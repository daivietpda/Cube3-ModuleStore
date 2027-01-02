package io.github.daivietpda.recentapps;

import java.io.File;
import java.util.List;

public final class ButtonsTest {
    private static int checks;

    private static void same(Object got, Object wanted) {
        checks++;
        if (!wanted.equals(got)) throw new AssertionError("got " + got + ", wanted " + wanted);
    }

    public static void main(String[] args) throws Exception {
        File file = File.createTempFile("buttons", null);
        file.delete();
        Buttons buttons = new Buttons(file, 0);
        String b13c = "000d:3838";
        // Three buttons of this remote have the number 240, which only says that the kernel does not know them.
        same(buttons.target(Buttons.id(b13c, 240, 0xc0200)), "vn.vtv.vtvgotv");
        same(buttons.target(Buttons.id(b13c, 240, 0xc000a)), "net.fptplay.ottbox");
        same(buttons.target(Buttons.id(b13c, 240, 0xc000c)), "com.google.android.youtube.tv");
        same(buttons.target(Buttons.id(b13c, 362, 0xc008d)), Buttons.SETTINGS);
        same(buttons.target(Buttons.id(b13c, 167, 0xc00b2)), Buttons.RECENTS);
        same(buttons.target(Buttons.id("005d:0001", 167, 0)), Buttons.NOTHING);
        same(buttons.target(Buttons.id(b13c, 353, 0xc0041)), Buttons.NOTHING);
        same(buttons.all().size(), 5);

        String netflix = Buttons.id(b13c, 240, 0xc000a), other = Buttons.id("005d:0001", 399, 0);
        buttons.set(netflix, "NETFLIX", "org.smarttube.stable/.Main");
        buttons.set(other, "GUIDE", Buttons.SETTINGS);
        buttons.set(Buttons.id(b13c, 362, 0), "GUIDE", Buttons.NOTHING);
        buttons = new Buttons(file, 99);  // after a restart; the old button does not come back
        same(buttons.target(netflix), "org.smarttube.stable/.Main");
        same(buttons.target(other), Buttons.SETTINGS);
        same(buttons.target(Buttons.id(b13c, 362, 0)), Buttons.NOTHING);
        same(buttons.target("1:2:99"), Buttons.NOTHING);
        List<Buttons.Button> all = buttons.all();
        same(all.size(), 6);
        same(all.get(5).id, other);
        same(all.get(5).own, false);
        buttons.set(other, "GUIDE", Buttons.NOTHING);
        same(buttons.all().size(), 5);
        buttons.reset();
        same(new Buttons(file, 0).target(netflix), "net.fptplay.ottbox");
        file.delete();

        // The button chosen in version 0.1.
        same(new Buttons(file, 59).target("0001:0001:59"), Buttons.RECENTS);
        same(new Buttons(file, 59).all().size(), 6);
        same(new Buttons(file, 167).all().size(), 5);

        for (String name : "BACK HOME POWER DPAD_UP VOLUME_UP VOICE_ASSIST ASSIST 5 MENU ALL_APPS CHANNEL_UP".split(" ")) same(Buttons.taken(name), true);
        for (String name : ",F1,GUIDE,DVR,BUTTON_2,APP_SWITCH,PROG_RED".split(",")) same(Buttons.taken(name), name.startsWith("PROG_"));
        for (String name : "F2 F3 F4 F7 F8 F9 F10 F11 F12 STEM_1 BUTTON_3 BUTTON_10 BUTTON_16 SDMCEXTEND8 NETFLIX YOUTUBE".split(" ")) same(Buttons.taken(name), true);
        for (String name : "F1 F5 F6 BUTTON_1 BUTTON_2 BUTTON_L1 STEM_PRIMARY DVR".split(" ")) same(Buttons.taken(name), false);
        System.out.println("ButtonsTest: " + checks + " checks passed");
    }
}
