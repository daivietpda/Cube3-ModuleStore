package io.github.daivietpda.voicesearch;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A list of TV channels or films and how to find one by what was said: "VTV1 HD" is "vtv 1",
 * "kênh vtv một" and "mở VTV1". Plain Java, see ChannelsTest.
 */
final class Channels {
    static final class Item {
        final String id;
        final String name;
        final String picture;
        final boolean free;
        /** The name and its parts, "VTVcab 3 - On Sports" being "vtvcab3onsports", "vtvcab3" and "onsports". */
        final List<String> keys = new ArrayList<>();
        final String words;
        /** One part is a call sign such as HBO or ANTV, which is no word. */
        final boolean sign;

        Item(String id, String name, String picture, boolean free) {
            this.id = id;
            this.name = name;
            this.picture = picture;
            this.free = free;
            words = " " + Query.plain(name) + " ";
            boolean sign = false;
            keys.add(key(name));
            String[] parts = PARTS.split(name);
            for (String part : parts) {
                String key = parts.length > 1 ? key(part) : "";
                if (key.length() > 1) keys.add(key);
                String bare = QUALITY.matcher(part.trim()).replaceAll("").trim();
                sign |= bare.length() > 1 && SIGN.matcher(bare).matches();
            }
            this.sign = sign;
        }
    }

    private static final Pattern LINE = Pattern.compile("[A-Za-z0-9_-]{1,80}\t[^\t\r]{1,200}\t(?:https://[^\t\r ]{1,500})?\t[01]");
    private static final Pattern PARTS = Pattern.compile("\\s+[-–—]\\s+|[|:\\[\\]()]+");
    private static final Pattern QUALITY = Pattern.compile("(?i)\\b(?:hd|sd|fhd|uhd|4k|hevc|h265)\\b");
    private static final Pattern SIGN = Pattern.compile("[A-Z0-9+]{2,8}");
    /** Spoken and written names of the same channels, without spaces and accents. */
    private static final Pattern[] SAME = {
        Pattern.compile("^(?:truyenhinhvinhlong|thvl)"),
        Pattern.compile("^(?:truyenhinh)?quocphong(?:vn|vietnam)?$"),
        Pattern.compile("^(?:truyenhinh)?congannhandan$|^anninhtv$"),
        Pattern.compile("^hanoitv"),
        Pattern.compile("^channelnewsasia$"),
    };
    private static final String[] SAME_AS = {"vinhlong", "qpvn", "antv", "hanoi", "cna"};
    private static final List<String> DIGITS =
            Arrays.asList("không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín", "mười");
    private static final Pattern CALLED = Pattern.compile("(?:vtv|htv|sctv|thvl|antv|qpvn)[a-z]*\\d*");

    private Channels() {}

    /** Lower case without accents, spaces and "HD". */
    static String key(String name) {
        String key = Query.plain(QUALITY.matcher(name).replaceAll(" ")).replace(" ", "");
        for (int i = 0; i < SAME.length; i++) key = SAME[i].matcher(key).replaceFirst(SAME_AS[i]);
        return key;
    }

    /** Lines of "id TAB name TAB picture TAB 1 when free"; anything else is left out. */
    static List<Item> parse(Reader table) throws IOException {
        List<Item> items = new ArrayList<>();
        BufferedReader lines = new BufferedReader(table);
        for (String line; (line = lines.readLine()) != null; ) {
            String[] parts = line.split("\t", -1);
            if (parts.length < 4 || parts[0].isEmpty()) continue;
            Item item = new Item(parts[0], parts[1], parts[2], !"0".equals(parts[3]));
            if (!item.keys.get(0).isEmpty()) items.add(item);
        }
        return items;
    }

    /**
     * Refuses a downloaded list that is not whole: too short, a line that is no channel, or a
     * number that comes twice. The numbers end up in links.
     */
    static void check(String table, int enough) throws IOException {
        Set<String> seen = new HashSet<>();
        for (String line : table.split("\n")) {
            if (!LINE.matcher(line).matches()) throw new IOException("line " + (seen.size() + 1) + " is no channel");
            if (!seen.add(line.substring(0, line.indexOf('\t')))) {
                throw new IOException("line " + (seen.size() + 1) + " has a number of another");
            }
        }
        if (seen.size() < enough) throw new IOException("only " + seen.size() + " lines");
    }

    /** 3 the same name, 2 starts with it, 1 has these words in it, 0 other. */
    private static int fit(Item item, String said) {
        return fit(item, key(said), Query.plain(said));
    }

    private static int fit(Item item, String key, String words) {
        if (key.length() < 2) return 0;
        if (item.keys.contains(key)) return 3;
        for (String name : item.keys) if (starts(name, key)) return 2;
        return words.length() > 3 && item.words.contains(" " + words + " ") ? 1 : 0;
    }

    /** "vtv1" starts "vtv1plus", but not "vtv10". */
    private static boolean starts(String name, String key) {
        return name.startsWith(key) && name.length() > key.length()
                && !(Character.isDigit(key.charAt(key.length() - 1)) && Character.isDigit(name.charAt(key.length())));
    }

    /** Best first, otherwise in the order of the list. */
    static List<Item> find(List<Item> items, String said, int max) {
        String key = key(said);
        String words = Query.plain(said);
        List<List<Item>> fits = new ArrayList<>();
        for (int fit = 0; fit <= 3; fit++) fits.add(new ArrayList<Item>());
        for (Item item : items) fits.get(fit(item, key, words)).add(item);
        List<Item> found = new ArrayList<>();
        for (int fit = 3; fit > 0; fit--) {
            for (Item item : fits.get(fit)) if (found.size() < max) found.add(item);
        }
        String digit = withDigit(said);
        return found.isEmpty() && !digit.equals(said) ? find(items, digit, max) : found;
    }

    /** "vtv ba" is "vtv 3". */
    private static String withDigit(String said) {
        int last = said.lastIndexOf(' ');
        int digit = last < 1 ? -1 : DIGITS.indexOf(said.substring(last + 1));
        return digit < 0 ? said : said.substring(0, last + 1) + digit;
    }

    /**
     * The one channel that was surely meant, or null. "Huế" is also a town, so such a name only
     * counts when a channel was asked for.
     */
    static Item sure(List<Item> found, String said, boolean askedForChannel) {
        if (found.isEmpty()) return null;
        Item first = found.get(0);
        String name = withDigit(said);
        int fit = Math.max(fit(first, said), fit(first, name));
        boolean number = Character.isDigit(name.charAt(name.length() - 1));
        if (fit < 2 || fit == 2 && !number && !askedForChannel) return null;
        if (fit == 2 && found.size() > 1 && Math.max(fit(found.get(1), said), fit(found.get(1), name)) == 2) return null;
        return askedForChannel || number || first.sign ? first : null;
    }

    /** Whether this can only be the name of a Vietnamese channel, which is no film. */
    static boolean isChannelName(String said) {
        return CALLED.matcher(Query.plain(withDigit(said)).replace(" ", "")).matches();
    }

    static List<Item> none() {
        return Collections.emptyList();
    }
}
