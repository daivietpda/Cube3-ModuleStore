package io.github.daivietpda.hwmonitor;

import android.app.IActivityManager;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Part of the daemon: reads the hardware. Most of these files are closed to apps. */
final class Sensors {
    // What a Bundle of values holds. What cannot be read is not in it.
    static final String DOWN = "down", UP = "up", IP = "ip", MAC = "mac", TEMPERATURE = "temperature",
            FREQUENCY = "frequency", LOAD = "load", USED = "used", TOTAL = "total", RESOLUTION = "resolution",
            RATE = "rate", COLOR = "color", AUDIO = "audio", UPTIME = "uptime", ROOT = "root",
            DOLBY_PROFILE = "dolby_profile", DOLBY_LAYER = "dolby_layer", DOLBY_COMPOSED = "dolby_composed",
            DOLBY_OUTPUT = "dolby_output", APP = "app", APP_MEMORY = "app_memory",
            VIDEO_CODEC = "video_codec", VIDEO_WIDTH = "video_width", VIDEO_HEIGHT = "video_height",
            VIDEO_RATE = "video_rate", DROPPED = "dropped", WIFI = "wifi", HDCP = "hdcp",
            INPUT_RESOLUTION = "input_resolution", INPUT_RATE = "input_rate", INPUT_COLOR = "input_color",
            DELAY = "delay";

    private static final String HDMI = "/sys/class/amhdmitx/amhdmitx0/";
    private static final String INPUT = "/sys/class/hdmirx/hdmirx0/";
    private static final String INPUT_SHOWN = "/sys/class/video/tvin_source_type";
    /** From when a picture of the input has come in until it is shown, in ms, as the driver counts it. */
    private static final String INPUT_DELAY = "/sys/class/video/vframe_walk_delay";
    private static final String DOLBY_FORMATS = "/sys/class/amdolby_vision/src_format";
    private static final String DECODERS = "/sys/class/vdec/vdec_status";
    private static final String DVFEL = "/sys/kernel/debug/dvfel/stats";
    /** The player's lines are written up to some seconds before the first picture. */
    private static final long LOG_BEFORE = 12000;
    private static final int LOG_TRIES = 2;
    private static final long SOUND_EVERY = 5000;
    /** The first that is up is the one in use: Fire OS switches Wi-Fi off when there is a cable. */
    private static final String[] NETWORKS = {"eth0", "wlan0"};
    /** A speed is only right when the last look was not long ago. */
    private static final long TOO_LONG = 5000;

    private final String root;
    private final List<String> temperatures;
    private final List<String> clocks = new ArrayList<>();
    private long[] traffic, cpu;
    private long trafficTime, cpuTime;
    private final Dolby dolby = new Dolby();
    private boolean dolbyPlays;
    private int logTries;
    private final Front front;
    private final Input input = new Input();
    private final Kodi kodi = new Kodi();
    private boolean isKodi;
    /** The ways out for sound. */
    private final List<String> streams = new ArrayList<>();
    private final Sound film = new Sound();
    private String sound = "";
    private int soundTries;
    private long soundTime = -SOUND_EVERY;

    Sensors(String root, IActivityManager activities) {
        this.root = root;
        front = new Front(activities);
        for (File card : files("/proc/asound", "card\\d+")) {
            for (File device : files(card.getPath(), "pcm\\d+p")) {
                for (File stream : files(device.getPath(), "sub\\d+")) streams.add(stream.getPath());
            }
        }
        List<String> cores = zones("a73_thermal", "a53_thermal");
        temperatures = cores.isEmpty() ? zones("soc_thermal") : cores;
        File[] policies = new File("/sys/devices/system/cpu/cpufreq").listFiles((folder, name) -> name.startsWith("policy"));
        if (policies != null) {
            Arrays.sort(policies);
            for (File policy : policies) clocks.add(policy + "/scaling_cur_freq");
        }
    }

    private static File[] files(String folder, String pattern) {
        File[] found = new File(folder).listFiles((in, name) -> name.matches(pattern));
        return found == null ? new File[0] : found;
    }

    private static List<String> zones(String... types) {
        List<String> found = new ArrayList<>();
        File[] zones = new File("/sys/class/thermal").listFiles((folder, name) -> name.startsWith("thermal_zone"));
        if (zones == null) return found;
        for (File zone : zones) {
            if (Arrays.asList(types).contains(read(zone + "/type").trim())) found.add(zone + "/temp");
        }
        return found;
    }

    Bundle read(int items) {
        Bundle values = new Bundle();
        if ((items & Item.NETWORK) != 0) speed(values);
        if ((items & (Item.IP | Item.MAC)) != 0) address(values);
        if ((items & Item.TEMPERATURE) != 0) temperature(values);
        if ((items & Item.FREQUENCY) != 0) frequency(values);
        if ((items & Item.LOAD) != 0) load(values);
        if ((items & Item.RAM) != 0) memory(values);
        boolean isInput = (items & (Item.INPUT | Item.DELAY | Item.APP)) != 0 && Input.isShown(read(INPUT_SHOWN));
        if ((items & Item.APP) != 0) front(values, isInput);
        if (isInput) input(values, items);
        else input.forget();
        if ((items & (Item.AUDIO | Item.DOLBY)) != 0) kodi();
        if ((items & (Item.DISPLAY | Item.COLOR | Item.AUDIO)) != 0) hdmi(values, items);
        if ((items & (Item.VIDEO | Item.DROPPED)) != 0) video(values);
        if ((items & Item.DOLBY) != 0) dolby(values);
        if ((items & Item.HDCP) != 0) {
            String version = Reading.hdcp(read(HDMI + "hdcp_mode"));
            if (!version.isEmpty()) values.putString(HDCP, version);
        }
        if ((items & Item.WIFI) != 0) {
            int signal = Reading.signal(read("/proc/net/wireless"), "wlan0");
            if (signal != 0) values.putInt(WIFI, signal);
        }
        if ((items & Item.UPTIME) != 0) values.putLong(UPTIME, SystemClock.elapsedRealtime());
        if ((items & Item.ROOT) != 0) values.putString(ROOT, root);
        return values;
    }

    private void speed(Bundle values) {
        long[] now = Reading.traffic(read("/proc/net/dev"));
        long time = SystemClock.elapsedRealtime();
        long passed = time - trafficTime;
        // It is less than before when an interface has gone.
        if (traffic != null && passed > 0 && passed <= TOO_LONG && now[0] >= traffic[0] && now[1] >= traffic[1]) {
            values.putLong(DOWN, (now[0] - traffic[0]) * 1000 / passed);
            values.putLong(UP, (now[1] - traffic[1]) * 1000 / passed);
        }
        traffic = now;
        trafficTime = time;
    }

    private void address(Bundle values) {
        for (String name : NETWORKS) {
            try {
                NetworkInterface network = NetworkInterface.getByName(name);
                if (network == null) continue;
                for (InetAddress address : Collections.list(network.getInetAddresses())) {
                    if (!(address instanceof Inet4Address)) continue;
                    values.putString(IP, address.getHostAddress());
                    values.putString(MAC, read("/sys/class/net/" + name + "/address").trim());
                    return;
                }
            } catch (SocketException e) {
                // As if it had no address.
            }
        }
    }

    /** The cores have a sensor for each kind; the warmer one counts. */
    private void temperature(Bundle values) {
        long most = Long.MIN_VALUE;
        for (String file : temperatures) most = Math.max(most, number(file, Long.MIN_VALUE));
        if (most != Long.MIN_VALUE) values.putInt(TEMPERATURE, Math.round(most / 1000f));
    }

    private void frequency(Bundle values) {
        int[] now = new int[clocks.size()];
        int count = 0;
        for (String file : clocks) {
            long value = number(file, -1);
            if (value > 0) now[count++] = (int) value;
        }
        if (count > 0) values.putIntArray(FREQUENCY, Arrays.copyOf(now, count));
    }

    private void load(Bundle values) {
        long[] now = Reading.cpu(read("/proc/stat"));
        long time = SystemClock.elapsedRealtime();
        if (cpu != null && now != null && time - cpuTime <= TOO_LONG) values.putInt(LOAD, Reading.load(cpu, now));
        cpu = now;
        cpuTime = time;
    }

    private void front(Bundle values, boolean isInput) {
        try {
            if (isInput && Input.APP.equals(front.app())) return;
        } catch (RemoteException e) {
            return;
        }
        front.look();
        if (front.name == null) return;
        values.putString(APP, front.name);
        if (front.memory > 0) values.putLong(APP_MEMORY, front.memory);
    }

    private void input(Bundle values, int items) {
        if ((items & Item.INPUT) != 0) {
            input.read(read(INPUT + "mode"), read(INPUT + "hdmi_hdr_status"), read(INPUT + "info"));
            if (!input.resolution.isEmpty()) {
                values.putString(INPUT_RESOLUTION, input.resolution);
                values.putDouble(INPUT_RATE, input.rate);
                values.putString(INPUT_COLOR, input.color);
            }
        }
        if ((items & Item.DELAY) != 0) {
            long delay = number(INPUT_DELAY, 0);
            if (delay > 0) values.putInt(DELAY, (int) delay);
        }
    }

    private void memory(Bundle values) {
        String info = read("/proc/meminfo");
        long total = Reading.memory(info, "MemTotal"), free = Reading.memory(info, "MemAvailable");
        if (total <= 0 || free < 0) return;
        values.putLong(USED, total - free);
        values.putLong(TOTAL, total);
    }

    private void hdmi(Bundle values, int items) {
        if ((items & Item.DISPLAY) != 0) {
            String mode = read(HDMI + "disp_mode");
            String resolution = Reading.resolution(mode);
            if (!resolution.isEmpty()) {
                values.putString(RESOLUTION, resolution);
                values.putDouble(RATE, Reading.rate(mode));
            }
        }
        if ((items & Item.COLOR) != 0) {
            String color = (Reading.range(read(HDMI + "hdmi_hdr_status")) + " " + Reading.color(read(HDMI + "attr"))).trim();
            if (!color.isEmpty()) values.putString(COLOR, color);
        }
        if ((items & Item.AUDIO) != 0) {
            String audio = audio();
            if (!audio.isEmpty()) values.putString(AUDIO, audio);
        }
    }

    /** Empty when nothing plays: the HDMI driver would still tell the kind of the last sound. */
    private String audio() {
        StringBuilder started = new StringBuilder();
        for (String stream : streams) {
            String settings = read(stream + "/hw_params");
            if (settings.isEmpty() || settings.startsWith("closed")) continue;
            started.append(stream).append(Reading.field(read(stream + "/status"), "trigger_time"));
        }
        if (started.length() == 0 && !streams.isEmpty()) {
            sound = "";
            return "";
        }
        String audio = Reading.audio(read(HDMI + "config"));
        if (isKodi) return kodi.sound(audio);
        if (!Sound.hides(audio)) return audio;
        // As for the film, only when the sound starts, and not at each start if there are many.
        String now = audio + started;
        if (!now.equals(sound)) {
            sound = now;
            soundTries = LOG_TRIES;
        }
        long time = SystemClock.elapsedRealtime();
        if (soundTries > 0 && time - soundTime >= SOUND_EVERY) {
            soundTime = time;
            boolean isNew = film.readLog(log(Sound.WRITERS));
            soundTries = isNew ? 0 : soundTries - 1;
            if (!isNew && !isInFront(film.process)) film.forget();
        }
        return film.text(audio);
    }

    /** The builds with other names, such as org.xbmc.kodi.fel, are the same in this. */
    private void kodi() {
        try {
            String app = front.app();
            isKodi = app != null && app.startsWith("org.xbmc.kodi");
        } catch (RemoteException e) {
            isKodi = false;
        }
        if (isKodi) kodi.ask();
        else kodi.leave();
    }

    /** After a pause the sound starts again, but the player has nothing new to write. */
    private boolean isInFront(int process) {
        if (process == 0) return false;
        try {
            String app = front.app();
            return app != null && Reading.belongs(read("/proc/" + process + "/cmdline").split("\0", 2)[0], app);
        } catch (RemoteException e) {
            return false;
        }
    }

    /** Nothing when no video plays, or when an app decodes it without the decoders of the Cube. */
    private static void video(Bundle values) {
        Video video = Video.of(read(DECODERS));
        if (video == null) return;
        values.putString(VIDEO_CODEC, video.codec);
        values.putInt(VIDEO_WIDTH, video.width);
        values.putInt(VIDEO_HEIGHT, video.height);
        values.putDouble(VIDEO_RATE, video.rate);
        values.putInt(DROPPED, video.dropped);
    }

    /** Nothing when no Dolby Vision film plays. */
    private void dolby(Bundle values) {
        boolean plays = Dolby.plays(read(DOLBY_FORMATS));
        if (plays && !dolbyPlays) {
            dolby.start();
            logTries = LOG_TRIES;
        }
        dolbyPlays = plays;
        if (!plays) return;
        // Only when a film starts: another process each second could cost it pictures.
        if (logTries > 0) logTries = dolby.readLog(log(Dolby.WRITERS)) ? 0 : logTries - 1;
        if (dolby.profile == 0) dolby.profile = kodi.profile();
        dolby.readDriver(read(DVFEL));
        values.putInt(DOLBY_PROFILE, dolby.profile);
        values.putInt(DOLBY_LAYER, dolby.layer);
        values.putInt(DOLBY_COMPOSED, dolby.composed);
        values.putString(DOLBY_OUTPUT, Dolby.output(read(HDMI + "hdmi_hdr_status")));
    }

    /** The last seconds of the log, with only these tags. */
    private static String log(String... tags) {
        String since = String.format(Locale.ROOT, "%.3f", (System.currentTimeMillis() - LOG_BEFORE) / 1000.0);
        List<String> command = new ArrayList<>(Arrays.asList("/system/bin/logcat", "-b", "main", "-v", "epoch",
                "-t", since, "-s"));
        for (String tag : tags) command.add(tag + ":I");
        try {
            Process logcat = new ProcessBuilder(command).redirectErrorStream(true).start();
            logcat.getOutputStream().close();
            try (InputStream in = logcat.getInputStream()) {
                return text(in);
            } finally {
                logcat.destroy();
            }
        } catch (IOException e) {
            return "";
        }
    }

    private static long number(String file, long otherwise) {
        try {
            return Long.parseLong(read(file).trim());
        } catch (NumberFormatException e) {
            return otherwise;
        }
    }

    /** Empty when it cannot be read. */
    private static String read(String file) {
        try (FileInputStream in = new FileInputStream(file)) {
            return text(in);
        } catch (IOException e) {
            return "";
        }
    }

    private static String text(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        for (int got; (got = in.read(buffer)) > 0; ) out.write(buffer, 0, got);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
