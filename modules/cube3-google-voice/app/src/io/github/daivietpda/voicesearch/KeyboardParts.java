package io.github.daivietpda.voicesearch;

import android.inputmethodservice.InputMethodService;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * The parts of the Fire TV keyboard that {@link KeyboardVoice} uses. All of them are looked up at
 * the start, so that a keyboard without one of them is left alone as a whole.
 */
final class KeyboardParts {
    private static final String IME = "com.amazon.tv.ime.FireTVIME";
    /** FireTVIME has about 20 numbered inner classes, and one is its listener for speech. */
    private static final int INNER = 60;

    private final Class<?> ime;
    private final Field recognizer;
    private final Field canListen;
    private final Field keys;
    private final Field letters;
    private final Field keyboard;
    private final Field picture;
    private final Field pictureView;
    private final Method down;
    private final Method up;
    private final Method finish;
    private final Method hint;
    private final Method hintError;
    private final Constructor<?> listener;

    KeyboardParts(ClassLoader loader) throws ReflectiveOperationException {
        ime = loader.loadClass(IME);
        recognizer = field("mSpeechRecognizer", SpeechRecognizer.class);
        canListen = field("sCanHandleVoiceInput", boolean.class);
        keys = field("mCurrent", Object[].class);
        letters = field("mFull", Object[].class);
        keyboard = field("mKeyboardView", ViewGroup.class);
        picture = field("mVoiceChromeScene", Object.class);
        pictureView = picture.getType().getField("m_view");
        down = ime.getMethod("onMicButtonDown", KeyEvent.class);
        up = ime.getMethod("onMicButtonUp");
        finish = ime.getMethod("finishVoiceInput");
        hint = ime.getMethod("setVoiceHintEnabled", boolean.class);
        hintError = ime.getMethod("setVoiceHintErrorText", String.class);
        listener = listener(loader);
    }

    private Field field(String name, Class<?> type) throws ReflectiveOperationException {
        Field field = ime.getDeclaredField(name);
        if (!type.isAssignableFrom(field.getType())) throw new NoSuchFieldException(name + " is a " + field.getType());
        field.setAccessible(true);
        return field;
    }

    private Constructor<?> listener(ClassLoader loader) throws ReflectiveOperationException {
        for (int i = 1; i <= INNER; i++) {
            Class<?> inner;
            try {
                inner = loader.loadClass(IME + "$" + i);
            } catch (ClassNotFoundException e) {
                continue;
            }
            if (!RecognitionListener.class.isAssignableFrom(inner)) continue;
            Constructor<?> constructor = inner.getDeclaredConstructor(ime);
            constructor.setAccessible(true);
            return constructor;
        }
        throw new ClassNotFoundException("the listener of " + IME);
    }

    boolean isKeyboard(Object service) {
        return ime.isInstance(service);
    }

    SpeechRecognizer recognizer(InputMethodService service) throws ReflectiveOperationException {
        return (SpeechRecognizer) recognizer.get(service);
    }

    /** Whether the letters are shown, and not the keys for numbers, passwords or dates. */
    boolean hasLetters(InputMethodService service) throws ReflectiveOperationException {
        return keys.get(service) == letters.get(service) && picture.get(service) != null && keyboard.get(service) != null;
    }

    /**
     * What the keyboard does itself when Alexa knows the language: a recognizer, the picture that
     * moves while listening, and the line about holding the button.
     */
    void prepare(InputMethodService service, SpeechRecognizer with) throws ReflectiveOperationException {
        if (recognizer.get(service) != null) finish.invoke(service);
        with.setRecognitionListener((RecognitionListener) listener.newInstance(service));
        recognizer.set(service, with);
        canListen.setBoolean(null, true);
        ViewGroup view = (ViewGroup) pictureView.get(picture.get(service));
        if (view.getParent() != null) ((ViewGroup) view.getParent()).removeView(view);
        ((ViewGroup) keyboard.get(service)).addView(view);
        halve(view.getChildAt(0));
        hintError.invoke(service, (Object) null);
        hint.invoke(service, true);
    }

    /** The picture is made for a screen of twice the width. */
    private static void halve(final View view) {
        if (view == null || view.getScaleX() <= 0.5f) return;
        view.post(new Runnable() {
            @Override
            public void run() {
                view.setScaleX(0.5f);
                view.setTranslationX(-view.getWidth() * view.getScaleX() / 2);
            }
        });
    }

    void listen(InputMethodService service) throws ReflectiveOperationException {
        down.invoke(service, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SEARCH));
    }

    /** Shows that it is thinking, and gives up after 5 seconds. */
    void released(InputMethodService service) throws ReflectiveOperationException {
        up.invoke(service);
    }
}
