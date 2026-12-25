package io.github.daivietpda.voicesearch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After a restart or an update: waits for "OK Google" again, when that is on. */
public final class StartReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (WakeWordService.isOn(context)) WakeWordService.follow(context);
    }
}
