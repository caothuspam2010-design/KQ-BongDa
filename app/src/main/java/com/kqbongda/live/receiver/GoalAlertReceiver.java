package com.kqbongda.live.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.AppSettings;
import com.kqbongda.live.util.GoalAlertMonitor;
import com.kqbongda.live.util.NetworkUtils;
import com.kqbongda.live.widget.ScoreWidgetProvider;

import java.util.List;
import java.util.concurrent.Executors;

/**
 * Periodically polls today's top leagues in the background to trigger live Goal Alerts
 * for favorited clubs and keep home screen widgets fresh.
 */
public class GoalAlertReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        if (!AppSettings.isGoalAlertsEnabled(appCtx) || !NetworkUtils.isNetworkAvailable(appCtx)) {
            return;
        }

        final PendingResult pendingResult = goAsync();
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                List<Match> matches = FootballApiClient.getInstance().fetchTodayTopMatchesSync(8, true);
                if (matches != null && !matches.isEmpty()) {
                    GoalAlertMonitor.processMatches(appCtx, matches);
                    ScoreWidgetProvider.updateAllWidgetsWithMatches(appCtx, matches);
                }
            } catch (Exception ignored) {
            } finally {
                pendingResult.finish();
            }
        });
    }
}
