package io.github.daivietpda.hwmonitor;

import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * The app's side of the talk with {@link Daemon}, which runs as root and reads what Android lets no
 * app read. The daemon sends its binder when it starts and when the settings open; see
 * {@link LinkProvider}.
 */
final class Link {
    static final String PACKAGE = "io.github.daivietpda.hwmonitor";
    /** The settings are different now. */
    static final int CHANGED = IBinder.FIRST_CALL_TRANSACTION;
    /** The same, and show the message. */
    static final int MESSAGE = CHANGED + 1;

    // What the daemon has to know of the settings.
    static final String SHOWN = "shown", ITEMS = "items", TELLS_DISPLAY = "tells_display", TELLS_AUDIO = "tells_audio",
            MESSAGE_TIME = "message_time";

    private static volatile IBinder daemon;

    private Link() {
    }

    static void set(IBinder binder) {
        daemon = binder;
    }

    static boolean ready() {
        IBinder binder = daemon;
        return binder != null && binder.isBinderAlive();
    }

    static Bundle state(Prefs prefs) {
        Bundle state = new Bundle();
        state.putBoolean(SHOWN, prefs.is(Prefs.SHOWN));
        state.putInt(ITEMS, prefs.get(Prefs.ITEMS));
        state.putBoolean(TELLS_DISPLAY, prefs.is(Prefs.TELLS_DISPLAY));
        state.putBoolean(TELLS_AUDIO, prefs.is(Prefs.TELLS_AUDIO));
        state.putInt(MESSAGE_TIME, prefs.get(Prefs.MESSAGE_TIME));
        return state;
    }

    static void send(int what, Prefs prefs) {
        IBinder binder = daemon;
        if (binder == null) return;  // it gets the settings when it links
        Parcel data = Parcel.obtain();
        try {
            data.writeBundle(state(prefs));
            binder.transact(what, data, null, IBinder.FLAG_ONEWAY);
        } catch (RemoteException e) {
            // It starts again by itself, and then gets the settings.
        } finally {
            data.recycle();
        }
    }
}
