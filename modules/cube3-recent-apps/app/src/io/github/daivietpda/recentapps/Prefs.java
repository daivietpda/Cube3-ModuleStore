package io.github.daivietpda.recentapps;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

/** The settings. Their ranges and first values are those of the Ugoos AM6, except for the button. */
final class Prefs {
    static final int VERTICAL = 0;
    static final int HORIZONTAL = 1;
    static final int PERSPECTIVE = 2;

    /** Percent of the screen's width. */
    static final int MIN_SIZE = 25, MAX_SIZE = 80;
    /** Percent of the size of the card in the middle. */
    static final int MIN_UNFOCUSED = 30, MAX_UNFOCUSED = 90;
    /** Percent of a card's width; less than 0 puts the cards over each other. */
    static final int MIN_SPACING = -80, MAX_SPACING = 80;

    private final Context context;
    private final SharedPreferences saved;

    int type;
    int size;
    int unfocused;
    int spacing;
    boolean loop;
    int background;
    int opacity;
    int tint;

    Prefs(Context context) {
        this.context = context;
        saved = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        type = in(saved.getInt("type", HORIZONTAL), VERTICAL, PERSPECTIVE);
        size = in(saved.getInt("size", 30), MIN_SIZE, MAX_SIZE);
        unfocused = in(saved.getInt("unfocused", 80), MIN_UNFOCUSED, MAX_UNFOCUSED);
        spacing = in(saved.getInt("spacing", 0), MIN_SPACING, MAX_SPACING);
        loop = saved.getBoolean("loop", true);
        background = in(saved.getInt("background", 0), 0, Backdrop.COUNT - 1);
        opacity = in(saved.getInt("opacity", 100), 0, 100);
        tint = in(saved.getInt("tint", 50), 0, 100);
    }

    private static int in(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    void save() {
        saved.edit().putInt("type", type).putInt("size", size).putInt("unfocused", unfocused)
                .putInt("spacing", spacing).putBoolean("loop", loop).putInt("background", background)
                .putInt("opacity", opacity).putInt("tint", tint).apply();
    }

    /** All but the remote's button. */
    void reset() {
        saved.edit().clear().apply();
        load();
    }

    /**
     * Fire OS asks for an activity when the remote's Recents button is pressed. While ours is off,
     * the only answer is Amazon's page.
     */
    boolean button() {
        return context.getPackageManager().getComponentEnabledSetting(alias())
                != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
    }

    void setButton(boolean ours) {
        context.getPackageManager().setComponentEnabledSetting(alias(),
                ours ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }

    private ComponentName alias() {
        return new ComponentName(context, Link.PACKAGE + ".RecentsButton");
    }
}
