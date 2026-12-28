package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.MatrixCursor;
import android.net.Uri;
import android.util.Log;
import java.io.IOException;
import org.json.JSONException;

/**
 * Opens YouTube as soon as a song or a video was asked for: "mở bài ...", "mở video ...". It
 * plays the first video that YouTube finds, or shows YouTube's own search. It has no cards, as
 * Google's own YouTube row is there for choosing.
 */
final class VideoRow extends Row {
    private static final String AMAZON = "com.amazon.firetv.youtube";
    private static final String GOOGLE = "com.google.android.youtube.tv";
    private static final String WATCH = "https://www.youtube.com/watch?v=";
    /** The page that Amazon's app makes of its own link for spoken words. Google's app has no such link. */
    private static final String ASK = "https://www.youtube.com/tv?launch=voice&vs=2&utm_content=v&va=play&vaa=";
    private static final String ASK_AMAZON = "youtube://play?query=";

    VideoRow() {
        super("video", R.string.row_video, "Video");
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    /** The app that opens, or null when there is none. */
    static String pkg(Context context) {
        boolean amazon = installed(context, AMAZON) != null;
        boolean google = installed(context, GOOGLE) != null;
        if (amazon && google) return GOOGLE.equals(prefs(context).getString("video_app", "")) ? GOOGLE : AMAZON;
        return amazon ? AMAZON : google ? GOOGLE : null;
    }

    static boolean hasBoth(Context context) {
        return installed(context, AMAZON) != null && installed(context, GOOGLE) != null;
    }

    static void otherApp(Context context) {
        prefs(context).edit().putString("video_app", AMAZON.equals(pkg(context)) ? GOOGLE : AMAZON).apply();
    }

    /** Whether to play at once and not only to search. */
    private static boolean plays(Context context) {
        return !"search".equals(prefs(context).getString("video", ""));
    }

    /** Play, search, off. */
    void chooseNext(Context context) {
        boolean on = isOn(context);
        if (on && !plays(context)) {
            turn(context, false);
            return;
        }
        prefs(context).edit().putString("video", on ? "search" : "play").apply();
        turn(context, true);
    }

    String value(Context context) {
        return context.getString(!isOn(context) ? R.string.off
                : plays(context) ? R.string.video_play : R.string.video_search);
    }

    @Override
    String app(Context context) {
        String pkg = pkg(context);
        return pkg == null ? null : context.getString(AMAZON.equals(pkg) ? R.string.youtube_amazon : R.string.youtube_google);
    }

    @Override
    String detail(Context context) {
        return context.getString(!isOn(context) ? R.string.video_off_detail
                : plays(context) ? R.string.video_play_detail : R.string.video_search_detail);
    }

    /** Whether these words are for YouTube, so that no other row needs to look for them. */
    boolean takes(Context context, String said) {
        return !Query.video(said).isEmpty() && isOn(context) && app(context) != null
                && (Query.namesVideo(said) || !Direct.takes(context, said));
    }

    @Override
    void find(Context context, String said, int limit, MatrixCursor cards) {
        if (Direct.again(said)) return;
        String words = Query.video(said);
        String video = "";
        if (plays(context)) {
            try {
                YouTube.Page found = YouTube.search(words);
                if (!found.videos.isEmpty()) video = found.videos.get(0).id;
            } catch (IOException | JSONException e) {
                Log.w(ResultsProvider.TAG, "No video from YouTube", e);
            }
        }
        // Without a video, YouTube's own search is the next best.
        String link = !video.isEmpty() ? WATCH + video
                : (AMAZON.equals(pkg(context)) ? ASK_AMAZON : ASK) + Uri.encode(words);
        boolean opened = open(context, Uri.parse(link));
        Log.i(ResultsProvider.TAG, "YouTube " + (video.isEmpty() ? "search" : "video") + (opened ? " opened" : " did not open"));
    }

    @Override
    boolean open(Context context, Uri link) {
        return start(context, new Intent(Intent.ACTION_VIEW, link).setPackage(pkg(context)));
    }
}
