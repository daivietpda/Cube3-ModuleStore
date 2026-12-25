package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * IMDb numbers to Netflix numbers, from Wikidata. The app brings the whole table
 * (assets/netflix.csv, made by netflix-ids.sh) and fetches it again once a week, so what is
 * searched for never goes to Wikidata.
 */
final class NetflixIds {
    static final String QUERY =
            "SELECT ?i ?n WHERE { ?w wdt:P1874 ?n; wdt:P345 ?i. FILTER(STRSTARTS(?i,\"tt\")) }";
    private static final String FILE = "netflix.csv";
    private static final int ENOUGH = 5000;
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static NetflixIds ids;

    /** IMDb number in the upper half, Netflix number in the lower half, sorted. */
    private final long[] pairs;

    private NetflixIds(long[] pairs) {
        this.pairs = pairs;
    }

    static synchronized NetflixIds get(final Context context) {
        if (ids == null) {
            ids = read(context);
            final SharedPreferences prefs = context.getSharedPreferences("netflix", Context.MODE_PRIVATE);
            long now = System.currentTimeMillis();
            long next = prefs.getLong("next", 0);
            // Also when the clock was wrong and the date lies far ahead.
            if (now >= next || next > now + 8 * DAY) {
                prefs.edit().putLong("next", now + DAY).apply();
                Catalogue.inBackground(() -> renew(context, prefs));
            }
        }
        return ids;
    }

    private static NetflixIds read(Context context) {
        File newer = new File(context.getFilesDir(), FILE);
        try (InputStream in = newer.exists() ? new FileInputStream(newer) : context.getAssets().open(FILE)) {
            return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w(ResultsProvider.TAG, "Could not read the Netflix table", e);
            return new NetflixIds(new long[0]);
        }
    }

    private static void renew(Context context, SharedPreferences prefs) {
        try {
            String csv = Catalogue.download("https://query.wikidata.org/sparql?query=" + Uri.encode(QUERY),
                    "text/csv", "VoiceSearchRow/1.0 (Android TV)", 60000);
            NetflixIds fresh = parse(new StringReader(csv));
            if (fresh.size() < ENOUGH) throw new IOException("only " + fresh.size() + " films");
            File part = new File(context.getFilesDir(), FILE + ".part");
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write(csv.getBytes(StandardCharsets.UTF_8));
            }
            if (!part.renameTo(new File(context.getFilesDir(), FILE))) throw new IOException("rename failed");
            prefs.edit().putLong("next", System.currentTimeMillis() + 7 * DAY).apply();
            synchronized (NetflixIds.class) {
                ids = fresh;
            }
        } catch (IOException e) {
            Log.w(ResultsProvider.TAG, "Netflix table not renewed, trying again tomorrow: " + e.getMessage());
        }
    }

    /** Lines of "tt0068646,60011152"; anything else is left out. */
    static NetflixIds parse(Reader csv) throws IOException {
        long[] pairs = new long[1 << 16];
        int count = 0;
        BufferedReader lines = new BufferedReader(csv);
        for (String line; (line = lines.readLine()) != null; ) {
            int comma = line.indexOf(',');
            if (comma < 3 || !line.startsWith("tt")) continue;
            try {
                long pair = (long) Integer.parseInt(line.substring(2, comma)) << 32
                        | Integer.parseInt(line.substring(comma + 1));
                if (count == pairs.length) pairs = Arrays.copyOf(pairs, count * 2);
                pairs[count++] = pair;
            } catch (NumberFormatException e) {
                // Not a film's number.
            }
        }
        pairs = Arrays.copyOf(pairs, count);
        Arrays.sort(pairs);
        return new NetflixIds(pairs);
    }

    int size() {
        return pairs.length;
    }

    /** Netflix's number for "tt0068646", or 0. */
    int of(String imdb) {
        long first;
        try {
            first = (long) Integer.parseInt(imdb.substring(2)) << 32;
        } catch (NumberFormatException e) {
            return 0;
        }
        int at = Arrays.binarySearch(pairs, first);
        if (at < 0) at = -at - 1;
        return at < pairs.length && pairs[at] >> 32 == first >> 32 ? (int) pairs[at] : 0;
    }
}
