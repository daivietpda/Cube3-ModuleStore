package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.net.Uri;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The channels of the user's own playlists. TiviMate keeps them to itself, so the module's
 * tivimate.sh lists them (names and logos only) and later tunes to the chosen one.
 */
final class TiviMateRow extends ChannelRow {
    private static final String FILE = "tivimate.tsv";
    private static final int ANSWER_MS = 3000;

    TiviMateRow() {
        super("tivimate", R.string.row_tivimate, "TiviMate", "ar.tvplayer.tv", "TiviMate", R.string.tivimate_detail);
    }

    @Override
    synchronized List<Channels.Item> channels(Context context) {
        try {
            // The module writes into this file, which must belong to the app.
            new File(context.getFilesDir(), FILE).createNewFile();
        } catch (IOException e) {
            return Channels.none();
        }
        // It does nothing when TiviMate has not changed since. No answer leaves the last list.
        Module.askAndWait(context, "channels", FILE, ANSWER_MS);
        return table(context, FILE);
    }

    @Override
    String link(Channels.Item channel) {
        return "tivimate://channel/" + channel.id;
    }

    @Override
    boolean open(Context context, Uri link) {
        return app(context) != null && Module.open(context, "tivimate", link, "channel");
    }
}
