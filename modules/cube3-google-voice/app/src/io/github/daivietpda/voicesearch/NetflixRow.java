package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.database.MatrixCursor;
import android.net.Uri;
import java.util.List;

/** Films and series that Netflix has in the user's country. */
final class NetflixRow extends Row {
    private static final String PACKAGE = "com.netflix.ninja";
    private static final String TITLE = "https://www.netflix.com/title/";

    NetflixRow() {
        super("netflix", R.string.row_netflix, "Netflix");
    }

    @Override
    String app(Context context) {
        return installed(context, PACKAGE) == null ? null : "Netflix";
    }

    @Override
    String detail(Context context) {
        return context.getString(app(context) == null ? R.string.not_installed : R.string.films_detail, "Netflix");
    }

    @Override
    void find(Context context, String words, int limit, MatrixCursor cards) {
        String title = Query.title(words);
        if (title.isEmpty() || app(context) == null || Query.isChannel(words)) return;
        NetflixIds ids = NetflixIds.get(context);
        List<Catalogue.Film> films = films(ids, title, limit);
        String shorter = Query.withoutVerb(title);
        if (films.isEmpty() && !shorter.equals(title)) films = films(ids, shorter, limit);
        for (Catalogue.Film film : films) addFilm(context, cards, film, TITLE + ids.of(film.id));
    }

    /** Netflix's site answers "not found" for a film it does not have in this country. */
    private static List<Catalogue.Film> films(NetflixIds ids, String title, int limit) {
        return Catalogue.search(title, limit, film -> film.related && ids.of(film.id) != 0,
                film -> Catalogue.exists(TITLE + ids.of(film.id), "GET"));
    }

    @Override
    boolean open(Context context, Uri link) {
        // Netflix wants to know who opens it; 30 is what Android TV sends.
        return app(context) != null && link.toString().startsWith(TITLE)
                && start(context, new Intent(Intent.ACTION_VIEW, link)
                        .setClassName(PACKAGE, PACKAGE + ".MainActivity")
                        .putExtra("source", "30"));
    }
}
