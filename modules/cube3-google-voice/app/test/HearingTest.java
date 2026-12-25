package io.github.daivietpda.voicesearch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HearingTest {
    private static int failed;

    private static void check(String what, boolean good) {
        if (good) return;
        failed++;
        System.out.println("FAILED " + what);
    }

    /** Feeds steps of 40 ms: {level, steps} pairs; the step and length of each find. */
    private static List<String> said(double... parts) {
        Utterance u = new Utterance();
        List<String> found = new ArrayList<>();
        int step = 0;
        for (int i = 0; i < parts.length; i += 2) {
            for (int k = 0; k < parts[i + 1]; k++, step++) {
                int length = u.step(parts[i]);
                if (length > 0) found.add(step + ":" + length);
            }
        }
        return found;
    }

    /** Real calls of one voice on a Cube: the highest scores at 1x4 1.15x1 1.15x4 1.15x16 1.3x4 1.3x16. */
    private static final double[][] CALLS = {
            {.0026, .0407, .0755, .0231, .0912, .0002}, {.0009, .0200, .0112, .0171, .0388, .0},
            {.0054, .0400, .0425, .0294, .0395, .0}, {.0032, .0361, .0307, .0371, .0645, .0},
            {.0003, .0039, .0161, .0056, .0081, .0}, {.0257, .1272, .1050, .0091, .0196, .0},
            {.0030, .0038, .0018, .0003, .0004, .0}, {.0002, .0030, .0053, .0035, .0028, .0},
            {.0009, .0095, .0039, .0020, .0018, .0}, {.0048, .0401, .0224, .0024, .0064, .0}};
    private static final int[] LENGTHS = {19, 20, 20, 21, 20, 20, 19, 22, 25, 24};

    private static float[] tops(double[] call) {
        float[] tops = new float[Hearing.ALL.ears.length];
        int[] at = {0, 2, 3, 4, 8};
        for (int i = 0; i < at.length; i++) tops[at[i]] = (float) call[i];
        return tops;
    }

    public static void main(String[] args) {
        check("on its own", said(8, 40, 250, 20, 8, 30).equals(Arrays.asList("66:20")));
        check("with a gap between the words", said(8, 40, 250, 7, 20, 5, 250, 9, 8, 30).equals(Arrays.asList("67:21")));
        check("over soft talk", said(50, 40, 250, 20, 50, 30).equals(Arrays.asList("66:20")));
        check("in the middle of talk", said(8, 40, 250, 200, 8, 30).isEmpty());
        check("right after other words", said(8, 40, 250, 60, 20, 5, 250, 20, 8, 30).isEmpty());
        check("too short", said(8, 40, 250, 5, 8, 30).isEmpty());
        check("not ended yet", said(8, 40, 250, 20, 8, 6).isEmpty());
        check("twice", said(8, 40, 250, 20, 8, 30, 90, 15, 8, 30).equals(Arrays.asList("66:20", "111:15")));
        check("silence", said(0, 400).isEmpty());

        List<Integer> lengths = new ArrayList<>();
        List<float[]> tops = new ArrayList<>();
        for (int i = 0; i < CALLS.length; i++) {
            lengths.add(LENGTHS[i]);
            tops.add(tops(CALLS[i]));
        }
        check("normal hears " + Hearing.NORMAL.count(lengths, tops) + " of 10", Hearing.NORMAL.count(lengths, tops) == 10);
        check("high hears all", Hearing.HIGH.count(lengths, tops) == 10);
        for (int from = 0; from + 5 <= CALLS.length; from++) {
            Hearing voice = Hearing.learn(lengths.subList(from, from + 5), tops.subList(from, from + 5));
            check("learnt from " + from + " (" + voice + ") hears its own calls",
                    voice.count(lengths.subList(from, from + 5), tops.subList(from, from + 5)) == 5);
            check("learnt from " + from + " (" + voice + ") hears " + voice.count(lengths, tops) + " of 10",
                    voice.count(lengths, tops) == 10);
            Hearing again = Hearing.read(voice.toString());
            check("reads " + voice, again != null && again.toString().equals(voice.toString()) && again.ears.length <= 8);
        }
        List<float[]> weak = new ArrayList<>();
        for (int i = 0; i < 5; i++) weak.add(tops(new double[] {0, .001, .0012, .0009, .0002, 0}));
        Hearing voice = Hearing.learn(lengths.subList(0, 5), weak);
        check("a weak voice: " + voice, voice.count(lengths.subList(0, 5), weak) == 5);
        check("a cough", !Hearing.isLike(new float[Hearing.ALL.ears.length]));
        for (String bad : new String[] {null, "", "2 1.000 11 33 3", "1 1.000 11 33", "1 1.000 11 33 99", "1 x 11 33 3", "1 0.001 11 33 3"}) {
            check("reads " + bad, Hearing.read(bad) == null);
        }
        check("the levels", Hearing.Level.HIGH.next(false) == Hearing.Level.NORMAL
                && Hearing.Level.HIGH.next(true) == Hearing.Level.VOICE && Hearing.Level.VOICE.next(true) == Hearing.Level.NORMAL);
        if (failed > 0) System.exit(1);
        System.out.println("HearingTest ok");
    }
}
