package io.github.daivietpda.voicesearch;

import java.io.IOException;
import java.io.StringReader;

/** Run by build.sh on the computer. */
public final class QueryTest {
    private static int failed;

    private static void is(Object want, Object got, String what) {
        if (want.equals(got)) return;
        failed++;
        System.out.println("FAIL " + what + ": want [" + want + "] got [" + got + "]");
    }

    public static void main(String[] args) {
        String[][] titles = {
            {"Bố già", "bố già"},
            {"tìm phim bố già", "bố già"},
            {"xem phim Người Nhện", "người nhện"},
            {"tập phim squid game", "squid game"},
            {"mở bộ phim mắt biếc trên Nuvio Arc", "mắt biếc"},
            {"tìm kiếm avatar", "avatar"},
            {"tìm xác", "tìm xác"},
            {"tìm mắt biếc", "mắt biếc"},
            {"mở squid game", "squid game"},
            {"phim", "phim"},
            {"play dirty", "play dirty"},
            {"watch the movie heat", "heat"},
            {"search for dune on nuvio", "dune"},
            {"xem phim squid game trên netflix", "squid game"},
            {"film stars don't die in liverpool", "stars don't die in liverpool"},
            {"ac/dc", "ac dc"},
            {"  what?  ", "what"},
            {"open", "open"},
            {"???", ""},
        };
        for (String[] t : titles) is(t[1], Query.title(t[0]), t[0]);
        String[][] karaoke = {
            {"karaoke bolero", "karaoke bolero"},
            {"Karaoke Người Lạ Thoáng Qua", "karaoke người lạ thoáng qua"},
            {"người lạ thoáng qua", "karaoke người lạ thoáng qua"},
            {"hoang mang", "karaoke hoang mang"},
            {"mở karaoke bài hoang mang", "karaoke hoang mang"},
            {"hoang mang karaoke", "karaoke hoang mang"},
            {"hát bài diễm xưa", "karaoke diễm xưa"},
            {"karaoke tìm lại bầu trời", "karaoke tìm lại bầu trời"},
            {"tìm lại bầu trời", "karaoke tìm lại bầu trời"},
            {"tìm karaoke bolero", "karaoke bolero"},
            {"mở nhạc đỏ karaoke", "karaoke nhạc đỏ"},
            {"mở karaoke", "karaoke"},
        };
        for (String[] t : karaoke) is(t[1], Query.karaoke(t[0]), t[0]);
        for (String s : new String[] {"karaoke bolero", "mở karaoke", "bolero kara oke"}) is(true, Query.namesKaraoke(s), s);
        for (String s : new String[] {"hoang mang", "người lạ thoáng qua", "bolero", "duyên phận", "giá như"}) {
            is(true, Query.canBeSong(s), s);
        }
        for (String s : new String[] {"phim hoang mang", "vtv1", "kênh discovery", "mở youtube", "avatar trên netflix",
                "thời tiết hôm nay", "mở bài hoang mang", "xem video nấu phở", "việt nam ở đâu", ""}) {
            is(false, Query.canBeSong(s), s);
        }
        is(true, Query.isKaraoke("Hoang Mang | KARAOKE | Tone Nam", "x"), "sung");
        is(true, Query.isKaraoke("Hoang Mang Beat Chuẩn", "x"), "beat");
        is(false, Query.isKaraoke("Hoang Mang - Hồ Quỳnh Hương", "MV"), "not sung");
        String[][] videos = {
            {"mở bài nỗi buồn đêm đông", "nỗi buồn đêm đông"},
            {"Mở bài hát Nỗi Buồn Đêm Đông", "nỗi buồn đêm đông"},
            {"mở video siêu nhân điện quang", "siêu nhân điện quang"},
            {"mở video clip hài hoài linh", "hài hoài linh"},
            {"xem video cách nấu phở", "cách nấu phở"},
            {"hãy mở cho tôi bài diễm xưa", "diễm xưa"},
            {"cho tôi nghe bài diễm xưa", "diễm xưa"},
            {"bật nhạc vàng", "nhạc vàng"},
            {"mở nhạc đỏ karaoke", "nhạc đỏ karaoke"},
            {"nghe nhạc trịnh công sơn", "nhạc trịnh công sơn"},
            {"mở karaoke duyên phận", "karaoke duyên phận"},
            {"nghe nỗi buồn đêm đông", "nỗi buồn đêm đông"},
            {"mở nhạc", "nhạc"},
            {"mở phim bố già trên youtube", "phim bố già"},
            {"nỗi buồn đêm đông trên YouTube", "nỗi buồn đêm đông"},
            {"mở bài diễm xưa trên youtube", "diễm xưa"},
            {"mở video vtv1", "vtv1"},
            {"play the song yesterday", "yesterday"},
            {"play song hotel california", "hotel california"},
            {"play the video baby shark", "baby shark"},
            {"play some music", "music"},
            {"listen to hotel california", "hotel california"},
            {"watch cat videos on youtube", "cat videos"},
            // Not asked for, so everything stays as it was.
            {"nỗi buồn đêm đông", ""}, {"nhạc vàng", ""}, {"nhạc đỏ karaoke", ""},
            {"mở bài", ""}, {"mở bài hát", ""}, {"mở video", ""}, {"xem video clip", ""},
            {"mở vtv1", ""}, {"mở kênh discovery", ""}, {"nghe kênh vov1", ""}, {"nghe vtv1", ""},
            {"xem phim bố già", ""}, {"mở phim bố già", ""}, {"mở youtube", ""}, {"mở netflix", ""},
            {"tìm bài hát diễm xưa", ""}, {"tìm diễm xưa trên youtube", ""}, {"nghe nói anh yêu em", ""},
            {"play dirty", ""}, {"watch the movie matrix", ""}, {"videodrome", ""}, {"bài thơ", ""}, {"???", ""},
        };
        for (String[] v : videos) is(v[1], Query.video(v[0]), "video: " + v[0]);
        is(true, Query.namesVideo("mở bài huế thương"), "a song");
        is(false, Query.namesVideo("mở nhạc vàng"), "maybe a channel");
        is("squid game", Query.withoutVerb("find squid game"), "verb");
        is("avatar", Query.withoutVerb("tìm avatar"), "verb");
        is("dirty", Query.withoutVerb("play dirty"), "verb");
        is("tìm", Query.withoutVerb("tìm"), "verb alone");
        is(3, Query.fit("người nhện", "Nguoi Nhen"), "accents");
        is(3, Query.fit("matrix", "The Matrix"), "the");
        is(2, Query.fit("avatar", "Avatar: The Way of Water"), "start");
        is(1, Query.fit("dragon", "House of the Dragon"), "inside");
        is(0, Query.fit("bố già", "The Godfather"), "other");
        is(0, Query.fit("man", "Batman"), "part of a word");
        is(true, Query.related("bố già", "The Godfather", "The Godfather Part II"), "sequel");
        is(true, Query.related("người nhện", "Spider-Man: Brand New Day", "The Amazing Spider-Man"), "same hero");
        is(true, Query.related("mai", "Mai", "Mai"), "first");
        is(true, Query.related("wednesday", "Other", "A Wednesday"), "fits");
        is(false, Query.related("mắt biếc", "Dreamy Eyes", "Gone in 60 Seconds"), "guess");
        is(false, Query.related("bố già", "The Godfather Part II", "Hitler: Part One"), "common word");
        try {
            NetflixIds ids = NetflixIds.parse(new StringReader(
                    "i,n\r\ntt10919420,81040344\r\ntt0068646,60011152\r\nbad line\r\ntt1,x\r\n"));
            is(2, ids.size(), "table size");
            is(60011152, ids.of("tt0068646"), "first film");
            is(81040344, ids.of("tt10919420"), "last film");
            is(0, ids.of("tt0068647"), "between");
            is(0, ids.of("tt99999999"), "after the last");
            is(0, NetflixIds.parse(new StringReader("<html>")).size(), "not a table");
        } catch (IOException e) {
            is("", e, "table");
        }
        System.out.println(failed == 0 ? "QueryTest: ok" : "QueryTest: " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
