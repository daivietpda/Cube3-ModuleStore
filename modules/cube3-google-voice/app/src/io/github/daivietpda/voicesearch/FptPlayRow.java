package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.database.MatrixCursor;
import android.net.Uri;
import java.util.List;

/** FPT Play's channels, and its own search for everything else. It opens links of its web site. */
final class FptPlayRow extends ChannelRow {
    private static final String PACKAGE = "net.fptplay.ottbox";
    private static final String SITE = "https://fptplay.vn/";

    FptPlayRow() {
        super("fptplay", R.string.row_fptplay, "FptPlay", PACKAGE, "FPT Play", R.string.fptplay_detail);
    }

    @Override
    List<Channels.Item> channels(Context context) {
        return storeTable(context, "fptplay-channels.tsv");
    }

    @Override
    String link(Channels.Item channel) {
        return SITE + "xem-truyen-hinh/" + channel.id;
    }

    @Override
    void findMore(Context context, String words, int limit, MatrixCursor cards) {
        String title = Query.isChannel(words) ? Query.channel(words) : Query.title(words);
        if (!title.isEmpty()) {
            addSearch(context, cards, "FPT Play", title, R.drawable.card_fptplay, SITE + "tim-kiem/" + Uri.encode(title));
        }
    }

    @Override
    boolean open(Context context, Uri link) {
        return app(context) != null && link.toString().startsWith(SITE)
                && start(context, new Intent(Intent.ACTION_VIEW, link).setPackage(PACKAGE));
    }
}
