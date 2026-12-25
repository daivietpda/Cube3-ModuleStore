package io.github.daivietpda.voicesearch;

import com.google.speech.micro.GoogleHotwordData;
import com.google.speech.micro.GoogleHotwordRecognizer;

/**
 * Listens for "OK Google" at several speeds at once. Google's model expects the words as quickly as
 * an American says them. Said slowly and clearly, as with a Vietnamese accent, they score almost
 * nothing, but ten times as much and more when the same sound is played a little faster.
 */
final class WakeWord {
    /** The Cube's microphones are quiet for the model. */
    private static final int LOUDER = 4;
    private static final int BYTES = 1280;

    /** One recognizer. Half an hour of other speech scored 0.006 at most at normal speed and 0.0023 faster. */
    private static final class Ear {
        final GoogleHotwordRecognizer recognizer;
        final double speed;
        final float needed;
        final byte[] sound = new byte[BYTES];
        int filled;
        /** Where the next sample is taken from: 0 is the last one of the sound before. */
        double next = 1;

        Ear(GoogleHotwordData data, double speed, float needed) {
            recognizer = new GoogleHotwordRecognizer(data);
            this.speed = speed;
            this.needed = needed;
        }

        /** @param samples the last sample of the sound before, then the new ones up to {@code count} */
        float hear(short[] samples, int count) {
            float best = 0;
            for (; next <= count; next += speed) {
                int at = (int) next;
                double part = next - at;
                double value = part == 0 ? samples[at] : samples[at] * (1 - part) + samples[at + 1] * part;
                int loud = (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value * LOUDER)));
                sound[filled++] = (byte) loud;
                sound[filled++] = (byte) (loud >> 8);
                if (filled == BYTES) {
                    filled = 0;
                    best = Math.max(best, recognizer.score(sound, BYTES) / needed);
                }
            }
            next -= count;
            return best;
        }
    }

    private final Ear[] ears;
    private short[] samples = new short[1];
    private double loudness;

    WakeWord(GoogleHotwordData data) {
        ears = new Ear[] {new Ear(data, 1, 0.015f), new Ear(data, 1.15, 0.0075f), new Ear(data, 1.3, 0.0075f)};
    }

    /** From 0 to far above 1; the words were said when it is 1 or more. 16 kHz, 16-bit mono sound. */
    float hear(byte[] sound, int length) {
        int count = length / 2;
        if (samples.length < count + 1) {
            short last = samples[0];
            samples = new short[count + 1];
            samples[0] = last;
        }
        double squares = 0;
        for (int i = 0; i < count; i++) {
            short value = (short) (sound[2 * i] & 255 | sound[2 * i + 1] << 8);
            samples[i + 1] = value;
            squares += (double) value * value;
        }
        // The mean of about the last second, in which the words were said.
        if (count > 0) loudness += (squares / count - loudness) / 25;
        float best = 0;
        for (Ear ear : ears) best = Math.max(best, ear.hear(samples, count));
        samples[0] = samples[count];
        return best;
    }

    long loudness() {
        return Math.round(Math.sqrt(loudness));
    }

    void close() {
        for (Ear ear : ears) ear.recognizer.close();
    }
}
