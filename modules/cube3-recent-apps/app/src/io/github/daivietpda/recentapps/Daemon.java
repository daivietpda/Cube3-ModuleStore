package io.github.daivietpda.recentapps;

import android.app.ActivityManager;
import android.app.ContentProviderHolder;
import android.app.IActivityManager;
import android.app.TaskStackListener;
import android.content.ComponentName;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.service.dreams.IDreamManager;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Not a part of the running app: the module's service.sh starts this as root. It knows the recent
 * tasks, takes a picture of an app when the user is about to leave it, and opens and closes tasks
 * for the app.
 */
public final class Daemon {
    static final String TAG = "Cube3RecentApps";
    private static final String FOLDER = "/data/adb/cube3_recent_apps";
    private static final int USER = 0;
    private static final int MAX_TASKS = 50;
    private static final int IGNORE_UNAVAILABLE = 2;  // ActivityManager.RECENT_IGNORE_UNAVAILABLE
    private static final int UNLOCKED = 4;            // ActivityManager.FLAG_AND_UNLOCKED
    private static final int TYPE_HOME = 2;           // WindowConfiguration.ACTIVITY_TYPE_HOME

    // Scan codes of the keys that leave an app: from the key layouts of the Fire TV remotes.
    private static final int KEY_HOME = 102, KEY_BACK = 158, KEY_HOMEPAGE = 172, KEY_ALEXA = 217, KEY_SETTINGS = 249,
            KEY_LIVE_TV = 362, KEY_APP_1 = 744, KEY_RECENTS = 748;
    /** Back is mostly used inside an app, so not every press needs a picture. */
    private static final long BACK_PAUSE = 1500;
    private static final long UNLOCK_PAUSE = 5000;
    /** When no key was seen, an app has at least a picture from this long after it was opened. */
    private static final long[] SETTLED = {3000, 15000};

    private final IActivityManager activities = IActivityManager.Stub.asInterface(ServiceManager.getService("activity"));
    private Camera camera;
    private Handler photos;
    private Handler links;
    private long lastPicture;
    private volatile int uid = -1;

    public static void main(String[] args) throws Exception {
        String what = args.length == 0 ? "" : args[0];
        Looper.prepareMainLooper();
        Daemon daemon = new Daemon();
        switch (what) {
            case "serve":
                daemon.serve();
                Looper.loop();
                break;
            case "list":  // to look for faults
                daemon.print();
                break;
            case "look":
                look(args[1]);
                break;
            default:
                System.err.println("serve | list | look FILE");
                System.exit(2);
        }
        System.exit(0);
    }

    private void print() throws RemoteException {
        System.out.println("front " + front());
        for (ActivityManager.RecentTaskInfo task : recent()) {
            System.out.println(task.persistentId + " " + activity(task).flattenToShortString()
                    + (home(task.getClass(), task) ? " home" : "") + (task.id < 0 ? " stopped" : ""));
        }
    }

    private static void look(String file) throws IOException {
        long start = SystemClock.uptimeMillis();
        Bitmap picture = Camera.look();
        long seen = SystemClock.uptimeMillis();
        if (picture == null) {
            System.out.println("blank, " + (seen - start) + " ms");
            return;
        }
        byte[] jpeg = Camera.jpeg(picture);
        System.out.println(picture.getWidth() + "x" + picture.getHeight() + ", " + (seen - start) + " ms + "
                + (SystemClock.uptimeMillis() - seen) + " ms, " + jpeg.length + " bytes");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(jpeg);
        }
    }

    private void serve() throws RemoteException {
        // When Android's own process restarts, service.sh starts this again.
        activities.asBinder().linkToDeath(() -> System.exit(1), 0);
        Os.umask(0077);  // the pictures are for root only
        camera = new Camera(new File(FOLDER));
        photos = handler("photos");
        links = handler("links");
        activities.registerTaskStackListener(new TaskStackListener() {
            @Override
            public void onTaskCreated(int task, ComponentName activity) {
                if (activity != null && Link.PACKAGE.equals(activity.getPackageName())) sendLink();
                waitForPicture();
            }

            @Override
            public void onTaskMovedToFront(int task) {
                sendLinkWhenInFront();
                waitForPicture();
            }

            @Override
            public void onTaskRemoved(int task) {
                photos.post(Daemon.this::forgetPictures);
            }
        });
        photos.post(this::forgetPictures);
        photos.post(Daemon::warmUp);
        waitForPicture();
        Thread keys = new Thread(new Keys(this::onKeyDown), "keys");
        keys.setPriority(Thread.MAX_PRIORITY);
        keys.start();
        Log.i(TAG, "Ready");
    }

    private static Handler handler(String name) {
        HandlerThread thread = new HandlerThread(name, Process.THREAD_PRIORITY_DISPLAY);
        thread.start();
        return new Handler(thread.getLooper());
    }

    // Pictures

    private void onKeyDown(int code) {
        boolean leaves = code == KEY_HOME || code == KEY_HOMEPAGE || code == KEY_ALEXA || code == KEY_SETTINGS
                || code == KEY_LIVE_TV || code >= KEY_APP_1 && code <= KEY_RECENTS;
        if (leaves) photos.postAtFrontOfQueue(() -> takePicture(0));
        else if (code == KEY_BACK) photos.postAtFrontOfQueue(() -> takePicture(BACK_PAUSE));
    }

    /**
     * The first picture takes more than 100 ms and the others 10, but the next app is on the screen
     * 50 ms after the key.
     */
    private static void warmUp() {
        try {
            Bitmap picture = Camera.look();
            if (picture != null) Camera.jpeg(picture);
        } catch (RuntimeException e) {
            Log.w(TAG, "No picture", e);
        }
    }

    private void waitForPicture() {
        photos.removeCallbacksAndMessages(SETTLED);
        long opened = SystemClock.uptimeMillis();
        for (long delay : SETTLED) {
            photos.postAtTime(() -> {
                if (lastPicture < opened) takePicture(0);
            }, SETTLED, opened + delay);
        }
    }

    private void takePicture(long pause) {
        if (SystemClock.uptimeMillis() - lastPicture < pause) return;
        try {
            ActivityManager.RunningTaskInfo before = top();
            if (before == null || ours(before) || home(before.getClass(), before) || dreaming()) return;
            Bitmap screen = Camera.screen();
            ActivityManager.RunningTaskInfo after = top();
            // Another app may have come in between, and then this could be its picture.
            if (after == null || after.id != before.id) return;
            Bitmap picture = Camera.read(screen);
            if (picture == null) return;
            camera.save(before.id, before.baseActivity.getPackageName(), picture);
            lastPicture = SystemClock.uptimeMillis();
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "No picture", e);
        }
    }

    private static boolean dreaming() throws RemoteException {
        IDreamManager dreams = IDreamManager.Stub.asInterface(ServiceManager.getService("dreams"));
        return dreams != null && dreams.isDreaming();
    }

    private void forgetPictures() {
        try {
            // Soon after a restart Android says that there are no tasks: it cannot read them yet.
            if (!activities.isUserRunning(USER, UNLOCKED)) {
                photos.postDelayed(this::forgetPictures, UNLOCK_PAUSE);
                return;
            }
            Set<Integer> ids = new HashSet<>();
            for (ActivityManager.RecentTaskInfo task : recent()) ids.add(task.persistentId);
            camera.keepOnly(ids);
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "Cannot clean up", e);
        }
    }

    // Tasks

    private ActivityManager.RunningTaskInfo top() throws RemoteException {
        List<ActivityManager.RunningTaskInfo> tasks = activities.getTasks(1);
        return tasks.isEmpty() ? null : tasks.get(0);
    }

    /** The task that is on the screen, or was before our own app, or -1 for the home screen. */
    private int front() throws RemoteException {
        for (ActivityManager.RunningTaskInfo task : activities.getTasks(5)) {
            if (!ours(task)) return home(task.getClass(), task) ? -1 : task.id;
        }
        return -1;
    }

    private List<ActivityManager.RecentTaskInfo> recent() throws RemoteException {
        return activities.getRecentTasks(MAX_TASKS, IGNORE_UNAVAILABLE, USER).getList();
    }

    private static boolean ours(ActivityManager.RunningTaskInfo task) {
        return task.baseActivity != null && Link.PACKAGE.equals(task.baseActivity.getPackageName());
    }

    private static ComponentName activity(ActivityManager.RecentTaskInfo task) {
        return task.baseIntent.getComponent() != null ? task.baseIntent.getComponent() : task.origActivity;
    }

    /** Only the task itself knows this, and only in hidden fields. */
    private static boolean home(Class<?> type, Object task) {
        try {
            Object configuration = type.getField("configuration").get(task);
            Object window = Configuration.class.getField("windowConfiguration").get(configuration);
            return (Integer) window.getClass().getMethod("getActivityType").invoke(window) == TYPE_HOME;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    // The app

    private void sendLinkWhenInFront() {
        links.post(() -> {
            try {
                ActivityManager.RunningTaskInfo top = top();
                if (top != null && ours(top)) sendLink();
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "No link", e);
            }
        });
    }

    private void sendLink() {
        links.post(() -> {
            IBinder token = new Binder();
            try {
                ContentProviderHolder holder = activities.getContentProviderExternal(Link.PACKAGE, USER, token);
                if (holder == null || holder.provider == null) return;
                try {
                    Bundle extras = new Bundle();
                    extras.putBinder(LinkProvider.BINDER, service);
                    holder.provider.call("root", LinkProvider.METHOD, null, extras);
                } finally {
                    activities.removeContentProviderExternal(Link.PACKAGE, token);
                }
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "No link", e);
            }
        });
    }

    private final Binder service = new Binder() {
        @Override
        protected boolean onTransact(int what, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (what < Link.LIST || what > Link.CLOSE) return super.onTransact(what, data, reply, flags);
            // Only our app gets this binder, and another app cannot use it when it got it from there.
            if (Binder.getCallingUid() != uid()) return false;
            int id = data.readInt();
            switch (what) {
                case Link.LIST:
                    list(reply);
                    break;
                case Link.PICTURE:
                    ActivityManager.RecentTaskInfo task = find(id);
                    reply.writeNoException();
                    reply.writeByteArray(task == null ? null : camera.load(id, activity(task).getPackageName()));
                    break;
                case Link.OPEN:
                    boolean opened = false;
                    try {
                        opened = activities.startActivityFromRecents(id, null) >= 0;
                    } catch (RuntimeException e) {
                        Log.w(TAG, "Cannot open task " + id, e);
                    }
                    reply.writeNoException();
                    reply.writeInt(opened ? 1 : 0);
                    break;
                case Link.CLOSE:
                    boolean closed = activities.removeTask(id);
                    reply.writeNoException();
                    reply.writeInt(closed ? 1 : 0);
                    break;
            }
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

    private ActivityManager.RecentTaskInfo find(int id) throws RemoteException {
        for (ActivityManager.RecentTaskInfo task : recent()) if (task.persistentId == id) return task;
        return null;
    }

    private void list(Parcel reply) throws RemoteException {
        List<ActivityManager.RecentTaskInfo> tasks = recent();
        tasks.removeIf(task -> activity(task) == null || home(task.getClass(), task)
                || Link.PACKAGE.equals(activity(task).getPackageName()));
        reply.writeNoException();
        reply.writeInt(front());
        reply.writeInt(tasks.size());
        for (ActivityManager.RecentTaskInfo task : tasks) {
            reply.writeInt(task.persistentId);
            ComponentName.writeToParcel(activity(task), reply);
        }
    }
}
