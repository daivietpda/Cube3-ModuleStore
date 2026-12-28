package io.github.daivietpda.voicesearch;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/** Run by build.sh on the computer. */
public final class AppsTest {
    private static final String[] APPS = {
        "YouTube", "Youtube TV", "Netflix", "Nuvio", "Nuvio Arc", "Spotify", "FPT Play", "TV360", "MyTV", "TiviMate",
        "X-plore", "DL Store", "Downloader", "Fire TV AV", "Cube3 Module Store", "Prime Video", "Tệp", "News",
        "Cửa hàng ứng dụng", "Trình duyệt Silk", "VTVgo TV", "Music & More",
    };
    private static int failed;

    private static void is(Object want, Object got, String what) {
        if (want == null ? got == null : want.equals(got)) return;
        failed++;
        System.out.println("FAIL " + what + ": want [" + want + "] got [" + got + "]");
    }

    private static String opens(String said) {
        String name = AppNames.opened(said);
        int one = name.isEmpty() ? -1 : AppNames.one(Arrays.asList(APPS), name);
        return one < 0 ? "" : APPS[one];
    }

    public static void main(String[] args) {
        String[][] opened = {
            {"mở Netflix", "Netflix"}, {"Mở ứng dụng Netflix.", "Netflix"}, {"mở app netflix lên", "Netflix"},
            {"hãy mở cho tôi Spotify", "Spotify"}, {"nghe spotify", "Spotify"}, {"vào youtube", "YouTube"},
            {"mở YouTube TV", "Youtube TV"}, {"mở FPT", "FPT Play"}, {"mở fpt play đi", "FPT Play"},
            {"mở tivi 360", "TV360"}, {"mở TV 360", "TV360"}, {"mở my tv", "MyTV"}, {"mở tivi mate", "TiviMate"},
            {"mở nuvio", "Nuvio"}, {"mở nuvio arc", "Nuvio Arc"}, {"mở arc", "Nuvio Arc"},
            {"mở x plore", "X-plore"}, {"mở xplore", "X-plore"}, {"chạy downloader", "Downloader"},
            {"open netflix", "Netflix"}, {"please open the app Spotify", "Spotify"}, {"launch prime video", "Prime Video"},
            {"mở cửa hàng ứng dụng", "Cửa hàng ứng dụng"}, {"mở vtvgo", "VTVgo TV"}, {"mở tệp", "Tệp"},
            {"mở music more", "Music & More"},
            // Not an app, or not asked to open.
            {"netflix", ""}, {"mở", ""}, {"mở phim bố già", ""}, {"mở vtv1", ""}, {"mở video", ""},
            {"mở bài diễm xưa", ""}, {"xem phim squid game trên netflix", ""}, {"mở nhạc", ""},
            {"mở store", ""}, {"mở fire tv", ""}, {"mở tv", ""}, {"tìm netflix", ""}, {"???", ""},
        };
        for (String[] o : opened) is(o[1], opens(o[0]), "open: " + o[0]);
        is(-1, AppNames.one(Arrays.asList("News", "News"), "news"), "two of the same name");
        is(AppNames.SIMILAR, AppNames.fit("DL Store", "store"), "part of a name");
        is(AppNames.SIMILAR, AppNames.fit("Netflix", "netf"), "start of a name");
        is(0, AppNames.fit("Netflix", "ne"), "too short");
        is(0, AppNames.fit("Netflix", ""), "nothing");

        Map<String, String> commands = new TreeMap<>();
        for (String c : new String[] {"xem đá bóng", "Bóng đá", "má", "mà", "giải trí", "mở cửa"}) commands.put(c, c);
        String[][] said = {
            {"xem đá bóng", "xem đá bóng"}, {"Xem Đá Bóng.", "xem đá bóng"}, {"xem da bong", "xem đá bóng"},
            {"mở bóng đá", "Bóng đá"}, {"mở ứng dụng giải trí", "giải trí"}, {"má", "má"}, {"mà", "mà"},
            {"mở cửa", "mở cửa"}, {"đá bóng", null}, {"xem đá bóng trực tiếp", null}, {"", null}, {"??", null},
        };
        for (String[] s : said) is(s[1], AppNames.command(commands, s[0]), "command: " + s[0]);
        is(true, AppNames.isSame("Xem đá bóng", "xem da  bong!"), "same command");
        is(false, AppNames.isSame("xem đá bóng", "đá bóng"), "another command");
        System.out.println(failed == 0 ? "AppsTest: ok" : "AppsTest: " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
