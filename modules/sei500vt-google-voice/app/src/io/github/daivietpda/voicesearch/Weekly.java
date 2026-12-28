package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Renews a table in the background once a week, or the next day when that failed. */
final class Weekly {
    interface Job {
        void run() throws IOException;
    }

    private static final long DAY = 24L * 60 * 60 * 1000;

    private Weekly() {}

    static synchronized void run(Context context, final String name, final Job job) {
        final SharedPreferences prefs = context.getSharedPreferences("weekly", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long next = prefs.getLong(name, 0);
        // Also when the clock was wrong and the date lies far ahead.
        if (now < next && next <= now + 8 * DAY) return;
        prefs.edit().putLong(name, now + DAY).apply();
        Catalogue.inBackground(new Runnable() {
            @Override
            public void run() {
                try {
                    job.run();
                    prefs.edit().putLong(name, System.currentTimeMillis() + 7 * DAY).apply();
                } catch (IOException e) {
                    Log.w(ResultsProvider.TAG, name + " table not renewed, trying again tomorrow: " + e.getMessage());
                }
            }
        });
    }

    static void save(Context context, String file, String text) throws IOException {
        File part = new File(context.getFilesDir(), file + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
        if (!part.renameTo(new File(context.getFilesDir(), file))) throw new IOException("rename failed");
    }
}
