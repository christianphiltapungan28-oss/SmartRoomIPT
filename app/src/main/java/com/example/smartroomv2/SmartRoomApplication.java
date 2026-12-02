package com.example.smartroomv2;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.database.FirebaseDatabase;

public class SmartRoomApplication extends Application {
    private static final String PREFERENCES = "appearance";
    private static final String NIGHT_MODE = "night_mode";

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(savedNightMode(this));
        try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        } catch (Exception ignored) {
        }
    }

    static int savedNightMode(Context context) {
        return context.getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                .getInt(NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    static void setNightMode(Context context, int mode) {
        context.getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                .putInt(NIGHT_MODE, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    static boolean isLightTheme(Context context) {
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                != Configuration.UI_MODE_NIGHT_YES;
    }
}
