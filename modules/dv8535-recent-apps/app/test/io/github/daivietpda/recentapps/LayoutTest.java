package io.github.daivietpda.recentapps;

import java.util.Arrays;

/** Run by build.sh. */
public final class LayoutTest {
    private static int checks;

    public static void main(String[] args) {
        Layout layout = Layout.parse(Arrays.asList(
                "# key 1 COMMENT", "", "key 102   HOME", "key 0x9e\tBACK    WAKE", "  key 580 ALL_APPS",
                "key usage 0x0c006e SETTINGS", "key usage 0x0c0040", "key x HOME", "key", "axis 0x00 X", "led 0x00 NUM_LOCK"));
        same("HOME", layout.name(102, 0));
        same("BACK", layout.name(158, 0));
        same("ALL_APPS", layout.name(580, 0));
        same("SETTINGS", layout.name(240, 0x0c006e));
        same("HOME", layout.name(102, 0x0c0223));  // a usage that is not in the table: the number counts
        same("", layout.name(1, 0));
        same("", layout.name(240, 0x0c0040));
        same("virtual-search", Layout.file("virtual-search"));
        same("FPT_Play_Remote", Layout.file("FPT Play Remote"));
        for (String name : new String[]{"DPAD_UP", "ENTER", "VOLUME_MUTE", "5", "A", "MEDIA_PLAY", "PROG_RED", "", "MENU"}) {
            same(name + " stays", name + (Layout.stays(name) ? " stays" : " leaves"));
        }
        for (String name : new String[]{"HOME", "BACK", "ALL_APPS", "F1", "NES_SHORTCUT_05", "TV_INPUT", "BUTTON_7", "POWER"}) {
            same(name + " leaves", name + (Layout.stays(name) ? " stays" : " leaves"));
        }
        System.out.println("LayoutTest: " + checks + " checks passed");
    }

    private static void same(String wanted, String got) {
        if (!wanted.equals(got)) throw new AssertionError("wanted " + wanted + ", got " + got);
        checks++;
    }
}
