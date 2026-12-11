package io.github.carlshg.notchs;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class FocusAlarm extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        ((Notchs) context.getApplicationContext()).finishIfDue();
    }
}
