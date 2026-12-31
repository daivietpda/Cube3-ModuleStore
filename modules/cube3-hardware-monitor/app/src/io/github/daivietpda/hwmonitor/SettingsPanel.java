package io.github.daivietpda.hwmonitor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** The settings. Every change shows at once in the window or the message. */
final class SettingsPanel extends LinearLayout {
    private static final int MAIN = 0, WINDOW = 1, MESSAGE = 2;
    private static final int ACCENT = 0xff7fd3f0, GREY = 0xffc4c7cc;

    private final Prefs prefs;
    private final TextView title;
    private final ScrollView scroll;
    private final LinearLayout rows;
    private int page;

    SettingsPanel(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        setOrientation(VERTICAL);
        setBackgroundColor(0xf5303338);
        title = text(24, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.BOTTOM);
        title.setPadding(dp(24), 0, dp(20), dp(16));
        title.setBackgroundColor(0xff282a2e);
        addView(title, new LayoutParams(LayoutParams.MATCH_PARENT, dp(92)));
        rows = new LinearLayout(context);
        rows.setOrientation(VERTICAL);
        rows.setPadding(0, 0, 0, dp(16));
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(rows);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
    }

    void open() {
        show(MAIN, 0);
    }

    /** One page back; false when there is none. */
    boolean back() {
        if (page == MAIN) return false;
        show(MAIN, page);  // the pages are in the order of their rows, after the switch
        return true;
    }

    private void show(int wanted, int focused) {
        page = wanted;
        rows.removeAllViews();
        scroll.scrollTo(0, 0);
        switch (page) {
            case MAIN:
                title.setText(R.string.app_name);
                rows.addView(new Toggle(R.string.shown, R.string.shown_hint, true, Prefs.SHOWN, 1));
                rows.addView(new Action(R.string.window_settings, 0, () -> show(WINDOW, 0)));
                rows.addView(new Action(R.string.message_settings, R.string.message_hint, () -> show(MESSAGE, 0)));
                section(R.string.network);
                item(R.string.network_usage, Item.NETWORK);
                item(R.string.wifi, Item.WIFI);
                item(R.string.ip, Item.IP);
                item(R.string.mac, Item.MAC);
                rows.addView(new Toggle(R.string.bytes, 0, true, Prefs.BYTES, 1));
                section(R.string.processor);
                item(R.string.temperature, Item.TEMPERATURE);
                item(R.string.frequency, Item.FREQUENCY);
                item(R.string.load, Item.LOAD);
                item(R.string.ram, Item.RAM);
                item(R.string.app, Item.APP);
                section(R.string.other);
                item(R.string.input, Item.INPUT);
                item(R.string.delay, Item.DELAY);
                item(R.string.display, Item.DISPLAY);
                item(R.string.color, Item.COLOR);
                item(R.string.audio, Item.AUDIO);
                item(R.string.hdcp, Item.HDCP);
                item(R.string.video, Item.VIDEO);
                item(R.string.dropped, Item.DROPPED);
                item(R.string.dolby, Item.DOLBY);
                item(R.string.uptime, Item.UPTIME);
                item(R.string.root, Item.ROOT);
                rows.addView(new Action(R.string.reset, 0, () -> {
                    prefs.reset();
                    changed();
                    show(MAIN, 0);
                }));
                break;
            case WINDOW:
                title.setText(R.string.window_settings);
                rows.addView(new Slider(R.string.across, Prefs.ACROSS, 5));
                rows.addView(new Slider(R.string.down, Prefs.DOWN, 5));
                rows.addView(new Slider(R.string.size, Prefs.SIZE, 1));
                rows.addView(new Slider(R.string.opacity, Prefs.OPACITY, 5));
                rows.addView(new Toggle(R.string.headers, 0, true, Prefs.HEADERS, 1));
                break;
            case MESSAGE:
                title.setText(R.string.message_settings);
                rows.addView(new Toggle(R.string.tells_display, 0, true, Prefs.TELLS_DISPLAY, 1));
                rows.addView(new Toggle(R.string.tells_audio, 0, true, Prefs.TELLS_AUDIO, 1));
                rows.addView(new Choice(R.string.message_color, Prefs.MESSAGE_COLOR, Message.COLOR_NAMES));
                rows.addView(new Choice(R.string.message_place, Prefs.MESSAGE_TOP, new int[]{R.string.bottom, R.string.top}));
                rows.addView(new Slider(R.string.message_time, Prefs.MESSAGE_TIME, 1));
                rows.addView(new Slider(R.string.size, Prefs.MESSAGE_SIZE, 1));
                rows.addView(new Slider(R.string.opacity, Prefs.MESSAGE_OPACITY, 5));
                rows.addView(new Action(R.string.message_now, 0, () -> Link.send(Link.MESSAGE, prefs)));
                break;
        }
        for (int i = 0, row = 0; i < rows.getChildCount(); i++) {
            View view = rows.getChildAt(i);
            if (view.isFocusable() && row++ == focused) view.requestFocus();
        }
    }

    private void changed() {
        Overlay.of(getContext()).settingsChanged();
        // How the message looks can only be seen when it is there.
        Link.send(page == MESSAGE ? Link.MESSAGE : Link.CHANGED, prefs);
    }

    private void section(int name) {
        TextView view = text(14, ACCENT);
        view.setText(name);
        view.setPadding(dp(24), dp(14), dp(20), dp(4));
        rows.addView(view);
    }

    private void item(int name, int item) {
        rows.addView(new Toggle(name, 0, false, Prefs.ITEMS, item));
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
        /** Under each other, at the left. */
        final LinearLayout texts;

        Row(int name) {
            super(SettingsPanel.this.getContext());
            setGravity(Gravity.CENTER_VERTICAL);
            setFocusable(true);
            setMinimumHeight(dp(44));
            setPadding(dp(24), dp(7), dp(20), dp(7));
            StateListDrawable background = new StateListDrawable();
            background.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(0xff575a61));
            background.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
            setBackground(background);
            texts = new LinearLayout(getContext());
            texts.setOrientation(VERTICAL);
            addView(texts, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            TextView label = text(16, Color.WHITE);
            label.setText(name);
            texts.addView(label);
            setOnClickListener(view -> change(1, true));
        }

        void hint(int text) {
            if (text == 0) return;
            TextView view = text(12, GREY);
            view.setText(text);
            texts.addView(view);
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

        Action(int name, int hint, Runnable action) {
            super(name);
            this.action = action;
            hint(hint);
        }

        @Override
        void change(int by, boolean round) {
            if (round) action.run();
        }
    }

    /** One bit of a setting: a switch for how things are done, a check box for what is shown. */
    private final class Toggle extends Row {
        private final String setting;
        private final int bit;
        private final CompoundButton button;

        Toggle(int name, int hint, boolean isSwitch, String setting, int bit) {
            super(name);
            this.setting = setting;
            this.bit = bit;
            hint(hint);
            button = isSwitch ? new Switch(getContext()) : new CheckBox(getContext());
            button.setFocusable(false);
            button.setClickable(false);
            button.setChecked((prefs.get(setting) & bit) != 0);
            addView(button);
        }

        @Override
        void change(int by, boolean round) {
            if (!round) return;
            prefs.set(setting, prefs.get(setting) ^ bit);
            button.setChecked((prefs.get(setting) & bit) != 0);
            changed();
        }
    }

    private final class Choice extends Row {
        private final String setting;
        private final int[] names;
        private final TextView value;

        Choice(int name, String setting, int[] names) {
            super(name);
            this.setting = setting;
            this.names = names;
            value = text(13, GREY);
            texts.addView(value);
            value.setText(names[prefs.get(setting)]);
        }

        @Override
        void change(int by, boolean round) {
            int next = prefs.get(setting) + by;
            if (round) next = Math.floorMod(next, names.length);
            if (next < 0 || next >= names.length) return;
            prefs.set(setting, next);
            value.setText(names[next]);
            changed();
        }
    }

    private final class Slider extends Row {
        private final String setting;
        private final int step;
        private final ProgressBar bar;
        private final TextView value;

        Slider(int name, String setting, int step) {
            super(name);
            this.setting = setting;
            this.step = step;
            LinearLayout line = new LinearLayout(getContext());
            line.setGravity(Gravity.CENTER_VERTICAL);
            bar = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(Prefs.max(setting) - Prefs.min(setting));
            bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(Color.WHITE));
            line.addView(bar, new LayoutParams(0, dp(16), 1));
            value = text(14, Color.WHITE);
            value.setGravity(Gravity.END);
            line.addView(value, new LayoutParams(dp(44), LayoutParams.WRAP_CONTENT));
            texts.addView(line, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            show();
        }

        private void show() {
            bar.setProgress(prefs.get(setting) - Prefs.min(setting));
            value.setText(String.valueOf(prefs.get(setting)));
        }

        @Override
        void change(int by, boolean round) {
            if (round) return;
            int now = prefs.get(setting);
            int next = Math.max(Prefs.min(setting), Math.min(Prefs.max(setting), now + by * step));
            if (next == now) return;
            prefs.set(setting, next);
            show();
            changed();
        }
    }
}
