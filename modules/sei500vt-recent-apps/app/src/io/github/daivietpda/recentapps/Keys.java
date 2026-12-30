package io.github.daivietpda.recentapps;

import android.os.FileObserver;
import android.os.Process;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;
import android.util.Log;

import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.TreeMap;

/**
 * Part of the daemon. Sees the keys of all remotes just before Android acts on them. It only looks:
 * every key still does what it does.
 */
final class Keys implements Runnable {
    interface Listener {
        /**
         * @param button see {@link Buttons}
         * @param name what the key means, without KEYCODE_ in front, or "" when it means nothing
         */
        void onKey(String button, String name, boolean down);
    }

    private static final String FOLDER = "/dev/input";
    /** struct input_event starts with the time, which is two longs. */
    private static final int TIME_SIZE = Process.is64Bit() ? 16 : 8;
    private static final int EVENT_SIZE = TIME_SIZE + 8;
    private static final int EV_SYN = 0, EV_KEY = 1, EV_MSC = 4, MSC_SCAN = 4;
    private static final int UP = 0, DOWN = 1;

    private static final class Remote {
        final FileDescriptor file;
        final Layout layout;
        int usage;

        Remote(FileDescriptor file, Layout layout) {
            this.file = file;
            this.layout = layout;
        }
    }

    private final Listener listener;
    private final Map<String, Remote> devices = new TreeMap<>();
    private FileDescriptor wakeRead, wakeWrite;
    private FileObserver observer;

    Keys(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void run() {
        try {
            FileDescriptor[] pipe = Os.pipe();
            wakeRead = pipe[0];
            wakeWrite = pipe[1];
            // A remote that sleeps loses its device and gets a new one when a key is pressed.
            observer = new FileObserver(FOLDER, FileObserver.CREATE) {
                @Override
                public void onEvent(int event, String name) {
                    try {
                        Os.write(wakeWrite, new byte[1], 0, 1);
                    } catch (ErrnoException | IOException e) {
                        Log.w(Daemon.TAG, "Cannot look for a new remote: " + e.getMessage());
                    }
                }
            };
            observer.startWatching();
            openAll();
            while (true) read();
        } catch (ErrnoException | IOException e) {
            Log.e(Daemon.TAG, "Cannot read the remote", e);
        }
    }

    private void openAll() {
        String[] names = new File(FOLDER).list();
        if (names == null) return;
        for (String name : names) {
            if (!name.startsWith("event") || devices.containsKey(name)) continue;
            try {
                FileDescriptor file = Os.open(FOLDER + "/" + name,
                        OsConstants.O_RDONLY | OsConstants.O_NONBLOCK | OsConstants.O_CLOEXEC, 0);
                devices.put(name, new Remote(file, Layout.of(name)));
            } catch (ErrnoException e) {
                Log.w(Daemon.TAG, "Cannot open " + name + ": " + e.getMessage());
            }
        }
    }

    private void read() throws ErrnoException, IOException {
        String[] names = devices.keySet().toArray(new String[0]);
        StructPollfd[] polls = new StructPollfd[names.length + 1];
        for (int i = 0; i < polls.length; i++) {
            polls[i] = new StructPollfd();
            polls[i].fd = i < names.length ? devices.get(names[i]).file : wakeRead;
            polls[i].events = (short) OsConstants.POLLIN;
        }
        try {
            Os.poll(polls, -1);
        } catch (ErrnoException e) {
            if (e.errno == OsConstants.EINTR) return;
            throw e;
        }
        byte[] buffer = new byte[EVENT_SIZE * 64];
        for (int i = 0; i < names.length; i++) {
            if (polls[i].revents == 0) continue;
            int got;
            try {
                got = Os.read(polls[i].fd, buffer, 0, buffer.length);
            } catch (ErrnoException e) {
                if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) continue;
                got = -1;
            }
            if (got <= 0) {
                Os.close(devices.remove(names[i]).file);
                continue;
            }
            ByteBuffer events = ByteBuffer.wrap(buffer, 0, got).order(ByteOrder.nativeOrder());
            for (int at = 0; at + EVENT_SIZE <= got; at += EVENT_SIZE) {
                onEvent(devices.get(names[i]), events.getShort(at + TIME_SIZE),
                        events.getShort(at + TIME_SIZE + 2) & 0xffff, events.getInt(at + TIME_SIZE + 4));
            }
        }
        if (polls[names.length].revents != 0) {
            Os.read(wakeRead, buffer, 0, buffer.length);
            openAll();
        }
    }

    /** A remote first says what it calls the key itself, then the key, and then that this was all. */
    private void onEvent(Remote remote, int type, int code, int value) {
        if (type == EV_MSC && code == MSC_SCAN) remote.usage = value;
        else if (type == EV_SYN) remote.usage = 0;
        else if (type == EV_KEY && (value == DOWN || value == UP)) {
            listener.onKey(Buttons.id(remote.layout.remote, code, remote.usage), remote.layout.name(code, remote.usage), value == DOWN);
        }
    }
}
