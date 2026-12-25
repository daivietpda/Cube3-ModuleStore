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

    private static List<Channels.Item> asset(String name) throws IOException {
        return Channels.parse(new StringReader(
                new String(Files.readAllBytes(Paths.get("app/assets", name)), StandardCharsets.UTF_8)));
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
        List<Channels.Item> films = asset("tv360-films.tsv");
        is(true, films.size() > 100, "TV360 films");
        for (Channels.Item film : films) {
            is(true, film.id.matches("\\d{1,9}") && film.picture.startsWith("https://"), "film " + film.id);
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
        is("", Query.app("vtv1"), "no app");
        is("bố già", Query.title("xem phim bố già trên tv360"), "film on TV360");
        if (failed > 0) System.exit(1);
        System.out.println("ChannelsTest: ok");
    }
}
