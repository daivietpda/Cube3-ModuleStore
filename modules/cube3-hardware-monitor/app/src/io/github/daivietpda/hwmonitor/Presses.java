package io.github.daivietpda.hwmonitor;

/** Counts presses of one key that come soon after each other. */
final class Presses {
    /** Milliseconds from one press to the next. */
    static final long PAUSE = 450;

    private int count;
    private long last;

    /** How many presses this makes; the third ends the row. */
    int press(long now) {
        count = count > 0 && now - last <= PAUSE ? count + 1 : 1;
        last = now;
        int result = count;
        if (count == 3) count = 0;
        return result;
    }

    /** Another key was pressed. */
    void stop() {
        count = 0;
    }

    /** Whether it stayed at two presses. */
    boolean twice(long now) {
        return count == 2 && now - last >= PAUSE;
    }
}
