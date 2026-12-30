package io.github.daivietpda.hwmonitor;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks Kodi what it plays. Kodi can pack the sound itself (AudioTrack IEC), and then the HDMI driver sees
 * only 8 channels with 192 kHz, which it takes for Dolby TrueHD, also for DTS-HD. With AudioTrack RAW it
 * has no name for DTS-HD. Kodi knows the exact kind, and answers apps on the same box, unless that is
 * switched off in its settings. Nothing of Android is in here, so that it can be tested on a PC.
 */
final class Kodi {
    private static final int PORT = 9090;
    private static final int TIMEOUT = 300;
    /** In ns. Kodi writes two lines to its log for each connection, so one is kept for as long as it holds. */
    private static final long RETRY = 5_000_000_000L;
    private static final int MOST = 1 << 16;

    private final int port;
    private Socket socket;
    private boolean tried;
    private long triedAt;
    private int question;
    private final StringBuilder received = new StringBuilder();
    private String decoder = "", codec = "", detail = "";

    Kodi() {
        this(PORT);
    }

    Kodi(int port) {
        this.port = port;
    }

    /** With each look, while Kodi is in front. */
    void ask() {
        try {
            if (socket == null && !connect()) return;
            question++;
            socket.getOutputStream().write(("{\"jsonrpc\":\"2.0\",\"id\":" + question + ",\"method\":\"XBMC.GetInfoLabels\","
                    + "\"params\":{\"labels\":[\"Player.Process(audiodecoder)\",\"VideoPlayer.AudioCodec\","
                    + "\"VideoPlayer.HdrDetail\"]}}").getBytes(StandardCharsets.UTF_8));
            String answer = answer();
            decoder = value(answer, "Player.Process(audiodecoder)");
            codec = value(answer, "VideoPlayer.AudioCodec");
            detail = value(answer, "VideoPlayer.HdrDetail");
        } catch (SocketTimeoutException e) {
            // It is busy, and what it said before still holds. The next question passes over a late answer.
        } catch (IOException e) {
            leave();
        }
    }

    /** Another app is in front. */
    void leave() {
        decoder = codec = detail = "";
        received.setLength(0);
        if (socket == null) return;
        try {
            socket.close();
        } catch (IOException e) {
            // It is of no use any more, closed or not.
        }
        socket = null;
    }

    private boolean connect() throws IOException {
        long now = System.nanoTime();
        if (tried && now - triedAt < RETRY) return false;
        tried = true;
        triedAt = now;
        socket = new Socket();
        socket.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), port), TIMEOUT);
        socket.setSoTimeout(TIMEOUT);
        return true;
    }

    /** Kodi also tells of each start and stop on the same way, without a number. */
    private String answer() throws IOException {
        Pattern pattern = Pattern.compile("\"id\":" + question + ",\"jsonrpc\":\"2\\.0\"(?:,\"result\":\\{(.*?)\\})?\\}");
        InputStream in = socket.getInputStream();
        byte[] buffer = new byte[4096];
        for (long end = System.nanoTime() + TIMEOUT * 1_000_000L; System.nanoTime() < end; ) {
            int got = in.read(buffer);
            if (got < 0) throw new IOException("Kodi has closed it");
            // What is looked for is all ASCII, and titles can come in parts of a letter.
            received.append(new String(buffer, 0, got, StandardCharsets.ISO_8859_1));
            Matcher found = pattern.matcher(received);
            if (found.find()) {
                String answer = found.group(1);
                received.delete(0, found.end());
                return answer == null ? "" : answer;
            }
            if (received.length() > MOST) throw new IOException("This is not Kodi");
        }
        throw new SocketTimeoutException();
    }

    static String value(String answer, String label) {
        Matcher found = Pattern.compile("\"" + Pattern.quote(label) + "\":\"([^\"]*)\"").matcher(answer);
        return found.find() ? found.group(1) : "";
    }

    /** The driver's kind, made exact. */
    String sound(String driver) {
        return sound(driver, decoder, codec);
    }

    /**
     * Only where the driver cannot tell. In all else it is right and Kodi may not be: Kodi starts with PCM and
     * goes back to it when it opens the way out again, and the Cube can send Dolby on as another kind.
     */
    static String sound(String driver, String decoder, String codec) {
        boolean isTrueHd = driver.equals("Dolby TrueHD");
        switch (decoder) {
            case "pt-eac3":
                return driver.equals("Dolby Digital+") && codec.endsWith("_atmos") ? driver + " Atmos" : driver;
            case "pt-truehd":
                return isTrueHd && codec.endsWith("_atmos") ? driver + " Atmos" : driver;
            case "pt-dtshd":
                // Packed by Kodi, DTS-HD MA looks like TrueHD, and DTS-HD HRA like PCM with four times the rate.
                if (!isTrueHd && !driver.matches("DTS-HD.*|PCM .* (192|176\\.4)kHz")) return driver;
                if (codec.endsWith("_x_imax")) return "DTS:X IMAX";
                if (codec.endsWith("_x")) return "DTS:X";
                return codec.endsWith("_hra") ? "DTS-HD HRA" : codec.endsWith("_ma") ? "DTS-HD MA" : "DTS-HD";
            default:  // it decodes the sound itself, or there is no more to it
                return driver;
        }
    }

    /** Of Dolby Vision, 0 when it is not known. */
    int profile() {
        return profile(detail);
    }

    /** Such as "8.1". For HDR10+ and others it is a word. */
    static int profile(String detail) {
        return detail.matches("\\d{1,2}(\\.\\d+)?") ? Integer.parseInt(detail.split("\\.")[0]) : 0;
    }
}
