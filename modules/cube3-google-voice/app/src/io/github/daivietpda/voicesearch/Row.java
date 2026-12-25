package io.github.daivietpda.voicesearch;

import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.MatrixCursor;
import android.net.Uri;

/** One row of results in Google Voice Search, for one app that has no search of its own. */
abstract class Row {
    static final Row[] ALL = {new NuvioRow(), new NetflixRow()};

    static final String[] COLUMNS = {
        "_id",
        SearchManager.SUGGEST_COLUMN_TEXT_1,
        SearchManager.SUGGEST_COLUMN_TEXT_2,
        SearchManager.SUGGEST_COLUMN_RESULT_CARD_IMAGE,
        SearchManager.SUGGEST_COLUMN_INTENT_ACTION,
        SearchManager.SUGGEST_COLUMN_INTENT_DATA,
    };

    /** searchSuggestPath in its xml/row_*.xml. */
    final String path;
    final int label;
    private final String alias;

    Row(String path, int label, String alias) {
        this.path = path;
        this.label = label;
        this.alias = alias;
    }

    /** Name of the installed app that opens the results, or null when there is none. */
    abstract String app(Context context);

    /** What the row shows and where it opens, for the settings. */
    abstract String detail(Context context);

    /** Adds at most limit cards for these words. Runs in the background and may use the network. */
    abstract void find(Context context, String words, int limit, MatrixCursor cards);

    /** Opens a chosen card's link, or null when the app is gone. */
    abstract Intent open(Context context, Uri link);

    /** The installed and enabled app, or null. */
    static PackageInfo installed(Context context, String pkg) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(pkg, 0);
            return info.applicationInfo.enabled ? info : null;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private ComponentName component(Context context) {
        return new ComponentName(context.getPackageName(), Row.class.getPackage().getName() + ".row." + alias);
    }

    boolean isOn(Context context) {
        return context.getPackageManager().getComponentEnabledSetting(component(context))
                != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
    }

    /** Google hears about it from Android and stops, or starts, asking this row. */
    void turn(Context context, boolean on) {
        context.getPackageManager().setComponentEnabledSetting(component(context),
                on ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }

    static Row byPath(String path) {
        for (Row row : ALL) if (row.path.equals(path)) return row;
        return null;
    }

    /** The row whose alias Google opened. */
    static Row byComponent(Context context, ComponentName component) {
        for (Row row : ALL) if (row.component(context).equals(component)) return row;
        return null;
    }

    /** The first card of a row: a search in the app itself. */
    static void addSearch(Context context, MatrixCursor cards, String app, String title, int image, String link) {
        add(cards, context.getString(R.string.search_in, app), title,
                "android.resource://" + context.getPackageName() + "/" + image, link);
    }

    static void addFilm(Context context, MatrixCursor cards, Catalogue.Film film, String link) {
        String type = context.getString("movie".equals(film.type) ? R.string.movie : R.string.series);
        add(cards, film.name, film.year.isEmpty() ? type : film.year + " · " + type, film.poster, link);
    }

    private static void add(MatrixCursor cards, String title, String line, String image, String link) {
        cards.addRow(new Object[] {cards.getCount(), title, line, image, Intent.ACTION_VIEW, link});
    }
}
