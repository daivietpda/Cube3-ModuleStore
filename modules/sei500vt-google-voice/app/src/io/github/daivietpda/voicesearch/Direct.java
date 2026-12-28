package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/** The setting that opens a channel as soon as its name was said: off, or in which app. */
final class Direct {
    /** Google asking twice for one search must not open it twice. Coming back to its results asks nothing. */
    private static final long AGAIN_MS = 5000;
    private static String lastWords = "";
    private static long lastTime;

    private Direct() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    private static List<ChannelRow> choices(Context context) {
        List<ChannelRow> rows = new ArrayList<>();
        for (Row row : Row.ALL) {
            if (row instanceof ChannelRow && row.app(context) != null && row.isOn(context)) rows.add((ChannelRow) row);
        }
        return rows;
    }

    /** The row whose app opens channels, or null when this is off. */
    static ChannelRow chosen(Context context) {
        String path = prefs(context).getString("direct", "");
        for (ChannelRow row : choices(context)) if (row.path.equals(path)) return row;
        return null;
    }

    static boolean possible(Context context) {
        return !choices(context).isEmpty();
    }

    /** Whether an app with channels is there at all. */
    static boolean hasApp(Context context) {
        for (Row row : Row.ALL) if (row instanceof ChannelRow && row.app(context) != null) return true;
        return false;
    }

    /** Another app that can be named for once, or null. */
    static String other(Context context) {
        ChannelRow chosen = chosen(context);
        for (ChannelRow row : choices(context)) if (row != chosen) return row.app(context);
        return null;
    }

    static void chooseNext(Context context) {
        List<ChannelRow> rows = choices(context);
        int next = rows.indexOf(chosen(context)) + 1;
        prefs(context).edit().putString("direct", next < rows.size() ? rows.get(next).path : "").apply();
    }

    /** The row that is to open a channel for these words, or null. "VTV1 trên TV360" names the app itself. */
    private static ChannelRow chosen(Context context, String words) {
        ChannelRow chosen = chosen(context);
        if (chosen == null) return null;
        String named = Query.app(words);
        for (ChannelRow choice : choices(context)) if (choice.path.equals(named)) return choice;
        return chosen;
    }

    /** Whether this row is to open the channel now. */
    static boolean wants(Context context, ChannelRow row, String words) {
        return chosen(context, words) == row && !again(words);
    }

    /** Whether these words open a channel. */
    static boolean takes(Context context, String words) {
        ChannelRow row = chosen(context, words);
        return row != null && row.has(context, words);
    }

    /** Whether the same was asked just now. */
    static synchronized boolean again(String words) {
        long now = SystemClock.elapsedRealtime();
        boolean again = words.equals(lastWords) && now - lastTime < AGAIN_MS;
        lastWords = words;
        lastTime = now;
        return again;
    }
}
