package io.github.daivietpda.recentapps;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/** Which tasks are apps to the user, and how those are called and look. */
final class Apps {
    /** The Fire TV settings are a screen of the home screen's app, which is no app of its own. */
    private static final ComponentName SETTINGS =
            new ComponentName("com.amazon.tv.launcher", "com.amazon.tv.launcher.ui.MainSettingsActivity");
    private static final String STORE = "com.amazon.venezia";

    static final class App {
        final int task;
        final ComponentName activity;
        private final ResolveInfo launcher;

        private App(int task, ComponentName activity, ResolveInfo launcher) {
            this.task = task;
            this.activity = activity;
            this.launcher = launcher;
        }

        String label(Context context) {
            if (launcher == null) return context.getString(R.string.fire_tv_settings);
            return launcher.loadLabel(context.getPackageManager()).toString();
        }

        Drawable icon(Context context) {
            PackageManager packages = context.getPackageManager();
            if (launcher != null) return launcher.loadIcon(packages);
            return context.getDrawable(R.drawable.settings);
        }

        Drawable banner(Context context) {
            if (launcher == null) return null;
            PackageManager packages = context.getPackageManager();
            Drawable banner = launcher.activityInfo.loadBanner(packages);
            return banner != null ? banner : launcher.activityInfo.applicationInfo.loadBanner(packages);
        }

        /** Opens the app anew, for when its task is gone. */
        Intent launch() {
            ComponentName opens = launcher == null ? activity
                    : new ComponentName(launcher.activityInfo.packageName, launcher.activityInfo.name);
            return new Intent(Intent.ACTION_MAIN).setComponent(opens).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
    }

    private final Map<String, ResolveInfo> launchers = new HashMap<>();

    Apps(Context context) {
        // The apps for TVs win over the others, because they are the ones the home screen has.
        for (ResolveInfo info : query(context, Intent.CATEGORY_LAUNCHER)) {
            ApplicationInfo app = info.activityInfo.applicationInfo;
            // Fire OS has parts of its own that say they are apps but are on no home screen.
            boolean system = (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (!system || STORE.equals(app.packageName)) launchers.putIfAbsent(app.packageName, info);
        }
        Map<String, ResolveInfo> forTv = new HashMap<>();
        for (ResolveInfo info : query(context, Intent.CATEGORY_LEANBACK_LAUNCHER)) {
            forTv.putIfAbsent(info.activityInfo.packageName, info);
        }
        launchers.putAll(forTv);
    }

    private static Iterable<ResolveInfo> query(Context context, String category) {
        return context.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0);
    }

    /** Null when the task is nothing that the user would look for here. */
    App find(Link.Task task) {
        if (SETTINGS.equals(task.activity)) return new App(task.id, task.activity, null);
        ResolveInfo launcher = launchers.get(task.activity.getPackageName());
        if (launcher == null) return null;
        // The store also has the question whether to uninstall an app, which is a task as well.
        if (STORE.equals(task.activity.getPackageName()) && task.activity.getClassName().contains(".uninstall.")) return null;
        return new App(task.id, task.activity, launcher);
    }
}
