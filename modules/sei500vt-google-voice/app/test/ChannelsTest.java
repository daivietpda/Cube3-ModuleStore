package io.github.daivietpda.voicesearch;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** Run by build.sh on the computer, in the module's folder. */
public final class ChannelsTest {
    private static int failed;

    private static void is(Object want, Object got, String what) {
        if (want.equals(got)) return;
        failed++;
        System.out.println("FAIL " + what + ": want [" + want + "] got [" + got + "]");
    }

    private static String text(String name) throws IOException {
        return new String(Files.readAllBytes(Paths.get("app/assets", name)), StandardCharsets.UTF_8);
    }

    private static List<Channels.Item> asset(String name) throws IOException {
        return Channels.parse(new StringReader(text(name)));
    }

    private static String refused(String table, int enough) {
        try {
            Channels.check(table, enough);
            return "";
        } catch (IOException e) {
            return e.getMessage();
        }
    }

    private static String first(List<Channels.Item> items, String said) {
        List<Channels.Item> found = Channels.find(items, Query.channel(said), 5);
        return found.isEmpty() ? "" : found.get(0).name;
    }

    private static String sure(List<Channels.Item> items, String said) {
        String name = Query.channel(said);
        Channels.Item one = Channels.sure(Channels.find(items, name, 5), name, Query.asksForChannel(said));
        return one == null ? "" : one.name;
    }

    public static void main(String[] args) throws IOException {
        List<Channels.Item> fpt = asset("fptplay-channels.tsv");
        List<Channels.Item> tv360 = asset("tv360-channels.tsv");
        is(true, fpt.size() > 80, "FPT Play channels");
        is(true, tv360.size() > 100, "TV360 channels");
        List<Channels.Item> mytv = asset("mytv-channels.tsv");
        is(true, mytv.size() > 140, "MyTV channels");
        for (Channels.Item channel : mytv) is(true, channel.id.matches("[1-9]\\d{0,2}"), "MyTV " + channel.id);
        List<Channels.Item> films = asset("tv360-films.tsv");
        is(true, films.size() > 100, "TV360 films");
        for (Channels.Item film : films) {
            is(true, film.id.matches("\\d{1,9}") && film.picture.startsWith("https://"), "film " + film.id);
        }

        // The repository's lists go to every installed module, see ChannelRow.storeTable.
        for (String name : new String[] {"fptplay-channels.tsv", "tv360-channels.tsv", "tv360-films.tsv", "mytv-channels.tsv", "vtvgo-channels.tsv"}) {
            is("", refused(text(name), 80), name);
        }
        String good = "a-1\tVTV1\thttps://x/1.png\t1\nb\tVTV2\t\t0\n";
        is("", refused(good, 2), "a list");
        is("", refused(good + "\n", 2), "an empty last line");
        is("only 2 lines", refused(good, 3), "a short list");
        for (String bad : new String[] {
            "", "404: Not Found", "<!DOCTYPE html>\n<html>", good + "a-1\tVTV3\t\t1\n",
            good + "c\tVTV3\thttps://x/3.p", good + "../../x\tVTV3\t\t1\n", good + "c\tVTV3\thttp://x/3.png\t1\n",
            good + "c?x=1\tVTV3\t\t1\n", good + "c\t\t\t1\n", good.replace("\n", "\r\n"),
        }) {
            is(false, refused(bad, 1).isEmpty(), "a broken list: " + bad);
        }

        String[][] fptPlay = {
            {"VTV1", "VTV1 HD"}, {"vtv 1", "VTV1 HD"}, {"vtv một", "VTV1 HD"}, {"mở kênh VTV1", "VTV1 HD"},
            {"xem vtv1 trực tiếp", "VTV1 HD"}, {"vtv10", "VTV10"}, {"mở vtv3 trên FPT Play", "VTV3 HD"},
            {"HTV bảy", "HTV7 HD"}, {"chuyển sang htv9", "HTV9 HD"}, {"THVL1", "Vĩnh Long 1 HD"},
            {"vĩnh long 1", "Vĩnh Long 1 HD"}, {"kênh quốc phòng", "Quốc Phòng VN HD"},
            {"kênh huế", ""}, {"mở kênh hà nội 1", "HaNoiTV 1"}, {"ANTV", "ANTV HD"},
            {"mở kênh hải phòng", "Hải Phòng HD"}, {"play cnbc", "CNBC"},
        };
        for (String[] c : fptPlay) is(c[1], sure(fpt, c[0]), "FPT Play " + c[0]);
        String[][] viettel = {
            {"HBO", "HBO"}, {"vtv cab 3", "VTVcab 3 - On Sports"}, {"on football", "VTVcab 16 - On Football HD"},
            {"kênh discovery", "Discovery Channel"}, {"mở kênh huế", "Huế"}, {"doraemon", "360 Doraemon"},
            {"thvl2", "Vĩnh Long 2"}, {"quốc phòng", "QPVN HD"}, {"sctv 6", "SCTV6"},
        };
        for (String[] c : viettel) is(c[1], first(tv360, c[0]), "TV360 " + c[0]);

        String[][] vnpt = {
            {"VTV1", "1"}, {"vtv ba", "3"}, {"mở VTV10", "6"}, {"HTV7", "94"}, {"THVL1", "24"}, {"kênh quốc phòng", "127"},
            {"hbo", "173"}, {"kênh discovery", "160"}, {"sctv 15", "54"}, {"hà nội 1", "190"}, {"kênh animal planet", "183"},
            {"mở vtv3 trên MyTV", "3"}, {"quảng ninh 1", "244"}, {"mở kênh huế", "751"},
        };
        for (String[] c : vnpt) {
            Channels.Item one = Channels.sure(Channels.find(mytv, Query.channel(c[0]), 5), Query.channel(c[0]), Query.asksForChannel(c[0]));
            is(c[1], one == null ? "" : one.id, "MyTV " + c[0]);
        }

        List<Channels.Item> vtvgo = asset("vtvgo-channels.tsv");
        is(true, vtvgo.size() > 100, "VTVgo channels");
        String[][] vtv = {
            {"VTV1", "1"}, {"vtv ba", "3"}, {"vtv5", "5"}, {"mở VTV10", "6"}, {"vtv6", "13"}, {"vtv7 trên VTV Go", "27"},
            {"HTV9", "10068"}, {"THVL1", "10009"}, {"vĩnh long 1", "10009"}, {"hà nội 1", "111"}, {"kênh quốc phòng", "103"},
            {"antv", "89"}, {"mở kênh công an nhân dân", "89"}, {"mở kênh huế", "127"}, {"mở kênh phú thọ", "229"},
            {"vtv cab 3", "vtvcab3"}, {"kênh on football", "vtvcab16"}, {"sctv 15", "sctv15"}, {"sctv1", "sctv1"},
            {"hbo", "live_dzones_hbo"}, {"kênh discovery", "live_dzones_dsc"}, {"mở vov1", "vov1"}, {"vov 5", "vov247"},
            {"mở vtv go", ""}, {"vtv", ""}, {"huế", ""}, {"ca nhạc", ""}, {"thời sự", ""}, {"hoang mang", ""},
        };
        for (String[] c : vtv) {
            Channels.Item one = Channels.sure(Channels.find(vtvgo, Query.channel(c[0]), 5), Query.channel(c[0]), Query.asksForChannel(c[0]));
            is(c[1], one == null ? "" : one.id, "VTVgo " + c[0]);
        }
        is("vtvgo://vn.vtv.vtvgotv/playProgram/eyJ0eXBlIjoxLCJpZCI6IjIifQ==", VtvGoNames.earlierLink("2"), "VTVgo 12.6 link");
        for (Channels.Item c : vtvgo) is(true, VtvGoNames.earlierLink(c.id).matches("vtvgo://vn\\.vtv\\.vtvgotv/playProgram/[A-Za-z0-9=]+"), "VTVgo 12.6 link " + c.id);
        is(true, VtvGoNames.needsAccount("sctv15", false) && VtvGoNames.needsAccount("vtvcab1", false), "VTVgo sign in");
        is(false, VtvGoNames.needsAccount("1", false) || VtvGoNames.needsAccount("vov1", false), "VTVgo without");
        for (Channels.Item c : vtvgo) if (VtvGoNames.needsAccount(c.id, false)) is(false, c.free, "VTVgo plan " + c.id);
        is("Hà Nội 1", VtvGoNames.name("111", "Truyền hình Hà Nội 1"), "a station");
        is("VTVcab 3 - ON Sports", VtvGoNames.name("vtvcab3", "ON Sports"), "a VTVcab channel");

        // Only names that can be nothing else open a channel at once.
        is("", sure(tv360, "huế"), "a town");
        is("Huế", sure(tv360, "mở huế"), "a town's channel");
        is("", sure(fpt, "bố già"), "a film");
        is("", sure(fpt, "vtv"), "many channels");
        is("", sure(tv360, "doraemon"), "part of a name");
        is("HBO", sure(tv360, "hbo"), "a call sign");
        is("VTVcab 3 - On Sports", sure(tv360, "vtvcab 3"), "the start of a name");
        is("VTV5", sure(tv360, "vtv5"), "not VTV5 Tây Nguyên");
        is("", first(tv360, "v"), "one letter");

        is(true, Query.isChannel("vtv1"), "vtv1");
        is(true, Query.isChannel("xem kênh discovery"), "kênh");
        is(true, Query.isChannel("vtv cab 3 trên tivimate"), "vtvcab");
        is(false, Query.isChannel("phim đài loan"), "đài loan");
        is(false, Query.isChannel("bố già"), "bố già");
        is("tivimate", Query.app("mở vtv1 trên tivi mate"), "TiviMate");
        is("fptplay", Query.app("vtv1 trên FPT"), "FPT Play");
        is("tv360", Query.app("bố già trên tv 360"), "TV360");
        is("mytv", Query.app("mở vtv1 trên MyTV"), "MyTV");
        is("mytv", Query.app("vtv1 trên my ti vi"), "MyTV, as Google may write it");
        is("vtvgo", Query.app("mở vtv1 trên VTV Go"), "VTVgo");
        is("vtvgo", Query.app("vtv3 trên vtvgo"), "VTVgo in one word");
        is("", Query.app("mở vtvgo"), "opening VTVgo itself");
        is("", Query.app("mở vtv1 trên tivi"), "a TV is no app");
        is("", Query.app("vtv1"), "no app");
        is("bố già", Query.title("xem phim bố già trên tv360"), "film on TV360");
        if (failed > 0) System.exit(1);
        System.out.println("ChannelsTest: ok");
    }
}
