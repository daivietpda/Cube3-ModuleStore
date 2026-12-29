package io.github.daivietpda.recentapps;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.RemoteException;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** The settings, at the right edge, so that the cards show every change at once. */
final class SettingsPanel extends LinearLayout {
    private static final int MAIN = 0, TILES = 1, BACKGROUND = 2;
    private static final int STEP = 5;
    private static final int ACCENT = 0xff7fd3f0;
    private static final int CHOOSE_TIMEOUT = 10000;  // milliseconds

    private final Prefs prefs;
    private final Runnable changed;
    private final Runnable closed;
    private final TextView title;
    private final LinearLayout rows;
    private final Runnable giveUp = () -> choose(null);
    private int page;
    private Choice homeRow;
    private Button buttonRow;
    private boolean choosing;

    SettingsPanel(Context context, Prefs prefs, Runnable changed, Runnable closed) {
        super(context);
        this.prefs = prefs;
        this.changed = changed;
        this.closed = closed;
        setOrientation(VERTICAL);
        setBackgroundColor(0xf5303338);
        title = new TextView(context);
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.BOTTOM);
        title.setPadding(dp(28), 0, dp(20), dp(18));
        title.setBackgroundColor(0xff282a2e);
        addView(title, new LayoutParams(LayoutParams.MATCH_PARENT, dp(104)));
        rows = new LinearLayout(context);
        rows.setOrientation(VERTICAL);
        addView(rows, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    void open() {
        setVisibility(VISIBLE);
        show(MAIN, 0);
    }

    /** One page back, or the end. */
    void back() {
        if (page == MAIN) closed.run();
        else show(MAIN, page == TILES ? 0 : 1);
    }

    private void show(int wanted, int focused) {
        page = wanted;
        rows.removeAllViews();
        switch (page) {
            case MAIN:
                title.setText(R.string.settings_title);
                section(R.string.tiles);
                link(R.string.tiles_settings, TILES);
                section(R.string.background);
                link(R.string.background_settings, BACKGROUND);
                section(R.string.remote);
                homeRow = new Choice(R.string.home, new int[]{R.string.home_nothing, R.string.home_window},
                        () -> setting(Link.HOME, Link.ASK, 1), value -> setting(Link.HOME, value, 1));
                rows.addView(homeRow);
                buttonRow = new Button();
                rows.addView(buttonRow);
                rows.addView(new Action(R.string.reset, () -> {
                    prefs.reset();
                    changed.run();
                }));
                break;
            case TILES:
                title.setText(R.string.tiles_settings);
                rows.addView(new Choice(R.string.type,
                        new int[]{R.string.type_vertical, R.string.type_horizontal, R.string.type_perspective},
                        () -> prefs.type, value -> prefs.type = value));
                rows.addView(new Slider(R.string.size, Prefs.MIN_SIZE, Prefs.MAX_SIZE,
                        () -> prefs.size, value -> prefs.size = value));
                rows.addView(new Slider(R.string.unfocused, Prefs.MIN_UNFOCUSED, Prefs.MAX_UNFOCUSED,
                        () -> prefs.unfocused, value -> prefs.unfocused = value));
                rows.addView(new Slider(R.string.spacing, Prefs.MIN_SPACING, Prefs.MAX_SPACING,
                        () -> prefs.spacing, value -> prefs.spacing = value));
                rows.addView(new Choice(R.string.loop, new int[]{R.string.off, R.string.on},
                        () -> prefs.loop ? 1 : 0, value -> prefs.loop = value == 1));
                break;
            case BACKGROUND:
                title.setText(R.string.background_settings);
                rows.addView(new Choice(R.string.background, new int[]{R.string.blue, R.string.purple, R.string.rainbow},
                        () -> prefs.background, value -> prefs.background = value));
                rows.addView(new Slider(R.string.background_opacity, 0, 100,
                        () -> prefs.opacity, value -> prefs.opacity = value));
                rows.addView(new Slider(R.string.tint_opacity, 0, 100, () -> prefs.tint, value -> prefs.tint = value));
                break;
        }
        for (int i = 0, row = 0; i < rows.getChildCount(); i++) {
            View view = rows.getChildAt(i);
            if (view.isFocusable() && row++ == focused) view.requestFocus();
        }
    }

    // The remote. The daemon looks at the buttons, so it also keeps these settings.

    private static int setting(int which, int value, int otherwise) {
        try {
            return Link.setting(which, value);
        } catch (RemoteException | RuntimeException e) {
            Log.w("RecentApps", "No daemon for the buttons");
            return otherwise;
        }
    }

    /** The daemon may come later than this page. */
    void showButtons() {
        if (page != MAIN) return;
        homeRow.show();
        buttonRow.show();
    }

    /** Whether the next button that is pressed is the one that will open the window. */
    boolean choosing() {
        return choosing;
    }

    /** @param event null when the user took too long */
    void choose(KeyEvent event) {
        String name = event == null ? "BACK" : KeyEvent.keyCodeToString(event.getKeyCode()).replace("KEYCODE_", "");
        // The window needs these itself, and a button without a number cannot be told from others.
        boolean back = name.equals("BACK");
        if (!back && (name.startsWith("DPAD_") || name.startsWith("VOLUME_") || name.equals("ENTER") || name.equals("MENU")
                || event.getScanCode() <= 0)) return;
        choosing = false;
        removeCallbacks(giveUp);
        if (!back) {
            prefs.button = name;
            prefs.save();
            setting(Link.BUTTON, event.getScanCode(), 0);
        }
        buttonRow.show();
    }

    private void section(int text) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextColor(ACCENT);
        view.setTextSize(14);
        view.setPadding(dp(28), dp(16), dp(20), dp(6));
        rows.addView(view);
    }

    private void link(int text, int to) {
        rows.addView(new Action(text, () -> show(to, 0)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(int size, int color) {
        TextView view = new TextView(getContext());
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private abstract class Row extends LinearLayout {
        Row(int name) {
            super(SettingsPanel.this.getContext());
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setFocusable(true);
            setMinimumHeight(dp(52));
            setPadding(dp(28), dp(9), dp(20), dp(9));
            StateListDrawable background = new StateListDrawable();
            background.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(0xff575a61));
            background.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
            setBackground(background);
            TextView label = text(17, Color.WHITE);
            label.setText(name);
            addView(label);
            setOnClickListener(view -> change(1, true));
        }

        /** By a press on Left or Right, or on OK, which goes round. */
        abstract void change(int by, boolean round);

        @Override
        public boolean onKeyDown(int code, KeyEvent event) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                change(code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1, false);
                return true;
            }
            return super.onKeyDown(code, event);
        }
    }

    private final class Action extends Row {
        private final Runnable action;

        Action(int name, Runnable action) {
            super(name);
            this.action = action;
        }

        @Override
        void change(int by, boolean round) {
            if (round) action.run();
        }
    }

    private final class Choice extends Row {
        private final int[] names;
        private final IntSupplier get;
        private final IntConsumer set;
        private final TextView value;

        Choice(int name, int[] names, IntSupplier get, IntConsumer set) {
            super(name);
            this.names = names;
            this.get = get;
            this.set = set;
            value = text(14, 0xffc4c7cc);
            addView(value);
            show();
        }

        void show() {
            value.setText(names[get.getAsInt()]);
        }

        @Override
        void change(int by, boolean round) {
            int next = get.getAsInt() + by;
            if (round) next = Math.floorMod(next, names.length);
            if (next < 0 || next >= names.length) return;
            set.accept(next);
            value.setText(names[next]);
            prefs.save();
            changed.run();
        }
    }

    private final class Button extends Row {
        private final TextView value = text(14, 0xffc4c7cc);

        Button() {
            super(R.string.button);
            addView(value);
            show();
        }

        void show() {
            int number = setting(Link.BUTTON, Link.ASK, 0);
            if (choosing) value.setText(R.string.button_press);
            else if (number == 0) value.setText(R.string.button_none);
            else value.setText(getContext().getString(R.string.button_is,
                    prefs.button.isEmpty() || prefs.button.equals("UNKNOWN") ? String.valueOf(number) : prefs.button));
        }

        /** OK waits for a button, and Left takes it away. */
        @Override
        void change(int by, boolean round) {
            if (round) {
                choosing = true;
                postDelayed(giveUp, CHOOSE_TIMEOUT);
            } else if (by < 0) {
                setting(Link.BUTTON, 0, 0);
            }
            show();
        }
    }

    private final class Slider extends Row {
        private final int min, max;
        private final IntSupplier get;
        private final IntConsumer set;
        private final ProgressBar bar;
        private final TextView value;

        Slider(int name, int min, int max, IntSupplier get, IntConsumer set) {
            super(name);
            this.min = min;
            this.max = max;
            this.get = get;
            this.set = set;
            LinearLayout line = new LinearLayout(getContext());
            line.setGravity(Gravity.CENTER_VERTICAL);
            bar = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(max - min);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            line.addView(bar, new LayoutParams(0, dp(16), 1));
            value = text(15, Color.WHITE);
            value.setGravity(Gravity.END);
            line.addView(value, new LayoutParams(dp(52), LayoutParams.WRAP_CONTENT));
            addView(line, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            show();
        }

        private void show() {
            bar.setProgress(get.getAsInt() - min);
            value.setText(String.valueOf(get.getAsInt()));
        }

        @Override
        void change(int by, boolean round) {
            if (round) return;
            int next = Math.max(min, Math.min(max, get.getAsInt() + by * STEP));
            if (next == get.getAsInt()) return;
            set.accept(next);
            show();
            prefs.save();
            changed.run();
        }
    }
}
