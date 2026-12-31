package io.github.daivietpda.hwmonitor;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The film that the video decoders of the Cube work on, from their driver's vdec_status. Nothing of
 * Android is in here, so that it can be tested on a PC.
 */
final class Video {
    private static final Pattern FIELD = Pattern.compile("(?m)^ *([a-z][a-z ]*?) *: *(\\S+)");
    private static final String[][] CODECS = {{"h265", "HEVC"}, {"h264", "H.264"}, {"av1", "AV1"}, {"vp9", "VP9"},
            {"mpeg12", "MPEG-2"}, {"mpeg4", "MPEG-4"}, {"mjpeg", "MJPEG"}, {"vc1", "VC-1"}, {"avs", "AVS"}};
    private static final double[] RATES = {24000 / 1001.0, 24, 25, 30000 / 1001.0, 30, 48, 50, 60000 / 1001.0, 60, 100,
            120000 / 1001.0, 120};

    String codec = "";
    int width, height;
    /** 0 when it is not known. */
    double rate;
    int dropped;

    /** Null when no decoder is at work. With two, as for FEL, the bigger picture is the film. */
    static Video of(String status) {
        Video film = null;
        int dropped = 0;
        for (String channel : status.split("vdec channel")) {
            Video video = new Video();
            int length = 0;
            Matcher field = FIELD.matcher(channel);
            while (field.find()) {
                String value = field.group(2);
                switch (field.group(1)) {
                    case "device name":
                        video.codec = codec(value);
                        break;
                    case "frame width":
                        video.width = number(value);
                        break;
                    case "frame height":
                        video.height = number(value);
                        break;
                    case "frame rate":
                        video.rate = number(value);
                        break;
                    case "frame dur":
                        length = number(value);
                        break;
                    case "drop count":
                        video.dropped = number(value);
                        break;
                    default:
                }
            }
            if (video.codec.isEmpty() || video.width <= 0 || video.height <= 0) continue;
            // In 1/96000 s, which tells 23.98 from 24, other than the whole number of "frame rate".
            if (length > 0) video.rate = rate(96000.0 / length);
            dropped += video.dropped;
            if (film == null || (long) video.width * video.height > (long) film.width * film.height) film = video;
        }
        if (film != null) film.dropped = dropped;
        return film;
    }

    private static String codec(String driver) {
        String name = driver.toLowerCase(Locale.ROOT);
        for (String[] codec : CODECS) {
            if (name.contains(codec[0])) return codec[1];
        }
        return name.replaceFirst("^amm?vdec_", "").toUpperCase(Locale.ROOT);
    }

    /** The length of a frame is a whole number, so the rate from it is a little off. */
    private static double rate(double measured) {
        double usual = usual(measured, 0.0005);
        return usual > 0 ? usual : measured;
    }

    /** The usual rate that is off by no more than this part of what was measured, or 0. */
    static double usual(double measured, double off) {
        double nearest = RATES[0];
        for (double rate : RATES) {
            if (Math.abs(rate - measured) < Math.abs(nearest - measured)) nearest = rate;
        }
        return Math.abs(nearest - measured) < measured * off ? nearest : 0;
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Such as "HEVC 3840x2160 23.98fps". */
    static String text(Locale locale, String codec, int width, int height, double rate) {
        String text = codec + " " + width + "x" + height;
        if (rate <= 0) return text;
        long whole = Math.round(rate);
        return text + (Math.abs(rate - whole) < 0.005 ? " " + whole + "fps" : String.format(locale, " %.2ffps", rate));
    }
}
