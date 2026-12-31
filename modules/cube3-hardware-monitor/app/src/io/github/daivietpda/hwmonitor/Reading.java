package io.github.daivietpda.hwmonitor;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Understands what the kernel of the Cube says, and writes it for people. Nothing of Android is in
 * here, so that it can be tested on a PC.
 */
final class Reading {
    private static final Pattern MODE = Pattern.compile("(?:(\\d+)x)?(\\d+[pi])(\\d+)hz.*");

    private Reading() {
    }

    // From the kernel

    /** Of all cores together: the time they worked, and all time. Null when this is not /proc/stat. */
    static long[] cpu(String stat) {
        String[] parts = stat.split("\n", 2)[0].trim().split("\\s+");
        if (parts.length < 6 || !parts[0].equals("cpu")) return null;
        long all = 0;
        // The last two, guest and guest_nice, are already in user and nice.
        for (int i = 1; i < parts.length && i <= 8; i++) all += Long.parseLong(parts[i]);
        return new long[]{all - Long.parseLong(parts[4]) - Long.parseLong(parts[5]), all};
    }

    /** Percent. */
    static int load(long[] before, long[] now) {
        long all = now[1] - before[1];
        if (all <= 0) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * (now[0] - before[0]) / all)));
    }

    /** Bytes received and sent by the cable and Wi-Fi; a VPN's bytes go through these as well. */
    static long[] traffic(String dev) {
        long[] sum = new long[2];
        for (String line : dev.split("\n")) {
            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String name = line.substring(0, colon).trim();
            if (!name.matches("(eth|wlan)\\d+")) continue;
            String[] parts = line.substring(colon + 1).trim().split("\\s+");
            if (parts.length < 9) continue;
            sum[0] += Long.parseLong(parts[0]);
            sum[1] += Long.parseLong(parts[8]);
        }
        return sum;
    }

    /** A line of /proc/meminfo, in kB, or -1. */
    static long memory(String info, String name) {
        Matcher line = Pattern.compile("(?m)^" + name + ":\\s+(\\d+) kB").matcher(info);
        return line.find() ? Long.parseLong(line.group(1)) : -1;
    }

    static String field(String text, String name) {
        Matcher line = Pattern.compile("(?m)^" + Pattern.quote(name) + ":[ \\t]*(.*?)\\s*$").matcher(text);
        return line.find() ? line.group(1) : "";
    }

    /** From disp_mode: 2160p, or 4096x2160p for the wider kind. Empty when nothing goes out. */
    static String resolution(String mode) {
        return size(field(mode, "sname"));
    }

    /** From the driver's name of a mode, such as 2160p60hz. */
    static String size(String name) {
        if (name.startsWith("smpte")) return "4096x2160p";
        Matcher parts = MODE.matcher(name);
        if (!parts.matches()) return name.equals("invalid") || name.equals("null") ? "" : name;
        return "4096".equals(parts.group(1)) ? "4096x" + parts.group(2) : parts.group(2);
    }

    /** From disp_mode: pictures in a second. The name says 60 for 59.94 too, so this divides. */
    static double rate(String mode) {
        String[] parts = field(mode, "sync_duration_num/den").split("/");
        if (parts.length != 2) return 0;
        try {
            double by = Double.parseDouble(parts[1]);
            return by == 0 ? 0 : Double.parseDouble(parts[0]) / by;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** From hdmi_hdr_status. What is not known here is shown as it is. */
    static String range(String status) {
        String text = status.trim();
        if (text.contains("DolbyVision")) return text.contains("Lowlatency") ? "Dolby Vision LL" : "Dolby Vision";
        if (text.contains("HDR10Plus")) return "HDR10+";
        if (text.contains("HLG")) return "HLG";
        if (text.startsWith("HDR10")) return "HDR10";
        return text;
    }

    /** From attr: "420,8bit" becomes "420 8bit". */
    static String color(String attr) {
        return attr.trim().replaceAll("[,\\s]+", " ");
    }

    /** From config. Only plain sound has its channels here: other kinds hide them inside. */
    static String audio(String config) {
        String type = field(config, "audio type");
        switch (type) {
            case "":
                return "";
            case "L-PCM":
                return ("PCM " + channels(field(config, "audio channel num")) + " "
                        + plain(field(config, "audio sample rate"))).trim().replaceAll(" +", " ");
            case "AC-3":
                return "Dolby Digital";
            case "Dolby Digital+":
            case "Dobly_Digital+":  // so in some versions of the driver
            case "Dobly Digital+":
                return "Dolby Digital+";
            case "MAT":
            case "MAT(Dolby TrueHD)":
                return "Dolby TrueHD";
            case "MAX":  // the end of the driver's list, where it has no name for this one
                return "DTS-HD MA";
            default:
                return plain(type);
        }
    }

    private static String channels(String text) {
        Matcher number = Pattern.compile("(\\d+) channels?").matcher(text);
        if (!number.matches()) return "";
        switch (number.group(1)) {
            case "1":
                return "mono";
            case "2":
                return "stereo";
            case "6":
                return "5.1";
            case "8":
                return "7.1";
            default:
                return number.group(1) + "ch";
        }
    }

    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).startsWith("refer to") ? "" : text;
    }

    // For people

    static String speed(Locale locale, long bytes, boolean inBytes) {
        double value = inBytes ? bytes : bytes * 8.0;
        String[] units = inBytes ? new String[]{"B/s", "kB/s", "MB/s", "GB/s"} : new String[]{"bit/s", "kbit/s", "Mbit/s", "Gbit/s"};
        int unit = 0;
        // 999.95 would be written as 1000.0.
        for (; value >= 999.95 && unit < units.length - 1; unit++) value /= 1000;
        return String.format(locale, unit == 0 ? "%.0f %s" : "%.1f %s", value, units[unit]);
    }

    static String memory(Locale locale, long used, long total) {
        return String.format(locale, "%.2f GB/%.2f GB", used / 1048576.0, total / 1048576.0);
    }

    static String memory(Locale locale, long used) {
        // 1023.5 would be written as 1024 MB.
        return used < 1023.5 * 1024 ? String.format(locale, "%.0f MB", used / 1024.0) : String.format(locale, "%.2f GB", used / 1048576.0);
    }

    /** From /proc/net/wireless, in dBm. 0 when that network is not in use. */
    static int signal(String wireless, String name) {
        for (String line : wireless.split("\n")) {
            String[] fields = line.trim().split("\\s+");
            if (fields.length < 4 || !fields[0].equals(name + ":")) continue;
            try {
                int level = (int) Double.parseDouble(fields[3]);
                // Some drivers write it as a byte without a sign.
                return level > 63 ? level - 256 : level;
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    /** From hdcp_mode: "22" is 2.2. Empty without it. */
    static String hdcp(String mode) {
        String text = mode.trim();
        return text.matches("\\d\\d") ? "HDCP " + text.charAt(0) + "." + text.charAt(1) : "";
    }

    /** Whether it is one of this app's processes: they have its name, some with an ending of their own. */
    static boolean belongs(String process, String app) {
        return process != null && (process.equals(app) || process.startsWith(app + ":"));
    }

    /** The Cube has two kinds of cores, each with a clock of its own. */
    static String frequency(int[] kilohertz) {
        StringBuilder text = new StringBuilder();
        for (int value : kilohertz) text.append(text.length() == 0 ? "" : "/").append(Math.round(value / 1000f));
        return text.append(" MHz").toString();
    }

    static String display(Locale locale, String resolution, double rate) {
        if (rate <= 0) return resolution;
        long whole = Math.round(rate);
        return Math.abs(rate - whole) < 0.005 ? resolution + " " + whole + "Hz"
                : resolution + String.format(locale, " %.2fHz", rate);
    }

    static String uptime(long milliseconds) {
        long seconds = milliseconds / 1000;
        String time = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600 % 24, seconds / 60 % 60, seconds % 60);
        return seconds >= 86400 ? seconds / 86400 + "d " + time : time;
    }
}
