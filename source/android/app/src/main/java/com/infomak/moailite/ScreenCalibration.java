package com.infomak.moailite;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

/** Physical screen margins. Does not change stream resolution or device settings. */
public final class ScreenCalibration {
    private ScreenCalibration() {}
    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("moai_lite_preferences", Context.MODE_PRIVATE);
    }
    public static boolean configured(Context context) {
        return prefs(context).getBoolean("screen_calibrated", false);
    }
    public static int clamp(int value) { return Math.max(0, Math.min(80, value)); }
    public static int horizontal(Context context) {
        return clamp(prefs(context).getInt("screen_margin_x", 20));
    }
    public static int vertical(Context context) {
        return clamp(prefs(context).getInt("screen_margin_y", 20));
    }
    public static void save(Context context, int x, int y) {
        prefs(context).edit().putInt("screen_margin_x", clamp(x))
                .putInt("screen_margin_y", clamp(y)).putBoolean("screen_calibrated", true).apply();
    }
    public static void apply(Context context, View view) {
        int x=horizontal(context), y=vertical(context);
        view.setPadding(x,y,x,y);
    }
    public static void fullscreen(Activity activity) {
        activity.getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
}

