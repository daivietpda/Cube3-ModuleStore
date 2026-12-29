package io.github.daivietpda.recentapps;

/** Where the cards are. No Android in here, so it can be tested on a PC. */
final class Geometry {
    private Geometry() {
    }

    /**
     * How many cards a card is away from the middle; less than 0 is before it. In a loop the shorter
     * way round counts.
     */
    static float offset(int card, float position, int count, boolean loop) {
        float offset = card - position;
        if (!loop) return offset;
        offset %= count;
        if (offset < -count / 2f) offset += count;
        else if (offset >= count / 2f) offset -= count;
        return offset;
    }

    /** A card jumps from one end of a loop to the other, which must not be seen. */
    static boolean canLoop(int count, float pitch, float card, float screen) {
        return count * pitch >= screen + card;
    }

    /** The size of a card, 1 for the one in the middle. */
    static float scale(float offset, float unfocused) {
        return 1 - (1 - unfocused) * Math.min(1, Math.abs(offset));
    }

    /** The next place to go to. In a loop it may be outside of the cards; see {@link #card}. */
    static int step(int target, int by, int count, boolean wrap, boolean loop) {
        if (loop) return target + by;
        int next = target + by;
        if (next >= 0 && next < count) return next;
        return wrap ? Math.floorMod(next, count) : target;
    }

    static int card(int target, int count) {
        return Math.floorMod(target, count);
    }

    /** One step of a movement that starts fast and ends softly. */
    static float approach(float from, float to, float milliseconds) {
        float left = (to - from) * (float) Math.exp(-milliseconds / 70);
        return Math.abs(left) < 0.002f ? to : to - left;
    }
}
