package com.google.speech.micro;

/**
 * The Java side of libgoogle_hotword_jni.so, written for this module. The library looks these
 * classes and their fields up by name. It comes from the user's own copy of Google Voice Search,
 * see WakeWordService; nothing of Google's is part of this app.
 */
public final class GoogleHotwordData {
    private final long nativeHotwordData;

    /** @param model assets/en-US/hotword.data */
    public GoogleHotwordData(byte[] model) {
        nativeHotwordData = nativeNew(model, 16000, false);
        if (nativeHotwordData == 0) throw new IllegalArgumentException("not a wake word model");
    }

    private static native long nativeNew(byte[] model, int hertz, boolean flag);
}
