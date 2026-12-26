package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.net.Uri;
import java.util.List;

/**
 * MyTV's channels, by the numbers that they have on the remote. It has no link for a channel, so
 * the module's mytv.sh opens it. Who has changed the numbers in MyTV's settings gets other channels.
 */
final class MyTvRow extends ChannelRow {
    MyTvRow() {
        super("mytv", R.string.row_mytv, "MyTv", "vn.mytvnet.b2cott", "MyTV", R.string.mytv_detail);
    }

    @Override
    List<Channels.Item> channels(Context context) {
        return storeTable(context, "mytv-channels.tsv");
    }

    @Override
    String link(Channels.Item channel) {
        return "mytv://live/" + channel.id;
    }

    @Override
    boolean open(Context context, Uri link) {
        return app(context) != null && Module.open(context, "mytv", link, "live");
    }
}
