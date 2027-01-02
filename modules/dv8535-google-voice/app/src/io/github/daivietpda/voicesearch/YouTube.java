package io.github.daivietpda.voicesearch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** YouTube's search. It asks like YouTube's web site, without an account. */
final class YouTube {
    private static final String SEARCH = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false";
    private static final String ONLY_VIDEOS = "EgIQAQ==";
    private static final int TIMEOUT = 4000;

    static final class Video {
        String id;
        String title;
        String channel;
        /** As "4:35", or "" for a live one. */
        String length;

        String picture() {
            return "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg";
        }
    }

    static final class Page {
        final List<Video> videos = new ArrayList<>();
        /** Asks for the next page, or "" after the last one. */
        String next = "";
    }

    private YouTube() {}

    static Page search(String words) throws IOException, JSONException {
        JSONObject answer = ask(new JSONObject().put("query", words).put("params", ONLY_VIDEOS));
        return read(answer.getJSONObject("contents").getJSONObject("twoColumnSearchResultsRenderer")
                .getJSONObject("primaryContents").getJSONObject("sectionListRenderer").getJSONArray("contents"));
    }

    static Page more(String next) throws IOException, JSONException {
        JSONArray commands = ask(new JSONObject().put("continuation", next)).getJSONArray("onResponseReceivedCommands");
        return read(commands.getJSONObject(0).getJSONObject("appendContinuationItemsAction")
                .getJSONArray("continuationItems"));
    }

    private static JSONObject ask(JSONObject ask) throws IOException, JSONException {
        Locale here = Locale.getDefault();
        JSONObject client = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20250101.00.00")
                .put("hl", here.toLanguageTag().split("-")[0]);
        if (here.getCountry().length() == 2) client.put("gl", here.getCountry());
        ask.put("context", new JSONObject().put("client", client));
        return new JSONObject(Catalogue.download(SEARCH, "application/json", "VoiceSearchRow/1.0 (Android TV)", TIMEOUT,
                ask.toString().getBytes(StandardCharsets.UTF_8)));
    }

    private static Page read(JSONArray parts) throws JSONException {
        Page page = new Page();
        for (int i = 0; i < parts.length(); i++) {
            JSONObject part = parts.getJSONObject(i);
            JSONObject more = part.optJSONObject("continuationItemRenderer");
            if (more != null) {
                page.next = more.getJSONObject("continuationEndpoint").getJSONObject("continuationCommand").getString("token");
            }
            JSONObject section = part.optJSONObject("itemSectionRenderer");
            JSONArray items = section == null ? null : section.optJSONArray("contents");
            for (int k = 0; items != null && k < items.length(); k++) {
                // Advertisements and the like are other renderers.
                JSONObject from = items.getJSONObject(k).optJSONObject("videoRenderer");
                if (from == null || !from.optString("videoId").matches("[A-Za-z0-9_-]{11}")) continue;
                Video video = new Video();
                video.id = from.getString("videoId");
                video.title = text(from.optJSONObject("title"));
                video.channel = text(from.optJSONObject("ownerText"));
                video.length = text(from.optJSONObject("lengthText"));
                page.videos.add(video);
            }
        }
        return page;
    }

    private static String text(JSONObject from) {
        if (from == null) return "";
        JSONArray runs = from.optJSONArray("runs");
        if (runs == null) return from.optString("simpleText");
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) text.append(runs.optJSONObject(i).optString("text"));
        return text.toString();
    }
}
