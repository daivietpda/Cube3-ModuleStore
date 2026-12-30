package io.github.daivietpda.recentapps;

import android.content.ComponentName;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;

import java.util.ArrayList;
import java.util.List;

/**
 * The app's side of the talk with {@link Daemon}, which runs as root and does what Android lets no
 * app do. The daemon sends its binder whenever this app comes to the front; see {@link LinkProvider}.
 */
final class Link {
    static final String PACKAGE = "io.github.daivietpda.recentapps";
    static final int LIST = IBinder.FIRST_CALL_TRANSACTION;
    static final int PICTURE = LIST + 1;
    static final int OPEN = LIST + 2;
    static final int CLOSE = LIST + 3;
    /** Whether pressing Home twice opens the window: 0, 1, or ASK. */
    static final int HOME = LIST + 4;
    /** All buttons that open something. */
    static final int BUTTONS = LIST + 5;
    static final int ASSIGN = LIST + 6;
    /** 1: the buttons open nothing for some seconds, because the user is choosing one. 0: that is over. */
    static final int CHOOSE = LIST + 7;
    /** The button that was pressed last. */
    static final int LAST = LIST + 8;
    /** The buttons as at first. */
    static final int RESET = LIST + 9;
    static final int ASK = -1;

    /** An app that was used, as the daemon tells of it. */
    static final class Task {
        final int id;
        final ComponentName activity;

        Task(int id, ComponentName activity) {
            this.id = id;
            this.activity = activity;
        }
    }

    /** The newest task first. */
    static final class Tasks {
        final List<Task> list = new ArrayList<>();
        /** The task that was on the screen before this app, or -1 when that was the home screen. */
        int front = -1;
    }

    interface Listener {
        void onLink();
    }

    private static volatile IBinder daemon;
    private static Listener listener;

    private Link() {
    }

    static void set(IBinder binder) {
        daemon = binder;
        new Handler(Looper.getMainLooper()).post(() -> {
            if (listener != null) listener.onLink();
        });
    }

    /** Tells the listener now, or as soon as the daemon is there. */
    static void listen(Listener wanted) {
        listener = wanted;
        if (wanted != null && ready()) wanted.onLink();
    }

    static boolean ready() {
        IBinder binder = daemon;
        return binder != null && binder.isBinderAlive();
    }

    static Tasks tasks() throws RemoteException {
        Parcel reply = call(LIST, 0);
        try {
            Tasks tasks = new Tasks();
            tasks.front = reply.readInt();
            for (int left = reply.readInt(); left > 0; left--) {
                tasks.list.add(new Task(reply.readInt(), ComponentName.readFromParcel(reply)));
            }
            return tasks;
        } finally {
            reply.recycle();
        }
    }

    /** A JPEG, or null when there is no picture of this task. */
    static byte[] picture(int task) throws RemoteException {
        Parcel reply = call(PICTURE, task);
        try {
            return reply.createByteArray();
        } finally {
            reply.recycle();
        }
    }

    static boolean open(int task) throws RemoteException {
        return yes(call(OPEN, task));
    }

    static boolean close(int task) throws RemoteException {
        return yes(call(CLOSE, task));
    }

    /** Tells the daemon one of its settings, unless the value is ASK, and returns what it is then. */
    static int setting(int which, int value) throws RemoteException {
        return number(call(which, value));
    }

    static List<Buttons.Button> buttons() throws RemoteException {
        Parcel reply = call(BUTTONS, 0);
        try {
            List<Buttons.Button> all = new ArrayList<>();
            for (int left = reply.readInt(); left > 0; left--) {
                all.add(new Buttons.Button(reply.readString(), reply.readString(), reply.readString(), reply.readInt() == 1));
            }
            return all;
        } finally {
            reply.recycle();
        }
    }

    static void assign(Buttons.Button button, String target) throws RemoteException {
        call(ASSIGN, 0, button.id, button.name, target).recycle();
    }

    static void resetButtons() throws RemoteException {
        call(RESET, 0).recycle();
    }

    static void choose(boolean now) throws RemoteException {
        call(CHOOSE, now ? 1 : 0).recycle();
    }

    /** Its id, and what Android calls it. */
    static String[] last() throws RemoteException {
        Parcel reply = call(LAST, 0);
        try {
            return new String[]{reply.readString(), reply.readString()};
        } finally {
            reply.recycle();
        }
    }

    private static boolean yes(Parcel reply) {
        return number(reply) == 1;
    }

    private static int number(Parcel reply) {
        try {
            return reply.readInt();
        } finally {
            reply.recycle();
        }
    }

    private static Parcel call(int what, int number, String... texts) throws RemoteException {
        IBinder binder = daemon;
        if (binder == null) throw new RemoteException("no daemon");
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInt(number);
            for (String text : texts) data.writeString(text);
            if (!binder.transact(what, data, reply, 0)) throw new RemoteException("refused");
            reply.readException();
            return reply;
        } catch (RemoteException | RuntimeException e) {
            reply.recycle();
            throw e;
        } finally {
            data.recycle();
        }
    }
}
