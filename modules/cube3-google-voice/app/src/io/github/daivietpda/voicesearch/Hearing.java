package io.github.daivietpda.voicesearch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * How {@link WakeWord} listens: at which speeds, and from which score on it was "OK Google".
 *
 * <p>The thresholds were measured with 74 minutes of read Vietnamese, as it is and as it sounds in a
 * room, and 43 minutes of English. In those 148 minutes of Vietnamese without a break NORMAL opened
 * Google by mistake 11 times and HIGH 25 times, and version 0.9.0 27 times; none did in English.
 */
final class Hearing {
    enum Level {
        NORMAL, HIGH, VOICE;

        Level next(boolean taught) {
            return this == NORMAL ? HIGH : this == HIGH && taught ? VOICE : NORMAL;
        }
    }

    /** One recognizer: how much faster and louder it gets the sound, and the scores it needs. */
    static final class Ear {
        final double speed;
        final int louder;
        /** For words said on their own, with a pause before and after them. */
        final float alone;
        /** For anything else, such as while others talk. */
        final float anywhere;

        Ear(double speed, int louder, double alone, double anywhere) {
            this.speed = speed;
            this.louder = louder;
            this.alone = (float) alone;
            this.anywhere = (float) anywhere;
        }

        Ear times(double alone, double anywhere) {
            return new Ear(speed, louder, this.alone * alone, this.anywhere * anywhere);
        }
    }

    /** To be raised when ALL changes: a voice is remembered by the numbers of its ears. */
    private static final String VERSION = "1";
    /** In steps of 40 ms. */
    private static final int SHORTEST = 11;
    private static final int LONGEST = 33;
    /** How many a voice may add to those of NORMAL. */
    private static final int MORE_EARS = 3;
    /** How far a voice may move the thresholds. */
    private static final double LOWEST = 0.3;
    private static final int[] USUAL = {0, 2, 3, 4, 8};

    /** What there is to choose from for a voice. */
    static final Hearing ALL = new Hearing(new Ear[] {
            new Ear(1, 4, 0.02, 0.06), new Ear(1.08, 4, 0.01, 0.05),
            new Ear(1.15, 1, 0.0035, 0.03), new Ear(1.15, 4, 0.0035, 0.03), new Ear(1.15, 16, 0.0035, 0.03),
            new Ear(1.2, 4, 0.003, 0.03), new Ear(1.2, 16, 0.003, 0.03),
            new Ear(1.3, 1, 0.0035, 0.03), new Ear(1.3, 4, 0.0035, 0.03), new Ear(1.3, 16, 0.0035, 0.03),
            new Ear(1.4, 4, 0.003, 0.03), new Ear(1.4, 16, 0.003, 0.03)}, SHORTEST, LONGEST);
    static final Hearing NORMAL = pick(USUAL, 1, 1, SHORTEST, LONGEST);
    static final Hearing HIGH = pick(USUAL, 0.4, 0.5, SHORTEST, LONGEST);

    final Ear[] ears;
    /** Of words said on their own, in steps of 40 ms. */
    final int shortest;
    final int longest;
    /** Its ears in ALL, and how much of their thresholds it needs for words said on their own. */
    private int[] picked;
    private double part;

    private Hearing(Ear[] ears, int shortest, int longest) {
        this.ears = ears;
        this.shortest = shortest;
        this.longest = longest;
    }

    private static Hearing pick(int[] picked, double alone, double anywhere, int shortest, int longest) {
        Ear[] ears = new Ear[picked.length];
        for (int i = 0; i < ears.length; i++) ears[i] = ALL.ears[picked[i]].times(alone, anywhere);
        Hearing hearing = new Hearing(ears, shortest, longest);
        hearing.picked = picked;
        hearing.part = alone;
        return hearing;
    }

    /** @param tops the highest scores in ALL */
    private static double best(float[] tops, List<Integer> ears) {
        double best = 0;
        for (int ear : ears) best = Math.max(best, tops[ear] / ALL.ears[ear].alone);
        return best;
    }

    /** Weak calls count most: from 8 times the threshold on it makes no difference. */
    private static double sum(List<float[]> tops, List<Integer> ears) {
        double sum = 0;
        for (float[] call : tops) sum += Math.log(Math.min(8, Math.max(0.01, best(call, ears))));
        return sum;
    }

    private static List<Integer> all() {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < ALL.ears.length; i++) all.add(i);
        return all;
    }

    /** Whether it can have been the call: coughs and most other words score nothing at all. */
    static boolean isLike(float[] tops) {
        return best(tops, all()) >= 0.2;
    }

    /**
     * Adds the ears that hear these calls better than the usual ones, and lowers the thresholds to a
     * third of the weakest call. Never makes it harder to be heard than NORMAL: the same voice may
     * score fifty times less a minute later.
     */
    static Hearing learn(List<Integer> lengths, List<float[]> tops) {
        List<Integer> picked = new ArrayList<>();
        for (int ear : USUAL) picked.add(ear);
        double reached = sum(tops, picked);
        while (picked.size() < USUAL.length + MORE_EARS) {
            int better = -1;
            for (int ear = 0; ear < ALL.ears.length; ear++) {
                if (picked.contains(ear)) continue;
                List<Integer> tried = new ArrayList<>(picked);
                tried.add(ear);
                double sum = sum(tops, tried);
                if (sum > reached + 0.05 * tops.size()) {
                    reached = sum;
                    better = ear;
                }
            }
            if (better < 0) break;
            picked.add(better);
        }
        double weakest = Double.MAX_VALUE;
        for (float[] call : tops) weakest = Math.min(weakest, best(call, picked));
        Collections.sort(picked);
        int[] ears = new int[picked.size()];
        for (int i = 0; i < ears.length; i++) ears[i] = picked.get(i);
        return pick(ears, Math.max(LOWEST, Math.min(1, weakest / 3)), 1,
                Math.max(SHORTEST, (int) Math.floor(Collections.min(lengths) * 0.7)),
                Math.min(LONGEST, (int) Math.ceil(Collections.max(lengths) * 1.4)));
    }

    /** How many of these calls it recognises. */
    int count(List<Integer> lengths, List<float[]> tops) {
        int count = 0;
        for (int i = 0; i < tops.size(); i++) {
            boolean heard = false;
            for (int j = 0; j < picked.length; j++) heard |= tops.get(i)[picked[j]] >= ears[j].alone;
            if (heard && lengths.get(i) >= shortest && lengths.get(i) <= longest) count++;
        }
        return count;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder(VERSION);
        text.append(String.format(Locale.US, " %.3f %d %d", part, shortest, longest));
        for (int ear : picked) text.append(' ').append(ear);
        return text.toString();
    }

    /** @return null unless it is what toString() gave */
    static Hearing read(String text) {
        if (text == null) return null;
        String[] words = text.split(" ");
        if (words.length < 5 || !words[0].equals(VERSION)) return null;
        try {
            int[] picked = new int[words.length - 4];
            for (int i = 0; i < picked.length; i++) {
                picked[i] = Integer.parseInt(words[i + 4]);
                if (picked[i] < 0 || picked[i] >= ALL.ears.length) return null;
            }
            double part = Double.parseDouble(words[1]);
            if (!(part >= LOWEST && part <= 1)) return null;
            return pick(picked, part, 1, Integer.parseInt(words[2]), Integer.parseInt(words[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
