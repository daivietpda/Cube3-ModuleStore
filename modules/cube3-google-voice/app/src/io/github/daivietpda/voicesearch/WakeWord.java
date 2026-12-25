package io.github.daivietpda.voicesearch;

import com.google.speech.micro.GoogleHotwordData;
import com.google.speech.micro.GoogleHotwordRecognizer;
import java.util.Arrays;

/**
 * Listens for "OK Google" at several speeds at once. Google's model expects the words as quickly as
 * an American says them. Said slowly and clearly, as with a Vietnamese accent, they score almost
 * nothing, but ten times as much and more when the same sound is played a little faster.
 *
 * <p>Vietnamese talk scores as much as a call now and then, but in the middle of a sentence. So a low
 * score is enough for words said on their own whose score comes at their end, where "Google" is, and
 * anything else needs a high one.
 */
final class WakeWord {
    private static final int BYTES = 1280;
    /** The score is highest this many steps of 40 ms after the end of the words. */
    private static final int FIRST = 2;
    private static final int LAST = 14;

    private static final class Ear {
        final GoogleHotwordRecognizer recognizer;
        final Hearing.Ear is;
        final byte[] sound = new byte[BYTES];
        /** The scores of the last steps. */
        final float[] scores = new float[64];
        /** The highest score before the end of the last words said on their own. */
        float early;
        int filled;
        /** Where the next sample is taken from: 0 is the last one of the sound before. */
        double next = 1;

        Ear(GoogleHotwordData data, Hearing.Ear is) {
            recognizer = new GoogleHotwordRecognizer(data);
            this.is = is;
        }

        /** @param samples the last sample of the sound before, then the new ones up to {@code count} */
        float hear(short[] samples, int count) {
            float best = 0;
            for (; next <= count; next += is.speed) {
                int at = (int) next;
                double part = next - at;
                double value = part == 0 ? samples[at] : samples[at] * (1 - part) + samples[at + 1] * part;
                int loud = (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value * is.louder)));
                sound[filled++] = (byte) loud;
                sound[filled++] = (byte) (loud >> 8);
                if (filled == BYTES) {
                    filled = 0;
                    best = Math.max(best, recognizer.score(sound, BYTES));
                }
            }
            next -= count;
            return best;
        }
    }

    private final Hearing hearing;
    private final Ear[] ears;
    private final Utterance utterance = new Utterance();
    private final float[] tops;
    private short[] samples = new short[1];
    private double loudness;
    private int step;
    /** The step up to which the last words said on their own may still score. */
    private int until = -1;
    private int length;
    private float alone;
    private boolean judged;

    WakeWord(GoogleHotwordData data, Hearing hearing) {
        this.hearing = hearing;
        ears = new Ear[hearing.ears.length];
        for (int i = 0; i < ears.length; i++) ears[i] = new Ear(data, hearing.ears[i]);
        tops = new float[ears.length];
    }

    /** From 0 to far above 1; the words were said when it is 1 or more. 40 ms of 16 kHz, 16-bit mono sound. */
    float hear(byte[] sound, int bytes) {
        int count = bytes / 2;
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
        double level = count > 0 ? squares / count : 0;
        // The mean of about the last second, in which the words were said.
        loudness += (level - loudness) / 25;
        judged = false;
        float best = 0;
        for (Ear ear : ears) {
            float score = ear.hear(samples, count);
            ear.scores[step & 63] = score;
            best = Math.max(best, score / ear.is.anywhere);
        }
        samples[0] = samples[count];

        int said = utterance.step(Math.sqrt(level));
        if (said >= hearing.shortest && said <= hearing.longest) {
            length = said;
            until = step - Utterance.AFTER + LAST;
            alone = 0;
            Arrays.fill(tops, 0);
            int ended = step - Utterance.AFTER;
            for (Ear ear : ears) {
                ear.early = 0;
                for (int past = ended - said + 1; past < ended + FIRST; past++) {
                    ear.early = Math.max(ear.early, ear.scores[past & 63]);
                }
            }
            for (int past = ended + FIRST; past < step; past++) judge(past);
        }
        if (step <= until) {
            judge(step);
            best = Math.max(best, alone);
            judged = step == until;
        }
        step++;
        return best;
    }

    private void judge(int at) {
        for (int i = 0; i < ears.length; i++) {
            float score = ears[i].scores[at & 63];
            if (score < ears[i].early) continue;
            tops[i] = Math.max(tops[i], score);
            alone = Math.max(alone, score / ears[i].is.alone);
        }
    }

    /** Whether the last step ended the judging of a few words said on their own. */
    boolean judged() {
        return judged;
    }

    /** How those words did: 1 and more was a call. */
    float alone() {
        return alone;
    }

    /** How long they were, in steps of 40 ms. */
    int length() {
        return length;
    }

    /** Their highest score in each ear of the {@link Hearing}. */
    float[] tops() {
        return tops.clone();
    }

    long loudness() {
        return Math.round(Math.sqrt(loudness));
    }

    void close() {
        for (Ear ear : ears) ear.recognizer.close();
    }
}
