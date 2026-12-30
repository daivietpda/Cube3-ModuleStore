package io.github.daivietpda.hwmonitor;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/** The settings: whole numbers, each with its first value and its range. */
final class Prefs {
    static final String SHOWN = "shown", ITEMS = "items", ITEMS_KNOWN = "items_known", BYTES = "bytes";
    /** The window. Its place is a percent of the room that is left beside it. */
    static final String HEADERS = "headers", ACROSS = "across", DOWN = "down", SIZE = "size", OPACITY = "opacity";
    /** The message. */
    static final String TELLS_DISPLAY = "tells_display", TELLS_AUDIO = "tells_audio", MESSAGE_COLOR = "message_color",
            MESSAGE_TOP = "message_top", MESSAGE_TIME = "message_time", MESSAGE_SIZE = "message_size",
            MESSAGE_OPACITY = "message_opacity";

    private static final Map<String, int[]> KNOWN = new HashMap<>();

    static {
        known(SHOWN, 1, 0, 1);
        known(ITEMS, Item.AT_FIRST, 0, Item.ALL);
        known(BYTES, 1, 0, 1);
        known(HEADERS, 0, 0, 1);
        known(ACROSS, 0, 0, 100);
        known(DOWN, 20, 0, 100);
        known(SIZE, 13, 8, 28);
        known(OPACITY, 60, 0, 100);
        known(TELLS_DISPLAY, 1, 0, 1);
        known(TELLS_AUDIO, 0, 0, 1);
        known(MESSAGE_COLOR, 0, 0, Message.COLORS.length - 1);
        known(MESSAGE_TOP, 1, 0, 1);
        known(MESSAGE_TIME, 5, 1, 12);
        known(MESSAGE_SIZE, 26, 14, 48);
        known(MESSAGE_OPACITY, 70, 0, 100);
    }

    private static void known(String name, int first, int min, int max) {
        KNOWN.put(name, new int[]{first, min, max});
    }

    private final SharedPreferences saved;

    Prefs(Context context) {
        saved = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int min(String name) {
        return KNOWN.get(name)[1];
    }

    static int max(String name) {
        return KNOWN.get(name)[2];
    }

    int get(String name) {
        if (name.equals(ITEMS)) return items();
        return Math.max(min(name), Math.min(max(name), saved.getInt(name, KNOWN.get(name)[0])));
    }

    /** An item that came with an update is as at first, also when others were chosen before. */
    private int items() {
        if (!saved.contains(ITEMS)) return Item.AT_FIRST;
        return Item.ALL & (saved.getInt(ITEMS, 0) | Item.AT_FIRST & ~saved.getInt(ITEMS_KNOWN, Item.OLD));
    }

    boolean is(String name) {
        return get(name) != 0;
    }

    void set(String name, int value) {
        SharedPreferences.Editor edit = saved.edit().putInt(name, value);
        if (name.equals(ITEMS)) edit.putInt(ITEMS_KNOWN, Item.ALL);
        edit.apply();
    }

    /** Written before this returns: Android may stop the app as soon as the daemon lets go of it. */
    void toggleShown() {
        saved.edit().putInt(SHOWN, is(SHOWN) ? 0 : 1).commit();
    }

    boolean has(int item) {
        return (get(ITEMS) & item) != 0;
    }

    /** All but whether the window is shown. */
    void reset() {
        int shown = get(SHOWN);
        saved.edit().clear().putInt(SHOWN, shown).apply();
    }
}
