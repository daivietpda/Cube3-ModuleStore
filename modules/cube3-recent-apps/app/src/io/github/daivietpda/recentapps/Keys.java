package io.github.daivietpda.recentapps;

import android.os.FileObserver;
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
 * Part of the daemon. Sees the keys of all remotes when they go down, which is just before Fire OS
 * acts on them. It only looks: every key still does what it does.
 */
final class Keys implements Runnable {
    interface Listener {
        void onKeyDown(int code);
    }

    private static final String FOLDER = "/dev/input";
    private static final int EVENT_SIZE = 16;  // struct input_event of a 32-bit program
    private static final int EV_KEY = 1;

    private final Listener listener;
    private final Map<String, FileDescriptor> devices = new TreeMap<>();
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
                devices.put(name, Os.open(FOLDER + "/" + name,
                        OsConstants.O_RDONLY | OsConstants.O_NONBLOCK | OsConstants.O_CLOEXEC, 0));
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
            polls[i].fd = i < names.length ? devices.get(names[i]) : wakeRead;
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
                Os.close(devices.remove(names[i]));
                continue;
            }
            ByteBuffer events = ByteBuffer.wrap(buffer, 0, got).order(ByteOrder.nativeOrder());
            for (int at = 0; at + EVENT_SIZE <= got; at += EVENT_SIZE) {
                if (events.getShort(at + 8) == EV_KEY && events.getInt(at + 12) == 1) {
                    listener.onKeyDown(events.getShort(at + 10) & 0xffff);
                }
            }
        }
        if (polls[names.length].revents != 0) {
            Os.read(wakeRead, buffer, 0, buffer.length);
            openAll();
        }
    }
}
