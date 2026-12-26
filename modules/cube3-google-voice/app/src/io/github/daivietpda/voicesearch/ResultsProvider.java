package io.github.daivietpda.voicesearch;

import android.app.SearchManager;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;
import android.util.Log;
import java.util.List;

/**
 * Answers Google Voice Search, which asks every row that is on:
 * content://io.github.daivietpda.voicesearch/ROW/search_suggest_query/WORDS?limit=10
 */
public final class ResultsProvider extends ContentProvider {
    static final String TAG = "VoiceSearch";

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        MatrixCursor cards = new MatrixCursor(Row.COLUMNS);
        List<String> path = uri.getPathSegments();
        if (path.size() != 3 || !SearchManager.SUGGEST_URI_PATH_QUERY.equals(path.get(1))) return cards;
        Row row = Row.byPath(path.get(0));
        if (row == null || !row.isOn(getContext())) return cards;

        int limit = 10;
        try {
            limit = Integer.parseInt(uri.getQueryParameter(SearchManager.SUGGEST_PARAMETER_LIMIT));
        } catch (NumberFormatException e) {
            // Google always sends one; keep the default for others.
        }
        // What YouTube is to play is for no other row, and everything else is not for YouTube.
        if (Row.VIDEO.takes(getContext(), path.get(2)) != (row == Row.VIDEO)) return cards;
        Log.i(TAG, row.path + " asked");
        row.find(getContext(), path.get(2), limit, cards);
        Log.i(TAG, row.path + " answers with " + cards.getCount());
        return cards;
    }

    /**
     * The module reports: as root the opening sound's state, a channel it could not find or a dead
     * microphone, and from inside Google Voice Search whether that is recording.
     */
    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("google".equals(method) && WakeWordService.GOOGLE.equals(getCallingPackage())) {
            WakeWordService.googleListens("on".equals(arg));
            return null;
        }
        int uid = Binder.getCallingUid();
        if (uid != Process.ROOT_UID && uid != Process.SHELL_UID) throw new SecurityException("root only");
        if ("sound".equals(method)) Sound.report(arg);
        if ("missed".equals(method)) {
            Module.tell(getContext(), getContext().getString(R.string.missed, arg == null ? "TiviMate" : arg));
        }
        if ("muted".equals(method)) Module.tell(getContext(), getContext().getString(R.string.muted));
        return null;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return SearchManager.SUGGEST_MIME_TYPE;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
