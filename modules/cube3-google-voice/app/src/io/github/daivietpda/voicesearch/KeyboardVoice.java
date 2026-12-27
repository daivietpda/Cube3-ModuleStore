package io.github.daivietpda.voicesearch;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Lets the Fire TV keyboard take dictation. This class does not run in the app but in the
 * keyboard's process, where the module's library starts it (keyboard.h). The keyboard has all it
 * needs, only it asks Alexa, and only in Alexa's languages. So it gets {@link DictationService}
 * in place of Alexa. The module's voicekey asks here first when the button goes down.
 */
public final class KeyboardVoice extends BroadcastReceiver {
    private static final String TAG = "VoiceSearch";
    private static final String APP = "io.github.daivietpda.voicesearch";
    private static final ComponentName SERVICE = new ComponentName(APP, APP + ".DictationService");
    /** As in voicekey.cpp. */
    private static final String SOCKET = "cube3_google_voice_keyboard";
    private static final int ANSWER_MS = 300;
    private static final int LOOK_AGAIN_MS = 1000;

    private final Context context;
    private final KeyboardParts parts;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean stopped;
    private InputMethodService keyboard;
    private Eye eye;
    private SpeechRecognizer own;
    private boolean on;
    private boolean bound;

    private KeyboardVoice(Context context) throws ReflectiveOperationException {
        this.context = context;
        parts = new KeyboardParts(context.getClassLoader());
    }

    /** Called by the library with the keyboard's application, on a thread of its own. */
    public static void start(Context context) {
        try {
            final KeyboardVoice voice = new KeyboardVoice(context);
            IntentFilter updates = new IntentFilter(Intent.ACTION_PACKAGE_REPLACED);
            updates.addDataScheme("package");
            context.registerReceiver(voice, updates);
            voice.main.post(new Runnable() {
                @Override
                public void run() {
                    voice.look();
                    if (voice.keyboard == null && !voice.stopped) voice.main.postDelayed(this, LOOK_AGAIN_MS);
                }
            });
            voice.serve();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.w(TAG, "This keyboard cannot take dictation", e);
        }
    }

    /** The app was updated: its new version takes over here, without a restart. */
    @Override
    public void onReceive(final Context context, Intent intent) {
        if (stopped || intent.getData() == null || !APP.equals(intent.getData().getSchemeSpecificPart())) return;
        stopped = true;
        this.context.unregisterReceiver(this);
        if (eye != null) ((ViewGroup) eye.getParent()).removeView(eye);
        rest();
        new Thread("KeyboardVoice") {
            @Override
            public void run() {
                try (LocalSocket wake = new LocalSocket()) {
                    wake.connect(new LocalSocketAddress(SOCKET));
                } catch (IOException e) {
                    // Then it is not waiting for the button.
                }
                try {
                    Context app = KeyboardVoice.this.context;
                    String apk = app.getPackageManager().getApplicationInfo(APP, 0).sourceDir;
                    new dalvik.system.PathClassLoader(apk, app.getClassLoader()).loadClass(APP + ".KeyboardVoice")
                            .getMethod("start", Context.class).invoke(null, app);
                } catch (PackageManager.NameNotFoundException | ReflectiveOperationException e) {
                    Log.w(TAG, "No new version for the keyboard", e);
                }
            }
        }.start();
    }

    // The button. voicekey connects and says 'd' for down, and wants to hear 'y' when the
    // keyboard listens now, or 'n' when Google is to open as always. After holding, 'u' is up.

    private void serve() {
        try (LocalServerSocket socket = open()) {
            Log.i(TAG, "The keyboard can take dictation");
            while (!stopped) {
                try (LocalSocket caller = socket.accept()) {
                    if (caller.getPeerCredentials().getUid() == 0) answer(caller);
                } catch (IOException e) {
                    Log.i(TAG, "The button's caller is gone");
                    SystemClock.sleep(100);
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "The keyboard cannot hear about the button", e);
        }
    }

    private static LocalServerSocket open() throws IOException {
        for (int tries = 0; ; tries++) {
            try {
                return new LocalServerSocket(SOCKET);
            } catch (IOException e) {
                // An older version of this class has it until it ends.
                if (tries == 20) throw e;
                SystemClock.sleep(100);
            }
        }
    }

    private void answer(LocalSocket caller) throws IOException {
        caller.setSoTimeout(ANSWER_MS);
        int said = caller.getInputStream().read();
        if (said == 'u') {
            main.post(new Runnable() {
                @Override
                public void run() {
                    button(false);
                }
            });
        }
        if (said != 'd') return;
        FutureTask<Boolean> ready = new FutureTask<>(new Callable<Boolean>() {
            @Override
            public Boolean call() {
                return isReady();
            }
        });
        main.post(ready);
        boolean yes = false;
        try {
            yes = ready.get(ANSWER_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            Log.w(TAG, "The keyboard is busy", e);
        }
        // When voicekey no longer waits, this fails and nothing starts.
        caller.getOutputStream().write(yes ? 'y' : 'n');
        if (!yes) return;
        main.post(new Runnable() {
            @Override
            public void run() {
                button(true);
            }
        });
    }

    private void button(boolean down) {
        if (keyboard == null) return;
        try {
            if (down) {
                prepare();
                parts.listen(keyboard);
            } else {
                parts.released(keyboard);
            }
            Log.i(TAG, down ? "The keyboard listens" : "The button is up");
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "The keyboard does not listen", e);
        }
    }

    // Everything below runs on the main thread.

    private boolean isReady() {
        try {
            if (eye == null || !eye.isAttachedToWindow()) look();
            on = isOn();
            return on && keyboard != null && keyboard.isInputViewShown() && takesText();
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "The keyboard cannot listen", e);
            return false;
        }
    }

    /** Finds the keyboard's service in this process. */
    private void look() {
        try {
            Class<?> thread = Class.forName("android.app.ActivityThread");
            Object current = thread.getMethod("currentActivityThread").invoke(null);
            Field services = thread.getDeclaredField("mServices");
            services.setAccessible(true);
            for (Object service : ((Map<?, ?>) services.get(current)).values()) {
                if (!parts.isKeyboard(service) || service == keyboard) continue;
                keyboard = (InputMethodService) (Service) service;
                eye = new Eye(keyboard);
                ((ViewGroup) keyboard.getWindow().getWindow().getDecorView()).addView(eye, 0, 0);
                Log.i(TAG, "Found the keyboard");
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "Did not find the keyboard", e);
        }
    }

    private boolean isOn() {
        try {
            context.getPackageManager().getServiceInfo(SERVICE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** The same fields as with Alexa: no numbers, e-mail addresses and passwords. */
    private boolean takesText() throws ReflectiveOperationException {
        EditorInfo field = keyboard.getCurrentInputEditorInfo();
        if (field == null) return false;
        switch (field.inputType & InputType.TYPE_MASK_CLASS) {
            case InputType.TYPE_CLASS_NUMBER:
            case InputType.TYPE_CLASS_PHONE:
            case InputType.TYPE_CLASS_DATETIME:
                return false;
            default:
        }
        switch (field.inputType & InputType.TYPE_MASK_VARIATION) {
            case InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
            case InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
            case InputType.TYPE_TEXT_VARIATION_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
                return false;
            default:
        }
        return parts.hasLetters(keyboard);
    }

    /** Also when the keyboard has made a recognizer itself: that one is Alexa's. */
    private void prepare() throws ReflectiveOperationException {
        if (own != null && parts.recognizer(keyboard) == own) return;
        own = SpeechRecognizer.createSpeechRecognizer(keyboard, SERVICE);
        parts.prepare(keyboard, own);
    }

    /** Something in the keyboard has changed, maybe the field that it is for. */
    private void changed() {
        if (!on || stopped) return;
        try {
            if (!keyboard.isInputViewShown() || !takesText()) return;
            if (!bound) bound = context.bindService(new Intent().setComponent(SERVICE), ready, Context.BIND_AUTO_CREATE);
            prepare();
        } catch (ReflectiveOperationException | RuntimeException e) {
            on = false;
            Log.w(TAG, "The keyboard cannot listen", e);
        }
    }

    private void rest() {
        if (bound) context.unbindService(ready);
        bound = false;
    }

    /** Keeps the service ready while the keyboard is open. */
    private final ServiceConnection ready = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {}

        @Override
        public void onServiceDisconnected(ComponentName name) {}
    };

    /** Shows nothing. Android tells it when the keyboard's window opens, closes and changes. */
    private final class Eye extends View implements ViewTreeObserver.OnGlobalLayoutListener {
        Eye(Context context) {
            super(context);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            getViewTreeObserver().addOnGlobalLayoutListener(this);
        }

        @Override
        protected void onDetachedFromWindow() {
            getViewTreeObserver().removeOnGlobalLayoutListener(this);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility == VISIBLE) {
                on = isOn();
            } else {
                on = false;
                rest();
            }
        }

        @Override
        public void onGlobalLayout() {
            changed();
        }
    }
}
