package io.github.daivietpda.recentapps;

public final class GeometryTest {
    public static void main(String[] args) {
        // In a row.
        same(2, Geometry.offset(3, 1, 5, false));
        same(-1, Geometry.offset(0, 1, 5, false));
        // In a loop, the last card is just before the first one, however far one has moved.
        same(-1, Geometry.offset(4, 0, 5, true));
        same(1, Geometry.offset(0, 4, 5, true));
        same(0, Geometry.offset(2, 12, 5, true));
        same(0, Geometry.offset(3, -7, 5, true));
        same(0.5f, Geometry.offset(0, -5.5f, 5, true));
        for (int count = 1; count < 9; count++) {
            for (float position = -20; position < 20; position += 0.25f) {
                for (int card = 0; card < count; card++) {
                    float offset = Geometry.offset(card, position, count, true);
                    check(offset >= -count / 2f && offset <= count / 2f, card + " of " + count + " at " + position);
                }
            }
        }
        check(Geometry.canLoop(5, 30, 30, 100), "five cards fill the screen");
        check(!Geometry.canLoop(4, 30, 30, 100), "four cards do not");
        same(1, Geometry.scale(0, 0.8f));
        same(0.8f, Geometry.scale(-3, 0.8f));
        same(0.9f, Geometry.scale(0.5f, 0.8f));
        // The ends of the row.
        check(Geometry.step(4, 1, 5, false, false) == 4, "stops at the end");
        check(Geometry.step(0, -1, 5, false, false) == 0, "stops at the start");
        check(Geometry.step(4, 1, 5, true, false) == 0, "goes round");
        check(Geometry.step(0, -1, 5, true, false) == 4, "goes round the other way");
        check(Geometry.step(4, 1, 5, true, true) == 5, "goes on in a loop");
        check(Geometry.card(-1, 5) == 4 && Geometry.card(5, 5) == 0, "card of a target");
        float at = 0;
        for (int i = 0; i < 60 && at != 1; i++) at = Geometry.approach(at, 1, 16);
        same(1, at);
        System.out.println("GeometryTest: good");
    }

    private static void same(float wanted, float got) {
        check(Math.abs(wanted - got) < 1e-4, "wanted " + wanted + ", got " + got);
    }

    private static void check(boolean good, String what) {
        if (!good) throw new AssertionError(what);
    }
}
