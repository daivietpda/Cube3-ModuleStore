package io.github.daivietpda.hwmonitor;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the drivers cannot tell of a film's sound. DTS:X goes to the TV inside of DTS-HD MA, and Atmos
 * inside of Dolby Digital+ or TrueHD, so that these look the same to them. When the player packs DTS-HD
 * itself (IEC 61937), it even looks like TrueHD, or like PCM with four times the rate. Nuvio knows, and
 * writes it to the log. Nothing of Android is in here, so that it can be tested on a PC.
 */
final class Sound {
    /**
     * The first tells the exact kind, as the sound of a film or of another track begins. The second only tells
     * DTS from TrueHD, but half a second before that, and each time that a packed sound begins.
     */
    static final String[] WRITERS = {"PlayerViewModel", "IecPassthrough"};
    private static final Pattern LINE = Pattern.compile("(?m)^\\s*([\\d.]+)\\s+(\\d+)\\s+\\d+ I (?:"
            + "PlayerViewModel *: AUDIO_START: .*?\\boutput=(.+?) \\u2192 (Passthrough, IEC)?"
            + "|IecPassthrough *: HBR active payload=\\S+ mime=(\\S+))");
    private static final Pattern DTS = Pattern.compile("DTS:X.*|DTS-HD .+|DTS Express");

    /** The process that wrote it, 0 when none did. */
    int process;
    private String film = "", filmTime = "";
    /** What the player has packed itself, empty when it left that to the Cube. */
    private String packed = "";

    /** False when no other film has started since the last look. The last one that started counts. */
    boolean readLog(String log) {
        Matcher line = LINE.matcher(log);
        String before = filmTime;
        while (line.find()) {
            process = Integer.parseInt(line.group(2));
            if (line.group(5) != null) {
                packed = line.group(5);
                continue;
            }
            filmTime = line.group(1);
            film = line.group(3);
            packed = line.group(4) == null ? "" : film;
        }
        return !filmTime.equals(before);
    }

    void forget() {
        process = 0;
        film = packed = "";
    }

    /** Whether there can be more in it than the driver tells. */
    static boolean hides(String driver) {
        return mayBeDts(driver) || driver.equals("Dolby Digital+");
    }

    /** What the driver takes DTS-HD for. */
    static boolean mayBeDts(String driver) {
        return driver.matches("DTS-HD.*|Dolby TrueHD|PCM .* (192|176\\.4)kHz");
    }

    /** The driver's kind, made exact. */
    String text(String driver) {
        if (driver.equals("Dolby Digital+")) return film.matches("E-AC-3.*(JOC|Atmos).*") ? driver + " Atmos" : driver;
        if (!mayBeDts(driver)) return driver;
        boolean isSure = driver.startsWith("DTS");
        if (isSure || packed.toUpperCase(Locale.ROOT).contains("DTS")) {
            return DTS.matcher(film).matches() ? film : isSure ? driver : "DTS-HD";
        }
        return driver.equals("Dolby TrueHD") && film.matches("TrueHD.*Atmos.*") ? driver + " Atmos" : driver;
    }
}
