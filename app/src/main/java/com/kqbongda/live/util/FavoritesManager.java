package com.kqbongda.live.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class FavoritesManager {

    private static final String PREF_NAME = "kq_bongda_favs";
    private static final String KEY_FAV_TEAMS = "fav_teams";

    private static FavoritesManager instance;
    private final SharedPreferences prefs;
    private final Set<String> favoriteTeams;

    private FavoritesManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        favoriteTeams = new HashSet<>(prefs.getStringSet(KEY_FAV_TEAMS, new HashSet<>()));
    }

    public static synchronized FavoritesManager getInstance(Context context) {
        if (instance == null) {
            instance = new FavoritesManager(context);
        }
        return instance;
    }

    public boolean isFavorite(String teamName) {
        if (teamName == null) return false;
        return favoriteTeams.contains(teamName.trim().toLowerCase(Locale.ROOT));
    }

    public void toggleFavorite(String teamName) {
        if (teamName == null) return;
        String key = teamName.trim().toLowerCase(Locale.ROOT);
        if (favoriteTeams.contains(key)) {
            favoriteTeams.remove(key);
        } else {
            favoriteTeams.add(key);
        }
        prefs.edit().putStringSet(KEY_FAV_TEAMS, new HashSet<>(favoriteTeams)).apply();
    }

    public void setFavorite(String teamName, boolean isFav) {
        if (teamName == null || teamName.trim().isEmpty()) return;
        String key = teamName.trim().toLowerCase(Locale.ROOT);
        if (isFav) {
            favoriteTeams.add(key);
        } else {
            favoriteTeams.remove(key);
        }
        prefs.edit().putStringSet(KEY_FAV_TEAMS, new HashSet<>(favoriteTeams)).apply();
    }

    public Set<String> getFavoriteTeams() {
        return favoriteTeams;
    }
}
