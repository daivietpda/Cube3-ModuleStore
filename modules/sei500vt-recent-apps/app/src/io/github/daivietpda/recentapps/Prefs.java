package io.github.daivietpda.recentapps;

import android.content.Context;
import android.content.SharedPreferences;

/** How the window looks. The ranges and first values are those of the Ugoos AM6. The remote's buttons are {@link Daemon}'s. */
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

    private final SharedPreferences saved;

    int type;
    int size;
    int unfocused;
    int spacing;
    boolean loop;
    int background;
    int opacity;
    int tint;
    /** What Android calls the button that opens the window, or "". */
    String button;

    Prefs(Context context) {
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
        button = saved.getString("button", "");
    }

    private static int in(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    void save() {
        saved.edit().putInt("type", type).putInt("size", size).putInt("unfocused", unfocused)
                .putInt("spacing", spacing).putBoolean("loop", loop).putInt("background", background)
                .putInt("opacity", opacity).putInt("tint", tint).putString("button", button).apply();
    }

    /** How the window looks, as at first. */
    void reset() {
        saved.edit().clear().putString("button", button).apply();
        load();
    }
}
