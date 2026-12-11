package io.github.carlshg.notchs;

import static io.github.carlshg.notchs.Ui.*;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity implements NotchPanel.Host {
    private static final int OVERLAY_REQUEST = 41, ALERT_REQUEST = 42;
    private Notchs app;
    private FrameLayout root;
    private NotchPanel preview;
    private PreviewStage stage;
    private TextView status, action, mediaNote, alertsNote, placeNote;
    private View light;
    private Switch hideLandscape;
    private boolean waitingForOverlay;
    private Boolean shownEnabled;
    private Insets safe = Insets.NONE;
    private ChecklistDialog checklist;
    private final Runnable observe = this::refresh;

    static Intent intent(Context c, String page) {
        return new Intent(c,MainActivity.class).putExtra("show",page)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        app = (Notchs) getApplication();
        getWindow().setDecorFitsSystemWindows(false);
        root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((v,insets) -> {
            safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            padRoot();
            return insets;
        });
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout main = column(this);
        pad(main,20,18,20,25);
        main.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout sheet = column(this);
        LinearLayout.LayoutParams sheetParams = lp(this,MATCH,WRAP);
        // Keep the companion readable on wide phones, foldables and in landscape.
        main.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int w = Math.min(dp(this,500),Math.max(1,r-l-main.getPaddingLeft()-main.getPaddingRight()));
            if (sheet.getLayoutParams().width != w) { sheet.getLayoutParams().width = w; sheet.requestLayout(); }
        });
        main.addView(sheet,sheetParams);
        scroll.addView(main);
        root.addView(scroll);
        setContentView(root);
        WindowInsetsController bars = getWindow().getInsetsController();
        if (bars != null) {
            int darkIcons = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            bars.setSystemBarsAppearance(darkIcons,darkIcons);
        }

        LinearLayout header = row(this);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.notchs_icon);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(mark,lp(this,42,42)); gap(header,10);
        TextView name = text(this,"Notchs",38,INK); medium(name); name.setLetterSpacing(-.055f);
        header.addView(name,weight(this,WRAP));
        LinearLayout badge = row(this); pad(badge,10,5,11,5); badge.setBackground(bg(this,0xffe6e7de,18));
        light = new View(this); badge.addView(light,lp(this,7,7)); gap(badge,6);
        status = text(this,"",12,SUB); mono(status); badge.addView(status);
        header.addView(badge,lp(this,WRAP,WRAP)); sheet.addView(header,lp(this,MATCH,54));

        gap(sheet,20);
        sheet.addView(section("Live preview"));
        gap(sheet,10);
        boolean expanded = saved == null || saved.getBoolean("expanded",true);
        preview = new NotchPanel(this,expanded,this);
        if (saved != null && expanded) preview.select(NotchPanel.Page.valueOf(saved.getString("page","DAY")));
        stage = new PreviewStage(this,preview);
        sheet.addView(stage,lp(this,MATCH,WRAP));
        gap(sheet,12);
        action = button(this,"Enable notch",RED,WHITE,this::toggleOverlay);
        sheet.addView(action,lp(this,MATCH,52));

        gap(sheet,24);
        sheet.addView(section("Controls")); gap(sheet,10);
        LinearLayout settings = column(this); settings.setBackground(bg(this,WHITE,20)); pad(settings,12,2,12,2);
        mediaNote = setting(settings,R.drawable.ic_music,"Media controls",() -> open("media"));
        divider(settings);
        alertsNote = setting(settings,R.drawable.ic_bell,"Timer alerts",this::openAlerts);
        divider(settings);
        placeNote = setting(settings,R.drawable.ic_position,"Notch position",this::placement);
        divider(settings);
        LinearLayout rotation = row(this); pad(rotation,3,7,3,7);
        rotation.addView(icon(this,R.drawable.ic_landscape,SUB),lp(this,21,21)); gap(rotation,12);
        rotation.addView(text(this,"Hide in landscape",15,INK),weight(this,WRAP));
        hideLandscape = new Switch(this);
        hideLandscape.setContentDescription("Hide in landscape");
        hideLandscape.setChecked(app.hideLandscape());
        hideLandscape.setOnCheckedChangeListener((v,b) -> app.setting(Notchs.HIDE_LANDSCAPE,b));
        rotation.addView(hideLandscape,lp(this,WRAP,48));
        rotation.setOnClickListener(v -> hideLandscape.toggle());
        settings.addView(rotation,lp(this,MATCH,62));
        sheet.addView(settings,lp(this,MATCH,WRAP));
        refresh();
        if (saved != null) {
            waitingForOverlay = saved.getBoolean("waiting");
            if (saved.containsKey("draft")) showChecklist(saved.getString("draft",""));
        } else route(getIntent());
    }

    private TextView section(String title) {
        TextView label = text(this,title,17,INK); medium(label);
        label.setAccessibilityHeading(true); return label;
    }

    private TextView setting(LinearLayout parent, int symbol, String title, Runnable open) {
        LinearLayout row = row(this);
        pad(row,3,6,3,6); row.setBackground(ripple(this,WHITE,12)); row.setFocusable(true);
        row.setOnClickListener(v -> open.run());
        row.addView(icon(this,symbol,SUB),lp(this,21,21)); gap(row,12);
        LinearLayout labels = column(this);
        labels.addView(text(this,title,15,INK)); gap(labels,3);
        TextView sub = text(this,"",12,SUB);
        labels.addView(sub); row.addView(labels,weight(this,WRAP));
        row.addView(icon(this,R.drawable.ic_forward,SUB),lp(this,16,16));
        row.setMinimumHeight(dp(this,62));
        parent.addView(row,lp(this,MATCH,WRAP));
        return sub;
    }

    private void divider(LinearLayout l) {
        View line = new View(this); line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH,1);
        p.leftMargin=dp(this,36); l.addView(line,p);
    }

    private void padRoot() {
        int extra = app.enabled() && !(app.hideLandscape() && getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                ? dp(this,46 + Math.max(0,app.prefs.getInt(Notchs.DY,0))) : 0;
        root.setPadding(safe.left,safe.top+extra,safe.right,safe.bottom);
    }

    private void refresh() {
        boolean on = app.enabled() && Settings.canDrawOverlays(this);
        if (shownEnabled == null || shownEnabled != on) {
            shownEnabled = on;
            status.setText(on ? "On" : "Off");
            light.setBackground(bg(this,on ? RED : 0xff74786d,8));
            action.setText(on ? "Turn off notch" : "Enable notch");
            action.setBackground(ripple(this,on ? INK : RED,26));
        }
        mediaNote.setText(app.media.allowed() ? "Connected to Android media sessions" : "Connect your music player");
        alertsNote.setText(alertsEnabled() ? "Enabled" : "Off");
        int x = app.prefs.getInt(Notchs.DX,0), y = app.prefs.getInt(Notchs.DY,0);
        placeNote.setText(x == 0 && y == 0 ? "Automatic camera alignment" : "Custom offset");
        if (hideLandscape.isChecked() != app.hideLandscape()) hideLandscape.setChecked(app.hideLandscape());
        padRoot();
    }

    private void toggleOverlay() {
        if (app.enabled()) {
            app.setting(Notchs.ENABLED,false);
            stopService(new Intent(this,OverlayService.class));
        } else if (Settings.canDrawOverlays(this)) startNotch();
        else {
            waitingForOverlay = true;
            Intent grant = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:" + getPackageName()));
            try { startActivityForResult(grant,OVERLAY_REQUEST); }
            catch (ActivityNotFoundException e) {
                waitingForOverlay = false;
                Toast.makeText(this,"Open Android’s “Display over other apps” setting for Notchs.",Toast.LENGTH_LONG).show();
            }
        }
        refresh();
    }

    private void startNotch() {
        app.setting(Notchs.ENABLED,true);
        startForegroundService(new Intent(this,OverlayService.class));
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        // Start after onResume, when this activity is eligible to start a foreground service.
        if (request == OVERLAY_REQUEST) waitingForOverlay = Settings.canDrawOverlays(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (waitingForOverlay && Settings.canDrawOverlays(this)) {
            waitingForOverlay=false;
            startNotch();
        } else if (app.enabled()) {
            if (Settings.canDrawOverlays(this)) startForegroundService(new Intent(this,OverlayService.class));
            else { app.setting(Notchs.ENABLED,false); stopService(new Intent(this,OverlayService.class)); }
        }
        app.media.accessChanged();
        refresh();
    }
    @Override protected void onStart() { super.onStart(); app.watch(observe); }
    @Override protected void onStop() { app.unwatch(observe); super.onStop(); }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent); route(intent);
    }
    private void route(Intent intent) {
        String to = intent.getStringExtra("show");
        intent.removeExtra("show");
        if (to != null && !to.equals("home")) root.post(() -> open(to));
    }

    @Override public void sizeChanged() { if (stage != null) stage.requestLayout(); }
    @Override public void open(String destination) {
        switch (destination) {
            case "focus": preview.select(NotchPanel.Page.FOCUS); break;
            case "tasks": showChecklist(""); break;
            case "media":
                Intent detail = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                                new ComponentName(this,MediaAccess.class).flattenToString());
                openSettings(detail,new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                break;
            default: break;
        }
    }

    private boolean alertsEnabled() {
        NotificationManager notifications = getSystemService(NotificationManager.class);
        return notifications.areNotificationsEnabled() && notifications.getNotificationChannel(Notchs.FOCUS_CHANNEL)
                .getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private void openAlerts() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED && !app.prefs.getBoolean("askedAlerts",false)) {
            app.prefs.edit().putBoolean("askedAlerts",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},ALERT_REQUEST);
        } else {
            Intent settings = new Intent(getSystemService(NotificationManager.class).areNotificationsEnabled()
                    ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS : Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID,Notchs.FOCUS_CHANNEL);
            openSettings(settings,new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
        }
    }

    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if (code == ALERT_REQUEST) refresh();
    }

    private void openSettings(Intent first, Intent fallback) {
        try { startActivity(first); }
        catch (ActivityNotFoundException missing) {
            try { startActivity(fallback); }
            catch (ActivityNotFoundException ignored) {
                Toast.makeText(this,"This setting is available from Android Settings.",Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showChecklist(String draft) {
        if (checklist != null && checklist.dialog.isShowing()) return;
        checklist = new ChecklistDialog(this,draft);
        checklist.show();
    }

    private void placement() {
        LinearLayout content = column(this); pad(content,23,10,23,4);
        TextView help = text(this,"Start with automatic alignment. Adjust the offset if the notch sits off-center.",14,SUB);
        content.addView(help); gap(content,12);
        SeekBar horizontal = offset(content,true,-40,40);
        SeekBar vertical = offset(content,false,-12,40);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Notch position").setView(content)
                .setPositiveButton("Done",null).setNeutralButton("Reset",null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            horizontal.setProgress(40); vertical.setProgress(12); app.offsets(0,0);
        }));
        dialog.show();
    }

    private SeekBar offset(LinearLayout host, boolean horizontal, int min, int max) {
        String title = horizontal ? "Horizontal" : "Vertical";
        int current = app.prefs.getInt(horizontal ? Notchs.DX : Notchs.DY,0);
        TextView label = text(this,title + "  " + current + " dp",14,INK);
        host.addView(label,lp(this,MATCH,30));
        SeekBar bar = new SeekBar(this); bar.setContentDescription(title + " offset");
        bar.setMax(max-min); bar.setProgress(current-min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user) {
                int value = progress+min;
                label.setText(title + "  " + value + " dp");
                if (user) app.offsets(horizontal ? value : app.prefs.getInt(Notchs.DX,0),
                        horizontal ? app.prefs.getInt(Notchs.DY,0) : value);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        host.addView(bar,lp(this,MATCH,48)); return bar;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("waiting",waitingForOverlay);
        out.putBoolean("expanded",preview.expanded());
        out.putString("page",preview.page().name());
        if (checklist != null && checklist.dialog.isShowing()) out.putString("draft",checklist.input.getText().toString());
    }
}
