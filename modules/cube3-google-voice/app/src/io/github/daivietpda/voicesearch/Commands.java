package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;
import java.util.TreeMap;

/** The user's own words for opening an app, as "xem đá bóng" for FPT Play: words to package. */
final class Commands {
    private Commands() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("commands", Context.MODE_PRIVATE);
    }

    static Map<String, String> all(Context context) {
        Map<String, String> commands = new TreeMap<>();
        for (Map.Entry<String, ?> entry : prefs(context).getAll().entrySet()) {
            commands.put(entry.getKey(), String.valueOf(entry.getValue()));
        }
        return commands;
    }

    /** The app that the words open, or null. */
    static AppList.App app(Context context, String said) {
        Map<String, String> commands = all(context);
        String command = AppNames.command(commands, said);
        return command == null ? null : AppList.of(context, commands.get(command));
    }

    static void put(Context context, String words, String pkg) {
        prefs(context).edit().putString(words, pkg).apply();
    }

    static void remove(Context context, String words) {
        prefs(context).edit().remove(words).apply();
    }
}
