package io.github.daivietpda.recentapps;

import android.content.Context;
import android.content.pm.PackageManager;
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
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** The settings, at the right edge, so that the cards show every change at once. */
final class SettingsPanel extends LinearLayout {
    private static final int MAIN = 0, TILES = 1, BACKGROUND = 2, BUTTONS = 3, APPS = 4;
    private static final int STEP = 5;
    private static final int ACCENT = 0xff7fd3f0;
    private static final int CHOOSE_TIMEOUT = 10000;  // milliseconds

    private final Prefs prefs;
    private final Runnable changed;
    private final Runnable closed;
    private final TextView title;
    private final LinearLayout rows;
    private final ScrollView scroll;
    private final Runnable giveUp = () -> choose(null);
    private int page;
    private Choice homeRow;
    private Action addRow;
    private boolean choosing;
    /** The button that gets an app, and its row on the page before. */
    private Buttons.Button button;
    private int buttonRow;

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
        scroll = new ScrollView(context);
        scroll.setFocusable(false);
        scroll.addView(rows);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
    }

    void open() {
        setVisibility(VISIBLE);
        show(MAIN, 0);
    }

    /** One page back, or the end. */
    void back() {
        if (page == MAIN) closed.run();
        else if (page == APPS) show(BUTTONS, buttonRow);
        else show(MAIN, page == TILES ? 0 : page == BACKGROUND ? 1 : 3);
    }

    private void show(int wanted, int focused) {
        page = wanted;
        rows.removeAllViews();
        scroll.scrollTo(0, 0);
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
                link(R.string.buttons, BUTTONS);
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
            case BUTTONS:
                title.setText(R.string.buttons);
                showAllButtons();
                break;
            case APPS:
                title.setText(getContext().getString(R.string.button_opens, button.name));
                showApps();
                break;
        }
        focus(focused);
    }

    private void focus(int wanted) {
        for (int i = 0, row = 0; i < rows.getChildCount(); i++) {
            View view = rows.getChildAt(i);
            if (view.isFocusable() && row++ == wanted) view.requestFocus();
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
        if (page == MAIN) homeRow.show();
        else if (page == BUTTONS && !choosing) show(BUTTONS, 0);
    }

    private void showAllButtons() {
        List<Buttons.Button> all;
        try {
            all = Link.buttons();
        } catch (RemoteException | RuntimeException e) {
            Log.w("RecentApps", "No daemon for the buttons");
            all = new ArrayList<>();
        }
        boolean others = false;
        int row = 0;
        for (Buttons.Button one : all) {
            if (row == 0) section(R.string.buttons_own);
            if (!one.own && !others) {
                others = true;
                section(R.string.buttons_others);
            }
            int at = row++;
            Action action = new Action(one.name, () -> {
                button = one;
                buttonRow = at;
                show(APPS, 0);
            });
            action.tell(name(one.target));
            rows.addView(action);
        }
        if (all.isEmpty()) return;
        section(R.string.buttons_more);
        addRow = new Action(getContext().getString(R.string.button_add), this::startChoosing);
        addRow.tell(getContext().getString(R.string.button_add_hint));
        rows.addView(addRow);
        rows.addView(new Action(R.string.buttons_reset, () -> {
            try {
                Link.resetButtons();
            } catch (RemoteException | RuntimeException e) {
                Log.w("RecentApps", "Cannot reset the buttons", e);
            }
            show(BUTTONS, 0);
        }));
    }

    /** What the user calls it. */
    private String name(String target) {
        if (target.equals(Buttons.NOTHING)) return getContext().getString(R.string.opens_nothing);
        if (target.equals(Buttons.RECENTS)) return getContext().getString(R.string.opens_recents);
        if (target.equals(Buttons.SETTINGS)) return getContext().getString(R.string.opens_settings);
        String app = target.split("/")[0];
        PackageManager packages = getContext().getPackageManager();
        try {
            return packages.getApplicationLabel(packages.getApplicationInfo(app, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return getContext().getString(R.string.opens_missing, app);
        }
    }

    private void showApps() {
        choice(Buttons.NOTHING, name(Buttons.NOTHING));
        choice(Buttons.RECENTS, name(Buttons.RECENTS));
        choice(Buttons.SETTINGS, name(Buttons.SETTINGS));
        Buttons.Button mine = button;
        // The names of all apps take a while.
        new Thread(() -> {
            List<Apps.Choice> apps = new Apps(getContext()).choices(getContext());
            post(() -> {
                if (page != APPS || button != mine) return;
                section(R.string.apps);
                int first = rows.getFocusedChild() == rows.getChildAt(0) ? 3 : -1;
                for (Apps.Choice app : apps) {
                    choice(app.target, app.label);
                    boolean chosen = app.target.split("/")[0].equals(mine.target.split("/")[0]);
                    if (chosen && first >= 0) focus(first);
                    if (first >= 0) first++;
                }
            });
        }).start();
        if (mine.target.equals(Buttons.RECENTS)) post(() -> focus(1));
        else if (mine.target.equals(Buttons.SETTINGS)) post(() -> focus(2));
    }

    private void choice(String target, String label) {
        boolean now = target.isEmpty() ? button.target.isEmpty() : target.split("/")[0].equals(button.target.split("/")[0]);
        rows.addView(new Action(now ? "✓ " + label : label, () -> {
            try {
                Link.assign(button, target);
            } catch (RemoteException | RuntimeException e) {
                Log.w("RecentApps", "Cannot save the button", e);
            }
            show(BUTTONS, buttonRow);
        }));
    }

    private void startChoosing() {
        try {
            Link.choose(true);
        } catch (RemoteException | RuntimeException e) {
            return;
        }
        choosing = true;
        addRow.tell(getContext().getString(R.string.button_press));
        postDelayed(giveUp, CHOOSE_TIMEOUT);
    }

    /** Whether the next button that is pressed is the one that gets an app. */
    boolean choosing() {
        return choosing;
    }

    /** @param event null when the user took too long */
    void choose(KeyEvent event) {
        Buttons.Button found = null;
        int row = 0;
        try {
            if (event != null && event.getKeyCode() != KeyEvent.KEYCODE_BACK) {
                // Android gives many buttons the same number, but the daemon can tell them apart.
                String[] last = Link.last();
                if (last[0].isEmpty() || Buttons.taken(last[1])) {
                    addRow.tell(getContext().getString(R.string.button_taken));
                    return;
                }
                List<Buttons.Button> all = Link.buttons();
                for (Buttons.Button one : all) {
                    if (one.id.equals(last[0])) {
                        found = one;
                        break;
                    }
                    row++;
                }
                String number = last[0].substring(last[0].lastIndexOf(':') + 1);
                if (found == null) {
                    found = new Buttons.Button(last[0], last[1].isEmpty() ? getContext().getString(R.string.button_name, number) : last[1],
                            Buttons.NOTHING, false);
                }
            }
            Link.choose(false);
        } catch (RemoteException | RuntimeException e) {
            Log.w("RecentApps", "Cannot choose a button", e);
        }
        choosing = false;
        removeCallbacks(giveUp);
        if (found == null) {
            addRow.tell(getContext().getString(R.string.button_add_hint));
            return;
        }
        button = found;
        buttonRow = row;
        show(APPS, 0);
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
        Row(CharSequence name) {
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
        private TextView note;

        Action(int name, Runnable action) {
            this(SettingsPanel.this.getContext().getString(name), action);
        }

        Action(String name, Runnable action) {
            super(name);
            this.action = action;
        }

        /** A second line. */
        void tell(String text) {
            if (note == null) addView(note = text(14, 0xffc4c7cc));
            note.setText(text);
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
            super(SettingsPanel.this.getContext().getString(name));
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

    private final class Slider extends Row {
        private final int min, max;
        private final IntSupplier get;
        private final IntConsumer set;
        private final ProgressBar bar;
        private final TextView value;

        Slider(int name, int min, int max, IntSupplier get, IntConsumer set) {
            super(SettingsPanel.this.getContext().getString(name));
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
