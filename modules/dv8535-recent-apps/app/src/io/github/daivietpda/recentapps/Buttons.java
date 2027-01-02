package io.github.daivietpda.recentapps;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;

/**
 * Part of the daemon. What the buttons of the remotes open that Android does nothing with. A button is
 * called VENDOR:PRODUCT:NUMBER, because the same number is another button on another remote.
 */
final class Buttons {
    /** What a button can open other than an app, which is PACKAGE or PACKAGE/ACTIVITY. */
    static final String NOTHING = "", RECENTS = "recents", SETTINGS = "settings";
    private static final String ANY = "*:";

    static final class Button {
        final String id, name, target;
        /** One of those that every box has, and not one that the user added. */
        final boolean own;

        Button(String id, String name, String target, boolean own) {
            this.id = id;
            this.name = name;
            this.target = target;
            this.own = own;
        }
    }

    /** Of the remote B13C. The names are what is printed on it. */
    private static final Button[] OWN = {
            own("362", "GUIDE", SETTINGS),
            own("167", "REC", RECENTS),
            own("uc0200", "T|V", "vn.vtv.vtvgotv"),
            own("uc000a", "NETFLIX", "net.fptplay.ottbox"),
            own("uc000c", "YouTube", "com.google.android.youtube.tv"),
    };

    private static Button own(String number, String name, String target) {
        return new Button("000d:3838:" + number, name, target, true);
    }

    private final File file;
    private final Properties saved = new Properties();

    /** @param old the button that opened the window in version 0.1, or 0 */
    Buttons(File file, int old) {
        this.file = file;
        try (FileInputStream in = new FileInputStream(file)) {
            saved.load(in);
        } catch (IOException | IllegalArgumentException e) {
            // The user changed nothing yet.
            if (old <= 0) return;
            for (Button button : OWN) if (button.id.endsWith(":" + old) && button.target.equals(RECENTS)) return;
            put(ANY + old, String.valueOf(old), RECENTS);
        }
    }

    /** @param usage what the remote calls the key itself, for those that have no number of their own */
    static String id(String remote, int code, int usage) {
        return remote + ":" + (code == 240 && usage != 0 ? "u" + Integer.toHexString(usage) : String.valueOf(code));
    }

    /** What the button opens, or NOTHING. */
    synchronized String target(String id) {
        String target = saved.getProperty("opens." + id);
        if (target != null) return target;
        for (Button button : OWN) if (button.id.equals(id)) return button.target;
        return saved.getProperty("opens." + ANY + id.substring(id.lastIndexOf(':') + 1), NOTHING);
    }

    synchronized List<Button> all() {
        List<Button> all = new ArrayList<>();
        TreeSet<String> others = new TreeSet<>();
        for (String key : saved.stringPropertyNames()) if (key.startsWith("opens.")) others.add(key.substring(6));
        for (Button button : OWN) {
            all.add(new Button(button.id, button.name, target(button.id), true));
            others.remove(button.id);
        }
        for (String id : others) all.add(new Button(id, saved.getProperty("name." + id, id), target(id), false));
        return all;
    }

    /** A button that the user added is forgotten when it opens nothing. */
    synchronized void set(String id, String name, String target) throws IOException {
        boolean own = false;
        for (Button button : OWN) own |= button.id.equals(id);
        if (target.equals(NOTHING) && !own) {
            saved.remove("opens." + id);
            saved.remove("name." + id);
        } else {
            put(id, name, target);
        }
        save();
    }

    synchronized void reset() throws IOException {
        saved.clear();
        save();
    }

    private void put(String id, String name, String target) {
        saved.setProperty("opens." + id, target);
        saved.setProperty("name." + id, name);
    }

    private void save() throws IOException {
        File temporary = new File(file.getPath() + ".new");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            saved.store(out, null);
        }
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Whether Android or the window itself uses this key, so that it cannot open an app as well. */
    static boolean taken(String name) {
        return Layout.stays(name) && !name.isEmpty() || name.equals("BACK") || name.equals("HOME") || name.equals("POWER")
                || name.equals("WAKEUP") || name.equals("SLEEP") || name.equals("SEARCH") || name.equals("ALL_APPS")
                || name.equals("SETTINGS") || name.endsWith("ASSIST") || name.startsWith("NES_") || global(name);
    }

    /** The app buttons of the DV8535's own remotes: Android sends these to com.sdmc.GlobalKey, see globalkey.xml in the ROM. */
    private static boolean global(String name) {
        return name.matches("F([2-4]|[7-9]|1[0-2])|STEM_[1-3]|BUTTON_([3-9]|1[0-6])|SDMCEXTEND[1-8]|HDTV|YOUTUBE|PLAYSTORE|PLAYMOIVE|NETFLIX|PRIMEVIDEO");
    }
}
