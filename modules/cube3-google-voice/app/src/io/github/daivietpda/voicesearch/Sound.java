package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * The opening sound is a setting of the module, which only root can read. The app writes "on",
 * "off" or "status" to a file, the module's settings.sh acts on it and calls
 * {@link ResultsProvider#call} with the state. So the app itself needs no root permission.
 */
final class Sound {
    interface Listener {
        /** TRUE or FALSE from the module, or null when it did not answer. Runs on the main thread. */
        void onSound(Boolean on);
    }

    private static final int ANSWER_MS = 5000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Listener listener;
    private static final Runnable NO_ANSWER = new Runnable() {
        @Override
        public void run() {
            if (listener != null) listener.onSound(null);
        }
    };

    private Sound() {}

    static void listen(Listener l) {
        listener = l;
        if (l == null) MAIN.removeCallbacks(NO_ANSWER);
    }

    static void ask(Context context, String request) {
        MAIN.removeCallbacks(NO_ANSWER);
        MAIN.postDelayed(NO_ANSWER, ANSWER_MS);
        // settings.sh is told when a file in this folder is closed after writing.
        try (FileOutputStream out = new FileOutputStream(new File(context.getDataDir(), "request"))) {
            out.write(request.getBytes(StandardCharsets.US_ASCII));
        } catch (IOException e) {
            Log.w(ResultsProvider.TAG, "Could not write the request", e);
        }
    }

    static void report(final String state) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                MAIN.removeCallbacks(NO_ANSWER);
                if (listener != null) listener.onSound(!"off".equals(state));
            }
        });
    }
}
