package io.github.carlshg.notchs;

import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.DateFormat;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class Notchs extends Application {
    static final String OVERLAY_CHANNEL = "notch", FOCUS_CHANNEL = "focus";
    static final String ENABLED = "enabled", HIDE_LANDSCAPE = "hideLandscape", DX = "offsetX", DY = "offsetY";
    final Handler handler = new Handler(Looper.getMainLooper());
    private final Set<Runnable> observers = new LinkedHashSet<>();
    final List<Task> tasks = new ArrayList<>();
    private boolean updatePosted;
    SharedPreferences prefs;
    MediaSource media;
    FocusTimer timer;
    int taskRevision;
    int battery = -1;
    boolean charging;

    static final class Task {
        final String id, title;
        boolean done;
        Task(String id, String title, boolean done) { this.id = id; this.title = title; this.done = done; }
    }

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("notchs", MODE_PRIVATE);
        timer = new FocusTimer(prefs.getInt("phase", FocusTimer.READY),
                prefs.getInt("minutes", 25), prefs.getLong("value", 0));
        if (prefs.getInt("timerBoot", -1) != bootCount() && timer.phase == FocusTimer.RUNNING) {
            saveTimer(timer.afterBootChange());
        }
        try {
            JSONArray saved = new JSONArray(prefs.getString("tasks", "[]"));
            for (int i = 0; i < saved.length(); i++) {
                JSONArray task = saved.optJSONArray(i);
                if (task != null && task.length() == 3) {
                    tasks.add(new Task(task.getString(0), task.getString(1), task.getBoolean(2)));
                }
            }
        } catch (JSONException ignored) { /* Start with any intact entries. */ }
        media = new MediaSource(this, this::signal);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(OVERLAY_CHANNEL, "Running notch", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(FOCUS_CHANNEL, "Focus timer", NotificationManager.IMPORTANCE_DEFAULT));
    }

    private int bootCount() { return Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, 0); }
    boolean enabled() { return prefs.getBoolean(ENABLED, false); }
    boolean hideLandscape() { return prefs.getBoolean(HIDE_LANDSCAPE, true); }

    void setting(String key, boolean value) { prefs.edit().putBoolean(key, value).apply(); signal(); }

    void offsets(int x, int y) { prefs.edit().putInt(DX, x).putInt(DY, y).apply(); signal(); }

    private void saveTasks() {
        taskRevision++;
        JSONArray array = new JSONArray();
        for (Task task : tasks) array.put(new JSONArray().put(task.id).put(task.title).put(task.done));
        prefs.edit().putString("tasks", array.toString()).apply();
        signal();
    }

    void addTask(String title) {
        String clean = title.trim();
        if (clean.isEmpty()) return;
        tasks.add(0, new Task(UUID.randomUUID().toString(), clean, false));
        saveTasks();
    }

    void toggle(Task task) { task.done = !task.done; saveTasks(); }
    void remove(Task task) { tasks.remove(task); saveTasks(); }

    String clock() { return DateFormat.getTimeFormat(this).format(new Date()); }

    private final BroadcastReceiver system = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                battery = level < 0 || scale <= 0 ? -1 : Math.round(100f * level / scale);
                charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            }
            signal();
        }
    };

    void watch(Runnable observer) {
        boolean first = observers.isEmpty();
        if (!observers.add(observer)) return;
        if (first) {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            f.addAction(Intent.ACTION_DATE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(system, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(system, f);
            media.start();
        }
        signal();
    }

    void unwatch(Runnable observer) {
        if (!observers.remove(observer) || !observers.isEmpty()) return;
        unregisterReceiver(system);
        media.stop();
        handler.removeCallbacks(update);
        updatePosted = false;
    }

    void signal() {
        if (updatePosted || observers.isEmpty()) return;
        handler.removeCallbacks(update);
        updatePosted = true;
        handler.post(update);
    }

    private final Runnable update = new Runnable() {
        @Override public void run() {
            updatePosted = false;
            finishIfDue();
            for (Runnable observer : new ArrayList<>(observers)) observer.run();
            if (!updatePosted && !observers.isEmpty() && timer.phase == FocusTimer.RUNNING) {
                long left = timer.remaining(SystemClock.elapsedRealtime());
                handler.postDelayed(this, left == 0 ? 1 : (left - 1) % 1000 + 1);
            }
        }
    };

    void toggleTimer() {
        if (finishIfDue()) return;
        setTimer(timer.toggle(SystemClock.elapsedRealtime()));
    }

    void resetTimer(int minutes) { setTimer(FocusTimer.ready(minutes)); }

    private void saveTimer(FocusTimer next) {
        timer = next;
        prefs.edit().putInt("phase", next.phase).putInt("minutes", next.minutes)
                .putLong("value", next.value).putInt("timerBoot", bootCount()).apply();
    }

    private void setTimer(FocusTimer next) {
        saveTimer(next);
        AlarmManager alarms = getSystemService(AlarmManager.class);
        PendingIntent alarm = PendingIntent.getBroadcast(this, 1, new Intent(this, FocusAlarm.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (next.phase == FocusTimer.RUNNING) {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, next.value, alarm);
        } else alarms.cancel(alarm);
        signal();
    }

    boolean finishIfDue() {
        if (timer.phase != FocusTimer.RUNNING || timer.remaining(SystemClock.elapsedRealtime()) != 0) return false;
        setTimer(new FocusTimer(FocusTimer.FINISHED, timer.minutes, 0));
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED)) {
            manager.notify(2, new Notification.Builder(this, FOCUS_CHANNEL)
                    .setSmallIcon(R.drawable.ic_status).setContentTitle("Focus complete")
                    .setContentText("Your " + timer.minutes + "-minute session has finished.")
                    .setContentIntent(openApp("focus")).setAutoCancel(true).setLocalOnly(true).build());
        }
        return true;
    }

    PendingIntent openApp(String page) {
        Intent open = MainActivity.intent(this, page);
        return PendingIntent.getActivity(this, page.hashCode(), open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
