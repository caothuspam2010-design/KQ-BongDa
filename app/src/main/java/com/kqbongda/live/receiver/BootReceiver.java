package com.kqbongda.live.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.kqbongda.live.util.GoalAlertMonitor;
import com.kqbongda.live.util.NotificationHelper;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            Context appCtx = context.getApplicationContext();
            NotificationHelper.rescheduleSavedReminders(appCtx);
            GoalAlertMonitor.syncBackgroundSchedule(appCtx);
        }
    }
}
