package com.kqbongda.live;

import androidx.multidex.MultiDexApplication;

import com.kqbongda.live.util.AppSettings;
import com.kqbongda.live.util.ResponseCache;

public class KQBongDaApp extends MultiDexApplication {

    @Override
    public void onCreate() {
        super.onCreate();
        ResponseCache.getInstance().init(this);
        AppSettings.applySavedTheme(this);
    }
}
