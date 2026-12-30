package io.github.daivietpda.hwmonitor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What is known of the Dolby Vision film that plays. Nothing of Android is in here, so that it can
 * be tested on a PC.
 *
 * <p>The Cube's own driver only tells that it is Dolby Vision. Profile 7 has a second layer, and when
 * that is a full one (FEL), the dvfel driver of the Fire TV AV module can put both together for a
 * player that asks for it. That driver counts the pictures it did so with. The profile of other films
 * is known in Nuvio and Kodi, when the module that brings FEL to them writes it to the log. Kodi also
 * tells it when asked, but not the kind of the second layer.
 */
final class Dolby {
    static final int NONE = 0, MEL = 1, FEL = 2;
    /** Whether the full layer is in the picture. */
    static final int NOT_YET_KNOWN = -1, BASE_ONLY = 0, COMPOSED = 1;

    private static final Pattern SOURCE = Pattern.compile("(?m)^(inst|vd)\\d.*FORMAT_DOVI");
    private static final Pattern SESSION = Pattern.compile("(?m)^fixes session (\\d+)");
    private static final Pattern PAIRS = Pattern.compile("(?m)^bl paired (\\d+) no_el (\\d+) no_hint (\\d+) no_crc (\\d+)");
    /** Who writes these lines: the FEL modules for Nuvio and for Kodi, both in the same words. */
    static final String[] WRITERS = {"NuvioFEL", "KodiFEL"};
    private static final String WRITER = "(?:" + String.join("|", WRITERS) + ") *: ";
    private static final Pattern CONFIGURED = Pattern.compile(WRITER + "configure video/dolby-vision profile 0x([0-9a-f]+) ");
    private static final Pattern PROBED = Pattern.compile(WRITER + "probe: profile (\\d{1,2}) el_type (\\d) ");

    /** 0 when it is not known. */
    int profile;
    int layer;
    int composed;
    private long paired, alone;
    private int without;
    /** The driver's session can open a moment after the film's first picture. */
    private static final int WAIT = 3;

    /** From src_format: whether the picture that is decoded now is Dolby Vision. */
    static boolean plays(String formats) {
        return SOURCE.matcher(formats).find();
    }

    /** From hdmi_hdr_status: who does the work of Dolby Vision, or what the TV gets in its place. */
    static String output(String status) {
        String range = Reading.range(status);
        if (range.equals("Dolby Vision")) return "display-led";
        if (range.equals("Dolby Vision LL")) return "player-led";
        return range;
    }

    /** A new film. */
    void start() {
        profile = 0;
        layer = NONE;
        composed = NOT_YET_KNOWN;
        paired = -1;  // or what the last film still added would count for this one
        without = 0;
    }

    /** From the log of the player, the oldest line first. False when it says nothing of the profile. */
    boolean readLog(String log) {
        int seen = 0, seenLayer = NONE;
        for (String line : log.split("\n")) {
            Matcher configured = CONFIGURED.matcher(line);
            if (configured.find()) {
                // One bit for each profile: 0x20 is 5, 0x80 is 7, 0x100 is 8. Kodi does not tell it, and
                // then it is 0xffffffff.
                long bits = Long.parseLong(configured.group(1), 16);
                seen = Long.bitCount(bits) == 1 ? Long.numberOfTrailingZeros(bits) : 0;
                seenLayer = NONE;
            }
            Matcher probed = PROBED.matcher(line);
            if (probed.find()) {
                seen = Integer.parseInt(probed.group(1));
                int type = Integer.parseInt(probed.group(2));
                seenLayer = seen == 7 && type <= FEL ? type : NONE;
            }
        }
        if (seen == 0) return false;
        profile = seen;
        layer = seenLayer;
        return true;
    }

    /** From the counters of dvfel, which go on from film to film. Empty without that driver. */
    void readDriver(String stats) {
        Matcher session = SESSION.matcher(stats), pairs = PAIRS.matcher(stats);
        if (!session.find() || session.group(1).equals("0") || !pairs.find()) {
            // Closed again at the end of a film: then it stays as it was.
            if (layer == FEL && composed == NOT_YET_KNOWN && ++without >= WAIT) composed = BASE_ONLY;
            return;
        }
        profile = 7;
        layer = FEL;
        long nowPaired = Long.parseLong(pairs.group(1));
        long nowAlone = Long.parseLong(pairs.group(2)) + Long.parseLong(pairs.group(3)) + Long.parseLong(pairs.group(4));
        // Neither goes up while the film is paused, and then it stays as it was.
        if (paired >= 0 && nowPaired > paired) composed = COMPOSED;
        else if (paired >= 0 && nowAlone > alone) composed = BASE_ONLY;
        paired = nowPaired;
        alone = nowAlone;
    }

    /** Such as "P7 FEL · display-led". */
    static String text(int profile, int layer, int composed, String output, String baseOnly) {
        StringBuilder text = new StringBuilder(profile > 0 ? "P" + profile : "Dolby Vision");
        if (layer == MEL) text.append(" MEL");
        if (layer == FEL) text.append(" FEL");
        if (layer == FEL && composed == BASE_ONLY) text.append(" (").append(baseOnly).append(")");
        if (!output.isEmpty()) text.append(" \u00b7 ").append(output);
        return text.toString();
    }
}
