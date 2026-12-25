package io.github.daivietpda.voicesearch;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Which rows Google shows, opening channels at once, "OK Google" and the opening sound. Opened by the module's action. */
public final class SettingsActivity extends Activity implements Sound.Listener {
    private static final int PAGE = 0xff11142f;
    private static final int LINE = 0xff1d2145;
    private static final int LINE_FOCUSED = 0xffe8eaff;
    private static final int TEXT = 0xffffffff;
    private static final int TEXT_FOCUSED = 0xff11142f;
    private static final int DIM = 0xffaeb4d9;
    private static final int DIM_FOCUSED = 0xff464c78;
    private static final int ON = 0xff8c9eff;
    private static final int ON_FOCUSED = 0xff303f9f;

    private LinearLayout page;
    private Line[] rows;
    private View noRows;
    private View channels;
    private Line direct;
    private View videos;
    private Line video;
    private Line videoApp;
    private Line wake;
    private Line level;
    private Line teach;
    private Line sound;
    private final Runnable wakeChanged = new Runnable() {
        @Override
        public void run() {
            showWake();
        }
    };
    private Boolean soundOn;
    private boolean soundAsked;

    /** One setting: name and detail on the left, its value on the right. */
    private final class Line extends LinearLayout {
        private final TextView name = text(20, true);
        private final TextView detail = text(14, false);
        private final TextView value = text(18, true);
        /** Null for a line that only opens something. */
        private Boolean on;

        Line(String title) {
            super(SettingsActivity.this);
            name.setText(title);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(20), dp(10), dp(20), dp(10));
            setMinimumHeight(dp(68));
            setFocusable(true);
            setClickable(true);
            LinearLayout words = new LinearLayout(SettingsActivity.this);
            words.setOrientation(VERTICAL);
            words.addView(name);
            words.addView(detail);
            addView(words, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            addView(value);
            paint();
        }

        void show(Boolean state, String text) {
            on = state;
            value.setText(text);
            paint();
        }

        private void paint() {
            boolean focused = isFocused();
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(10));
            shape.setColor(focused ? LINE_FOCUSED : LINE);
            setBackground(shape);
            name.setTextColor(focused ? TEXT_FOCUSED : TEXT);
            detail.setTextColor(focused ? DIM_FOCUSED : DIM);
            boolean bright = on == null || on;
            value.setTextColor(bright ? (focused ? ON_FOCUSED : ON) : (focused ? DIM_FOCUSED : DIM));
        }

        @Override
        protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect from) {
            super.onFocusChanged(focused, direction, from);
            paint();
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (on == null) return;
            info.setClassName(Switch.class.getName());
            info.setCheckable(true);
            info.setChecked(on);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(56), dp(32), dp(56), dp(32));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(PAGE);
        scroll.addView(page);
        setContentView(scroll);

        TextView title = text(30, true);
        title.setTextColor(TEXT);
        title.setText(R.string.app_name);
        page.addView(title);

        heading(R.string.results);
        noRows = note(R.string.no_rows);
        rows = new Line[Row.ALL.length];
        for (int i = 0; i < rows.length; i++) {
            final Row row = Row.ALL[i];
            final Line line = rows[i] = add(new Line(getString(row.label)));
            line.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    row.turn(SettingsActivity.this, !row.isOn(SettingsActivity.this));
                    showRow(row, line);
                    showDirect();
                }
            });
        }
        final Intent google = new Intent(SearchManager.INTENT_ACTION_SEARCH_SETTINGS)
                .setPackage("com.google.android.katniss");
        Line others = add(new Line(getString(R.string.others)));
        others.detail.setText(R.string.others_detail);
        others.show(null, "›");
        others.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(google);
                } catch (ActivityNotFoundException e) {
                    // The module always brings Google's app, so there is nothing to explain.
                }
            }
        });
        note(R.string.youtube_note);

        channels = heading(R.string.channels);
        direct = add(new Line(getString(R.string.direct)));
        direct.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Direct.chooseNext(SettingsActivity.this);
                showDirect();
            }
        });

        videos = heading(Row.VIDEO.label);
        video = add(new Line(getString(R.string.video)));
        video.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Row.VIDEO.chooseNext(SettingsActivity.this);
                showVideo();
            }
        });
        videoApp = add(new Line(getString(R.string.video_app)));
        videoApp.detail.setText(R.string.video_app_detail);
        videoApp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                VideoRow.otherApp(SettingsActivity.this);
                showVideo();
            }
        });

        heading(R.string.general);
        wake = add(new Line(getString(R.string.wake)));
        wake.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WakeWordService.turn(SettingsActivity.this, !WakeWordService.isOn(SettingsActivity.this));
                showWake();
            }
        });
        level = add(new Line(getString(R.string.level)));
        level.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Hearing.Level now = WakeWordService.level(SettingsActivity.this);
                WakeWordService.set(SettingsActivity.this, now.next(WakeWordService.voice(SettingsActivity.this) != null));
                showWake();
            }
        });
        teach = add(new Line(getString(R.string.teach)));
        teach.detail.setText(R.string.teach_detail);
        teach.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, TeachActivity.class));
            }
        });
        sound = add(new Line(getString(R.string.sound)));
        sound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (soundAsked) return;
                askSound(soundOn == null ? "status" : soundOn ? "off" : "on");
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // An app may have been installed or removed since.
        boolean any = false;
        for (int i = 0; i < rows.length; i++) {
            boolean there = Row.ALL[i].app(this) != null;
            rows[i].setVisibility(there ? View.VISIBLE : View.GONE);
            if (!there) continue;
            showRow(Row.ALL[i], rows[i]);
            any = true;
        }
        noRows.setVisibility(any ? View.GONE : View.VISIBLE);
        channels.setVisibility(Direct.hasApp(this) ? View.VISIBLE : View.GONE);
        direct.setVisibility(channels.getVisibility());
        showDirect();
        videos.setVisibility(Row.VIDEO.app(this) != null ? View.VISIBLE : View.GONE);
        video.setVisibility(videos.getVisibility());
        videoApp.setVisibility(VideoRow.hasBoth(this) ? View.VISIBLE : View.GONE);
        showVideo();
        focusLine();
        WakeWordService.listen(wakeChanged);
        // It starts with the Cube; this is for when Android or something else has ended it.
        WakeWordService.follow(this);
        showWake();
        Sound.listen(this);
        askSound("status");
    }

    @Override
    protected void onStop() {
        Sound.listen(null);
        WakeWordService.unlisten(wakeChanged);
        super.onStop();
    }

    /** The first line, unless one that is still there has the focus. */
    private void focusLine() {
        if (getCurrentFocus() instanceof Line) return;
        for (int i = 0; i < page.getChildCount(); i++) {
            if (page.getChildAt(i) instanceof Line && page.getChildAt(i).requestFocus()) return;
        }
    }

    private void showRow(Row row, Line line) {
        boolean on = row.isOn(this);
        line.detail.setText(row.detail(this));
        line.show(on, getString(on ? R.string.on : R.string.off));
    }

    private void showDirect() {
        ChannelRow app = Direct.chosen(this);
        String other = Direct.other(this);
        direct.detail.setText(app == null
                ? getString(Direct.possible(this) ? R.string.direct_off : R.string.direct_none)
                : other == null ? getString(R.string.direct_on)
                : getString(R.string.direct_on) + " " + getString(R.string.direct_other, other));
        direct.show(app != null, app != null ? app.app(this) : getString(R.string.off));
    }

    private void showVideo() {
        video.detail.setText(Row.VIDEO.detail(this));
        video.show(Row.VIDEO.isOn(this), Row.VIDEO.value(this));
        videoApp.show(null, Row.VIDEO.app(this));
    }

    private void showWake() {
        boolean on = WakeWordService.isOn(this);
        int detail = on ? R.string.wake_on : R.string.wake_off;
        if (on) {
            switch (WakeWordService.state()) {
                case NO_MODULE: detail = R.string.sound_failed; break;
                case NO_LIBRARY: detail = R.string.wake_no_library; break;
                case NO_MICROPHONE: detail = R.string.wake_no_microphone; break;
                default:
            }
        }
        wake.detail.setText(detail);
        wake.show(on, getString(on ? R.string.on : R.string.off));
        level.setVisibility(on ? View.VISIBLE : View.GONE);
        teach.setVisibility(level.getVisibility());
        switch (WakeWordService.level(this)) {
            case VOICE:
                level.detail.setText(R.string.level_voice_detail);
                level.show(null, getString(R.string.level_voice));
                break;
            case HIGH:
                level.detail.setText(R.string.level_high_detail);
                level.show(null, getString(R.string.level_high));
                break;
            default:
                level.detail.setText(R.string.level_normal_detail);
                level.show(null, getString(R.string.level_normal));
        }
        teach.show(null, getString(WakeWordService.voice(this) != null ? R.string.taught : R.string.not_taught));
    }

    private void askSound(String request) {
        soundAsked = true;
        sound.detail.setText(R.string.sound_detail);
        sound.show(null, "…");
        Sound.ask(this, request);
    }

    @Override
    public void onSound(Boolean on) {
        soundAsked = false;
        soundOn = on;
        sound.detail.setText(on == null ? R.string.sound_failed : R.string.sound_detail);
        sound.show(on, on == null ? "?" : getString(on ? R.string.on : R.string.off));
    }

    private Line add(Line line) {
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.topMargin = dp(8);
        page.addView(line, at);
        return line;
    }

    private View note(int words) {
        TextView t = text(14, false);
        t.setTextColor(DIM);
        t.setText(words);
        t.setPadding(dp(20), dp(8), dp(20), 0);
        page.addView(t);
        return t;
    }

    private View heading(int words) {
        TextView t = text(16, true);
        t.setTextColor(ON);
        t.setText(words);
        t.setPadding(dp(20), dp(20), 0, 0);
        page.addView(t);
        return t;
    }

    private TextView text(int size, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
