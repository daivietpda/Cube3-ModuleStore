package io.github.daivietpda.voicesearch;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns what was said into a title: "tìm phim bố già" is "bố già". Plain Java, see QueryTest. */
final class Query {
    // The catalogue finds little when these words stay in front of the title. They are never a
    // title's own first words, or the title is found without them just as well.
    private static final Pattern PHRASE = Pattern.compile(
            "^(?:(?:tìm kiếm|tìm|xem|mở|bật|chiếu) )?(?:bộ phim|tập phim|phim bộ|phim lẻ|phim) "
            + "|^(?:tìm kiếm|xem|mở|bật|chiếu) "
            + "|^tìm (?=\\S+ \\S)"
            + "|^(?:(?:search for|search|find|watch|play|open|show me) )?"
            + "(?:the )?(?:movie|film|tv show|series) "
            + "|^(?:search for|show me) ");
    // These can start a title ("Tìm Xác", "Play Dirty"), so they only go when nothing was found.
    private static final Pattern VERB = Pattern.compile(
            "^(?:tìm|search|find|watch|play|open) ");
    private static final Pattern APP = Pattern.compile(
            " (?:trên|trong|bằng|on|in|with) (?:app |ứng dụng )?"
            + "(nuvio arc|nuvio|arc|netflix|tivi ?mate|tv ?mate|fpt play|fpt|tv ?360|ti vi 360|tivi 360"
            + "|vtv ?go|(?:my|mai) ?(?:tv|tivi|ti vi))$");
    private static final Pattern CHANNEL = Pattern.compile(
            "^(?:(?:hãy |cho tôi |cho mình )?(?:tìm kiếm|tìm|xem|coi|mở|bật|chuyển sang|chuyển qua|chuyển|"
            + "search for|search|find|watch|play|open|turn on|switch to|go to) )?"
            + "(?:(?:the )?(?:kênh truyền hình|kênh tivi|kênh tv|kênh|đài truyền hình|tv channel|channel) )?");
    private static final Pattern ASKED = Pattern.compile(
            "(?:^|.* )(?:kênh|đài truyền hình) .+|(?:tv )?channel .+|.+ channel"
            + "|(?:hãy |cho tôi |cho mình )?(?:mở|bật|chuyển|open|turn on|switch to|go to) .+");
    private static final Pattern CHANNEL_END = Pattern.compile(
            "(?: channel)?(?: trực tiếp| live| online)?$");

    // What YouTube is to play. A song or a video that is called so: "mở bài ...", "xem video ...".
    private static final String ASK = "^(?:(?:hãy|làm ơn|cho tôi|cho mình|please) )*";
    private static final String TO = "(?: (?:cho tôi|cho mình|giúp tôi|giúp mình|me))?";
    private static final Pattern VIDEO = Pattern.compile(ASK
            + "(?:(?:mở|bật|phát|nghe|xem|coi|chiếu)" + TO + " (?:một |1 )?"
            + "(?>bài hát|bài nhạc|bài|ca khúc|video clip|video|clip)"
            + "|(?:play|watch|open|listen to|put on)" + TO + " (?:the |a |some )?"
            + "(?>music videos?|songs?|tracks?|videos?|clips?)) (.+)$");
    // Music without a name, whose kind is part of what to look for: "bật nhạc vàng".
    private static final Pattern MUSIC = Pattern.compile(ASK
            + "(?:(?:mở|bật|phát|nghe)" + TO + "|(?:play|listen to|put on)" + TO + "(?: some)?) "
            + "((?:nhạc|ca nhạc|karaoke|liên khúc|lk|album|playlist|mv|music)(?: .+)?)$");
    // "Nghe nói ..." and the like start a sentence or a title.
    private static final Pattern LISTEN = Pattern.compile(ASK
            + "(?:nghe" + TO + " (?!(?:nói|đồn|như|rằng|lời|kể|đài)(?: |$))|listen to )(.+)$");
    private static final Pattern YOUTUBE = Pattern.compile(
            " (?:trên|trong|bằng|ở|on|in|with|from) (?:app |ứng dụng )?you ?tube$");
    private static final Pattern YOUTUBE_VERB = Pattern.compile(ASK
            + "(?:mở|bật|phát|nghe|xem|coi|chiếu|play|watch|open|listen to|put on)" + TO + " ");
    private static final Pattern SEARCH = Pattern.compile(ASK + "(?:tìm|search|find)(?: .*)?$");

    private static final Pattern KARAOKE = Pattern.compile("(?<!\\p{L})(?:karaokê|karaoke|kara ?oke|ka ra ô kê|ca ra ô kê)(?!\\p{L})");
    // What stands before "karaoke" or a song's name. "Tìm" and the like also start names ("Tìm lại
    // bầu trời"), so they only go when nothing or "bài" follows.
    private static final Pattern SING = Pattern.compile(ASK
            + "(?:(?:tìm kiếm|tìm|mở|bật|phát|nghe|xem|hát|search for|search|find|play|open|sing)" + TO
            + "(?: *$| (?=(?:bài|ca khúc|the song|song) ))|(?:mở|bật|phát|play|open) )?");
    private static final Pattern SONG = Pattern.compile("^ *(?:bài hát|bài nhạc|bài|ca khúc|the song|song) (?=\\S)");
    private static final Pattern NO_SONG = Pattern.compile(
            "^(?:(?:tìm kiếm|tìm|xem|mở|bật|chiếu) )?(?:bộ phim|tập phim|phim|chương trình|video|clip|app|ứng dụng) "
            + "|^(?:thời tiết|dự báo|nhiệt độ|mấy giờ|giá (?:vàng|xăng|đô|bitcoin|cà phê)|tỷ giá|tỉ giá|kết quả|lịch |tin tức|cài đặt|weather|what|who|how|when)"
            + "|(?:là gì|là ai|ở đâu|mấy giờ|bao nhiêu)$"
            + "|^(?:watch |search for |find )?(?:the )?(?:movie|film|tv show|series) ");
    private static final Pattern SUNG = Pattern.compile("(?:^| )(?:karaoke|kara|beat|tone (?:nam|nu)|instrumental)(?: |$)");

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern OTHER = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern SYMBOLS = Pattern.compile("[/\\\\?#%&\"“”\\s]+");
    private static final Pattern CALLED = Pattern.compile("(?:.* )?(?:kênh|đài truyền hình) .+");

    private static final List<String> COMMON =
            Arrays.asList("from", "with", "that", "this", "part", "movie", "season", "making");

    private Query() {}

    static String title(String said) {
        return PHRASE.matcher(APP.matcher(clean(said)).replaceFirst("")).replaceFirst("").trim();
    }

    private static String clean(String said) {
        String text = Normalizer.normalize(said, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return SYMBOLS.matcher(text).replaceAll(" ").trim();
    }

    /** The name of a channel: "mở kênh VTV1 trên TV360" is "vtv1". */
    static String channel(String said) {
        String name = APP.matcher(clean(said)).replaceFirst("");
        String bare = CHANNEL_END.matcher(CHANNEL.matcher(name).replaceFirst("")).replaceFirst("").trim();
        return bare.isEmpty() ? name : bare;
    }

    /** Whether something was to be opened, as in "mở huế" or "kênh huế", and not just named. */
    static boolean asksForChannel(String said) {
        return ASKED.matcher(clean(said)).matches();
    }

    /** Whether this is no film: "kênh discovery", "xem vtv1". */
    static boolean isChannel(String said) {
        return CALLED.matcher(clean(said)).matches() || Channels.isChannelName(channel(said));
    }

    /** Whether a song, a video or YouTube was named, so that no channel can be meant. */
    static boolean namesVideo(String said) {
        String text = clean(said);
        return YOUTUBE.matcher(text).find() || VIDEO.matcher(text).matches();
    }

    /** What YouTube is to play, or "" when nothing was asked for: "mở bài diễm xưa" is "diễm xưa". */
    static String video(String said) {
        String text = clean(said);
        String bare = YOUTUBE.matcher(text).replaceFirst("");
        for (Pattern pattern : new Pattern[] {VIDEO, MUSIC, LISTEN}) {
            Matcher asked = pattern.matcher(bare);
            if (asked.matches()) return pattern == VIDEO || !isChannel(asked.group(1)) ? asked.group(1) : "";
        }
        if (bare.equals(text) || SEARCH.matcher(bare).matches()) return "";
        return YOUTUBE_VERB.matcher(bare).replaceFirst("");
    }

    /** Whether karaoke was asked for by its name. */
    static boolean namesKaraoke(String said) {
        return KARAOKE.matcher(clean(said)).find();
    }

    /** What to look for on YouTube: "mở karaoke bài hoang mang" and "hoang mang" are "karaoke hoang mang". */
    static String karaoke(String said) {
        String text = YOUTUBE.matcher(clean(said)).replaceFirst("");
        Matcher word = KARAOKE.matcher(text);
        boolean named = word.find();
        String before = SING.matcher(named ? text.substring(0, word.start()) : text).replaceFirst("");
        String after = named ? word.replaceAll(" ").substring(word.reset().find() ? word.start() : 0) : "";
        String song = SONG.matcher(before).replaceFirst("").trim() + " " + SONG.matcher(after).replaceFirst("").trim();
        song = song.replaceAll(" +", " ").trim();
        return song.isEmpty() ? "karaoke" : "karaoke " + song;
    }

    /** Whether these words can be a song's name alone: no film, channel, app, video or question. */
    static boolean canBeSong(String said) {
        String text = clean(said);
        return !text.isEmpty() && !NO_SONG.matcher(text).find() && app(said).isEmpty() && !isChannel(said)
                && !asksForChannel(said) && video(said).isEmpty();
    }

    /** Whether a video is one to sing to. */
    static boolean isKaraoke(String title, String channel) {
        return SUNG.matcher(plain(title + " " + channel)).find();
    }

    /** The app that was named, as "tivimate", "fpt play", "tv360", "vtvgo" and so on, or "". */
    static String app(String said) {
        Matcher app = APP.matcher(clean(said));
        if (!app.find()) return "";
        String name = app.group(1).replace(" ", "").replace("tivi360", "tv360");
        if (name.matches("(?:my|mai)(?:tv|tivi)")) return "mytv";
        return name.equals("tvmate") ? "tivimate" : name.equals("fpt") ? "fptplay" : name;
    }

    /** The title without a leading verb, for a second try; the same text when there is none. */
    static String withoutVerb(String title) {
        return VERB.matcher(title).replaceFirst("").trim();
    }

    /** Lower case with accents, no punctuation. */
    static String words(String text) {
        String same = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return OTHER.matcher(same).replaceAll(" ").trim();
    }

    /** Lower case, no accents, no punctuation. */
    static String plain(String text) {
        String bare = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        return OTHER.matcher(bare.toLowerCase(Locale.ROOT).replace('đ', 'd')).replaceAll(" ").trim();
    }

    /** How well a film's name fits the title: 3 the same, 2 starts with it, 1 contains it, 0 other. */
    static int fit(String title, String name) {
        String t = plain(title);
        String n = plain(name);
        if (t.isEmpty()) return 0;
        if (n.equals(t) || n.equals("the " + t)) return 3;
        if (n.startsWith(t + " ")) return 2;
        return (" " + n + " ").contains(" " + t + " ") ? 1 : 0;
    }

    /**
     * Whether a film found for the title is more than a wild guess. The catalogue fills its list
     * with films that only resemble the title, so a film must fit it or share a word with the
     * first and best one: "bố già" finds "The Godfather" first, and then its second part too.
     */
    static boolean related(String title, String first, String name) {
        if (name.equals(first) || fit(title, name) > 0) return true;
        String words = " " + plain(name) + " ";
        for (String word : plain(first).split(" ")) {
            if (word.length() > 3 && !COMMON.contains(word) && words.contains(" " + word + " ")) return true;
        }
        return false;
    }
}
