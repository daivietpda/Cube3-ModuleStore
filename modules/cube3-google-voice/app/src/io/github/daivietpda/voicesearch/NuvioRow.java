package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.database.MatrixCursor;
import android.net.Uri;
import java.util.List;

/** Films and series from the public catalogue, opened in Nuvio Arc or else in the original Nuvio. */
final class NuvioRow extends Row {
    // Both claim nuvio:// links, so an intent must name the package.
    private static final String[] PACKAGES = {"com.nuvio.tv.test", "com.nuvio.tv"};

    NuvioRow() {
        super("nuvio", R.string.row_nuvio, "Nuvio");
    }

    private static PackageInfo nuvio(Context context) {
        for (String pkg : PACKAGES) {
            PackageInfo info = installed(context, pkg);
            if (info != null) return info;
        }
        return null;
    }

    /** Only Arc opens nuvio://search links. */
    private static boolean isArc(PackageInfo nuvio) {
        return nuvio.versionName != null && nuvio.versionName.contains("arc");
    }

    @Override
    String app(Context context) {
        PackageInfo nuvio = nuvio(context);
        return nuvio == null ? null : isArc(nuvio) ? "Nuvio Arc" : "Nuvio";
    }

    @Override
    String detail(Context context) {
        String app = app(context);
        return app == null ? context.getString(R.string.not_installed, "Nuvio")
                : context.getString(R.string.films_detail, app);
    }

    @Override
    void find(Context context, String words, int limit, MatrixCursor cards) {
        String title = Query.title(words);
        PackageInfo nuvio = nuvio(context);
        if (title.isEmpty() || nuvio == null || Query.isChannel(words)) return;

        List<Catalogue.Film> films = films(title, limit);
        String shorter = Query.withoutVerb(title);
        if (films.isEmpty() && !shorter.equals(title)) {
            title = shorter;
            films = films(title, limit);
        }

        // With the user's own addons.
        if (isArc(nuvio)) {
            addSearch(context, cards, "Arc", title, R.drawable.card_nuvio, "nuvio://search?q=" + Uri.encode(title));
        }
        for (Catalogue.Film film : films) {
            if (cards.getCount() >= limit) break;
            addFilm(context, cards, film, "nuvio://" + film.type + "/" + film.id);
        }
    }

    /**
     * The catalogue lists obscure films without any details, which Nuvio cannot open; none of
     * them has a poster.
     */
    private static List<Catalogue.Film> films(String title, int limit) {
        return Catalogue.search(title, limit, film -> true, film -> Catalogue.exists(film.poster, "HEAD"));
    }

    @Override
    boolean open(Context context, Uri link) {
        PackageInfo nuvio = nuvio(context);
        return nuvio != null && "nuvio".equals(link.getScheme())
                && start(context, new Intent(Intent.ACTION_VIEW, link).setPackage(nuvio.packageName));
    }
}
