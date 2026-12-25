package io.github.daivietpda.voicesearch;

/**
 * Finds a few words said on their own, with a pause before and after them, as "OK Google" is. In
 * the middle of other talk something may sound like it now and then, but seldom between two pauses.
 */
final class Utterance {
    /** In steps of 40 ms. */
    static final int AFTER = 7;
    private static final int BEFORE = 10;
    private static final int SHORTEST = 10;
    private static final int LONGEST = 40;
    /** What counts as a pause, next to the loudest moment of the words. */
    private static final double QUIET = 0.3;

    private final double[] levels = new double[64];
    private int count;

    /**
     * @param level how loud the last step was
     * @return the length of the words that ended {@link #AFTER} steps ago, or 0
     */
    int step(double level) {
        levels[count++ & 63] = level;
        if (count < BEFORE + SHORTEST + AFTER) return 0;
        int end = count - 1 - AFTER;
        double loudest = 0;
        int length = 0;
        for (int back = 0, quiet = 0; quiet < BEFORE; back++) {
            if (back >= LONGEST + BEFORE || back > end) return 0;
            double one = levels[end - back & 63];
            loudest = Math.max(loudest, one);
            if (one < QUIET * loudest) quiet++;
            else {
                quiet = 0;
                length = back + 1;
            }
        }
        if (length < SHORTEST || length > LONGEST || levels[end & 63] < QUIET * loudest) return 0;
        for (int i = end + 1; i < count; i++) if (levels[i & 63] >= QUIET * loudest) return 0;
        return length;
    }
}
