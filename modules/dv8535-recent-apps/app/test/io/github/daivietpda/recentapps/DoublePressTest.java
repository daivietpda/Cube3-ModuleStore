package io.github.daivietpda.recentapps;

/** Run by build.sh. */
public final class DoublePressTest {
    private static int checks;

    public static void main(String[] args) {
        DoublePress home = new DoublePress();
        check("one press", !press(home, 1000, 100));
        check("two presses", press(home, 1300, 100));
        check("the third is a first one again", !press(home, 1600, 100));
        check("and the fourth a second one", press(home, 1900, 100));

        check("one press again", !press(home, 5000, 100));
        check("too late", !press(home, 5000 + DoublePress.PAUSE + 1, 100));
        check("in time after that", press(home, 5000 + 2 * DoublePress.PAUSE, 100));

        check("held", !press(home, 9000, DoublePress.HOLD));
        check("a press after holding", !press(home, 9000 + DoublePress.HOLD + 20, 60));
        check("press", !press(home, 20000, 80));
        check("then held", !press(home, 20200, 2000));

        check("press before sleep", !press(home, 30000, 80));
        home.down(30200);
        home.forget();
        check("up of a forgotten press", !home.up(30300));
        check("nothing is left of it", !press(home, 30400, 80));

        check("up without down", !new DoublePress().up(5));
        DoublePress early = new DoublePress();
        check("just after the start", !press(early, 0, 50));
        check("and twice", press(early, 200, 50));
        System.out.println("DoublePressTest: " + checks + " checks passed");
    }

    private static boolean press(DoublePress key, long at, long held) {
        key.down(at);
        return key.up(at + held);
    }

    private static void check(String what, boolean good) {
        if (!good) throw new AssertionError(what);
        checks++;
    }
}
