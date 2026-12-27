package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * Asks the module for what only root can do. The app writes its wish to a file in its own
 * folder; the module's settings.sh is told when it is closed, acts on it and removes it. So the
 * app itself needs no root permission.
 */
final class Module {
    private static final int ANSWER_MS = 3000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Module() {}

    static boolean ask(Context context, String file, String wish) {
        try (FileOutputStream out = new FileOutputStream(new File(context.getDataDir(), file))) {
            out.write(wish.getBytes(StandardCharsets.US_ASCII));
            return true;
        } catch (IOException e) {
            Log.w(ResultsProvider.TAG, "Could not write the request", e);
            return false;
        }
    }

    /** False when the module did not answer in time. Not for the main thread. */
    static boolean askAndWait(Context context, String file, String wish, int time) {
        if (!ask(context, file, wish)) return false;
        File asked = new File(context.getDataDir(), file);
        for (long end = SystemClock.elapsedRealtime() + time; asked.exists(); ) {
            if (SystemClock.elapsedRealtime() > end) return false;
            SystemClock.sleep(30);
        }
        return true;
    }

    /** Asks, and tells the user with these words when the module has not done it in time. */
    static boolean askOrTell(final Context context, String file, String wish, final int words, int time) {
        if (!ask(context, file, wish)) return false;
        final File asked = new File(context.getDataDir(), file);
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (asked.exists()) tell(context, context.getString(words));
            }
        }, time);
        return true;
    }

    /** Opens tv360://film/123, when the kind is one of these. */
    static boolean open(Context context, String app, Uri link, String... kinds) {
        List<String> path = link.getPathSegments();
        if (!app.equals(link.getScheme()) || !Arrays.asList(kinds).contains(link.getHost())
                || path.size() != 1 || !path.get(0).matches("\\d{1,9}")) return false;
        return askOrTell(context, "open", app + " " + link.getHost() + " " + path.get(0),
                R.string.sound_failed, ANSWER_MS);
    }

    static void tell(final Context context, final String words) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(context.getApplicationContext(), words, Toast.LENGTH_LONG).show();
            }
        });
    }
}
