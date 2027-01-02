package io.github.daivietpda.recentapps;

/** Tells when a key was pressed twice in a row. No Android in here, so it can be tested on a PC. */
final class DoublePress {
    /** The longest time from one press to the next, in milliseconds. */
    static final long PAUSE = 500;
    /** Holding Home opens all apps, so that is not a press. */
    static final long HOLD = 450;
    private static final long NONE = Long.MIN_VALUE;

    private long started = NONE;
    private long previous = NONE;
    private boolean second;

    void down(long now) {
        second = previous != NONE && now - previous <= PAUSE;
        started = now;
    }

    /** True when the key was let go for the second time. */
    boolean up(long now) {
        if (started == NONE) return false;
        boolean press = now - started < HOLD;
        boolean twice = press && second;
        previous = press && !twice ? started : NONE;
        started = NONE;
        return twice;
    }

    void forget() {
        started = NONE;
        previous = NONE;
    }
}
