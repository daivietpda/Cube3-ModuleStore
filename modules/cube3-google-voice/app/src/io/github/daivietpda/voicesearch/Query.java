package io.github.daivietpda.voicesearch;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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
            " (?:trên|trong|bằng|on|in|with) (?:nuvio arc|nuvio|arc|netflix)$");

    private static final List<String> COMMON =
            Arrays.asList("from", "with", "that", "this", "part", "movie", "season", "making");

    private Query() {}

    static String title(String said) {
        String title = Normalizer.normalize(said, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[/\\\\?#%&\"“”]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
        title = APP.matcher(title).replaceFirst("");
        return PHRASE.matcher(title).replaceFirst("").trim();
    }

    /** The title without a leading verb, for a second try; the same text when there is none. */
    static String withoutVerb(String title) {
        return VERB.matcher(title).replaceFirst("").trim();
    }

    /** Lower case, no accents, no punctuation. */
    static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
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
