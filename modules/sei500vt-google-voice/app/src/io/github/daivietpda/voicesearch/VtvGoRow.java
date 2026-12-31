package io.github.daivietpda.voicesearch;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** VTVgo's channels. The app has a link for each, so this needs no root. Made with VTVgo TV 12.11.18 and 12.6.29. */
final class VtvGoRow extends ChannelRow {
    private static final String PKG = "vn.vtv.vtvgotv";
    private static final String CHANNELS = "vtvgo-channels.tsv";
    private static final String LIST = "https://api.vtvdigital.org/display/v21.0/catalogs/with-channels";
    private static final String PLAY = "vtvgo://play?mediaType=CHANNEL&contentId=";
    /** Takes the links in VTVgo 12.6.29, which knows no {@link #PLAY}. 12.11 has it no more. */
    private static final ComponentName EARLIER = new ComponentName(PKG, "com.vtvcab.activities.SProgramActivity");
    private static final String ASKED = "vtvgo_account";
    private static final int ENOUGH = 60;

    VtvGoRow() {
        super("vtvgo", R.string.row_vtvgo, "VtvGo", PKG, "VTVgo", R.string.vtvgo_detail);
    }

    /** The list that vtvgo.vn shows to everyone, renewed once a week. */
    @Override
    List<Channels.Item> channels(final Context context) {
        Weekly.run(context, "vtvgo", new Weekly.Job() {
            @Override
            public void run() throws IOException {
                String table = lines(Catalogue.download(LIST, "application/json", "VoiceSearchRow/1.0 (Android TV)", 20000));
                Channels.check(table, ENOUGH);
                Weekly.save(context, CHANNELS, table);
            }
        });
        return table(context, CHANNELS);
    }

    @Override
    String link(Channels.Item channel) {
        return PLAY + channel.id;
    }

    @Override
    boolean open(Context context, Uri link) {
        if (app(context) == null || !link.toString().startsWith(PLAY)) return false;
        // While VTVgo asks to sign in, it takes no other link, and it keeps asking until its process
        // ends. So it starts anew after a channel that may have led there. Google is in front of it now.
        SharedPreferences prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (prefs.getBoolean(ASKED, false)) {
            ((ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE)).killBackgroundProcesses(PKG);
        }
        String id = link.toString().substring(PLAY.length());
        boolean account = VtvGoNames.needsAccount(id, false);
        for (Channels.Item channel : table(context, CHANNELS)) if (channel.id.equals(id)) account |= !channel.free;
        prefs.edit().putBoolean(ASKED, account).apply();
        Uri known = earlier(context) ? Uri.parse(VtvGoNames.earlierLink(id)) : link;
        return start(context, new Intent(Intent.ACTION_VIEW, known).setPackage(PKG));
    }

    /** Whether the VTVgo of Android 9 is installed. Asked each time, as an update can replace it. */
    private static boolean earlier(Context context) {
        try {
            context.getPackageManager().getActivityInfo(EARLIER, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Lines for {@link Channels#parse}. A channel can stand in several groups. */
    private static String lines(String json) throws IOException {
        StringBuilder lines = new StringBuilder();
        Set<String> seen = new HashSet<>();
        try {
            JSONArray groups = new JSONObject(json).getJSONArray("data");
            for (int i = 0; i < groups.length(); i++) {
                JSONArray channels = groups.getJSONObject(i).optJSONArray("channels");
                for (int j = 0; channels != null && j < channels.length(); j++) {
                    JSONObject channel = channels.getJSONObject(j);
                    String id = channel.optString("id");
                    String name = channel.optString("name");
                    if (!channel.optBoolean("enabled", true) || id.isEmpty() || name.trim().isEmpty() || !seen.add(id)) continue;
                    String picture = channel.optString("thumbnail");
                    lines.append(id).append('\t').append(VtvGoNames.name(id, name)).append('\t')
                            .append(picture.matches("https://[^\\s]{1,500}") ? picture : "").append('\t')
                            .append(VtvGoNames.needsAccount(id, channel.optBoolean("mustLogin")) ? '0' : '1').append('\n');
                }
            }
        } catch (JSONException e) {
            throw new IOException("the list has changed");
        }
        return lines.toString();
    }
}
