package com.kqbongda.live.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import com.kqbongda.live.MainActivity;
import com.kqbongda.live.R;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.FavoritesManager;
import com.kqbongda.live.util.TimeUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

/**
 * Home Screen Widget displaying today's top / live / favorited matches in Vietnam time (GMT+7).
 */
public class ScoreWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH_WIDGET = "com.kqbongda.live.widget.ACTION_REFRESH";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        triggerAsyncRefresh(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && ACTION_REFRESH_WIDGET.equals(intent.getAction())) {
            triggerAsyncRefresh(context);
        }
    }

    public static void triggerAsyncRefresh(Context context) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(appCtx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(appCtx, ScoreWidgetProvider.class));
        if (ids == null || ids.length == 0) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                List<Match> matches = FootballApiClient.getInstance().fetchTodayTopMatchesSync(8, true);
                updateAllWidgetsWithMatches(appCtx, matches);
            } catch (Exception ignored) {
            }
        });
    }

    public static void updateAllWidgetsWithMatches(Context context, List<Match> matches) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(appCtx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(appCtx, ScoreWidgetProvider.class));
        if (ids == null || ids.length == 0) return;

        List<Match> sorted = new ArrayList<>();
        if (matches != null) {
            FavoritesManager favMgr = FavoritesManager.getInstance(appCtx);
            for (Match m : matches) {
                boolean isFav = favMgr.isFavorite(m.getHomeTeamName()) || favMgr.isFavorite(m.getAwayTeamName());
                m.setFavorite(isFav);
                sorted.add(m);
            }
            Collections.sort(sorted, (a, b) -> {
                if (a.isLive() != b.isLive()) return a.isLive() ? -1 : 1;
                if (a.isFavorite() != b.isFavorite()) return a.isFavorite() ? -1 : 1;
                return 0;
            });
        }

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.US);
        sdf.setTimeZone(TimeUtils.VN_TIMEZONE);
        String updatedLabel = sdf.format(new Date()) + " VN";

        int[] rowIds = {R.id.tvWidgetMatch1, R.id.tvWidgetMatch2, R.id.tvWidgetMatch3, R.id.tvWidgetMatch4};

        for (int widgetId : ids) {
            RemoteViews views = new RemoteViews(appCtx.getPackageName(), R.layout.widget_live_scores);
            views.setTextViewText(R.id.tvWidgetUpdated, updatedLabel);

            Intent openApp = new Intent(appCtx, MainActivity.class);
            openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent openPi = PendingIntent.getActivity(appCtx, 501, openApp, flags);
            views.setOnClickPendingIntent(R.id.widgetRoot, openPi);

            Intent refreshIntent = new Intent(appCtx, ScoreWidgetProvider.class);
            refreshIntent.setAction(ACTION_REFRESH_WIDGET);
            PendingIntent refreshPi = PendingIntent.getBroadcast(appCtx, 502, refreshIntent, flags);
            views.setOnClickPendingIntent(R.id.btnWidgetRefresh, refreshPi);

            if (sorted.isEmpty()) {
                views.setTextViewText(R.id.tvWidgetMatch1, "Hôm nay chưa có trận nào thuộc các giải lớn.");
                views.setViewVisibility(R.id.tvWidgetMatch1, View.VISIBLE);
                for (int i = 1; i < rowIds.length; i++) {
                    views.setViewVisibility(rowIds[i], View.GONE);
                }
            } else {
                for (int i = 0; i < rowIds.length; i++) {
                    if (i < sorted.size()) {
                        views.setTextViewText(rowIds[i], formatWidgetMatchLine(sorted.get(i)));
                        views.setViewVisibility(rowIds[i], View.VISIBLE);
                    } else {
                        views.setViewVisibility(rowIds[i], View.GONE);
                    }
                }
            }
            mgr.updateAppWidget(widgetId, views);
        }
    }

    public static String formatWidgetMatchLine(Match m) {
        String home = (m.getHomeTeamShortName() != null && !m.getHomeTeamShortName().isEmpty())
                ? m.getHomeTeamShortName() : m.getHomeTeamName();
        String away = (m.getAwayTeamShortName() != null && !m.getAwayTeamShortName().isEmpty())
                ? m.getAwayTeamShortName() : m.getAwayTeamName();

        if (m.isLive()) {
            return "🔴 " + (m.getStatusDetail() != null ? m.getStatusDetail() : "LIVE")
                    + "  " + home + " " + m.getHomeScore() + " - " + m.getAwayScore() + " " + away;
        }
        if (m.isFinished()) {
            return "FT  " + home + " " + m.getHomeScore() + " - " + m.getAwayScore() + " " + away;
        }
        String time = m.getStatusDetail() != null ? m.getStatusDetail() : "--:--";
        return "⏰ " + time + "  " + home + " vs " + away;
    }
}
