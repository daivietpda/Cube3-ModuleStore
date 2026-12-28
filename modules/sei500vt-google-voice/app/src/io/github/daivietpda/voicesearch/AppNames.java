package io.github.daivietpda.voicesearch;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Which app was meant by what was said: "mở netflix" or a command of the user's own. Plain Java, see AppsTest. */
final class AppNames {
    private static final String ASK = "^(?:(?:hãy|làm ơn|cho tôi|cho mình|giúp tôi|giúp mình|please) )*";
    private static final Pattern OPEN = Pattern.compile(ASK
            + "(?:mở|bật|khởi động|khởi chạy|chạy|vào|xem|coi|nghe|open|launch|start|run|go to|watch)"
            + "(?: (?:cho tôi|cho mình|giúp tôi|giúp mình|me|up))? "
            + "(?:(?:the )?(?:ứng dụng|phần mềm|app|application) )?(.+)$");
    private static final Pattern END = Pattern.compile(
            " (?:app|lên|ra|đi|nhé|cho tôi|cho mình|giúp tôi|giúp mình|please)$");
    private static final Pattern DEVICE = Pattern.compile(" (?:for )?(?:(?:android|fire|google|smart) )?tv$");

    /** How well an app's name fits, see {@link #fit}. */
    static final int SAME = 3;
    static final int SAME_BUT_TV = 2;
    static final int SIMILAR = 1;

    private AppNames() {}

    /** The app that was to be opened, as it was said: "mở ứng dụng Netflix lên" is "netflix". "" when none was. */
    static String opened(String said) {
        Matcher open = OPEN.matcher(Query.words(said));
        if (!open.matches()) return "";
        String name = open.group(1);
        for (String shorter; !(shorter = END.matcher(name).replaceFirst("")).equals(name); ) name = shorter;
        return name;
    }

    /** One spelling for all the ways to say and write a name: "FPT Play" and "fpt" are "fptplay". */
    private static String key(String name) {
        String plain = Query.plain(name);
        String known = Query.app("x on " + plain);
        return known.equals("arc") ? "nuvioarc" : known.isEmpty() ? plain.replace(" ", "") : known;
    }

    /** Whether the app of this name was meant; "VTVgo" also fits "VTVgo TV". */
    static int fit(String app, String said) {
        String want = key(said);
        if (want.isEmpty()) return 0;
        if (key(app).equals(want)) return SAME;
        String plain = Query.plain(app);
        String bare = DEVICE.matcher(plain).replaceFirst("");
        if (!bare.equals(plain) && key(bare).equals(want)) return SAME_BUT_TV;
        if (want.length() < 3) return 0;
        return key(app).startsWith(want) || (" " + plain + " ").contains(" " + Query.plain(said) + " ") ? SIMILAR : 0;
    }

    /** The place of the one name that was meant, or -1 when none or several could be. */
    static int one(List<String> apps, String said) {
        int best = -1;
        int fits = SIMILAR;
        for (int i = 0; i < apps.size(); i++) {
            int fit = fit(apps.get(i), said);
            if (fit < fits || fit == SIMILAR) continue;
            best = fit > fits ? i : -1;
            fits = fit;
        }
        return best;
    }

    /**
     * The command that was said, one of the keys of this map, or null. Accents, capitals, spaces
     * and a "mở" in front make no difference, unless another command has just these.
     */
    static String command(Map<String, String> commands, String said) {
        String words = Query.words(said);
        if (words.isEmpty()) return null;
        for (String command : commands.keySet()) if (Query.words(command).equals(words)) return command;
        for (String command : commands.keySet()) if (isSame(command, words)) return command;
        String opened = opened(said);
        if (opened.isEmpty()) return null;
        for (String command : commands.keySet()) if (isSame(command, opened)) return command;
        return null;
    }

    /** Whether two commands are the same words but for accents, capitals and spaces. */
    static boolean isSame(String command, String other) {
        return close(command).equals(close(other));
    }

    private static String close(String words) {
        return Query.plain(words).replace(" ", "");
    }
}
