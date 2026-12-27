package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ChangedPackages;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.util.TypedValue;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        final Collator order = Collator.getInstance();
        Collections.sort(list, new Comparator<App>() {
            @Override
            public int compare(App a, App b) {
                return a.system != b.system ? (a.system ? 1 : -1) : order.compare(a.name, b.name);
            }
        });
        return list;
    }

    /** The app of this package, or null when it is not there. */
    static App of(Context context, String pkg) {
        for (App app : all(context)) if (app.pkg.equals(pkg)) return app;
        return null;
    }

    static boolean start(Context context, String pkg) {
        PackageManager manager = context.getPackageManager();
        Intent screen = manager.getLeanbackLaunchIntentForPackage(pkg);
        if (screen == null) screen = manager.getLaunchIntentForPackage(pkg);
        return screen != null && Row.start(context, screen);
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
