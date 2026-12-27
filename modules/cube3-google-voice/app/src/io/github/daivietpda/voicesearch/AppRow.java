package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.database.MatrixCursor;
import android.net.Uri;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * Opens an app as soon as it was asked for, by its name ("mở netflix") or by a command of the
 * user's own. A name alone, or one that fits several apps, gives cards to choose from.
 */
final class AppRow extends Row {
    AppRow() {
        super("apps", R.string.row_apps, "Apps");
    }

    @Override
    String app(Context context) {
        return context.getString(label);
    }

    @Override
    String detail(Context context) {
        return context.getString(isOn(context) ? R.string.apps_on : R.string.apps_off);
    }

    /** The app that a command of the user's own opens, or null. */
    AppList.App commanded(Context context, String said) {
        return isOn(context) ? Commands.app(context, said) : null;
    }

    /** The one app that was asked for by its name, or null. */
    AppList.App named(Context context, String said) {
        String name = AppNames.opened(said);
        if (name.isEmpty() || !isOn(context)) return null;
        if (AppNames.fit("YouTube", name) == AppNames.SAME && VideoRow.hasBoth(context)) {
            return AppList.of(context, VideoRow.pkg(context));
        }
        List<AppList.App> apps = AppList.all(context);
        List<String> names = new ArrayList<>();
        for (AppList.App app : apps) names.add(app.name);
        int one = AppNames.one(names, name);
        return one < 0 ? null : apps.get(one);
    }

    @Override
    void find(Context context, String said, int limit, MatrixCursor cards) {
        AppList.App app = commanded(context, said);
        if (app == null) app = named(context, said);
        if (app != null) {
            if (Direct.again(said)) return;
            Log.i(ResultsProvider.TAG, app.pkg + (AppList.start(context, app.pkg) ? " opened" : " did not open"));
            return;
        }
        String name = AppNames.opened(said);
        for (int fit = AppNames.SAME; fit >= AppNames.SIMILAR; fit--) {
            for (AppList.App other : AppList.all(context)) {
                if (cards.getCount() < limit && AppNames.fit(other.name, name.isEmpty() ? said : name) == fit) {
                    addCard(cards, other.name, context.getString(R.string.app), AppList.picture(context, other),
                            "app://open/" + other.pkg);
                }
            }
        }
    }

    @Override
    boolean open(Context context, Uri link) {
        String pkg = link.getLastPathSegment();
        return "app".equals(link.getScheme()) && pkg != null && AppList.start(context, pkg);
    }
}
