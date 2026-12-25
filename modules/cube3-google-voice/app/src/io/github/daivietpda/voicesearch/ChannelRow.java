package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.database.MatrixCursor;
import android.net.Uri;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A row of TV channels, any of which can also be opened at once, see {@link Direct}. */
abstract class ChannelRow extends Row {
    private static final String STORE = "https://raw.githubusercontent.com/daivietpda/Cube3-ModuleStore/main/"
            + "modules/cube3-google-voice/app/assets/";

    private final String pkg;
    private final String name;
    private final int detail;

    ChannelRow(String path, int label, String alias, String pkg, String name, int detail) {
        super(path, label, alias);
        this.pkg = pkg;
        this.name = name;
        this.detail = detail;
    }

    /** All channels of the app. May take a moment. */
    abstract List<Channels.Item> channels(Context context);

    abstract String link(Channels.Item channel);

    /** Adds what the app has besides channels. */
    void findMore(Context context, String words, int limit, MatrixCursor cards) {}

    @Override
    String app(Context context) {
        return installed(context, pkg) == null ? null : name;
    }

    @Override
    String detail(Context context) {
        return context.getString(detail);
    }

    private List<Channels.Item> found(Context context, String words, int limit) {
        return Channels.find(channels(context), Query.channel(words), limit);
    }

    private static Channels.Item meant(List<Channels.Item> found, String words) {
        return Channels.sure(found, Query.channel(words), Query.asksForChannel(words));
    }

    /** Whether these words surely mean one of the channels. */
    final boolean has(Context context, String words) {
        return meant(found(context, words, 10), words) != null;
    }

    @Override
    final void find(Context context, String words, int limit, MatrixCursor cards) {
        if (app(context) == null) return;
        List<Channels.Item> found = found(context, words, limit);
        Channels.Item one = meant(found, words);
        if (one != null && Direct.wants(context, this, words)) open(context, Uri.parse(link(one)));
        for (Channels.Item channel : found) {
            addCard(cards, channel.name, context.getString(channel.free ? R.string.channel : R.string.channel_plan),
                    channel.picture.isEmpty() ? picture(context, R.drawable.card_channel) : channel.picture, link(channel));
        }
        if (cards.getCount() < limit) findMore(context, words, limit, cards);
    }

    /**
     * A table that the app also renews once a week from the module's folder in the store's
     * repository, so that a new channel needs no new version of the module. Only someone with
     * the row's app gets here, and nothing of what was said is sent.
     */
    static List<Channels.Item> storeTable(final Context context, final String file) {
        final List<Channels.Item> items = table(context, file);
        Weekly.run(context, file, new Weekly.Job() {
            @Override
            public void run() throws IOException {
                String text = Catalogue.download(STORE + file, "text/plain", "VoiceSearchRow/1.0 (Android TV)", 20000);
                Channels.check(text, items.size() / 2);
                Weekly.save(context, file, text);
            }
        });
        return items;
    }

    private static final Map<String, Table> TABLES = new HashMap<>();

    private static final class Table {
        long time = -1;
        List<Channels.Item> items = Channels.none();
    }

    /** A table in the app's own folder, or the one that the APK brings. Read once, and when it has changed. */
    static List<Channels.Item> table(Context context, String file) {
        Table table;
        synchronized (TABLES) {
            table = TABLES.get(file);
            if (table == null) TABLES.put(file, table = new Table());
        }
        synchronized (table) {
            File newer = new File(context.getFilesDir(), file);
            long time = newer.lastModified();
            if (time == table.time) return table.items;
            try (InputStream in = newer.exists() ? new FileInputStream(newer) : context.getAssets().open(file)) {
                table.items = Channels.parse(new InputStreamReader(in, StandardCharsets.UTF_8));
                table.time = time;
            } catch (IOException e) {
                Log.w(ResultsProvider.TAG, "Could not read " + file, e);
            }
            return table.items;
        }
    }
}
