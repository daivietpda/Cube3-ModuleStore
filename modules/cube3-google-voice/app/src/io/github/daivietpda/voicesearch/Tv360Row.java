package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.database.MatrixCursor;
import android.net.Uri;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * TV360's channels and the films that its public pages list. The app keeps its screens to
 * itself, so the module's open.sh opens the chosen one.
 */
final class Tv360Row extends ChannelRow {
    private static final String SITE = "https://tv360.vn/";
    private static final String CHANNELS = "tv360-channels.tsv";
    private static final int ENOUGH = 100;
    private static final int FILMS = 6;
    private static final Pattern DATA =
            Pattern.compile("<script id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>", Pattern.DOTALL);
    private static final Pattern NUMBER = Pattern.compile("/tv/[^?]+\\?ch=(\\d+)");

    Tv360Row() {
        super("tv360", R.string.row_tv360, "Tv360", "com.viettel.tv360.tv", "TV360", R.string.tv360_detail);
    }

    @Override
    List<Channels.Item> channels(final Context context) {
        Weekly.run(context, "tv360", new Weekly.Job() {
            @Override
            public void run() throws IOException {
                Weekly.save(context, CHANNELS, download());
            }
        });
        return table(context, CHANNELS);
    }

    @Override
    String link(Channels.Item channel) {
        return "tv360://live/" + channel.id;
    }

    /** Only the films that fit the title, and that TV360 still has. */
    @Override
    void findMore(Context context, String words, int limit, MatrixCursor cards) {
        String title = Query.title(words);
        if (title.isEmpty() || Query.isChannel(words)) return;
        List<Channels.Item> films = storeTable(context, "tv360-films.tsv");
        List<Channels.Item> found = Channels.find(films, title, FILMS);
        if (found.isEmpty()) found = Channels.find(films, Query.withoutVerb(title), FILMS);
        List<String> pages = new ArrayList<>();
        for (Channels.Item film : found) pages.add(SITE + "movie/x?m=" + film.id);
        List<Boolean> there = Catalogue.exist(pages);
        for (int i = 0; i < found.size() && cards.getCount() < limit; i++) {
            Channels.Item film = found.get(i);
            if (!there.get(i)) continue;
            addCard(cards, film.name, context.getString(film.free ? R.string.film : R.string.film_plan),
                    film.picture, "tv360://film/" + film.id);
        }
    }

    @Override
    boolean open(Context context, Uri link) {
        return app(context) != null && Module.open(context, "tv360", link, "live", "film");
    }

    /** The page with all channels, as lines for {@link Channels#parse}. The same as tv360-lists.py. */
    private static String download() throws IOException {
        Matcher data = DATA.matcher(Catalogue.download(SITE + "tv", "text/html", "Mozilla/5.0", 20000));
        if (!data.find()) throw new IOException("no data in the page");
        StringBuilder lines = new StringBuilder();
        List<String> seen = new ArrayList<>();
        try {
            collect(new JSONObject(data.group(1)), seen, lines);
        } catch (JSONException e) {
            throw new IOException("the page has changed");
        }
        if (seen.size() < ENOUGH) throw new IOException("only " + seen.size() + " channels");
        return lines.toString();
    }

    private static void collect(Object node, List<String> seen, StringBuilder lines) {
        if (node instanceof JSONArray) {
            JSONArray list = (JSONArray) node;
            for (int i = 0; i < list.length(); i++) collect(list.opt(i), seen, lines);
        } else if (node instanceof JSONObject) {
            JSONObject item = (JSONObject) node;
            Matcher number = NUMBER.matcher(item.optString("link"));
            String name = item.optString("name").replaceAll("\\s+", " ").trim();
            String picture = item.optString("coverImage");
            if (number.find() && !name.isEmpty() && picture.startsWith("https://") && !seen.contains(number.group(1))) {
                seen.add(number.group(1));
                lines.append(number.group(1)).append('\t').append(name).append('\t').append(picture)
                        .append('\t').append(item.optInt("isFree") == 0 ? "0" : "1").append('\n');
            }
            for (java.util.Iterator<String> keys = item.keys(); keys.hasNext(); ) {
                collect(item.opt(keys.next()), seen, lines);
            }
        }
    }
}
