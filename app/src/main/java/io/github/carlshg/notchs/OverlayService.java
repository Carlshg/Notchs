package io.github.carlshg.notchs;

import static io.github.carlshg.notchs.Ui.dp;
import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.ContextThemeWrapper;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.FrameLayout;
import android.widget.Toast;

public final class OverlayService extends Service implements NotchPanel.Host {
    private static final String STOP = "io.github.carlshg.notchs.STOP";
    private Notchs app;
    private Context windowContext;
    private WindowManager windows;
    private FrameLayout window;
    private NotchPanel panel;
    private boolean started;
    private final Runnable relayout = this::reconcile;
    private final SharedPreferences.OnSharedPreferenceChangeListener settings = (prefs, key) -> {
        if (Notchs.DX.equals(key) || Notchs.DY.equals(key) || Notchs.HIDE_LANDSCAPE.equals(key)
                || Notchs.ENABLED.equals(key)) reconcile();
    };
    private final AppOpsManager.OnOpChangedListener grant = (op, pkg) -> {
        if (getPackageName().equals(pkg)) app.handler.post(relayout);
    };
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) hideWindow();
            else reconcile();
        }
    };
    private final DisplayManager.DisplayListener display = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) {}
        @Override public void onDisplayRemoved(int id) { if (id == Display.DEFAULT_DISPLAY) hideWindow(); }
        @Override public void onDisplayChanged(int id) {
            if (id == Display.DEFAULT_DISPLAY) app.handler.post(relayout);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        app = (Notchs) getApplication();
        DisplayManager displays = getSystemService(DisplayManager.class);
        Display primary = displays.getDisplay(Display.DEFAULT_DISPLAY);
        Context visual = createDisplayContext(primary).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        windowContext = new ContextThemeWrapper(visual, R.style.AppTheme);
        windows = visual.getSystemService(WindowManager.class);
        app.prefs.registerOnSharedPreferenceChangeListener(settings);
        getSystemService(AppOpsManager.class).startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, getPackageName(), grant);
        displays.registerDisplayListener(display, app.handler);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON); filter.addAction(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screen,filter);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            disable();
            return START_NOT_STICKY;
        }
        PendingIntent stop = PendingIntent.getService(this,0,new Intent(this,OverlayService.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new Notification.Builder(this,Notchs.OVERLAY_CHANNEL)
                .setSmallIcon(R.drawable.ic_status).setContentTitle("Notchs is on")
                .setContentText("Tap for settings or turn off the notch.")
                .setContentIntent(app.openApp("home")).setLocalOnly(true).setOngoing(true)
                .addAction(new Notification.Action.Builder(null,"Turn off",stop).build()).build();
        startForeground(1,notification);
        started = true;
        reconcile();
        return app.enabled() ? START_STICKY : START_NOT_STICKY;
    }

    private void disable() {
        started = false;
        app.setting(Notchs.ENABLED,false);
        hideWindow();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void reconcile() {
        if (!started) return;
        if (!app.enabled() || !Settings.canDrawOverlays(this)) { disable(); return; }
        WindowMetrics metrics = windows.getMaximumWindowMetrics();
        Rect bounds = metrics.getBounds();
        boolean landscape = bounds.width() > bounds.height();
        if ((landscape && app.hideLandscape()) || !getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            hideWindow();
            return;
        }
        boolean attach = window == null;
        if (attach) {
            window = new FrameLayout(windowContext) {
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE && panel != null && panel.expanded()) {
                        panel.setExpanded(false);
                        return true;
                    }
                    return super.dispatchTouchEvent(event);
                }
            };
            panel = new NotchPanel(windowContext,false,this);
            window.addView(panel,new FrameLayout.LayoutParams(-1,-2));
        }
        WindowInsets insets = metrics.getWindowInsets();
        Insets bars = insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        DisplayCutout cutout = insets.getDisplayCutout();
        Rect camera = cutout == null ? new Rect() : cutout.getBoundingRectTop();
        int offsetX = dp(windowContext,app.prefs.getInt(Notchs.DX,0));
        Placement p = Placement.fit(bounds.width(),bounds.height(),bars.left,bars.right,bars.top,bars.bottom,
                camera.centerX(),camera.top,camera.bottom,dp(windowContext,panel.expanded() ? 350 : 118),
                dp(windowContext,10),offsetX,
                dp(windowContext,app.prefs.getInt(Notchs.DY,0)));
        panel.geometry(p.headroom,p.maxHeight,camera.centerX()+offsetX-p.x,camera.width());
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (panel.expanded()) flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(p.width,WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = p.x; params.y = p.y;
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        params.setFitInsetsTypes(0);
        params.setTitle("Notchs camera notch");
        try {
            if (attach) windows.addView(window,params);
            else windows.updateViewLayout(window,params);
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException | SecurityException unavailable) {
            Toast.makeText(this,"Android could not show the notch. Check display access in Notchs.",Toast.LENGTH_LONG).show();
            disable();
        }
    }

    private void hideWindow() {
        if (window != null && window.isAttachedToWindow()) windows.removeViewImmediate(window);
        window = null; panel = null;
    }

    @Override public void sizeChanged() { reconcile(); }

    @Override public void open(String destination) {
        if (panel != null) panel.setExpanded(false);
        startActivity(MainActivity.intent(this,destination));
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (app != null) app.handler.post(relayout);
    }

    @Override public void onDestroy() {
        started = false;
        app.handler.removeCallbacks(relayout);
        hideWindow();
        app.prefs.unregisterOnSharedPreferenceChangeListener(settings);
        getSystemService(DisplayManager.class).unregisterDisplayListener(display);
        getSystemService(AppOpsManager.class).stopWatchingMode(grant);
        unregisterReceiver(screen);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
