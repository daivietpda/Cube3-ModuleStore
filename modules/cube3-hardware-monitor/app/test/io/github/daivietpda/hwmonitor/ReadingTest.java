package io.github.daivietpda.hwmonitor;

import java.util.Arrays;
import java.util.Locale;

/** Runs on the PC, with texts as the Cube gave them. */
public final class ReadingTest {
    private static final Locale EN = Locale.US;
    private static final String MODE = "cd/cs/cr: 4/3/1\nvic: 97\nname: 3840x2160p60hz\nsname: 2160p60hz\npi_mode: P\n"
            + "name: 2160p60hz\nfrac: 1\nsync_duration_num/den: 2997/50\nhdmichecksum:\n000000\n";
    private static final String CONFIG = "cur_VIC: 0\ncolordepth: 8bit\naudio on/off: on\naudio source: SPDIF\n"
            + "audio type: AC-3\naudio channel num: 2 channels\naudio sample rate: 48kHz\naudio sample size: 16bit\n";

    public static void main(String[] args) throws Exception {
        long[] before = Reading.cpu("cpu  70406 7553 32164 435622 2830 5499 2365 0 0 0\ncpu0 1 2 3 4 5\n");
        is(before, new long[]{117987, 556439});
        is(Reading.load(before, new long[]{117987 + 25, 556439 + 100}), 25);
        is(Reading.load(before, before), 0);
        is(Reading.cpu(""), null);

        is(Reading.traffic(" face |bytes    packets\n  eth0: 671660946  472498    0    0    0     0          0         0 "
                + "16009981  216593    0    0    0     0       0          0\n wlan0:5 0 0 0 0 0 0 0 7 0 0 0 0 0 0 0\n"
                + "    lo:   28435     274    0    0    0     0          0         0    28435     274    0    0    0     0\n"),
                new long[]{671660951, 16009988});
        is(Reading.memory("MemTotal:        2023044 kB\nMemAvailable:     718716 kB\n", "MemAvailable"), 718716L);
        is(Reading.memory("", "MemTotal"), -1L);

        is(Reading.resolution(MODE), "2160p");
        is(Reading.display(EN, Reading.resolution(MODE), Reading.rate(MODE)), "2160p 59.94Hz");
        is(Reading.resolution("sname: 1080i50hz\n"), "1080i");
        is(Reading.resolution("sname: 4096x2160p60hz\n"), "4096x2160p");
        is(Reading.resolution("sname: smpte24hz\n"), "4096x2160p");
        is(Reading.resolution("sname: invalid\n"), "");
        is(Reading.resolution(""), "");
        is(Reading.display(EN, "1080p", 60), "1080p 60Hz");
        is(Reading.display(EN, "2160p", 24000 / 1001.0), "2160p 23.98Hz");
        is(Reading.display(EN, "720p", Reading.rate("sync_duration_num/den: 60/0\n")), "720p");

        is(Reading.range("HDR10-GAMMA_ST2084"), "HDR10");
        is(Reading.range("HDR10-GAMMA_HLG"), "HLG");
        is(Reading.range("HDR10Plus-VSIF"), "HDR10+");
        is(Reading.range("DolbyVision-Std\n"), "Dolby Vision");
        is(Reading.range("DolbyVision-Lowlatency"), "Dolby Vision LL");
        is(Reading.range("SDR"), "SDR");
        is(Reading.color("420,8bit\n"), "420 8bit");

        is(Reading.audio(CONFIG), "Dolby Digital");
        is(Reading.audio(CONFIG.replace("AC-3", "L-PCM")), "PCM stereo 48kHz");
        is(Reading.audio(CONFIG.replace("AC-3", "L-PCM").replace("2 channels", "8 channels")), "PCM 7.1 48kHz");
        is(Reading.audio("audio type: L-PCM\naudio channel num: refer to stream header\naudio sample rate: refer to stream header\n"), "PCM");
        is(Reading.audio("audio type: DTS-HD\n"), "DTS-HD");
        is(Reading.audio("audio type: refer to stream header\n"), "");
        is(Reading.audio("audio type: MAX\naudio channel num: 8 channels\naudio sample rate: 192kHz\n"), "DTS-HD MA");
        is(Reading.audio("audio type: Dobly Digital+\n"), "Dolby Digital+");
        sound();
        packedSound();
        input();
        is(Reading.audio(""), "");

        is(Reading.speed(EN, 65, true), "65 B/s");
        is(Reading.speed(EN, 900, false), "7.2 kbit/s");
        is(Reading.speed(EN, 999_949, true), "999.9 kB/s");
        is(Reading.speed(EN, 999_950, true), "1.0 MB/s");
        is(Reading.speed(Locale.GERMANY, 27_800_000, true), "27,8 MB/s");
        is(Reading.memory(EN, 1304328, 2023044), "1.24 GB/1.93 GB");
        is(Reading.memory(EN, 319700), "312 MB");
        is(Reading.memory(EN, 1023 * 1024 + 600), "1.00 GB");
        is(Reading.belongs("com.nuvio.tv.test", "com.nuvio.tv.test"), true);
        is(Reading.belongs("com.nuvio.tv.test:player", "com.nuvio.tv.test"), true);
        is(Reading.belongs("com.nuvio.tv.testing", "com.nuvio.tv.test"), false);
        is(Reading.belongs(null, "com.nuvio.tv.test"), false);
        is(Reading.frequency(new int[]{1608000, 666000}), "1608/666 MHz");
        is(Reading.uptime(3_661_000), "01:01:01");
        is(Reading.uptime(90_061_000), "1d 01:01:01");

        Settled mode = new Settled();
        is(mode.changed("a"), false);
        is(mode.changed("a"), false);
        is(mode.changed("b"), false);
        is(mode.changed("c"), false);
        is(mode.changed("c"), true);
        is(mode.changed("c"), false);
        is(mode.changed("a"), false);
        is(mode.changed("c"), false);
        is(mode.changed("c"), false);

        dolby();
        video();
        kodi();

        Presses menu = new Presses();
        is(menu.press(1000), 1);
        is(menu.press(1300), 2);
        is(menu.twice(1400), false);
        is(menu.twice(1770), true);
        is(menu.press(1600), 3);
        is(menu.twice(2100), false);
        is(menu.press(1700), 1);
        is(menu.press(5000), 1);
        menu.stop();
        is(menu.press(5100), 1);
        System.out.println("ReadingTest: fine");
    }

    private static String stats(int session, int paired, int alone) {
        return "fixes session " + session + " composer 1 receiver 1 peek 85 canvas 85 register 264 el 1 half 1\ndraining 0 checks 0\n"
                + "bl paired " + paired + " no_el " + alone + " no_hint 0 no_crc 0\nhints in 116 pending 31 skipped 0 overflow 0\n";
    }

    private static String text(Dolby film) {
        return Dolby.text(film.profile, film.layer, film.composed, Dolby.output("DolbyVision-Std"), "base layer only");
    }

    private static String decoder(String name, int width, int height, int rate, int length, int dropped) {
        return "vdec channel 0 statistics:\n  device name : " + name + "\n  frame width : " + width + "\n frame height : " + height
                + "\n   frame rate : " + rate + " fps\n     bit rate : 0 kbps\n       status : 53\n    frame dur : " + length
                + "\n   frame data : 0 KB\n  frame count : 720\n   drop count : " + dropped + "\nfra err count : 0\n hw err count : 0\n"
                + "   total data : 0 KB\nratio_control : 0\n\n";
    }

    private static String film(String status) {
        Video video = Video.of(status);
        return Video.text(EN, video.codec, video.width, video.height, video.rate) + "/" + video.dropped;
    }

    /** As the driver writes it, here with an onn 4K Pro at the input. */
    private static String info(String space, int depth, int rate) {
        return "HDMI info\n\nColor Space: " + space + "\nDvi: 0\nInterlace: 0\nHtotal: 4400\nHactive: 3840\nVtotal: 2250\n"
                + "Vactive: 2160\nRepetition: 0\nColor Depth: " + depth + "\nFrame Rate: " + rate + "\nSkip frame: 0\n"
                + "TMDS clock: 148312500\nHDR EOTF: SDR\nDolby Vision: 0\n";
    }

    private static String text(Input input) {
        return Input.text(EN, input.resolution, input.rate, input.color);
    }

    private static void input() {
        is(Input.isShown("tvin_source_type:2\n"), true);
        is(Input.isShown("tvin_source_type:0\n"), false);
        is(Input.isShown(""), false);

        Input input = new Input();
        input.read("2160p60hz", "SDR", info("2-YUV444", 8, 5993));
        is(text(input), "2160p 59.94Hz \u00b7 SDR \u00b7 444 8bit");
        input.read("2160p60hz\n", "DolbyVision-Std\n", info("0-RGB", 8, 5992));
        is(text(input), "2160p 59.94Hz \u00b7 Dolby Vision \u00b7 RGB 8bit");
        // Now and then it is off for a moment, also two times in a row.
        for (int rate : new int[]{5993, 5982, 5981, 5992, 5990, 5982}) {
            input.read("2160p60hz", "SDR", info("2-YUV444", 8, rate));
            is(text(input), "2160p 59.94Hz \u00b7 SDR \u00b7 444 8bit");
        }
        input.read("2160p24hz", "HDR10-GAMMA_ST2084", info("1-YUV422", 12, 2398));
        is(text(input), "2160p 23.98Hz \u00b7 HDR10 \u00b7 422 12bit");
        input.read("2160p24hz", "HDR10Plus-VSIF", info("3-YUV420", 10, 2400));
        input.read("2160p24hz", "HDR10Plus-VSIF", info("3-YUV420", 10, 2400));
        input.read("2160p24hz", "HDR10Plus-VSIF", info("3-YUV420", 10, 2400));
        is(text(input), "2160p 24Hz \u00b7 HDR10+ \u00b7 420 10bit");
        input.read("1080i50hz", "HDR10-GAMMA_HLG", info("3-YUV420", 10, 5000));
        is(text(input), "1080i 50Hz \u00b7 HLG \u00b7 420 10bit");
        // The first look was off; and a rate that only a PC has.
        input.forget();
        input.read("1080p60hz", "SDR", info("0-RGB", 8, 5982));
        input.read("1080p60hz", "SDR", info("0-RGB", 8, 5993));
        is(text(input), "1080p 59.94Hz \u00b7 SDR \u00b7 RGB 8bit");
        input.forget();
        for (int rate : new int[]{7480, 7503, 7503}) input.read("1080p75hz", "SDR", info("0-RGB", 8, rate));
        is(text(input), "1080p 75.03Hz \u00b7 SDR \u00b7 RGB 8bit");
        // From 60 to 59.94, which the driver gives the same name.
        input.forget();
        for (int i = 0; i < 5; i++) input.read("1080p60hz", "SDR", info("0-RGB", 8, 5999));
        is(text(input), "1080p 60Hz \u00b7 SDR \u00b7 RGB 8bit");
        for (int i = 0; i < 3; i++) input.read("1080p60hz", "SDR", info("0-RGB", 8, 5993));
        is(text(input), "1080p 59.94Hz \u00b7 SDR \u00b7 RGB 8bit");
        input.read("1080p60hz", "", info("", 0, 0));
        is(text(input), "1080p 59.94Hz");
        input.read("invalid", "SDR", info("0-RGB", 0, 0));
        is(input.resolution, "");
        is(input.rate, 0.0);
        input.read("", "", "");
        is(input.resolution, "");
    }

    private static int lines;

    private static String started(String kind) {
        return started(kind, "Passthrough (DTS-HD)");
    }

    private static String started(String kind, String way) {
        return "         1798643373." + (100 + lines++) + " 10932 10932 I PlayerViewModel: AUDIO_START: route=type:hdmi|name:aftgazl session=577 output="
                + kind + " \u2192 " + way + " (48 kHz, 8ch) tunnel=off outputTakes=[AC3,EAC3,EAC3-JOC,AC4,TrueHD,DTS,DTS-HD] muted=no\n";
    }

    private static String packed(String mime) {
        return "         1798643373." + (100 + lines++) + " 10932 28324 I IecPassthrough: opened IEC61937 192000/8 buffer=3072000 bytes (1000 ms) frames=192000\n"
                + "         1798643373." + (100 + lines++) + " 10932 28324 I IecPassthrough: HBR active payload=IEC_BURST mime=" + mime
                + " path=IEC 61937 rate=192000\n";
    }

    private static void sound() {
        Sound film = new Sound();
        is(film.readLog("--------- beginning of main\n"), false);
        is(film.text("DTS-HD MA"), "DTS-HD MA");
        is(film.readLog(started("DTS-HD MA") + started("DTS:X")), true);
        is(film.process, 10932);
        is(film.text("DTS-HD MA"), "DTS:X");
        is(film.text("DTS"), "DTS");
        is(film.text("Dolby Digital+"), "Dolby Digital+");
        is(film.readLog(started("DTS:X") + started("DTS-HD MA")), true);
        is(film.text("DTS-HD MA"), "DTS-HD MA");
        // The names after the arrow are those of all kinds that the TV takes.
        is(film.readLog(started("E-AC-3")), true);
        is(film.text("Dolby Digital+"), "Dolby Digital+");
        is(film.readLog(started("E-AC-3 JOC")), true);
        is(film.text("Dolby Digital+"), "Dolby Digital+ Atmos");
        is(film.text("Dolby Digital"), "Dolby Digital");
        is(film.text("PCM stereo 48kHz"), "PCM stereo 48kHz");
        film.forget();
        is(film.text("Dolby Digital+"), "Dolby Digital+");
        is(film.readLog(started("DTS:X IMAX")), true);
        is(film.text("DTS-HD MA"), "DTS:X IMAX");
        is(film.readLog(started("DTS-HD HRA")), true);
        is(film.text("DTS-HD MA"), "DTS-HD HRA");
        is(film.readLog(started("DTS-HD")), true);
        is(film.text("DTS-HD MA"), "DTS-HD MA");
        is(film.readLog(started("TrueHD Atmos")), true);
        is(film.text("Dolby TrueHD"), "Dolby TrueHD Atmos");
        is(film.text("DTS-HD MA"), "DTS-HD MA");
        is(film.text("Dolby Digital+"), "Dolby Digital+");
    }

    /** Nuvio with "system passthrough" switched off, as seen on the Cube. */
    private static void packedSound() {
        String way = "Passthrough, IEC 61937 (DTS-HD MA)";
        Sound film = new Sound();
        String start = packed("audio/vnd.dts.hd") + started("DTS-HD MA", way);
        is(film.readLog(start), true);
        is(film.text("Dolby TrueHD"), "DTS-HD MA");
        is(film.text("DTS"), "DTS");
        is(film.text("PCM stereo 48kHz"), "PCM stereo 48kHz");
        // After a pause there is nothing new in it.
        is(film.readLog(start), false);
        is(film.readLog(""), false);
        is(film.text("Dolby TrueHD"), "DTS-HD MA");
        is(film.readLog(packed("audio/vnd.dts.hd") + started("DTS:X", way)), true);
        is(film.text("Dolby TrueHD"), "DTS:X");
        is(film.readLog(started("DTS-HD HRA", way)), true);
        is(film.text("PCM stereo 192kHz"), "DTS-HD HRA");
        is(film.readLog(packed("audio/true-hd") + started("TrueHD Atmos", way)), true);
        is(film.text("Dolby TrueHD"), "Dolby TrueHD Atmos");
        // Another track of the same film.
        is(film.readLog(packed("audio/vnd.dts.hd")), false);
        is(film.text("Dolby TrueHD"), "DTS-HD");
        is(film.readLog(packed("audio/true-hd")), false);
        is(film.text("Dolby TrueHD"), "Dolby TrueHD Atmos");
        is(film.readLog(started("DTS:X", way) + packed("audio/true-hd")), true);
        is(film.text("Dolby TrueHD"), "Dolby TrueHD");
        // The line with the kind comes a little later.
        film.forget();
        is(film.readLog(packed("audio/vnd.dts.hd")), false);
        is(film.process, 10932);
        is(film.text("Dolby TrueHD"), "DTS-HD");
        // The Cube packs it again, so its driver is right.
        is(film.readLog(started("TrueHD")), true);
        is(film.text("Dolby TrueHD"), "Dolby TrueHD");
        is(film.readLog(started("DTS-HD MA", "PCM decode")), true);
        is(film.text("PCM 7.1 192kHz"), "PCM 7.1 192kHz");
        film.forget();
        is(film.text("Dolby TrueHD"), "Dolby TrueHD");
        is(Sound.hides("PCM stereo 192kHz"), true);
        is(Sound.hides("PCM stereo 48kHz"), false);
        is(Sound.hides("DTS"), false);
    }

    /** As seen on the Cube, first with AudioTrack (RAW), then with AudioTrack (IEC). */
    private static void kodi() throws Exception {
        is(Kodi.sound("DTS-HD MA", "pt-dtshd", "dtshd_ma_x"), "DTS:X");
        is(Kodi.sound("DTS-HD MA", "pt-dtshd", "dtshd_ma_x_imax"), "DTS:X IMAX");
        is(Kodi.sound("DTS-HD MA", "pt-dtshd", "dtshd_ma"), "DTS-HD MA");
        is(Kodi.sound("DTS-HD MA", "pt-dtshd", "dtshd_hra"), "DTS-HD HRA");
        is(Kodi.sound("Dolby TrueHD", "pt-truehd", "truehd_atmos"), "Dolby TrueHD Atmos");
        is(Kodi.sound("Dolby TrueHD", "pt-truehd", "truehd"), "Dolby TrueHD");
        is(Kodi.sound("Dolby Digital+", "pt-eac3", "eac3_ddp_atmos"), "Dolby Digital+ Atmos");
        is(Kodi.sound("Dolby Digital+", "pt-eac3", "eac3"), "Dolby Digital+");
        is(Kodi.sound("Dolby Digital", "pt-ac3", "ac3"), "Dolby Digital");
        is(Kodi.sound("DTS", "pt-dts", "dtshd_ma"), "DTS");
        is(Kodi.sound("Dolby TrueHD", "pt-dtshd", "dtshd_ma_x"), "DTS:X");
        is(Kodi.sound("Dolby TrueHD", "pt-dtshd", "dtshd_ma"), "DTS-HD MA");
        is(Kodi.sound("PCM stereo 192kHz", "pt-dtshd", "dtshd_hra"), "DTS-HD HRA");
        // Not what goes to the TV at this moment, whatever the film has.
        is(Kodi.sound("PCM stereo 48kHz", "pt-dtshd", "dtshd_ma_x"), "PCM stereo 48kHz");
        is(Kodi.sound("DTS", "pt-dtshd", "dtshd_ma"), "DTS");
        is(Kodi.sound("Dolby TrueHD", "pt-eac3", "eac3_ddp_atmos"), "Dolby TrueHD");
        is(Kodi.sound("PCM stereo 48kHz", "pt-ac3", "ac3"), "PCM stereo 48kHz");
        is(Kodi.sound("PCM stereo 48kHz", "ff-pcm_s16le", "pcm_s16le"), "PCM stereo 48kHz");
        is(Kodi.sound("Dolby Digital", "ff-dca", "dtshd_ma"), "Dolby Digital");
        is(Kodi.sound("Dolby TrueHD", "", ""), "Dolby TrueHD");
        is(Kodi.profile("8.4"), 8);
        is(Kodi.profile("5"), 5);
        is(Kodi.profile("hdr10plus"), 0);
        is(Kodi.profile(""), 0);

        // It tells of a start before it answers, in two parts, then not at all, then late, and then it goes.
        String told = "{\"jsonrpc\":\"2.0\",\"method\":\"Player.OnPlay\",\"params\":{\"data\":{\"title\":\"{\\\"id\\\":1}\"}}}";
        String all = "\"jsonrpc\":\"2.0\",\"result\":{\"Player.Process(audiodecoder)\":\"pt-dtshd\",\"VideoPlayer.AudioCodec\":\"dtshd_ma_x\",\"VideoPlayer.HdrDetail\":\"8.1\"}}";
        String none = "\"jsonrpc\":\"2.0\",\"result\":{\"Player.Process(audiodecoder)\":\"\",\"VideoPlayer.AudioCodec\":\"dtshd_ma_x\",\"VideoPlayer.HdrDetail\":\"\"}}";
        try (java.net.ServerSocket server = new java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            Thread box = new Thread(() -> {
                try (java.net.Socket kodi = server.accept()) {
                    byte[] question = new byte[4096];
                    String[][] answers = {{told + "{\"id\":1,", all}, {}, {"{\"id\":2," + all + "{\"id\":3,", none},
                            {"{\"error\":{\"code\":-32601},\"id\":4,\"jsonrpc\":\"2.0\"}"}};
                    for (String[] answer : answers) {
                        if (kodi.getInputStream().read(question) < 0) return;
                        for (String part : answer) {
                            kodi.getOutputStream().write(part.getBytes("UTF-8"));
                            Thread.sleep(30);
                        }
                    }
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
            });
            box.start();
            Kodi kodi = new Kodi(server.getLocalPort());
            kodi.ask();
            is(kodi.sound("Dolby TrueHD"), "DTS:X");
            is(kodi.profile(), 8);
            kodi.ask();
            is(kodi.sound("Dolby TrueHD"), "DTS:X");
            kodi.ask();
            is(kodi.sound("Dolby TrueHD"), "Dolby TrueHD");
            kodi.ask();
            is(kodi.profile(), 0);
            box.join();
            kodi.ask();
            is(kodi.sound("Dolby TrueHD"), "Dolby TrueHD");
            kodi.leave();
        }
    }

    private static void video() {
        is(Video.of("No vdec.\n") == null, true);
        is(Video.of("") == null, true);
        is(film(decoder("amvdec_av1", 1920, 1080, 60, 1600, 0)), "AV1 1920x1080 60fps/0");
        is(film(decoder("amvdec_h264", 1280, 720, 59, 1601, 3)), "H.264 1280x720 59.94fps/3");
        is(film(decoder("ammvdec_h265", 1920, 1080, 24, 4004, 1) + decoder("ammvdec_h265", 3840, 2160, 24, 4004, 2)),
                "HEVC 3840x2160 23.98fps/3");
        is(film(decoder("amvdec_new_v4l", 1920, 1080, 0, 0, 0)), "NEW_V4L 1920x1080/0");

        String wireless = "Inter-| sta-|   Quality        |   Discarded packets\n face | tus | link level noise |  nwid  crypt\n"
                + " wlan0: 0000    0.  215.    0.       0      0      0\n  p2p0: 0000    0   215     0        0      0      0\n";
        is(Reading.signal(wireless, "wlan0"), -41);
        is(Reading.signal(wireless.replace("215.", "-60."), "wlan0"), -60);
        is(Reading.signal(wireless.replace("0.  215.    0.", "0     0     0"), "wlan0"), 0);
        is(Reading.signal("", "wlan0"), 0);
        is(Reading.hdcp("22"), "HDCP 2.2");
        is(Reading.hdcp("14\n"), "HDCP 1.4");
        is(Reading.hdcp("off"), "");
    }

    private static void dolby() {
        is(Dolby.plays("inst1: DV FORMAT_DOVI\ninst2: NONE FORMAT_INVALID\ngraphic: FORMAT_SDR\n"), true);
        is(Dolby.plays("inst1: NONE FORMAT_SDR\ninst2: NONE FORMAT_INVALID\ngraphic: FORMAT_DOVI\n"), false);
        is(Dolby.plays(""), false);
        is(Dolby.output("DolbyVision-Lowlatency"), "player-led");
        is(Dolby.output("HDR10-GAMMA_ST2084"), "HDR10");

        String configured = "1798638782.127 21070 21200 I NuvioFEL: configure video/dolby-vision profile 0x80 3840x2160 surface 1 crypto 0 -> P7\n";
        String probed = "1798638782.778 21070 21200 I NuvioFEL: probe: profile 7 el_type 2 has_el 1 (after 1 tries)\n";
        Dolby film = new Dolby();
        film.start();
        is(text(film), "Dolby Vision \u00b7 display-led");
        is(film.readLog("--------- beginning of main\n"), false);
        is(film.readLog(configured + probed), true);
        // Known from the log, but no player asked the driver for it.
        film.readDriver("");
        is(film.composed, Dolby.NOT_YET_KNOWN);
        film.readDriver("");
        film.readDriver("");
        is(text(film), "P7 FEL (base layer only) \u00b7 display-led");
        film.readDriver(stats(0, 85, 0));
        is(film.composed, Dolby.BASE_ONLY);

        film.start();
        film.readDriver(stats(1, 85, 0));
        is(film.composed, Dolby.NOT_YET_KNOWN);
        film.readDriver(stats(1, 109, 0));
        is(text(film), "P7 FEL \u00b7 display-led");
        film.readDriver(stats(1, 109, 0));
        is(film.composed, Dolby.COMPOSED);
        film.readDriver(stats(1, 109, 24));
        is(film.composed, Dolby.BASE_ONLY);
        film.readDriver(stats(1, 130, 27));
        is(film.composed, Dolby.COMPOSED);
        for (int i = 0; i < 4; i++) film.readDriver(stats(0, 131, 27));
        is(film.composed, Dolby.COMPOSED);
        film.start();
        film.readDriver(stats(1, 140, 27));
        is(film.composed, Dolby.NOT_YET_KNOWN);

        // Kodi does not tell the profile, but its module finds it in the film.
        String kodi = "1798644375.134 13075 14874 I KodiFEL : configure video/dolby-vision profile 0xffffffff 3840x2160 surface 1 crypto 0 -> P7/unset-profile: probing AUs\n";
        String found = "1798644375.198 13075 14881 I KodiFEL : probe: profile 8 el_type 0 has_el 0 (after 1 tries)\n";
        film.start();
        is(film.readLog(kodi + found + "1798644375.198 13075 14881 I KodiFEL : not profile 7: passthrough\n"), true);
        is(text(film), "P8 \u00b7 display-led");
        film.start();
        is(film.readLog(kodi + found.replace("profile 8 el_type 0 has_el 0", "profile 7 el_type 1 has_el 1")), true);
        is(text(film), "P7 MEL \u00b7 display-led");
        // The film before this one does not count.
        film.start();
        is(film.readLog(configured + probed + kodi), false);
        is(text(film), "Dolby Vision \u00b7 display-led");

        film.start();
        is(film.readLog(configured + probed + configured.replace("0x80", "0x100")), true);
        film.readDriver(stats(0, 130, 27));
        is(text(film), "P8 \u00b7 display-led");
        is(film.readLog(configured + probed.replace("el_type 2", "el_type 1")), true);
        film.readDriver(stats(0, 130, 27));
        is(text(film), "P7 MEL \u00b7 display-led");
        is(film.readLog(configured.replace("0x80", "0x20")), true);
        is(film.profile, 5);
    }

    private static void is(Object got, Object wanted) {
        boolean same = got instanceof long[] ? Arrays.equals((long[]) got, (long[]) wanted)
                : got == null ? wanted == null : got.equals(wanted);
        if (!same) {
            throw new AssertionError("got " + (got instanceof long[] ? Arrays.toString((long[]) got) : got) + ", wanted " + wanted);
        }
    }
}
