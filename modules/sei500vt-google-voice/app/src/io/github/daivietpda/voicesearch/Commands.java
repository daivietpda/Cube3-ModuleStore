package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;
import java.util.TreeMap;

/** The user's own words for opening an app, as "xem đá bóng" for FPT Play: words to target, see {@link AppList#start}. */
final class Commands {
    /** The one command that is there at first: it opens this app. */
    private static final String FIRST = "tìm kiếm giọng nói";

    private Commands() {}

    private static synchronized SharedPreferences prefs(Context context) {
        SharedPreferences commands = context.getSharedPreferences("commands", Context.MODE_PRIVATE);
        SharedPreferences settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        // Only once, so that it stays away when the user removes it.
        if (!settings.getBoolean("first_command", false)) {
            settings.edit().putBoolean("first_command", true).apply();
            boolean taken = false;
            for (String command : commands.getAll().keySet()) taken |= AppNames.isSame(command, FIRST);
            if (!taken) commands.edit().putString(FIRST, context.getPackageName()).apply();
        }
        return commands;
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
