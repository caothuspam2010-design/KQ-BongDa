package com.kqbongda.live.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Persistent user personalization settings (theme, reminder lead time, live goal alerts).
 */
public final class AppSettings {

    private static final String PREF_NAME = "kq_bongda_settings";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_REMINDER_MINUTES = "reminder_minutes";
    private static final String KEY_GOAL_ALERTS = "goal_alerts_enabled";

    public static final int THEME_DARK = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_SYSTEM = 2;

    public static final int DEFAULT_REMINDER_MINUTES = 15;

    private AppSettings() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getThemeMode(Context context) {
        if (context == null) return THEME_DARK;
        return prefs(context).getInt(KEY_THEME_MODE, THEME_DARK);
    }

    public static void setThemeMode(Context context, int mode) {
        if (context == null) return;
        int sanitized = (mode == THEME_LIGHT || mode == THEME_SYSTEM) ? mode : THEME_DARK;
        prefs(context).edit().putInt(KEY_THEME_MODE, sanitized).apply();
        applyThemeMode(sanitized);
    }

    public static void applySavedTheme(Context context) {
        applyThemeMode(getThemeMode(context));
    }

    public static void applyThemeMode(int mode) {
        if (mode == THEME_LIGHT) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (mode == THEME_SYSTEM) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
    }

    public static int getReminderLeadMinutes(Context context) {
        if (context == null) return DEFAULT_REMINDER_MINUTES;
        int mins = prefs(context).getInt(KEY_REMINDER_MINUTES, DEFAULT_REMINDER_MINUTES);
        if (mins != 15 && mins != 30 && mins != 60) {
            return DEFAULT_REMINDER_MINUTES;
        }
        return mins;
    }

    public static void setReminderLeadMinutes(Context context, int minutes) {
        if (context == null) return;
        int valid = (minutes == 30 || minutes == 60) ? minutes : 15;
        prefs(context).edit().putInt(KEY_REMINDER_MINUTES, valid).apply();
    }

    public static boolean isGoalAlertsEnabled(Context context) {
        if (context == null) return true;
        return prefs(context).getBoolean(KEY_GOAL_ALERTS, true);
    }

    public static void setGoalAlertsEnabled(Context context, boolean enabled) {
        if (context == null) return;
        prefs(context).edit().putBoolean(KEY_GOAL_ALERTS, enabled).apply();
    }
}
