package com.google.speech.micro;

/** Hears "Ok Google" in 16 kHz, 16-bit mono sound. See {@link GoogleHotwordData}. */
public final class GoogleHotwordRecognizer {
    private final long handle;

    public GoogleHotwordRecognizer(GoogleHotwordData data) {
        handle = nativeNew(data);
        if (handle == 0) throw new IllegalStateException("no recognizer");
    }

    /** How much the last sound was like the words, from 0 to 1; Google goes by about 0.037. The length must be even. */
    public float score(byte[] sound, int length) {
        GoogleHotwordResult result = nativeProcess(handle, sound, 0, length);
        if (result == null) return 0;
        float score = 0;
        if (result.hotwordResults != null) {
            for (GoogleHotwordResult.HotwordResult one : result.hotwordResults) {
                if (one != null) score = Math.max(score, one.hotwordScore);
            }
        }
        return score;
    }

    public void close() {
        nativeClose(handle);
    }

    private static native long nativeNew(GoogleHotwordData data);

    private static native void nativeClose(long handle);

    private static native GoogleHotwordResult nativeProcess(long handle, byte[] sound, int offset, int length);

    static final class AdaptSpeakerModelResult {
        byte[] speakerModel;
        boolean acceptableQuality;
        float modelScore;
    }

    static final class GoogleHotwordResult {
        int bytesConsumed;
        boolean speechDetected;
        boolean hotwordDetected;
        HotwordResult[] hotwordResults;
        SpeakerResult speakerResult;

        static final class HotwordResult {
            boolean hotwordFired;
            float hotwordScore;
            long hotwordStartTime;
            long hotwordEndTime;
        }

        static final class SpeakerResult {
            int speakerDetected;
            float[] speakerScores;
        }
    }
}
