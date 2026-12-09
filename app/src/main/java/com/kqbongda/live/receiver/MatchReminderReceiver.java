package com.kqbongda.live.receiver;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.kqbongda.live.MainActivity;
import com.kqbongda.live.R;
import com.kqbongda.live.util.NotificationHelper;

public class MatchReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String matchId = intent.getStringExtra("match_id");
        String homeTeam = intent.getStringExtra("home_team");
        String awayTeam = intent.getStringExtra("away_team");
        String kickoffVn = intent.getStringExtra("kickoff_vn");
        String leagueName = intent.getStringExtra("league_name");

        if (homeTeam == null)
            homeTeam = "Đội nhà";
        if (awayTeam == null)
            awayTeam = "Đội khách";
        if (kickoffVn == null)
            kickoffVn = "sắp tới";

        NotificationHelper.createNotificationChannel(context);

        Intent openAppIntent = new Intent(context, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        int notifId = NotificationHelper.getSafeRequestCode(matchId);
        PendingIntent pi = PendingIntent.getActivity(context, notifId, openAppIntent, flags);

        // Clean up saved reminder after it fires so UI bell resets cleanly
        if (matchId != null) {
            NotificationHelper.removeReminderRecord(context, matchId);
        }

        Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);

        String title = "⚽ Sắp diễn ra: " + homeTeam + " vs " + awayTeam;
        String contentText = "Trận đấu (" + (leagueName != null ? leagueName : "Bóng Đá") + ") sẽ bắt đầu lúc "
                + kickoffVn + ". Đừng bỏ lỡ!";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_soccer)
                .setContentTitle(title)
                .setContentText(contentText)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(contentText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(soundUri)
                .setVibrate(new long[] { 0, 250, 200, 250 })
                .setAutoCancel(true)
                .setContentIntent(pi);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.notify(notifId, builder.build());
            } catch (SecurityException ignored) {
                // Permission revoked on Android 13+
            }
        }
    }
}
