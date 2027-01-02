package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Log;

/**
 * Shows karaoke videos only. Google always shows the rows of every app, so this one shows a page of
 * its own over Google's and gives Google no cards.
 */
final class KaraokeRow extends Row {
    /** After the page was used, a song's name alone is enough for this long: about four songs. */
    private static final long SINGING_MS = 20 * 60000;
    private static final String WATCH = "https://www.youtube.com/watch?v=";
    private static long singingUntil;

    KaraokeRow() {
        super("karaoke", R.string.row_karaoke, "Karaoke");
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static synchronized void singing(boolean on) {
        singingUntil = on ? SystemClock.elapsedRealtime() + SINGING_MS : 0;
    }

    private static synchronized boolean isSinging() {
        return SystemClock.elapsedRealtime() < singingUntil;
    }

    /** Whether a song's name alone is always enough, and not only after "karaoke" was said, as at first. */
    private static boolean always(Context context) {
        return "always".equals(prefs(context).getString("karaoke", ""));
    }

    /** Every name, only with the word, off. */
    void chooseNext(Context context) {
        boolean on = isOn(context);
        if (on && !always(context)) {
            turn(context, false);
            return;
        }
        prefs(context).edit().putString("karaoke", on ? "word" : "always").apply();
        turn(context, true);
    }

    String value(Context context) {
        return context.getString(!isOn(context) ? R.string.off
                : always(context) ? R.string.karaoke_always : R.string.karaoke_word);
    }

    @Override
    String app(Context context) {
        return context.getString(label);
    }

    @Override
    String detail(Context context) {
        return context.getString(!isOn(context) ? R.string.karaoke_off_detail
                : always(context) ? R.string.karaoke_always_detail : R.string.karaoke_word_detail);
    }

    /** Whether karaoke was said. */
    boolean named(Context context, String said) {
        return isOn(context) && Query.namesKaraoke(said);
    }

    /** Whether these words, which open nothing else, can be a song's name. */
    boolean takes(Context context, String said) {
        if (!isOn(context) || !(always(context) || isSinging()) || !Query.canBeSong(said)) return false;
        for (Row row : ALL) {
            if (row instanceof ChannelRow && row.app(context) != null && row.isOn(context)
                    && ((ChannelRow) row).has(context, said)) return false;
        }
        for (AppList.App app : AppList.all(context)) {
            if (AppNames.fit(app.name, said) >= AppNames.SAME_BUT_TV) return false;
        }
        return true;
    }

    @Override
    void find(Context context, String said, int limit, MatrixCursor cards) {
        if (Direct.again(said)) return;
        boolean opened = start(context, new Intent(context, KaraokeActivity.class)
                .putExtra(KaraokeActivity.WORDS, Query.karaoke(said)));
        Log.i(ResultsProvider.TAG, "Karaoke page" + (opened ? " opened" : " did not open"));
    }

    @Override
    boolean open(Context context, Uri link) {
        return false;
    }

    /** Plays a video in YouTube, or in any other app that takes its links, as SmartTube does. */
    static boolean play(Context context, String id) {
        Intent watch = new Intent(Intent.ACTION_VIEW, Uri.parse(WATCH + id));
        String pkg = VideoRow.pkg(context);
        return start(context, pkg == null ? watch : watch.setPackage(pkg));
    }
}
