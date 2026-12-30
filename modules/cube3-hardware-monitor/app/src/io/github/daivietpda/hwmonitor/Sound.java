package io.github.daivietpda.hwmonitor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the drivers cannot tell of a film's sound. DTS:X goes to the TV inside of DTS-HD MA, and Atmos
 * inside of Dolby Digital+ or TrueHD, so that these look the same to them. Nuvio knows, and writes it to
 * the log when a film starts. Nothing of Android is in here, so that it can be tested on a PC.
 */
final class Sound {
    private static final Pattern STARTED = Pattern.compile(
            "(?m)^\\s*[\\d.]+\\s+(\\d+)\\s+\\d+ I PlayerViewModel *: AUDIO_START: .*?\\boutput=(.+?) \\u2192 ");
    private static final Pattern ATMOS = Pattern.compile("(?i)\\b(JOC|Atmos)\\b");

    /** The process that wrote it, 0 when none did. */
    int process;
    private String film = "";

    /** False when it says nothing of a film's sound. The last one that started counts. */
    boolean readLog(String log) {
        Matcher started = STARTED.matcher(log);
        boolean found = false;
        while (started.find()) {
            process = Integer.parseInt(started.group(1));
            film = started.group(2);
            found = true;
        }
        return found;
    }

    void forget() {
        process = 0;
        film = "";
    }

    /** Whether there can be more in it than the driver tells. */
    static boolean hides(String audio) {
        return audio.startsWith("DTS-HD") || audio.equals("Dolby Digital+") || audio.equals("Dolby TrueHD");
    }

    /** The driver's kind, made exact. */
    String text(String audio) {
        if (!hides(audio)) return audio;
        if (audio.startsWith("DTS")) return film.contains("DTS:X") ? "DTS:X" : audio;
        return ATMOS.matcher(film).find() ? audio + " Atmos" : audio;
    }
}
