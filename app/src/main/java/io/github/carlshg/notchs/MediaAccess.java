package io.github.carlshg.notchs;

import android.service.notification.NotificationListenerService;

/** Android uses listener access to authorize media session controls. Notification contents are unused. */
public final class MediaAccess extends NotificationListenerService {
    @Override public void onListenerConnected() {
        super.onListenerConnected();
        ((Notchs) getApplication()).media.accessChanged();
    }

    @Override public void onListenerDisconnected() {
        super.onListenerDisconnected();
        ((Notchs) getApplication()).media.accessChanged();
    }
}
