package io.github.daivietpda.recentapps;

import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/** Part of the daemon. Which keys of the remotes open the window, and the user's choice of them. */
final class Opener {
    static final int NEVER = -1;
    /** Milliseconds. Android goes home when Home is let go, and the window must come after that. */
    static final int AFTER_HOME = 80;
    /** Time for the picture of the app that is on the screen. */
    static final int AFTER_BUTTON = 40;

    private final File file;
    private final Properties saved = new Properties();
    private final DoublePress home = new DoublePress();
    private volatile boolean homeOpens;
    private volatile int button;

    Opener(File file) {
        this.file = file;
        try (FileInputStream in = new FileInputStream(file)) {
            saved.load(in);
        } catch (IOException e) {
            // The user changed nothing yet.
        }
        homeOpens = !"0".equals(saved.getProperty("home"));
        try {
            button = Integer.parseInt(saved.getProperty("button", "0"));
        } catch (NumberFormatException e) {
            button = 0;
        }
    }

    /** After how many milliseconds this key opens the window, or NEVER. */
    int onKey(String name, int code, boolean down) {
        if (name.equals("HOME")) {
            long now = SystemClock.uptimeMillis();
            if (down) home.down(now);
            else if (home.up(now) && homeOpens) return AFTER_HOME;
            return NEVER;
        }
        // Another key in between makes it two single presses.
        home.forget();
        // Some remotes have a button for this, but Android does nothing with it on a TV.
        return down && (name.equals("APP_SWITCH") || code == button && code != 0) ? AFTER_BUTTON : NEVER;
    }

    /** One setting as it is now, after a change unless the value is ASK. */
    synchronized int setting(int which, int value) {
        if (value >= 0) {
            if (which == Link.HOME) homeOpens = value != 0;
            else button = value;
            saved.setProperty("home", homeOpens ? "1" : "0");
            saved.setProperty("button", String.valueOf(button));
            try (FileOutputStream out = new FileOutputStream(file)) {
                saved.store(out, null);
            } catch (IOException e) {
                Log.w(Daemon.TAG, "Cannot save the buttons", e);
            }
        }
        return which == Link.HOME ? homeOpens ? 1 : 0 : button;
    }
}
