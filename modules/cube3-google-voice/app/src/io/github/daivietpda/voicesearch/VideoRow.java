package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.MatrixCursor;
import android.net.Uri;
import android.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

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

    private static final String SEARCH = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false";
    private static final String ONLY_VIDEOS = "EgIQAQ==";
    private static final int TIMEOUT = 4000;

    VideoRow() {
        super("video", R.string.row_video, "Video");
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    /** The app that opens, or null when there is none. */
    private static String pkg(Context context) {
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
                video = first(words);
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

    /** The first video that YouTube finds for these words, or "". It asks like YouTube's web site, without an account. */
    static String first(String words) throws IOException, JSONException {
        Locale here = Locale.getDefault();
        JSONObject client = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20250101.00.00")
                .put("hl", here.toLanguageTag().split("-")[0]);
        if (here.getCountry().length() == 2) client.put("gl", here.getCountry());
        JSONObject ask = new JSONObject().put("context", new JSONObject().put("client", client))
                .put("query", words).put("params", ONLY_VIDEOS);
        String answer = Catalogue.download(SEARCH, "application/json", "VoiceSearchRow/1.0 (Android TV)", TIMEOUT,
                ask.toString().getBytes(StandardCharsets.UTF_8));
        JSONArray parts = new JSONObject(answer).getJSONObject("contents").getJSONObject("twoColumnSearchResultsRenderer")
                .getJSONObject("primaryContents").getJSONObject("sectionListRenderer").getJSONArray("contents");
        for (int i = 0; i < parts.length(); i++) {
            JSONObject section = parts.getJSONObject(i).optJSONObject("itemSectionRenderer");
            JSONArray items = section == null ? null : section.optJSONArray("contents");
            for (int k = 0; items != null && k < items.length(); k++) {
                // Advertisements and the like are other renderers.
                JSONObject video = items.getJSONObject(k).optJSONObject("videoRenderer");
                String id = video == null ? "" : video.optString("videoId");
                if (id.matches("[A-Za-z0-9_-]{11}")) return id;
            }
        }
        return "";
    }
}
