package io.github.daivietpda.voicesearch;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import com.google.speech.micro.GoogleHotwordData;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

/**
 * Waits for "OK Google" on the Cube's own microphones and then has the module open Google Voice
 * Search, as the button does. Off until it is switched on in the settings. The sound is only
 * looked at here, on the Cube, and is neither kept nor sent.
 *
 * <p>Google left the wake word out of version 2.2's code, but not its library and model. Both are
 * read from the user's own copy of the app.
 */
public final class WakeWordService extends Service {
    enum State { OFF, STARTING, LISTENING, NO_MODULE, NO_LIBRARY, NO_MICROPHONE }

    /** Wants to know how the words said on their own do, instead of having Google opened. */
    interface Pupil {
        /** On the main thread. @see WakeWord#length() */
        void heard(int length, float[] tops);
    }

    static final String GOOGLE = "com.google.android.katniss";
    private static final String LIBRARY = "libgoogle_hotword_jni.so";
    private static final String LIBRARY_SHA256 = "a5a8858787a09c26c996b7d38cc652497ba2d547ab8244016b2382f46ad65109";
    private static final String MODEL = "en-US/hotword.data";
    private static final String MODEL_SHA256 = "b92e999ce603fdcd1b772961c3d68a3701a72cda12b4ec6f64c8b93b1548d76f";
    private static final String SETTING = "wakeword";
    private static final String LEVEL = "wakeword_level";
    private static final String VOICE = "wakeword_voice";
    private static final String CHANNEL = "wakeword";
    private static final int HERTZ = 16000;
    private static final int STEP_BYTES = 1280;  // 40 ms
    private static final int AGAIN_MS = 10000;
    /** Google needs a moment to start its recording, and never listens for longer than the second. */
    private static final int GOOGLE_STARTS_MS = 3000;
    private static final int GOOGLE_ENDS_MS = 25000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile State state = State.OFF;
    private static Runnable listener;
    private static GoogleHotwordData data;
    private static volatile Pupil pupil;
    /** Goes up when the listener has to start afresh, with another {@link Hearing}. */
    private static volatile int change;
    /** When Google began to record, or 0. */
    private static volatile long googleSince;

    private final Object lock = new Object();
    private volatile boolean running;
    private volatile boolean awake;
    private Thread thread;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            synchronized (lock) {
                awake = Intent.ACTION_SCREEN_ON.equals(intent.getAction());
                lock.notifyAll();
            }
        }
    };

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("settings", MODE_PRIVATE);
    }

    static boolean isOn(Context context) {
        return prefs(context).getBoolean(SETTING, false);
    }

    static void turn(Context context, boolean on) {
        prefs(context).edit().putBoolean(SETTING, on).apply();
        if (on) state = State.STARTING;
        follow(context);
    }

    static Hearing.Level level(Context context) {
        int level = prefs(context).getInt(LEVEL, 0);
        return level == 2 && voice(context) != null ? Hearing.Level.VOICE
                : level == 1 ? Hearing.Level.HIGH : Hearing.Level.NORMAL;
    }

    static void set(Context context, Hearing.Level level) {
        prefs(context).edit().putInt(LEVEL, level.ordinal()).apply();
        change++;
    }

    /** What was learnt from the user's voice on this Cube, or null. */
    static Hearing voice(Context context) {
        return Hearing.read(prefs(context).getString(VOICE, null));
    }

    static void learnt(Context context, Hearing voice) {
        prefs(context).edit().putString(VOICE, voice.toString()).apply();
        set(context, Hearing.Level.VOICE);
    }

    private static Hearing hearing(Context context) {
        switch (level(context)) {
            case VOICE: return voice(context);
            case HIGH: return Hearing.HIGH;
            default: return Hearing.NORMAL;
        }
    }

    /** @param p null when it has learnt enough */
    static void teach(Pupil p) {
        pupil = p;
        change++;
    }

    /** Starts or stops the service, as the setting says. */
    static void follow(Context context) {
        Intent service = new Intent(context, WakeWordService.class);
        if (isOn(context)) context.startForegroundService(service);
        else context.stopService(service);
    }

    static State state() {
        return state;
    }

    /** Called on the main thread when the state has changed. */
    static void listen(Runnable l) {
        listener = l;
    }

    /** The next screen may already have taken over. */
    static void unlisten(Runnable l) {
        if (listener == l) listener = null;
    }

    private void is(State now) {
        if (!running && now != State.OFF) return;
        state = now;
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.run();
            }
        });
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        startForeground(1, notice());
        if (thread == null) {
            running = true;
            is(State.STARTING);
            IntentFilter both = new IntentFilter(Intent.ACTION_SCREEN_ON);
            both.addAction(Intent.ACTION_SCREEN_OFF);
            registerReceiver(screen, both);
            awake = getSystemService(PowerManager.class).isInteractive();
            thread = new Thread(new Runnable() {
                @Override
                public void run() {
                    listen();
                }
            }, "wakeword");
            thread.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (thread != null) {
            unregisterReceiver(screen);
            synchronized (lock) {
                running = false;
                lock.notifyAll();
            }
            thread = null;
        }
        is(State.OFF);
        super.onDestroy();
    }

    /** Android shows it as long as the microphone is in use. */
    private Notification notice() {
        NotificationChannel channel =
                new NotificationChannel(CHANNEL, getString(R.string.wake), NotificationManager.IMPORTANCE_MIN);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle(getString(R.string.wake_notice))
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, SettingsActivity.class), 0))
                .build();
    }

    private void listen() {
        while (running) {
            State problem = prepare();
            if (problem == null) problem = hear();
            if (problem == null) continue;
            is(problem);
            pause(AGAIN_MS);
        }
    }

    /** Gets the microphone permission and Google's library, or says what is wrong. */
    private State prepare() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Module.askAndWait(this, "wake", "mic", 5000);
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return State.NO_MODULE;
            }
        }
        synchronized (WakeWordService.class) {
            if (data != null) return null;
            try {
                Context google = createPackageContext(GOOGLE, 0);
                ApplicationInfo app = google.getApplicationInfo();
                byte[] library = read(new FileInputStream(new File(app.nativeLibraryDir, LIBRARY)), LIBRARY_SHA256);
                byte[] model = read(google.getAssets().open(MODEL), MODEL_SHA256);
                // Android only loads libraries from an app's own folders.
                File own = new File(getFilesDir(), LIBRARY);
                if (own.exists() && !own.delete()) throw new IOException("cannot replace " + own);
                try (FileOutputStream out = new FileOutputStream(own)) {
                    out.write(library);
                }
                System.load(own.getPath());
                data = new GoogleHotwordData(model);
                return null;
            } catch (PackageManager.NameNotFoundException | IOException | GeneralSecurityException
                    | IllegalArgumentException | UnsatisfiedLinkError e) {
                Log.w(ResultsProvider.TAG, "No wake word: " + e);
                return State.NO_LIBRARY;
            }
        }
    }

    /** Only exactly the files of version 2.2, for which the classes in com.google.speech.micro are made. */
    private static byte[] read(InputStream file, String sha256) throws IOException, GeneralSecurityException {
        try (InputStream in = file) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            StringBuilder sum = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(out.toByteArray())) {
                sum.append(String.format("%02x", b));
            }
            if (!sum.toString().equals(sha256)) throw new IOException("another version of the wake word");
            return out.toByteArray();
        }
    }

    /** Listens while the Cube is awake, until the words were heard or something goes wrong. */
    private State hear() {
        synchronized (lock) {
            while (running && !awake) {
                try {
                    lock.wait();
                } catch (InterruptedException e) {
                    return null;
                }
            }
        }
        // What is said to Google is not for this service, whether the words or the button opened it.
        while (running && googleListens()) pause(200);
        if (!running) return null;
        AudioRecord record = record();
        if (record == null) return State.NO_MICROPHONE;
        final int now = change;
        final Pupil taught = pupil;
        final WakeWord words = new WakeWord(data, taught != null ? Hearing.ALL : hearing(this));
        float score = 0;
        try {
            byte[] sound = new byte[STEP_BYTES];
            is(State.LISTENING);
            while (running && awake && score < 1 && now == change && !googleListens()) {
                int got = record.read(sound, 0, sound.length);
                if (got <= 0) return State.NO_MICROPHONE;
                score = words.hear(sound, got);
                if (taught != null) score = 0;
                if (!words.judged()) continue;
                if (taught != null) {
                    tell(taught, words.length(), words.tops());
                } else if (words.alone() >= 0.1f && score < 1) {
                    Log.i(ResultsProvider.TAG, "Almost OK Google, " + words.alone() + " of 1, loudness " + words.loudness());
                }
            }
            if (score >= 1) Log.i(ResultsProvider.TAG, "OK Google heard, " + score + " of 1, loudness " + words.loudness());
        } finally {
            record.release();
            words.close();
        }
        if (score >= 1) google();
        return null;
    }

    private static void tell(final Pupil taught, final int length, final float[] tops) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (taught == pupil) taught.heard(length, tops);
            }
        });
    }

    private AudioRecord record() {
        int size = Math.max(HERTZ, AudioRecord.getMinBufferSize(HERTZ, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT));
        // Not VOICE_RECOGNITION: Android 9 sends all recordings of one kind to the device that one of them
        // has chosen, so Google would no longer hear the remote. On the Cube both kinds sound the same.
        AudioRecord record = new AudioRecord(MediaRecorder.AudioSource.UNPROCESSED, HERTZ,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
        // Fire OS would pick the remote, which is silent unless its button is held.
        for (AudioDeviceInfo device : getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_INPUTS)) {
            if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_MIC && record.setPreferredDevice(device)
                    && record.getState() == AudioRecord.STATE_INITIALIZED) {
                record.startRecording();
                if (record.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) return record;
            }
        }
        record.release();
        return null;
    }

    /** Opens Google and gives it time to start its recording; hear() then waits for the end of that. */
    private void google() {
        Module.ask(this, "wake", "open");
        long asked = SystemClock.elapsedRealtime();
        while (running && !googleListens() && SystemClock.elapsedRealtime() - asked < GOOGLE_STARTS_MS) pause(100);
    }

    /** The module calls this through the provider when Google Voice Search starts and stops recording. */
    static void googleListens(boolean now) {
        googleSince = now ? SystemClock.elapsedRealtime() : 0;
    }

    private static boolean googleListens() {
        long since = googleSince;
        return since != 0 && SystemClock.elapsedRealtime() - since < GOOGLE_ENDS_MS;
    }

    private void pause(long time) {
        long end = SystemClock.elapsedRealtime() + time;
        synchronized (lock) {
            for (long left; running && (left = end - SystemClock.elapsedRealtime()) > 0; ) {
                try {
                    lock.wait(left);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }
}
