package io.github.daivietpda.recentapps;

import android.app.ActivityManager;
import android.app.ContentProviderHolder;
import android.app.IActivityManager;
import android.app.TaskStackListener;
import android.content.AttributionSource;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.IPackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.IPowerManager;
import android.os.Looper;
import android.os.Parcel;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.dreams.IDreamManager;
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
 * tasks, takes a picture of an app when the user is about to leave it, opens and closes tasks for
 * the app, and opens the app itself when the user asks for it with the remote.
 */
public final class Daemon {
    static final String TAG = "RecentApps";
    private static final String FOLDER = "/data/adb/dv8535_recent_apps";
    private static final int USER = 0;
    private static final int MAX_TASKS = 50;
    private static final int IGNORE_UNAVAILABLE = 2;  // ActivityManager.RECENT_IGNORE_UNAVAILABLE
    private static final int UNLOCKED = 4;            // ActivityManager.FLAG_AND_UNLOCKED
    private static final int TYPE_HOME = 2;           // WindowConfiguration.ACTIVITY_TYPE_HOME

    /** Back and the like are mostly used inside an app, so not every press needs a picture. */
    private static final long KEY_PAUSE = 1500;
    private static final long UNLOCK_PAUSE = 5000;
    /** When no key was seen, an app has at least a picture from this long after it was opened. */
    private static final long[] SETTLED = {3000, 15000};
    /** The home screen may be late, and then it is in front of the window. */
    private static final long LATE = 400;
    /** Time for the picture of the app that is on the screen. */
    private static final int AFTER_BUTTON = 40;
    private static final long CHOOSING = 11000;
    private static final String STORE = "com.android.vending";

    private final IActivityManager activities = IActivityManager.Stub.asInterface(ServiceManager.getService("activity"));
    private final IPowerManager power = IPowerManager.Stub.asInterface(ServiceManager.getService("power"));
    private final Runnable openAgain = this::openAgain;
    private Camera camera;
    private Opener opener;
    private Buttons buttons;
    private volatile String lastButton = "", lastName = "";
    private volatile long choosing;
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
            case "keys":
                new Keys((button, name, down) -> System.out.println(button + " " + name + (down ? " down" : " up"))).run();
                break;
            default:
                System.err.println("serve | list | look FILE | keys");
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
        camera = new Camera(new File(FOLDER, "pictures"));
        opener = new Opener(new File(FOLDER, "buttons"));
        buttons = new Buttons(new File(FOLDER, "apps"), opener.button);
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
        Thread keys = new Thread(new Keys(this::onKey), "keys");
        keys.setPriority(Thread.MAX_PRIORITY);
        keys.start();
        Log.i(TAG, "Ready");
    }

    private static Handler handler(String name) {
        HandlerThread thread = new HandlerThread(name, Process.THREAD_PRIORITY_DISPLAY);
        thread.start();
        return new Handler(thread.getLooper());
    }

    private void onKey(String button, String name, boolean down) {
        links.removeCallbacks(openAgain);
        if (down) {
            lastName = name;
            lastButton = button;
        }
        int delay = opener.onKey(name, down);
        // The user is choosing a button in the settings.
        if (SystemClock.uptimeMillis() < choosing) return;
        String target = down ? buttons.target(button) : Buttons.NOTHING;
        // Some remotes have a button for the window, but Android does nothing with it on a TV.
        if (down && target.isEmpty() && name.equals("APP_SWITCH")) target = Buttons.RECENTS;
        boolean opens = !target.isEmpty();
        if (opens || down && !Layout.stays(name)) {
            long pause = opens || name.equals("HOME") ? 0 : KEY_PAUSE;
            photos.postAtFrontOfQueue(() -> takePicture(pause));
        }
        if (opens) {
            String wanted = target;
            links.postDelayed(() -> open(wanted), AFTER_BUTTON);
        } else if (delay != Opener.NEVER) {
            links.postDelayed(this::open, delay);
            links.postDelayed(openAgain, delay + LATE);
        }
    }

    /** @param target see {@link Buttons} */
    private void open(String target) {
        if (target.equals(Buttons.RECENTS)) {
            open();
            return;
        }
        try {
            if (!power.isInteractive()) return;
            if (target.equals(Buttons.SETTINGS)) {
                start(new Intent(Settings.ACTION_SETTINGS));
                return;
            }
            ComponentName activity = ComponentName.unflattenFromString(target);
            String app = activity == null ? target : activity.getPackageName();
            // The user's choice, or after an update of the app whatever it opens with now, or its page in the store.
            if (activity != null && start(new Intent(Intent.ACTION_MAIN).setComponent(activity))) return;
            if (startApp(app, Intent.CATEGORY_LEANBACK_LAUNCHER) || startApp(app, Intent.CATEGORY_LAUNCHER)) return;
            start(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + app)).setPackage(STORE));
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "Cannot open " + target, e);
        }
    }

    /** Android itself would only find the apps that also say they are for the category DEFAULT, and many do not. */
    private boolean startApp(String app, String category) throws RemoteException {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(app);
        List<ResolveInfo> found = packages().queryIntentActivities(intent, null, 0, USER).getList();
        if (found.isEmpty()) return false;
        ActivityInfo activity = found.get(0).activityInfo;
        return start(intent.setPackage(null).setClassName(activity.packageName, activity.name));
    }

    private static IPackageManager packages() {
        return IPackageManager.Stub.asInterface(ServiceManager.getService("package"));
    }

    private boolean start(Intent intent) throws RemoteException {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        // Less than 0 is an error, such as no such activity.
        return activities.startActivity(null, "com.android.shell", intent, null, null, null, 0, 0, null, null) >= 0;
    }

    private void open() {
        try {
            if (!power.isInteractive()) return;
            Intent window = new Intent(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .setClassName(Link.PACKAGE, Link.PACKAGE + ".RecentsActivity");
            activities.startActivity(null, "com.android.shell", window, null, null, null, 0, 0, null, null);
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "Cannot open the window", e);
        }
    }

    private void openAgain() {
        try {
            ActivityManager.RunningTaskInfo top = top();
            if (top != null && home(top.getClass(), top)) open();
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, "Cannot look at the window", e);
        }
    }

    // Pictures

    /**
     * The first picture takes more than 100 ms and the others 10, but the next app is on the screen
     * 50 ms after the key.
     */
    private static void warmUp() {
        try {
            Bitmap picture = Camera.look();
            if (picture == null) return;
            Camera.jpeg(picture);
            picture.recycle();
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
            if (after == null || after.id != before.id) {
                if (screen != null) screen.recycle();
                return;
            }
            Bitmap picture = Camera.read(screen);
            if (picture == null) return;
            camera.save(before.id, before.baseActivity.getPackageName(), picture);
            picture.recycle();  // almost 1 MB, which would stay for a long time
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
                boolean ten = Build.VERSION.SDK_INT >= 29;
                ContentProviderHolder holder = ten ? activities.getContentProviderExternal(Link.PACKAGE, USER, token, TAG)
                        : activities.getContentProviderExternal(Link.PACKAGE, USER, token);
                if (holder == null || holder.provider == null) return;
                try {
                    Bundle extras = new Bundle();
                    extras.putBinder(LinkProvider.BINDER, service);
                    if (Build.VERSION.SDK_INT >= 31) {
                        holder.provider.call(new AttributionSource(Process.myUid(), "root", null), Link.PACKAGE, LinkProvider.METHOD, null, extras);
                    } else if (ten) holder.provider.call("root", Link.PACKAGE, LinkProvider.METHOD, null, extras);
                    else holder.provider.call("root", LinkProvider.METHOD, null, extras);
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
            if (what < Link.LIST || what > Link.RESET) return super.onTransact(what, data, reply, flags);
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
                case Link.HOME:
                    int value = opener.setting(id);
                    reply.writeNoException();
                    reply.writeInt(value);
                    break;
                case Link.BUTTONS:
                    List<Buttons.Button> all = buttons.all();
                    reply.writeNoException();
                    reply.writeInt(all.size());
                    for (Buttons.Button button : all) {
                        reply.writeString(button.id);
                        reply.writeString(button.name);
                        reply.writeString(button.target);
                        reply.writeInt(button.own ? 1 : 0);
                    }
                    break;
                case Link.ASSIGN:
                case Link.RESET:
                    try {
                        if (what == Link.RESET) buttons.reset();
                        else buttons.set(data.readString(), data.readString(), data.readString());
                    } catch (IOException e) {
                        Log.w(TAG, "Cannot save the buttons", e);
                    }
                    reply.writeNoException();
                    break;
                case Link.CHOOSE:
                    choosing = id == 0 ? 0 : SystemClock.uptimeMillis() + CHOOSING;
                    reply.writeNoException();
                    break;
                case Link.LAST:
                    reply.writeNoException();
                    reply.writeString(lastButton);
                    reply.writeString(lastName);
                    break;
            }
            return true;
        }
    };

    /** The user that Android made for our app. */
    private int uid() throws RemoteException {
        if (uid < 0) {
            uid = packages().getPackageUid(Link.PACKAGE, 0, USER);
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
