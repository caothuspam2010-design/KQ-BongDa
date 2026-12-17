package com.kqbongda.live.util;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.receiver.GoalAlertReceiver;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Tracks score snapshots for favorited clubs and triggers instant goal / full-time alerts.
 */
public final class GoalAlertMonitor {

    private static final String PREF_NAME = "kq_goal_alert_snapshots";
    private static final String KEY_SNAPSHOTS = "match_snapshots_json";
    private static final int GOAL_ALARM_REQ_CODE = 7701;
    private static final long CHECK_INTERVAL_MS = 15 * 60 * 1000L;

    private static final Gson GSON = new Gson();
    private static final Type SNAPSHOT_MAP_TYPE = new TypeToken<Map<String, ScoreSnapshot>>() {}.getType();

    public static class ScoreSnapshot {
        public String homeScore;
        public String awayScore;
        public boolean live;
        public boolean finished;
        public long updatedAt;

        public ScoreSnapshot() {
        }

        public ScoreSnapshot(String homeScore, String awayScore, boolean live, boolean finished, long updatedAt) {
            this.homeScore = homeScore != null ? homeScore : "-";
            this.awayScore = awayScore != null ? awayScore : "-";
            this.live = live;
            this.finished = finished;
            this.updatedAt = updatedAt;
        }
    }

    public static class AlertNotification {
        public final String matchId;
        public final String title;
        public final String body;

        public AlertNotification(String matchId, String title, String body) {
            this.matchId = matchId;
            this.title = title;
            this.body = body;
        }
    }

    private GoalAlertMonitor() {
    }

    /**
     * Pure diff function comparing previous score snapshots against freshly fetched matches.
     */
    public static List<AlertNotification> detectAlerts(Map<String, ScoreSnapshot> previous,
                                                       List<Match> currentMatches,
                                                       Set<String> favoriteTeamsLower) {
        List<AlertNotification> alerts = new ArrayList<>();
        if (currentMatches == null || favoriteTeamsLower == null || favoriteTeamsLower.isEmpty()) {
            return alerts;
        }

        for (Match m : currentMatches) {
            if (m == null || m.getId() == null || m.getId().isEmpty()) continue;
            if (!isFavoriteMatch(m, favoriteTeamsLower)) continue;
            if (!m.isLive() && !m.isFinished()) continue;

            ScoreSnapshot prev = previous != null ? previous.get(m.getId()) : null;
            if (prev == null) {
                continue; // First observation establishes baseline without spamming old goals
            }

            int prevH = parseScore(prev.homeScore);
            int prevA = parseScore(prev.awayScore);
            int curH = parseScore(m.getHomeScore());
            int curA = parseScore(m.getAwayScore());

            String league = (m.getLeagueName() != null && !m.getLeagueName().isEmpty())
                    ? m.getLeagueName() : "Bóng Đá";
            String clock = (m.getStatusDetail() != null && !m.getStatusDetail().isEmpty())
                    ? (" (" + m.getStatusDetail() + ")") : "";

            if ((curH > prevH || curA > prevA) && (curH >= 0 && curA >= 0)) {
                String title = "⚽ VÀO! " + m.getHomeTeamName() + " " + curH + " - " + curA + " " + m.getAwayTeamName();
                StringBuilder body = new StringBuilder(league).append(clock);
                String scorers = m.getGoalScorersSummary();
                if (scorers != null && !scorers.trim().isEmpty()) {
                    body.append("\n").append(scorers);
                }
                alerts.add(new AlertNotification(m.getId(), title, body.toString()));
            } else if (!prev.finished && m.isFinished()) {
                String title = "🏁 HẾT GIỜ! " + m.getHomeTeamName() + " "
                        + m.getHomeScore() + " - " + m.getAwayScore() + " " + m.getAwayTeamName();
                String body = league + " • Trận đấu của đội yêu thích đã kết thúc.";
                alerts.add(new AlertNotification(m.getId(), title, body));
            }
        }
        return alerts;
    }

    public static synchronized void processMatches(Context context, List<Match> matches) {
        if (context == null || matches == null || matches.isEmpty()) return;
        if (!AppSettings.isGoalAlertsEnabled(context)) return;

        FavoritesManager favMgr = FavoritesManager.getInstance(context);
        Set<String> favs = favMgr.getFavoriteTeams();
        if (favs == null || favs.isEmpty()) return;

        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        Map<String, ScoreSnapshot> snapshots = loadSnapshots(sp);

        List<AlertNotification> alerts = detectAlerts(snapshots, matches, favs);
        for (AlertNotification alert : alerts) {
            NotificationHelper.sendGoalOrMatchAlert(context, alert.matchId, alert.title, alert.body);
        }

        long now = System.currentTimeMillis();
        long staleCutoff = now - (36L * 60 * 60 * 1000);
        Iterator<Map.Entry<String, ScoreSnapshot>> it = snapshots.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, ScoreSnapshot> e = it.next();
            if (e.getValue() == null || e.getValue().updatedAt < staleCutoff) {
                it.remove();
            }
        }

        for (Match m : matches) {
            if (m != null && m.getId() != null && !m.getId().isEmpty()
                    && (m.isLive() || m.isFinished())
                    && isFavoriteMatch(m, favs)) {
                snapshots.put(m.getId(), new ScoreSnapshot(
                        m.getHomeScore(), m.getAwayScore(), m.isLive(), m.isFinished(), now));
            }
        }
        sp.edit().putString(KEY_SNAPSHOTS, GSON.toJson(snapshots)).apply();
    }

    public static void syncBackgroundSchedule(Context context) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        AlarmManager am = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent intent = new Intent(appCtx, GoalAlertReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getBroadcast(appCtx, GOAL_ALARM_REQ_CODE, intent, flags);

        boolean shouldRun = AppSettings.isGoalAlertsEnabled(appCtx)
                && !FavoritesManager.getInstance(appCtx).getFavoriteTeams().isEmpty();

        if (shouldRun) {
            am.setInexactRepeating(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + CHECK_INTERVAL_MS,
                    CHECK_INTERVAL_MS,
                    pi
            );
        } else {
            am.cancel(pi);
        }
    }

    private static boolean isFavoriteMatch(Match m, Set<String> favLowerSet) {
        String home = m.getHomeTeamName() != null ? m.getHomeTeamName().trim().toLowerCase(Locale.ROOT) : "";
        String away = m.getAwayTeamName() != null ? m.getAwayTeamName().trim().toLowerCase(Locale.ROOT) : "";
        return (!home.isEmpty() && favLowerSet.contains(home))
                || (!away.isEmpty() && favLowerSet.contains(away));
    }

    private static int parseScore(String score) {
        if (score == null) return -1;
        String trimmed = score.trim();
        if (trimmed.isEmpty() || "-".equals(trimmed)) return 0;
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static Map<String, ScoreSnapshot> loadSnapshots(SharedPreferences sp) {
        try {
            String json = sp.getString(KEY_SNAPSHOTS, "");
            if (json != null && !json.isEmpty()) {
                Map<String, ScoreSnapshot> parsed = GSON.fromJson(json, SNAPSHOT_MAP_TYPE);
                if (parsed != null) return parsed;
            }
        } catch (Exception ignored) {
        }
        return new HashMap<>();
    }
}
