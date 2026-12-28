package io.github.daivietpda.voicesearch;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;

/** Karaoke videos from YouTube in rows of four. More rows come when the last ones are reached. */
public final class KaraokeActivity extends Activity {
    static final String WORDS = "words";

    private static final int COLUMNS = 4;
    private static final int MOST = 120;
    private static final int TIMEOUT = 5000;
    private static final int PAGE = 0xff11142f;
    private static final int CARD = 0xff1d2145;
    private static final int CARD_FOCUSED = 0xffe8eaff;
    private static final int TEXT = 0xffffffff;
    private static final int TEXT_FOCUSED = 0xff11142f;
    private static final int DIM = 0xffaeb4d9;
    private static final int DIM_FOCUSED = 0xff464c78;

    private final ExecutorService pictures = Executors.newFixedThreadPool(4);
    private final Set<String> shown = new HashSet<>();
    private ScrollView scroll;
    private LinearLayout rows;
    private TextView title;
    private TextView note;
    private String words = "";
    private String next = "";
    private boolean loading;
    private boolean again;
    private int tries;
    /** Grows with every search, so that a late answer to an older one is dropped. */
    private int search;

    /** The home button ends the singing: after it, a name may mean a film again. */
    private final BroadcastReceiver home = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("homekey".equals(intent.getStringExtra("reason"))) KaraokeRow.singing(false);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(PAGE);
        page.setPadding(dp(40), dp(24), dp(40), 0);
        title = text(26, true, 1);
        title.setTextColor(TEXT);
        page.addView(title);
        note = text(14, false, 2);
        note.setTextColor(DIM);
        page.addView(note);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(0, dp(8), 0, dp(24));
        scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(rows);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(page);
        registerReceiver(home, new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        show(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        KaraokeRow.singing(true);
    }

    /** Not back to Google's page below, which has the other apps' rows. */
    @Override
    public void onBackPressed() {
        KaraokeRow.singing(false);
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(home);
        pictures.shutdownNow();
        super.onDestroy();
    }

    private void show(Intent intent) {
        String asked = intent.getStringExtra(WORDS);
        words = asked == null || asked.isEmpty() ? "karaoke" : asked;
        search++;
        next = "";
        loading = false;
        again = false;
        tries = 0;
        shown.clear();
        rows.removeAllViews();
        scroll.scrollTo(0, 0);
        String name = words.substring(0, 1).toUpperCase() + words.substring(1);
        title.setText(name);
        load();
    }

    private void load() {
        if (loading || shown.size() >= MOST) return;
        loading = true;
        if (shown.isEmpty()) note.setText(R.string.karaoke_loading);
        final int mine = search;
        final String from = next;
        final String asked = words;
        Catalogue.inBackground(new Runnable() {
            @Override
            public void run() {
                YouTube.Page found = null;
                try {
                    found = from.isEmpty() ? YouTube.search(asked) : YouTube.more(from);
                } catch (IOException | JSONException | RuntimeException e) {
                    // The words that were said stay out of the log.
                    Log.w(ResultsProvider.TAG, "Karaoke search failed: " + e.getClass().getSimpleName());
                }
                final YouTube.Page page = found;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (mine == search && !isDestroyed()) take(page);
                    }
                });
            }
        });
    }

    private void take(YouTube.Page page) {
        loading = false;
        if (page == null) {
            if (shown.isEmpty() && !again) {
                again = true;
                load();
            } else if (shown.isEmpty()) {
                note.setText(R.string.karaoke_offline);
            }
            return;
        }
        next = page.next;
        boolean first = shown.isEmpty();
        for (YouTube.Video video : page.videos) {
            if (shown.size() < MOST && Query.isKaraoke(video.title, video.channel) && shown.add(video.id)) add(video);
        }
        // A page may have hardly any karaoke in it.
        if (shown.size() < 3 * COLUMNS && !next.isEmpty() && tries++ < 3) load();
        else tries = 0;
        note.setText(shown.isEmpty() ? loading ? R.string.karaoke_loading : R.string.karaoke_none : R.string.karaoke_note);
        if (first && !shown.isEmpty()) ((ViewGroup) rows.getChildAt(0)).getChildAt(0).requestFocus();
    }

    private void add(YouTube.Video video) {
        LinearLayout row = rows.getChildCount() == 0 ? null : (LinearLayout) rows.getChildAt(rows.getChildCount() - 1);
        if (row == null || row.getChildCount() == COLUMNS) {
            row = new LinearLayout(this);
            row.setWeightSum(COLUMNS);
            rows.addView(row);
        }
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        at.setMargins(dp(6), dp(6), dp(6), dp(6));
        row.addView(new Card(video, rows.getChildCount() - 1), at);
    }

    private final class Card extends LinearLayout {
        private final TextView name = text(14, true, 2);
        private final TextView from = text(12, false, 1);
        private final int row;

        Card(final YouTube.Video video, int row) {
            super(KaraokeActivity.this);
            this.row = row;
            setOrientation(VERTICAL);
            setFocusable(true);
            setClickable(true);
            setPadding(dp(4), dp(4), dp(4), dp(8));

            FrameLayout top = new FrameLayout(KaraokeActivity.this);
            final ImageView picture = new ImageView(KaraokeActivity.this);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            int width = (getResources().getDisplayMetrics().widthPixels - dp(80)) / COLUMNS - dp(20);
            top.addView(picture, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, width * 9 / 16));
            if (!video.length.isEmpty()) {
                TextView length = text(12, true, 1);
                length.setText(video.length);
                length.setTextColor(TEXT);
                length.setBackgroundColor(0xcc000000);
                length.setPadding(dp(5), dp(1), dp(5), dp(1));
                FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
                corner.setMargins(0, 0, dp(4), dp(4));
                top.addView(length, corner);
            }
            addView(top);
            name.setText(video.title);
            name.setLines(2);
            name.setPadding(dp(6), dp(6), dp(6), 0);
            addView(name);
            from.setText(video.channel);
            from.setPadding(dp(6), dp(2), dp(6), 0);
            addView(from);
            setContentDescription(video.title);
            paint(false);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    KaraokeRow.singing(true);
                    if (!KaraokeRow.play(KaraokeActivity.this, video.id)) note.setText(R.string.karaoke_no_app);
                }
            });
            load(video.picture(), picture);
        }

        private void paint(boolean focused) {
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(8));
            shape.setColor(focused ? CARD_FOCUSED : CARD);
            setBackground(shape);
            name.setTextColor(focused ? TEXT_FOCUSED : TEXT);
            from.setTextColor(focused ? DIM_FOCUSED : DIM);
        }

        @Override
        protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect before) {
            super.onFocusChanged(focused, direction, before);
            paint(focused);
            if (focused && row >= rows.getChildCount() - 2 && !next.isEmpty()) KaraokeActivity.this.load();
        }
    }

    private void load(final String url, final ImageView into) {
        pictures.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap picture = picture(url);
                if (picture == null) return;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        into.setImageBitmap(picture);
                    }
                });
            }
        });
    }

    private static Bitmap picture(String url) {
        HttpURLConnection http = null;
        try {
            http = (HttpURLConnection) new URL(url).openConnection();
            http.setConnectTimeout(TIMEOUT);
            http.setReadTimeout(TIMEOUT);
            BitmapFactory.Options small = new BitmapFactory.Options();
            small.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream in = http.getInputStream()) {
                return BitmapFactory.decodeStream(in, null, small);
            }
        } catch (IOException e) {
            return null;
        } finally {
            if (http != null) http.disconnect();
        }
    }

    private TextView text(int size, boolean bold, int lines) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setMaxLines(lines);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
