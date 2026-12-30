package io.github.daivietpda.hwmonitor;

import android.app.ContentProviderHolder;
import android.app.IActivityManager;
import android.app.TaskStackListener;
import android.content.ComponentName;
import android.content.IContentProvider;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.IPowerManager;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;

/**
 * Not a part of the running app: the module's service.sh starts this as root. It reads the hardware
 * and the Menu button of the remote, and tells the app what to show. While the window is hidden, the
 * app need not run.
 */
public final class Daemon {
    static final String TAG = "Cube3HwMonitor";
    private static final int USER = 0;
    private static final long TICK = 1000;
    private static final long ASLEEP = 5000;
    private static final long NO_APP = 5000;
    /** Scan codes of Menu: from the key layouts of the Fire TV remotes. */
    private static final int KEY_COMPOSE = 127, KEY_MENU = 139;

    private final IActivityManager activities = IActivityManager.Stub.asInterface(ServiceManager.getService("activity"));
    private final IBinder token = new Binder();
    private final Sensors sensors;
    private final Presses presses = new Presses();
    private final Settled display = new Settled(), audio = new Settled();
    private Handler work;
    private volatile int uid = -1;

    // Only for the work thread.
    /** While this is held, Android keeps the app running. */
    private IContentProvider app;
    private boolean shown, tellsDisplay, tellsAudio;
    private int items;
    private long messageTime;
    private long messageEnd;

    private Daemon(String root) {
        sensors = new Sensors(root, activities);
    }

    public static void main(String[] args) throws Exception {
        String what = args.length == 0 ? "" : args[0];
        Daemon daemon = new Daemon(args.length < 2 ? "" : args[1]);
        switch (what) {
            case "serve":
                Looper.prepareMainLooper();
                daemon.serve();
                Looper.loop();
                break;
            case "read":  // to look for faults
                daemon.sensors.read(Item.ALL);
                Thread.sleep(TICK);
                long start = SystemClock.uptimeMillis();
                Bundle values = daemon.sensors.read(Item.ALL);
                long end = SystemClock.uptimeMillis();
                for (String name : values.keySet()) {
                    Object value = values.get(name);
                    System.out.println(name + " = " + (value instanceof int[] ? Reading.frequency((int[]) value) : value));
                }
                System.out.println("in " + (end - start) + " ms");
                break;
            default:
                System.err.println("serve | read");
                System.exit(2);
        }
        System.exit(0);
    }

    private void serve() throws RemoteException {
        // When Android's own process restarts, service.sh starts this again.
        activities.asBinder().linkToDeath(() -> System.exit(1), 0);
        HandlerThread thread = new HandlerThread("work");
        thread.start();
        work = new Handler(thread.getLooper());
        activities.registerTaskStackListener(new TaskStackListener() {
            @Override
            public void onTaskCreated(int task, ComponentName activity) {
                // The settings were opened: the app may be a new process that does not know the daemon.
                if (activity != null && Link.PACKAGE.equals(activity.getPackageName())) work.post(Daemon.this::link);
            }
        });
        work.post(this::link);
        new Thread(new Keys(this::onKeyDown), "keys").start();
        Log.i(TAG, "Ready");
    }

    // The app

    /** Gives the app the way to talk back, and gets the settings from it. */
    private void link() {
        work.removeCallbacks(link);
        Bundle extras = new Bundle();
        extras.putBinder(LinkProvider.BINDER, service);
        Bundle state = call(LinkProvider.LINK, extras);
        if (state == null) work.postDelayed(link, NO_APP);  // soon after a restart Android does not start it yet
        else use(state);
    }

    private final Runnable link = this::link;

    private Bundle call(String method, Bundle extras) {
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                if (app == null) {
                    ContentProviderHolder holder = activities.getContentProviderExternal(Link.PACKAGE, USER, token);
                    if (holder == null || holder.provider == null) return null;
                    app = holder.provider;
                }
                return app.call("root", method, null, extras);
            } catch (RemoteException | RuntimeException e) {
                // The app has stopped, for one because it was updated. A second try starts it.
                Log.w(TAG, "No answer to " + method + ": " + e);
                release();
            }
        }
        return null;
    }

    private void release() {
        if (app == null) return;
        app = null;
        try {
            activities.removeContentProviderExternal(Link.PACKAGE, token);
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "Cannot let go of the app: " + e);
        }
    }

    private void releaseIfIdle() {
        if (!shown && SystemClock.uptimeMillis() >= messageEnd) release();
    }

    private void use(Bundle state) {
        shown = state.getBoolean(Link.SHOWN);
        items = state.getInt(Link.ITEMS);
        tellsDisplay = state.getBoolean(Link.TELLS_DISPLAY);
        tellsAudio = state.getBoolean(Link.TELLS_AUDIO);
        messageTime = state.getInt(Link.MESSAGE_TIME) * 1000L;
        work.removeCallbacks(tick);
        if (shown || tellsDisplay || tellsAudio) work.post(tick);
        releaseIfIdle();
    }

    private final Binder service = new Binder() {
        @Override
        protected boolean onTransact(int what, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (what != Link.CHANGED && what != Link.MESSAGE) return super.onTransact(what, data, reply, flags);
            // Only our app gets this binder, and another app cannot use it when it got it from there.
            if (Binder.getCallingUid() != uid()) return false;
            Bundle state = data.readBundle(Daemon.class.getClassLoader());
            work.post(() -> {
                if (state != null) use(state);
                if (what == Link.MESSAGE) tell();
            });
            return true;
        }
    };

    /** Our app's own user, who owns its folder. */
    private int uid() {
        try {
            if (uid < 0) uid = Os.stat("/data/user/" + USER + "/" + Link.PACKAGE).st_uid;
        } catch (ErrnoException e) {
            Log.w(TAG, "No app", e);
        }
        return uid;
    }

    // Every second

    private final Runnable tick = this::tick;

    private void tick() {
        long start = SystemClock.uptimeMillis();
        if (!awake()) {
            work.postDelayed(tick, ASLEEP);
            return;
        }
        boolean tells = tellsDisplay || tellsAudio;
        Bundle values = sensors.read((shown ? items : 0) | (tells ? Item.HDMI : 0));
        if (shown && call(LinkProvider.VALUES, values) == null) {
            release();
            link();
            return;
        }
        // Without a TV there is no mode, and that is no change to tell of.
        boolean changed = false;
        if (tells && values.containsKey(Sensors.RESOLUTION)) {
            changed = display.changed(values.getString(Sensors.RESOLUTION) + values.getDouble(Sensors.RATE)
                    + values.getString(Sensors.COLOR)) && tellsDisplay;
            // The same kind after a silence is no change either.
            if (values.containsKey(Sensors.AUDIO)) changed |= audio.changed(values.getString(Sensors.AUDIO)) && tellsAudio;
        }
        if (changed) tell(values);
        work.postAtTime(tick, Math.max(start + TICK, SystemClock.uptimeMillis() + TICK / 2));
    }

    private static boolean awake() {
        try {
            IPowerManager power = IPowerManager.Stub.asInterface(ServiceManager.getService("power"));
            return power == null || power.isInteractive();
        } catch (RemoteException e) {
            return true;
        }
    }

    // The message with the display mode and the sound

    private void tell() {
        tell(sensors.read(Item.HDMI));
    }

    private void tell(Bundle values) {
        if (call(LinkProvider.MESSAGE, values) == null) return;
        long left = messageTime + TICK;
        messageEnd = SystemClock.uptimeMillis() + left;
        work.postDelayed(this::releaseIfIdle, left);
    }

    // The Menu button

    private void onKeyDown(int code) {
        long now = SystemClock.uptimeMillis();
        work.post(() -> {
            if (code != KEY_MENU && code != KEY_COMPOSE) {
                presses.stop();
                return;
            }
            int count = presses.press(now);
            if (count == 2) {
                work.postDelayed(() -> {
                    if (!presses.twice(SystemClock.uptimeMillis())) return;
                    presses.stop();
                    tell();
                }, Presses.PAUSE + 20);
            } else if (count == 3) {
                Bundle state = call(LinkProvider.TOGGLE, null);
                if (state != null) use(state);
            }
        });
    }
}
