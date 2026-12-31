package io.github.daivietpda.voicesearch;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** VTVgo's channels under the names that people say. Plain Java, see ChannelsTest. */
final class VtvGoNames {
    private static final Pattern STATION = Pattern.compile("^(?:Truyền hình|Đài PTTH(?: tỉnh)?) (?=\\S)");
    private static final Pattern CAB = Pattern.compile("vtvcab(\\d{1,2})");
    private static final Pattern RADIO = Pattern.compile("vov(\\d)");

    private static final Pattern ACCOUNT = Pattern.compile("(?:sctv|vtvcab|live_dzones_).*");

    private VtvGoNames() {}

    /** Whether VTVgo asks to sign in first. It does so for all channels of these groups, also where its list says otherwise. */
    static boolean needsAccount(String id, boolean listed) {
        return listed || ACCOUNT.matcher(id).matches();
    }

    /** The link to a channel for VTVgo 12.6.29, whose last part is JSON in Base64. Type 1 is a channel. */
    static String earlierLink(String id) {
        String json = "{\"type\":1,\"id\":\"" + id.replaceAll("[^\\w-]", "") + "\"}";
        return "vtvgo://vn.vtv.vtvgotv/playProgram/"
                + Base64.getUrlEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    /** "Truyền hình Hà Nội 1" is "Hà Nội 1", and "ON Sports" with the id vtvcab3 "VTVcab 3 - ON Sports". */
    static String name(String id, String name) {
        String bare = STATION.matcher(name.replaceAll("\\s+", " ").trim()).replaceFirst("");
        Matcher cab = CAB.matcher(id);
        if (cab.matches()) return "VTVcab " + cab.group(1) + " - " + bare;
        Matcher radio = RADIO.matcher(id);
        // Commas, as " - " would make a channel of every word.
        if (radio.matches()) return "VOV" + radio.group(1) + " " + bare.replaceFirst("^VOV ", "").replace(" - ", ", ");
        switch (id) {
            case "89": return "ANTV - " + bare;
            case "103": return "QPVN - " + bare;
            case "live_dzones_tlc": return "TLC - Travel & Living";
            case "sctvphimth": return "SCTV Phim tổng hợp";
            default: return bare.equals("Thừa Thiên Huế") ? "Thừa Thiên - Huế" : bare;
        }
    }
}
