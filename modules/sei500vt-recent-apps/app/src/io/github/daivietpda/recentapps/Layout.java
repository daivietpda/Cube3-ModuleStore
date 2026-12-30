package io.github.daivietpda.recentapps;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Part of the daemon. What the keys of a remote mean. This box is used with many remotes, and the
 * same number is another key on each, so this reads the table that Android itself uses for a remote.
 */
final class Layout {
    /** In the order in which Android looks. */
    private static final String[] ROOTS = {"/odm", "/vendor", "/system"};

    /** The remote's maker and model, as in the name of its table. */
    String remote = "";

    private final Map<Integer, String> codes = new HashMap<>();
    private final Map<Integer, String> usages = new HashMap<>();

    /** @param event the remote's name in /dev/input */
    static Layout of(String event) {
        String device = "/sys/class/input/" + event + "/device/";
        String vendor = word(device + "id/vendor"), product = word(device + "id/product");
        Layout layout = find("Vendor_" + vendor + "_Product_" + product, device);
        layout.remote = vendor + ":" + product;
        return layout;
    }

    private static Layout find(String ids, String device) {
        String[] names = {ids + "_Version_" + word(device + "id/version"), ids, file(word(device + "name")), "Generic"};
        for (String name : names) {
            for (String root : ROOTS) {
                try {
                    return parse(Files.readAllLines(new File(root + "/usr/keylayout/" + name + ".kl").toPath(),
                            StandardCharsets.ISO_8859_1));
                } catch (IOException e) {
                    // There is none with this name, so the next one counts.
                }
            }
        }
        return new Layout();
    }

    private static String word(String path) {
        try {
            return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "";
        }
    }

    static String file(String device) {
        return device.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    static Layout parse(List<String> lines) {
        Layout layout = new Layout();
        for (String line : lines) {
            // key 102 HOME, or key usage 0x0c0223 HOME, and there may be a flag behind it.
            String[] words = line.trim().split("\\s+");
            if (!words[0].equals("key")) continue;
            boolean usage = words.length > 1 && words[1].equals("usage");
            int at = usage ? 2 : 1;
            if (words.length < at + 2) continue;
            try {
                (usage ? layout.usages : layout.codes).put(Integer.decode(words[at]), words[at + 1]);
            } catch (NumberFormatException e) {
                // Not a key.
            }
        }
        return layout;
    }

    /**
     * The key as Android calls it, without KEYCODE_ in front, or "" when it means nothing.
     *
     * @param usage what a Bluetooth or USB remote calls the key itself, or 0
     */
    String name(int code, int usage) {
        String name = usage == 0 ? null : usages.get(usage);
        return name != null ? name : codes.getOrDefault(code, "");
    }

    /** Whether a key is used inside an app. All others may open something else. */
    static boolean stays(String name) {
        return name.length() < 2 || name.equals("ENTER") || name.equals("MENU") || name.equals("DEL")
                || name.startsWith("DPAD_") || name.startsWith("VOLUME_") || name.startsWith("MEDIA_")
                || name.startsWith("CHANNEL_") || name.startsWith("PAGE_") || name.startsWith("PROG_")
                || name.startsWith("NUMPAD_");
    }
}
