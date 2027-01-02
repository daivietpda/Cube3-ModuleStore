package io.github.daivietpda.voicesearch;

import android.app.SearchManager;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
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
    private static final String GOOGLE = "com.google.android.katniss";

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        MatrixCursor cards = new MatrixCursor(Row.COLUMNS);
        try {
            if (GOOGLE.equals(getCallingPackage()) || isRoot()) find(uri, cards);
        } catch (RuntimeException e) {
            // Google never again asks an app that lets an error out, see unblock.sh.
            Log.e(TAG, "No answer", e);
        }
        return cards;
    }

    private void find(Uri uri, MatrixCursor cards) {
        List<String> path = uri.getPathSegments();
        if (path.size() != 3 || !SearchManager.SUGGEST_URI_PATH_QUERY.equals(path.get(1))) return;
        Row row = Row.byPath(path.get(0));
        if (row == null || !row.isOn(getContext())) return;

        int limit = 10;
        try {
            limit = Integer.parseInt(uri.getQueryParameter(SearchManager.SUGGEST_PARAMETER_LIMIT));
        } catch (NumberFormatException e) {
            // Google always sends one; keep the default for others.
        }
        if (Lesson.takes(getContext(), path.get(2))) return;
        // What opens something at once is for no other row, and everything else is not for YouTube.
        Row only = only(path.get(2));
        if (only != null ? row != only : row == Row.VIDEO || row == Row.KARAOKE) return;
        Log.i(TAG, row.path + " asked");
        row.find(getContext(), path.get(2), limit, cards);
        Log.i(TAG, row.path + " answers with " + cards.getCount());
    }

    private static boolean isRoot() {
        int uid = Binder.getCallingUid();
        return uid == Process.ROOT_UID || uid == Process.SHELL_UID;
    }

    /** The row that alone answers these words, because they open an app or a video, or null. */
    private Row only(String said) {
        Context context = getContext();
        if (Row.APPS.commanded(context, said) != null) return Row.APPS;
        if (Row.KARAOKE.named(context, said)) return Row.KARAOKE;
        boolean video = Row.VIDEO.takes(context, said);
        if (video && Query.namesVideo(said)) return Row.VIDEO;
        if (Row.APPS.named(context, said) != null && !Direct.takes(context, said)) return Row.APPS;
        if (video) return Row.VIDEO;
        return Row.KARAOKE.takes(context, said) ? Row.KARAOKE : null;
    }

    /** The module reports, as root, a channel that it could not open. */
    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if (!isRoot()) throw new SecurityException("root only");
        if ("missed".equals(method)) {
            Module.tell(getContext(), getContext().getString(R.string.missed, arg == null ? "TiviMate" : arg));
        }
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
