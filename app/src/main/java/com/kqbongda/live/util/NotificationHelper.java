package com.kqbongda.live.util;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.kqbongda.live.MainActivity;
import com.kqbongda.live.R;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.receiver.MatchReminderReceiver;

import java.lang.reflect.Type;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public class NotificationHelper {

    public static final String CHANNEL_ID = "match_reminders_channel";
    public static final String CHANNEL_NAME = "Nhắc nhở trận đấu bóng đá";
    private static final String TAG = "NotificationHelper";
    private static final String PREF_NAME = "match_reminders_pref";
    private static final String KEY_REMINDERS = "active_reminders";
    private static final String KEY_REMINDER_PAYLOADS = "reminder_payloads_json";

    private static final Gson GSON = new Gson();
    private static final Type PAYLOAD_MAP_TYPE = new TypeToken<Map<String, SavedReminder>>() {}.getType();

    private static Set<String> cachedReminderIds;

    public static class SavedReminder {
        public String matchId;
        public String homeTeam;
        public String awayTeam;
        public String kickoffVn;
        public String leagueName;
        public long triggerTimeMillis;
        public long matchKickoffMillis;
    }

    private static synchronized Set<String> getReminderIdSet(Context context) {
        if (cachedReminderIds == null) {
            SharedPreferences sp = context.getApplicationContext()
                    .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            cachedReminderIds = new HashSet<>(sp.getStringSet(KEY_REMINDERS, new HashSet<>()));
        }
        return cachedReminderIds;
    }

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Thông báo nhắc nhở khi trận đấu bóng đá sắp diễn ra");
                channel.enableVibration(true);
                channel.setVibrationPattern(new long[]{0, 250, 200, 250});
                nm.createNotificationChannel(channel);
            }
        }
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    public static synchronized boolean isReminderSet(Context context, String matchId) {
        if (matchId == null || context == null) return false;
        return getReminderIdSet(context).contains(matchId);
    }

    public static void toggleMatchReminder(Context context, Match match) {
        if (match == null || match.getId() == null) return;
        if (isReminderSet(context, match.getId())) {
            cancelMatchReminder(context, match.getId());
        } else {
            scheduleMatchReminder(context, match);
        }
    }

    /**
     * Computes reminder trigger time (15 minutes before kickoff), or -1 if kickoff time
     * is missing, invalid, or already passed.
     */
    public static long computeReminderTriggerTime(String rawDateIso, long nowMillis) {
        if (rawDateIso == null || rawDateIso.trim().isEmpty()) {
            return -1L;
        }
        Date matchDate = TimeUtils.parseIsoDate(rawDateIso);
        if (matchDate == null) {
            return -1L;
        }
        long matchMillis = matchDate.getTime();
        if (matchMillis <= nowMillis) {
            return -1L;
        }
        long reminderTime = matchMillis - (15 * 60 * 1000L);
        return Math.max(nowMillis + 5_000L, reminderTime);
    }

    public static boolean scheduleMatchReminder(Context context, Match match) {
        if (context == null || match == null || match.getId() == null) return false;
        createNotificationChannel(context);

        long now = System.currentTimeMillis();
        long triggerTime = computeReminderTriggerTime(match.getRawDateIso(), now);
        if (triggerTime <= 0L) {
            return false;
        }
        Date matchDate = TimeUtils.parseIsoDate(match.getRawDateIso());
        long matchMillis = matchDate != null ? matchDate.getTime() : 0L;

        SavedReminder sr = new SavedReminder();
        sr.matchId = match.getId();
        sr.homeTeam = match.getHomeTeamName();
        sr.awayTeam = match.getAwayTeamName();
        sr.kickoffVn = match.getKickoffTimeVn() != null ? match.getKickoffTimeVn() : match.getMatchDate();
        sr.leagueName = match.getLeagueName();
        sr.triggerTimeMillis = triggerTime;
        sr.matchKickoffMillis = matchMillis;

        scheduleAlarmFromSaved(context.getApplicationContext(), sr);

        synchronized (NotificationHelper.class) {
            SharedPreferences sp = context.getApplicationContext()
                    .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            Set<String> set = new HashSet<>(getReminderIdSet(context));
            set.add(match.getId());
            cachedReminderIds = set;

            Map<String, SavedReminder> map = loadSavedReminders(sp);
            map.put(match.getId(), sr);

            sp.edit()
                    .putStringSet(KEY_REMINDERS, new HashSet<>(set))
                    .putString(KEY_REMINDER_PAYLOADS, GSON.toJson(map))
                    .apply();
        }
        return true;
    }

    private static void scheduleAlarmFromSaved(Context context, SavedReminder sr) {
        Intent intent = new Intent(context, MatchReminderReceiver.class);
        intent.putExtra("match_id", sr.matchId);
        intent.putExtra("home_team", sr.homeTeam);
        intent.putExtra("away_team", sr.awayTeam);
        intent.putExtra("kickoff_vn", sr.kickoffVn);
        intent.putExtra("league_name", sr.leagueName);

        int reqCode = getSafeRequestCode(sr.matchId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, intent, flags);
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            scheduleAlarmSafely(am, sr.triggerTimeMillis, pi);
        }
    }

    @SuppressLint("MissingPermission")
    private static void scheduleAlarmSafely(AlarmManager am, long triggerTime, PendingIntent pi) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            }
        } catch (SecurityException e) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            }
        }
    }

    public static void cancelMatchReminder(Context context, String matchId) {
        if (context == null || matchId == null) return;
        Context appContext = context.getApplicationContext();
        Intent intent = new Intent(appContext, MatchReminderReceiver.class);
        int reqCode = getSafeRequestCode(matchId);
        int flags = PendingIntent.FLAG_NO_CREATE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getBroadcast(appContext, reqCode, intent, flags);
        if (pi != null) {
            AlarmManager am = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
            if (am != null) {
                am.cancel(pi);
            }
            pi.cancel();
        }
        removeReminderRecord(appContext, matchId);
    }

    public static synchronized void removeReminderRecord(Context context, String matchId) {
        if (context == null || matchId == null) return;
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        Set<String> set = new HashSet<>(getReminderIdSet(context));
        set.remove(matchId);
        cachedReminderIds = set;

        Map<String, SavedReminder> map = loadSavedReminders(sp);
        map.remove(matchId);

        sp.edit()
                .putStringSet(KEY_REMINDERS, new HashSet<>(set))
                .putString(KEY_REMINDER_PAYLOADS, GSON.toJson(map))
                .apply();
    }

    /**
     * Re-registers valid future reminders after device reboot or app startup and prunes expired entries.
     */
    public static synchronized void rescheduleSavedReminders(Context context) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        createNotificationChannel(appContext);
        SharedPreferences sp = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        Set<String> set = new HashSet<>(getReminderIdSet(appContext));
        Map<String, SavedReminder> map = loadSavedReminders(sp);

        long now = System.currentTimeMillis();
        boolean changed = false;

        Iterator<Map.Entry<String, SavedReminder>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, SavedReminder> entry = it.next();
            SavedReminder sr = entry.getValue();
            if (sr == null || (sr.matchKickoffMillis > 0 && sr.matchKickoffMillis <= now)
                    || (sr.matchKickoffMillis == 0 && sr.triggerTimeMillis <= now)) {
                set.remove(entry.getKey());
                it.remove();
                changed = true;
            } else {
                if (sr.triggerTimeMillis <= now) {
                    sr.triggerTimeMillis = now + 5_000L;
                }
                scheduleAlarmFromSaved(appContext, sr);
            }
        }

        // Prune orphaned reminder IDs missing from payload map
        Iterator<String> idIt = set.iterator();
        while (idIt.hasNext()) {
            String id = idIt.next();
            if (!map.containsKey(id)) {
                idIt.remove();
                changed = true;
            }
        }

        cachedReminderIds = set;
        if (changed) {
            sp.edit()
                    .putStringSet(KEY_REMINDERS, new HashSet<>(set))
                    .putString(KEY_REMINDER_PAYLOADS, GSON.toJson(map))
                    .apply();
        }
    }

    private static Map<String, SavedReminder> loadSavedReminders(SharedPreferences sp) {
        try {
            String json = sp.getString(KEY_REMINDER_PAYLOADS, "");
            if (json != null && !json.isEmpty()) {
                Map<String, SavedReminder> parsed = GSON.fromJson(json, PAYLOAD_MAP_TYPE);
                if (parsed != null) return parsed;
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse saved reminders JSON: " + e.getMessage());
        }
        return new HashMap<>();
    }

    public static int getSafeRequestCode(String matchId) {
        return matchId != null ? (matchId.hashCode() & 0x7fffffff) : 1001;
    }

    public static void sendImmediateTestNotification(Context context, String homeTeam, String awayTeam, String kickoffTime) {
        createNotificationChannel(context);

        Intent intent = new Intent(context, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(context, 999, intent, flags);

        Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_soccer)
                .setContentTitle("⚽ Sắp diễn ra: " + homeTeam + " vs " + awayTeam)
                .setContentText("Trận đấu sẽ bắt đầu lúc " + kickoffTime + " (Giờ VN). Đừng bỏ lỡ!")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Trận đấu tâm điểm giữa " + homeTeam + " và " + awayTeam + " sẽ khởi tranh lúc " + kickoffTime + " theo Giờ Việt Nam (GMT+7). Mở ứng dụng ngay để theo dõi trực tiếp!"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(soundUri)
                .setVibrate(new long[]{0, 250, 200, 250})
                .setAutoCancel(true)
                .setContentIntent(pi);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.notify(999, builder.build());
            } catch (SecurityException e) {
                Log.w(TAG, "Missing notification permission for test notification: " + e.getMessage());
            }
        }
    }
}
