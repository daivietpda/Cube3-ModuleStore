package io.github.daivietpda.voicesearch;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ChangedPackages;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.util.TypedValue;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The apps that can be started, with the user's own first. */
final class AppList {
    static final class App {
        final String pkg;
        final String name;
        private final boolean system;
        private final int[] pictures;

        App(String pkg, String name, boolean system, int... pictures) {
            this.pkg = pkg;
            this.name = name;
            this.system = system;
            this.pictures = pictures;
        }
    }

    /** Within this time a screen is open, or the user hears that it is not. */
    static final int OPEN_MS = 5000;

    private static List<App> apps;
    private static Locale language;
    private static int sequence;

    private AppList() {}

    /** Read once, and again when an app was installed, removed, switched on or off. */
    static synchronized List<App> all(Context context) {
        PackageManager manager = context.getPackageManager();
        ChangedPackages changed = manager.getChangedPackages(sequence);
        if (changed != null) sequence = changed.getSequenceNumber();
        if (apps == null || changed != null || !Locale.getDefault().equals(language)) {
            language = Locale.getDefault();
            apps = Collections.unmodifiableList(read(manager));
        }
        return apps;
    }

    private static List<App> read(PackageManager manager) {
        Map<String, App> found = new LinkedHashMap<>();
        for (String category : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo screen : manager.queryIntentActivities(main, 0)) {
                ActivityInfo info = screen.activityInfo;
                if (found.containsKey(info.packageName)) continue;
                found.put(info.packageName, new App(info.packageName, screen.loadLabel(manager).toString().trim(),
                        (info.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0,
                        info.banner, info.applicationInfo.banner, info.icon, info.applicationInfo.icon));
            }
        }
        List<App> list = new ArrayList<>(found.values());
        sort(list);
        return list;
    }

    private static void sort(List<App> list) {
        final Collator order = Collator.getInstance();
        Collections.sort(list, new Comparator<App>() {
            @Override
            public int compare(App a, App b) {
                return a.system != b.system ? (a.system ? 1 : -1) : order.compare(a.name, b.name);
            }
        });
    }

    /** The app of this package, or null when it is not there. */
    static App of(Context context, String pkg) {
        for (App app : all(context)) if (app.pkg.equals(pkg)) return app;
        return null;
    }

    /**
     * The apps that have screens but no icon, most of them parts of Android. Takes a while: not
     * for the main thread.
     */
    static List<App> others(Context context) {
        PackageManager manager = context.getPackageManager();
        Set<String> shown = new HashSet<>();
        for (App app : all(context)) shown.add(app.pkg);
        List<App> list = new ArrayList<>();
        for (PackageInfo info : manager.getInstalledPackages(PackageManager.GET_ACTIVITIES)) {
            if (info.activities == null || shown.contains(info.packageName)) continue;
            list.add(new App(info.packageName, info.applicationInfo.loadLabel(manager).toString().trim(), false));
        }
        sort(list);
        return list;
    }

    /** The screens of an app, as its maker listed them. */
    static List<ActivityInfo> screens(Context context, String pkg) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(pkg, PackageManager.GET_ACTIVITIES);
            if (info.activities != null) return Arrays.asList(info.activities);
        } catch (PackageManager.NameNotFoundException e) {
            // Just removed.
        }
        return Collections.emptyList();
    }

    /** Opens the app as its icon does; null when it has none. */
    static Intent main(Context context, String pkg) {
        PackageManager manager = context.getPackageManager();
        Intent screen = manager.getLeanbackLaunchIntentForPackage(pkg);
        return screen != null ? screen : manager.getLaunchIntentForPackage(pkg);
    }

    /** Whether the app lets others open it. */
    static boolean isFree(Context context, String pkg) {
        Intent screen = main(context, pkg);
        ActivityInfo info = screen == null ? null : screen.resolveActivityInfo(context.getPackageManager(), 0);
        return info != null && info.exported && (info.permission == null
                || context.checkSelfPermission(info.permission) == PackageManager.PERMISSION_GRANTED);
    }

    /** The app of a target, see {@link #start}. */
    static String pkg(String target) {
        int end = target.indexOf('/');
        return end < 0 ? target : target.substring(0, end);
    }

    /** The name of a target for the user: "Netflix", or "Settings · Wi-Fi" for one screen; null when it is gone. */
    static String name(Context context, String target) {
        PackageManager manager = context.getPackageManager();
        ComponentName screen = ComponentName.unflattenFromString(target);
        try {
            String app = manager.getApplicationInfo(pkg(target), 0).loadLabel(manager).toString().trim();
            return screen == null ? app : app + " · " + name(context, manager.getActivityInfo(screen, 0), app);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** The name of a screen. Many only have the app's, and then the maker's own name says more. */
    static String name(Context context, ActivityInfo screen, String app) {
        String name = screen.loadLabel(context.getPackageManager()).toString().trim();
        return name.isEmpty() || name.equals(app) ? screen.name.substring(screen.name.lastIndexOf('.') + 1) : name;
    }

    /**
     * Opens a target: an app, "com.x", or one of its screens, "com.x/com.x.Screen". What Android
     * lets no other app open, the module opens. Only for what the user asked for.
     */
    static boolean start(Context context, String target) {
        ComponentName screen = ComponentName.unflattenFromString(target);
        Intent open = screen != null ? new Intent(Intent.ACTION_MAIN).setComponent(screen) : main(context, target);
        if (open == null) return false;
        try {
            context.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        } catch (SecurityException e) {
            return Module.askOrTell(context, "screen", open.getComponent().flattenToString(),
                    R.string.open_failed, OPEN_MS);
        }
    }

    /** A picture that Google can show: its banner or icon, unless that is a drawing, which only Android reads. */
    static String picture(Context context, App app) {
        try {
            Resources resources = context.getPackageManager().getResourcesForApplication(app.pkg);
            TypedValue file = new TypedValue();
            for (int id : app.pictures) {
                if (id == 0) continue;
                resources.getValue(id, file, true);
                if (file.string != null && !file.string.toString().endsWith(".xml")) {
                    return "android.resource://" + app.pkg + "/" + id;
                }
            }
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
            // Then it is the common picture.
        }
        return Row.picture(context, R.drawable.card_app);
    }
}
