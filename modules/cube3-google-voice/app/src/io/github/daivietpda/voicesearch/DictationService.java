package io.github.daivietpda.voicesearch;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.speech.RecognitionListener;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;

/**
 * Turns speech into text for the Fire TV keyboard, see {@link KeyboardVoice}. Google Voice Search
 * does the work with a service of its own. This one is in between because Google's drops the text
 * when it is told that the button was released, while the keyboard always tells.
 */
public final class DictationService extends RecognitionService {
    private static final ComponentName GOOGLE = new ComponentName(WakeWordService.GOOGLE,
            WakeWordService.GOOGLE + ".search.serviceapi.KatnissRecognitionService");
    private static final long LONGEST_MS = 60000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer google;
    private Callback keyboard;

    private final Runnable tooLong = new Runnable() {
        @Override
        public void run() {
            google.cancel();
            fail(SpeechRecognizer.ERROR_SPEECH_TIMEOUT);
        }
    };

    /** Keeps Google's app ready while the keyboard is open, as it may take seconds to start. */
    private final ServiceConnection ready = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {}

        @Override
        public void onServiceDisconnected(ComponentName name) {}
    };

    static ComponentName component(Context context) {
        return new ComponentName(context.getPackageName(), DictationService.class.getName());
    }

    /** The keyboard looks at this too, so it needs no other setting. */
    static boolean isOn(Context context) {
        return context.getPackageManager().getComponentEnabledSetting(component(context))
                != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
    }

    static void turn(Context context, boolean on) {
        context.getPackageManager().setComponentEnabledSetting(component(context),
                on ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // Google only works for apps that may use the microphone. The module grants it in a moment.
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Module.ask(this, "wake", "mic");
        }
        bindService(new Intent().setComponent(GOOGLE), ready, BIND_AUTO_CREATE);
    }

    @Override
    protected void onStartListening(Intent intent, Callback callback) {
        keyboard = callback;
        // A new one every time: when the button goes down again soon, the text of the last sentence
        // may still be on its way, and must not end this one.
        if (google != null) google.destroy();
        google = SpeechRecognizer.createSpeechRecognizer(getApplicationContext(), GOOGLE);
        google.setRecognitionListener(new Ear(callback));
        google.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH));
        handler.postDelayed(tooLong, LONGEST_MS);
    }

    /** Google hears the end by itself: after the release the remote is silent. */
    @Override
    protected void onStopListening(Callback callback) {}

    @Override
    protected void onCancel(Callback callback) {
        if (done() != null) google.cancel();
    }

    @Override
    public void onDestroy() {
        done();
        unbindService(ready);
        if (google != null) {
            // Google goes on reporting how loud it is after it has given the text, until it is
            // cancelled, and it only takes that while it listens.
            final SpeechRecognizer last = google;
            last.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH));
            last.cancel();
            handler.post(new Runnable() {
                @Override
                public void run() {
                    last.destroy();
                }
            });
            google = null;
        }
        super.onDestroy();
    }

    /** Who waits for an answer; nobody does afterwards. */
    private Callback done() {
        Callback waiting = keyboard;
        keyboard = null;
        handler.removeCallbacks(tooLong);
        return waiting;
    }

    private void fail(int error) {
        Callback waiting = done();
        if (waiting == null) return;
        Log.i(ResultsProvider.TAG, "No text for the keyboard, error " + error);
        try {
            waiting.error(error);
        } catch (RemoteException e) {
            // The keyboard is gone.
        }
    }

    /** What Google reports about one sentence goes on to the keyboard, as long as it waits for that one. */
    private final class Ear implements RecognitionListener {
        private final Callback sentence;

        Ear(Callback sentence) {
            this.sentence = sentence;
        }

        @Override
        public void onReadyForSpeech(Bundle params) {
            if (keyboard != sentence) return;
            try {
                keyboard.readyForSpeech(params);
            } catch (RemoteException e) {
                // The keyboard is gone.
            }
        }

        @Override
        public void onRmsChanged(float loudness) {
            if (keyboard != sentence) return;
            try {
                // Google's -2 to 10 as Alexa's 0 to 0.25, which moves the keyboard's picture.
                keyboard.rmsChanged(Math.max(0, loudness + 2) / 48);
            } catch (RemoteException e) {
                // The keyboard is gone.
            }
        }

        @Override
        public void onResults(Bundle results) {
            if (keyboard != sentence) return;
            done();
            Log.i(ResultsProvider.TAG, "Text for the keyboard");
            try {
                sentence.results(results);
            } catch (RemoteException e) {
                // The keyboard is gone.
            }
        }

        @Override
        public void onError(int error) {
            if (keyboard == sentence) fail(error);
        }

        @Override
        public void onBeginningOfSpeech() {}

        @Override
        public void onEndOfSpeech() {}

        @Override
        public void onBufferReceived(byte[] buffer) {}

        @Override
        public void onPartialResults(Bundle results) {}

        @Override
        public void onEvent(int type, Bundle params) {}
    }
}
