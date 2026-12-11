package io.github.carlshg.notchs;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;

final class MediaSource {
    private final MediaSessionManager manager;
    private final NotificationManager notifications;
    private final ComponentName access;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable changed;
    private final List<MediaController> sessions = new ArrayList<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessionListener = this::replace;
    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata ignored) { select(); }
        @Override public void onPlaybackStateChanged(PlaybackState ignored) { select(); }
        @Override public void onSessionDestroyed() { main.post(MediaSource.this::reload); }
    };
    private boolean observing, registered;
    private MediaController current;

    MediaSource(Context context, Runnable changed) {
        manager = context.getSystemService(MediaSessionManager.class);
        notifications = context.getSystemService(NotificationManager.class);
        access = new ComponentName(context, MediaAccess.class);
        this.changed = changed;
    }

    boolean allowed() { return notifications.isNotificationListenerAccessGranted(access); }

    void start() { observing = true; reload(); }

    void stop() {
        observing = false;
        disconnect();
    }

    void accessChanged() { main.post(this::reload); }

    private void disconnect() {
        if (registered) manager.removeOnActiveSessionsChangedListener(sessionListener);
        registered = false;
        for (MediaController session : sessions) session.unregisterCallback(callback);
        sessions.clear();
        current = null;
    }

    private void reload() {
        if (!observing) return;
        disconnect();
        if (allowed()) {
            try {
                manager.addOnActiveSessionsChangedListener(sessionListener, access, main);
                registered = true;
                replace(manager.getActiveSessions(access));
                return;
            } catch (SecurityException revoked) {
                disconnect();
            }
        }
        changed.run();
    }

    private void replace(List<MediaController> active) {
        if (!observing || !registered) return;
        for (MediaController session : sessions) session.unregisterCallback(callback);
        sessions.clear();
        if (active != null) sessions.addAll(active);
        for (MediaController session : sessions) session.registerCallback(callback, main);
        select();
    }

    private static boolean playing(MediaController session) {
        PlaybackState state = session == null ? null : session.getPlaybackState();
        return state != null && (state.getState() == PlaybackState.STATE_PLAYING
                || state.getState() == PlaybackState.STATE_BUFFERING
                || state.getState() == PlaybackState.STATE_CONNECTING);
    }

    private void select() {
        current = sessions.isEmpty() ? null : sessions.get(0);
        for (MediaController session : sessions) {
            if (playing(session)) { current = session; break; }
        }
        changed.run();
    }

    boolean hasPlayer() { return current != null; }
    boolean isPlaying() { return playing(current); }

    MediaDescription description() {
        MediaMetadata metadata = current == null ? null : current.getMetadata();
        return metadata == null ? null : metadata.getDescription();
    }

    String appName(Context context) {
        if (current == null) return "";
        String pkg = current.getPackageName();
        try {
            return context.getPackageManager().getApplicationLabel(
                    context.getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return pkg.substring(pkg.lastIndexOf('.') + 1);
        }
    }

    boolean supports(long requested) {
        PlaybackState state = current == null ? null : current.getPlaybackState();
        return state != null && (state.getActions() & requested) != 0;
    }

    long toggleActions() {
        return PlaybackState.ACTION_PLAY_PAUSE |
                (isPlaying() ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY);
    }

    void command(long action) {
        if (current == null || !supports(action)) return;
        MediaController.TransportControls controls = current.getTransportControls();
        if (action == PlaybackState.ACTION_SKIP_TO_PREVIOUS) controls.skipToPrevious();
        else if (action == PlaybackState.ACTION_SKIP_TO_NEXT) controls.skipToNext();
        else if (isPlaying()) controls.pause();
        else controls.play();
    }
}
