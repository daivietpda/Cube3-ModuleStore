package io.github.daivietpda.voicesearch;

import android.net.Uri;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Cinemeta, the public film catalogue. It needs no key and also knows Vietnamese titles. */
final class Catalogue {
    private static final String BASE = "https://v3-cinemeta.strem.io/catalog/";
    private static final int TIMEOUT_MS = 5000;
    private static final int CHECK_TIMEOUT_MS = 2000;
    private static final int MAX_BYTES = 8 << 20;

    static final class Film {
        String type;
        String id;
        String name;
        String year;
        String poster;
        /** False for the wild guesses at the end of the list, see {@link Query#related}. */
        boolean related;
    }

    private static final ExecutorService POOL = Executors.newCachedThreadPool();
    /** Google asks all rows at once, for the same title. Keeps the last few answers. */
    private static final Map<String, Future<List<Film>>> RECENT =
            new LinkedHashMap<String, Future<List<Film>>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Future<List<Film>>> eldest) {
                    return size() > 8;
                }
            };

    private Catalogue() {}

    /**
     * Films and series for this title, best first. Empty when there are none or it is offline.
     *
     * @param wanted a quick test, before the list is cut to max films
     * @param opens whether the app can open the film; may ask a server, runs in parallel
     */
    static List<Film> search(String title, int max, Predicate<Film> wanted, Predicate<Film> opens) {
        Future<List<Film>> movieList = list("movie", title);
        Future<List<Film>> showList = list("series", title);
        List<Future<Film>> movieChecks = check(movieList, max, wanted, opens);
        List<Future<Film>> showChecks = check(showList, max, wanted, opens);
        List<Film> movies = passed(movieChecks);
        List<Film> shows = passed(showChecks);

        // Each list comes best first, so keep its order. The list whose first name fits better
        // leads with two films to one of the other, which is often less to the point:
        // "squid game" is a series, "avatar" a film.
        boolean showsLead = !shows.isEmpty() && (movies.isEmpty()
                || Query.fit(title, shows.get(0).name) > Query.fit(title, movies.get(0).name));
        List<Film> lead = showsLead ? shows : movies;
        List<Film> other = showsLead ? movies : shows;
        List<Film> found = new ArrayList<>();
        for (int i = 0, j = 0; i < lead.size() || j < other.size(); ) {
            if (i < lead.size()) found.add(lead.get(i++));
            if (i < lead.size()) found.add(lead.get(i++));
            if (j < other.size()) found.add(other.get(j++));
        }
        return found.size() > max ? found.subList(0, max) : found;
    }

    private static Future<List<Film>> list(final String type, final String title) {
        final String key = type + " " + title;
        synchronized (RECENT) {
            Future<List<Film>> list = RECENT.get(key);
            if (list == null) {
                list = POOL.submit(new Callable<List<Film>>() {
                    @Override
                    public List<Film> call() {
                        List<Film> films = fetch(type, title);
                        // Nothing found may also mean offline, so ask again next time.
                        if (films.isEmpty()) {
                            synchronized (RECENT) {
                                RECENT.remove(key);
                            }
                        }
                        return films;
                    }
                });
                RECENT.put(key, list);
            }
            return list;
        }
    }

    private static List<Film> fetch(String type, String title) {
        List<Film> films = new ArrayList<>();
        try {
            String url = BASE + type + "/top/search=" + Uri.encode(title) + ".json";
            JSONArray metas = new JSONObject(download(url, "application/json", "Mozilla/5.0", TIMEOUT_MS)).optJSONArray("metas");
            for (int i = 0; metas != null && i < metas.length(); i++) {
                JSONObject meta = metas.getJSONObject(i);
                Film film = new Film();
                film.type = type;
                film.id = meta.optString("id");
                film.name = meta.optString("name");
                film.year = meta.optString("releaseInfo");
                film.poster = meta.optString("poster");
                // The rows need the IMDb number.
                if (film.id.matches("tt\\d+") && !film.name.isEmpty() && film.poster.startsWith("https://")) {
                    film.related = Query.related(title, films.isEmpty() ? film.name : films.get(0).name, film.name);
                    films.add(film);
                }
            }
        } catch (IOException | JSONException e) {
            // The words that were said stay out of the log.
            Log.w(ResultsProvider.TAG, type + " search failed: " + e.getClass().getSimpleName());
        }
        return films;
    }

    /** Each gives the film, or null when it cannot be opened. */
    private static List<Future<Film>> check(Future<List<Film>> list, int max,
            Predicate<Film> wanted, final Predicate<Film> opens) {
        List<Future<Film>> checks = new ArrayList<>();
        for (final Film film : get(list, new ArrayList<Film>())) {
            if (checks.size() == max) break;
            if (!wanted.test(film)) continue;
            checks.add(POOL.submit(new Callable<Film>() {
                @Override
                public Film call() {
                    return opens.test(film) ? film : null;
                }
            }));
        }
        return checks;
    }

    private static List<Film> passed(List<Future<Film>> checks) {
        List<Film> films = new ArrayList<>();
        for (Future<Film> check : checks) {
            Film film = get(check, null);
            if (film != null) films.add(film);
        }
        return films;
    }

    private static <T> T get(Future<T> future, T otherwise) {
        try {
            return future.get();
        } catch (InterruptedException | ExecutionException e) {
            return otherwise;
        }
    }

    /** Asks for all of these pages at once. */
    static List<Boolean> exist(List<String> urls) {
        List<Future<Boolean>> checks = new ArrayList<>();
        for (final String url : urls) {
            checks.add(POOL.submit(new Callable<Boolean>() {
                @Override
                public Boolean call() {
                    return exists(url, "HEAD");
                }
            }));
        }
        List<Boolean> found = new ArrayList<>();
        for (Future<Boolean> check : checks) found.add(get(check, true));
        return found;
    }

    static void inBackground(Runnable work) {
        POOL.execute(work);
    }

    /** False only when the server says so: a slow answer must not hide a film. */
    static boolean exists(String url, String method) {
        HttpURLConnection http = null;
        try {
            http = (HttpURLConnection) new URL(url).openConnection();
            http.setRequestMethod(method);
            http.setInstanceFollowRedirects(false);
            http.setConnectTimeout(CHECK_TIMEOUT_MS);
            http.setReadTimeout(CHECK_TIMEOUT_MS);
            http.setRequestProperty("User-Agent", "Mozilla/5.0");
            int code = http.getResponseCode();
            return code != 404 && code != 410;
        } catch (IOException e) {
            return true;
        } finally {
            if (http != null) http.disconnect();
        }
    }

    static String download(String url, String type, String agent, int timeout) throws IOException {
        return download(url, type, agent, timeout, null);
    }

    /** With a body, which is JSON, it posts that. */
    static String download(String url, String type, String agent, int timeout, byte[] body) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(url).openConnection();
        try {
            http.setConnectTimeout(timeout);
            http.setReadTimeout(timeout);
            http.setRequestProperty("Accept", type);
            http.setRequestProperty("User-Agent", agent);
            if (body != null) {
                http.setRequestProperty("Content-Type", "application/json");
                http.setDoOutput(true);
                http.getOutputStream().write(body);
            }
            if (http.getResponseCode() != 200) throw new IOException("HTTP " + http.getResponseCode());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            try (InputStream in = http.getInputStream()) {
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    if (out.size() > MAX_BYTES) throw new IOException("too long");
                }
            }
            return out.toString("UTF-8");
        } finally {
            http.disconnect();
        }
    }
}
