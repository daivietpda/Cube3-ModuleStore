package io.github.daivietpda.recentapps;

import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/** Part of the daemon. Whether pressing Home twice opens the window. */
final class Opener {
    static final int NEVER = -1;
    /** Milliseconds. Android goes home when Home is let go, and the window must come after that. */
    static final int AFTER_HOME = 80;

    private final File file;
    private final Properties saved = new Properties();
    private final DoublePress home = new DoublePress();
    private volatile boolean homeOpens;
    /** The button that opened the window in version 0.1, or 0: now one of {@link Buttons}. */
    final int button;

    Opener(File file) {
        this.file = file;
        try (FileInputStream in = new FileInputStream(file)) {
            saved.load(in);
        } catch (IOException e) {
            // The user changed nothing yet.
        }
        homeOpens = !"0".equals(saved.getProperty("home"));
        int old = 0;
        try {
            old = Integer.parseInt(saved.getProperty("button", "0"));
        } catch (NumberFormatException e) {
            // None.
        }
        button = old;
    }

    /** After how many milliseconds this key opens the window, or NEVER. */
    int onKey(String name, boolean down) {
        if (name.equals("HOME")) {
            long now = SystemClock.uptimeMillis();
            if (down) home.down(now);
            else if (home.up(now) && homeOpens) return AFTER_HOME;
            return NEVER;
        }
        // Another key in between makes it two single presses.
        home.forget();
        return NEVER;
    }

    /** The setting as it is now, after a change unless the value is ASK. */
    synchronized int setting(int value) {
        if (value >= 0) {
            homeOpens = value != 0;
            saved.setProperty("home", homeOpens ? "1" : "0");
            try (FileOutputStream out = new FileOutputStream(file)) {
                saved.store(out, null);
            } catch (IOException e) {
                Log.w(Daemon.TAG, "Cannot save the buttons", e);
            }
        }
        return homeOpens ? 1 : 0;
    }
}
