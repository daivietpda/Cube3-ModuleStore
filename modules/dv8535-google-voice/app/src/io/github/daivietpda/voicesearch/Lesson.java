package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.util.List;

/**
 * Teaches a command by saying it. While CommandActivity is open, the button calls Google as
 * always, and what Google heard comes back here in place of being searched for. So a command is
 * stored just as Google will write it the next time.
 */
final class Lesson {
    /** Google covers the screen, then listens: with another reason for leaving it does not. */
    private static final long OPENS_MS = 8000;
    private static final long TALK_MS = 30000;
    private static final long AGAIN_MS = 5000;

    private static final AudioManager.AudioRecordingCallback RECORDING = new AudioManager.AudioRecordingCallback() {
        @Override
        public void onRecordingConfigChanged(List<AudioRecordingConfiguration> all) {
            if (!all.isEmpty()) listens();
        }
    };

    private static boolean listening;
    private static long until;
    private static String heard = "";
    private static long heardAt;

    private Lesson() {}

    /** The screen is in front. */
    static synchronized void pause() {
        until = 0;
    }

    /** Something covers the screen, maybe Google. */
    static synchronized void begin(Context context) {
        if (!listening) {
            context.getApplicationContext().getSystemService(AudioManager.class)
                    .registerAudioRecordingCallback(RECORDING, new Handler(Looper.getMainLooper()));
            listening = true;
        }
        until = SystemClock.elapsedRealtime() + OPENS_MS;
    }

    /** Something records, which then can only be Google. */
    private static synchronized void listens() {
        long now = SystemClock.elapsedRealtime();
        if (now < until) until = now + TALK_MS;
    }

    /** Whether these words were the lesson. Google asks once for every row. */
    static synchronized boolean takes(Context context, String said) {
        long now = SystemClock.elapsedRealtime();
        if (said.equals(heard) && now - heardAt < AGAIN_MS) return true;
        if (now >= until) return false;
        until = 0;
        heard = said;
        heardAt = now;
        boolean back = Row.start(context, new Intent(context, CommandActivity.class)
                .putExtra(CommandActivity.HEARD, said).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
        Log.i(ResultsProvider.TAG, "Command heard" + (back ? "" : ", but its screen did not open"));
        return true;
    }
}
