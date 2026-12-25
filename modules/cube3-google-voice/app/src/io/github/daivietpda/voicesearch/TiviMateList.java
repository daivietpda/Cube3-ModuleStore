package io.github.daivietpda.voicesearch;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.PrintStream;

/**
 * Run as root by the module's tivimate.sh on a copy of TiviMate's database, because the Cube has
 * no sqlite3 command. Prints id, name, logo, "1", playlist, number in "All channels" and the
 * playlist's own number of every channel, with tabs between them. Addresses are never read.
 */
final class TiviMateList {
    private static final String CHANNELS =
            "SELECT c.id, COALESCE(NULLIF(c.custom_name, ''), c.name), c.logo, c.playlist_id, c.tvg_ch_no "
            + "FROM channels c JOIN playlists p ON p.id = c.playlist_id "
            + "WHERE p.is_enabled = 1 AND p.include_tv_channels = 1 AND c.is_visible = 1 AND c.deleted_time IS NULL "
            + "ORDER BY p.position, p.id, c.position_in_playlist, c.id";

    private TiviMateList() {}

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, false, "UTF-8");
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(args[0], null, SQLiteDatabase.OPEN_READWRITE);
                Cursor c = db.rawQuery(CHANNELS, null)) {
            long playlist = -1;
            for (int number = 1; c.moveToNext(); number++) {
                if (c.getLong(3) != playlist) number = 1;
                playlist = c.getLong(3);
                String logo = c.isNull(2) ? "" : clean(c.getString(2));
                out.print(c.getLong(0) + "\t" + clean(c.getString(1)) + "\t" + (logo.startsWith("http") ? logo : "")
                        + "\t1\t" + playlist + "\t" + number + "\t" + c.getLong(4) + "\n");
            }
        }
        out.flush();
        System.exit(out.checkError() ? 1 : 0);
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }
}
