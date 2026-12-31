package io.github.daivietpda.hwmonitor;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What another device sends into the HDMI input of the Cube, from the driver of that input. Nothing of
 * Android is in here, so that it can be tested on a PC.
 */
final class Input {
    /** Amazon's app that shows the input. It is all the same then, and its RAM too. */
    static final String APP = "com.amazon.tv.inputpreference.service";
    private static final Pattern SPACE = Pattern.compile("(?m)^Color Space: *\\d+-(?:YUV)?(\\w+)");
    private static final Pattern DEPTH = Pattern.compile("(?m)^Color Depth: *([1-9]\\d*)");
    private static final Pattern RATE = Pattern.compile("(?m)^Frame Rate: *(\\d+)");
    /** The driver measures the rate, and now and then it is off for a moment. */
    private static final int LOOKS = 5;
    private static final double OFF = 0.001;

    /** Empty without a signal. */
    String resolution = "";
    /** Pictures in a second, 0 when it is not known. */
    double rate;
    /** Such as "Dolby Vision · RGB 8bit". */
    String color = "";
    private final double[] measured = new double[LOOKS];
    private int count;

    /** From tvin_source_type: whether the input is on the screen. A device that is only plugged in does not count. */
    static boolean isShown(String source) {
        return source.trim().endsWith(":2");
    }

    /** From mode, hdmi_hdr_status and info of the driver. */
    void read(String mode, String status, String info) {
        String now = Reading.size(mode.trim());
        if (now.isEmpty()) {
            forget();
            return;
        }
        if (!now.equals(resolution)) count = 0;
        resolution = now;
        color = join(" · ", Reading.range(status), join(" ", first(SPACE, info), join("", first(DEPTH, info), "bit")));
        String hundredths = first(RATE, info);
        if (!hundredths.isEmpty()) measure(Integer.parseInt(hundredths) / 100.0);
    }

    void forget() {
        resolution = "";
        color = "";
        rate = 0;
        count = 0;
    }

    static String text(Locale locale, String resolution, double rate, String color) {
        return join(" · ", Reading.display(locale, resolution, rate), color);
    }

    private void measure(double now) {
        if (now <= 0) return;
        double usual = Video.usual(now, OFF);
        if (count > 0) {
            if (Math.abs(now - rate) > now * 0.01) count = 0;  // another rate, and not the measuring
            else if (usual == 0 && Video.usual(rate, OFF) > 0) return;
        }
        measured[count++ % LOOKS] = now;
        double[] sorted = Arrays.copyOf(measured, Math.min(count, LOOKS));
        Arrays.sort(sorted);
        double middle = sorted[sorted.length / 2];
        usual = Video.usual(middle, OFF);
        rate = usual > 0 ? usual : middle;
    }

    private static String first(Pattern pattern, String text) {
        Matcher found = pattern.matcher(text);
        return found.find() ? found.group(1) : "";
    }

    /** Empty when the first is; without what comes between when the second is. */
    private static String join(String between, String first, String second) {
        return first.isEmpty() || second.isEmpty() ? first : first + between + second;
    }
}
