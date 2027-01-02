package io.github.daivietpda.recentapps;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.provider.Settings;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Which tasks are apps to the user, and how those are called and look. */
final class Apps {
    private static final String STORE = "com.android.vending";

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
            return launcher.loadLabel(context.getPackageManager()).toString();
        }

        Drawable icon(Context context) {
            return launcher.loadIcon(context.getPackageManager());
        }

        Drawable banner(Context context) {
            PackageManager packages = context.getPackageManager();
            Drawable banner = launcher.activityInfo.loadBanner(packages);
            return banner != null ? banner : launcher.activityInfo.applicationInfo.loadBanner(packages);
        }

        /** Opens the app anew, for when its task is gone. */
        Intent launch() {
            return new Intent(Intent.ACTION_MAIN)
                    .setComponent(new ComponentName(launcher.activityInfo.packageName, launcher.activityInfo.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
    }

    private final Map<String, ResolveInfo> launchers = new HashMap<>();
    private final ResolveInfo settings;

    Apps(Context context) {
        // The apps for TVs win over the others, because they are the ones the home screen has.
        for (ResolveInfo info : query(context, Intent.CATEGORY_LEANBACK_LAUNCHER)) add(info);
        for (ResolveInfo info : query(context, Intent.CATEGORY_LAUNCHER)) {
            // The box has parts of its own that say they are apps but are on no home screen.
            if ((info.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0) add(info);
        }
        // The settings are on the home screen as well, but not as an app.
        settings = context.getPackageManager().resolveActivity(new Intent(Settings.ACTION_SETTINGS), 0);
        if (settings != null) add(settings);
    }

    /** An app that a button of the remote can open. */
    static final class Choice {
        final String target, label;

        private Choice(String target, String label) {
            this.target = target;
            this.label = label;
        }
    }

    /** All apps that the home screen has, by name. */
    List<Choice> choices(Context context) {
        List<Choice> choices = new ArrayList<>();
        for (ResolveInfo info : launchers.values()) {
            if (info == settings || info.activityInfo.packageName.equals(Link.PACKAGE)) continue;
            choices.add(new Choice(new ComponentName(info.activityInfo.packageName, info.activityInfo.name).flattenToString(),
                    info.loadLabel(context.getPackageManager()).toString()));
        }
        Collator order = Collator.getInstance();
        choices.sort((one, other) -> order.compare(one.label, other.label));
        return choices;
    }

    private void add(ResolveInfo info) {
        launchers.putIfAbsent(info.activityInfo.packageName, info);
    }

    private static Iterable<ResolveInfo> query(Context context, String category) {
        return context.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0);
    }

    /** Null when the task is nothing that the user would look for here. */
    App find(Link.Task task) {
        ResolveInfo launcher = launchers.get(task.activity.getPackageName());
        if (launcher == null) return null;
        // The store also has the warnings of Play Protect, and each is a task as well.
        if (STORE.equals(task.activity.getPackageName()) && task.activity.getClassName().contains(".protectdialogs.")) return null;
        return new App(task.id, task.activity, launcher);
    }
}
