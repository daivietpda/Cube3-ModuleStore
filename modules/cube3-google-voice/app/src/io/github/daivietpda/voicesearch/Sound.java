package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

/**
 * The opening sound is a setting of the module, which only root can read. The app asks the
 * {@link Module} for "on", "off" or "status", which answers with the state through
 * {@link ResultsProvider#call}.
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
        Module.ask(context, "request", request);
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
