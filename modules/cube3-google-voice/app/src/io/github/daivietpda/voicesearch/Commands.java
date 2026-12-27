package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;
import java.util.TreeMap;

/** The user's own words for opening an app, as "xem đá bóng" for FPT Play: words to target, see {@link AppList#start}. */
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

    /** What the words open, or null, also when its app is gone. */
    static String target(Context context, String said) {
        Map<String, String> commands = all(context);
        String command = AppNames.command(commands, said);
        String target = command == null ? null : commands.get(command);
        return target == null || Row.installed(context, AppList.pkg(target)) == null ? null : target;
    }

    static void put(Context context, String words, String target) {
        prefs(context).edit().putString(words, target).apply();
    }

    static void remove(Context context, String words) {
        prefs(context).edit().remove(words).apply();
    }
}
