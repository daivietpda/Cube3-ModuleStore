package io.github.daivietpda.voicesearch;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.util.List;

/**
 * MyTV's channels, by the numbers that they have on the remote. It has no link for a channel, so
 * the module's mytv.sh opens it. Who has changed the numbers in MyTV's settings gets other channels.
 */
final class MyTvRow extends ChannelRow {
    private static final String PKG = "vn.mytvnet.b2cott";
    /** The screen that takes the numbers, as in mytv.sh. MyTV 3.17.1 has another one, views.home.MainActivity. */
    private static final String MAIN = "vn.vnptmedia.mytvb2c.views.main.MainActivity";
    /** MyTV 4.67.0, which the module was made with. */
    private static final int KNOWN = 530;

    MyTvRow() {
        super("mytv", R.string.row_mytv, "MyTv", PKG, "MyTV", R.string.mytv_detail);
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
        PackageInfo app = installed(context, PKG);
        if (app == null) return false;
        if (tooOld(context, app)) {
            Module.tell(context, context.getString(R.string.mytv_old));
            return true;
        }
        return Module.open(context, "mytv", link, "live");
    }

    /** mytv.sh would wait a minute for a screen that an old MyTV does not have. A newer one gets its chance. */
    private static boolean tooOld(Context context, PackageInfo app) {
        if (app.versionCode >= KNOWN) return false;
        try {
            context.getPackageManager().getActivityInfo(new ComponentName(PKG, MAIN), 0);
            return false;
        } catch (PackageManager.NameNotFoundException e) {
            return true;
        }
    }
}
