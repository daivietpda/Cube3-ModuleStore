package io.github.daivietpda.recentapps;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.RemoteException;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The recent apps: go to one, close one or close all. */
public final class RecentsActivity extends Activity implements Link.Listener {
    /** An extra that opens the settings as well. */
    private static final String SETTINGS = "settings";
    private static final String TAG = "RecentApps";
    private static final int MAX_CARDS = 20;
    private static final int LINK_TIMEOUT = 6000;  // milliseconds

    // The pictures take a while, and a press must not wait for them.
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final ExecutorService commands = Executors.newSingleThreadExecutor();

    private Prefs prefs;
    private FrameLayout root;
    private Backdrop backdrop;
    private CardStrip strip;
    private ImageView closeAll;
    private TextView hint;
    private TextView message;
    private SettingsPanel settings;
    private boolean loading;
    private boolean leaving;
    private boolean onButton;
    private int front = -1;
    private boolean frontClosed;
    private int pressed;
    private int held;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        root = new FrameLayout(this);
        root.setFocusable(true);
        root.setDefaultFocusHighlightEnabled(false);
        backdrop = new Backdrop(this);
        root.addView(backdrop, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        strip = new CardStrip(this, prefs);
        root.addView(strip, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        message = text(20);
        root.addView(message, new FrameLayout.LayoutParams(dp(560), LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        closeAll = new ImageView(this);
        closeAll.setImageResource(R.drawable.close);
        closeAll.setContentDescription(getString(R.string.close_all));
        root.addView(closeAll, new FrameLayout.LayoutParams(dp(40), dp(40)));
        hint = text(13);
        hint.setAlpha(0.75f);
        root.addView(hint, new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        settings = new SettingsPanel(this, prefs, this::refresh, this::closeSettings);
        settings.setVisibility(View.GONE);
        root.addView(settings, new FrameLayout.LayoutParams(dp(330), LayoutParams.MATCH_PARENT, Gravity.END));
        setContentView(root);
        refresh();
        showControls(false);

        root.setAlpha(0);
        root.animate().alpha(1).setDuration(160);
        root.postDelayed(() -> {
            if (!loading) say(R.string.no_daemon);
        }, LINK_TIMEOUT);
        Link.listen(this);
        if (getIntent().getBooleanExtra(SETTINGS, false)) openSettings();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        // The button that opened this also closes it, unless the user is choosing it again.
        if (settings.isShown() && settings.choosing()) return;
        if (intent.getBooleanExtra(SETTINGS, false)) openSettings();
        else leave();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isFinishing()) finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Link.listen(null);
        loader.shutdownNow();
        commands.shutdown();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(int size) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        view.setShadowLayer(6, 0, 1, 0xcc000000);
        return view;
    }

    private boolean vertical() {
        return prefs.type == Prefs.VERTICAL;
    }

    private void refresh() {
        backdrop.show(prefs);
        strip.refresh();
        FrameLayout.LayoutParams place = (FrameLayout.LayoutParams) closeAll.getLayoutParams();
        place.gravity = vertical() ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        place.setMargins(0, 0, vertical() ? dp(72) : 0, vertical() ? 0 : dp(56));
        closeAll.setLayoutParams(place);
        // Beside the column, or below the row.
        place = (FrameLayout.LayoutParams) hint.getLayoutParams();
        place.gravity = Gravity.BOTTOM | (vertical() ? Gravity.END : Gravity.CENTER_HORIZONTAL);
        place.setMargins(0, 0, vertical() ? dp(24) : 0, dp(20));
        hint.setLayoutParams(place);
        hint.setText(vertical() ? R.string.hint_vertical : R.string.hint);
    }

    private void showControls(boolean shown) {
        closeAll.setVisibility(shown ? View.VISIBLE : View.INVISIBLE);
        hint.setVisibility(shown ? View.VISIBLE : View.INVISIBLE);
        chooseButton(false);
    }

    private void chooseButton(boolean chosen) {
        onButton = chosen;
        closeAll.setBackgroundResource(chosen ? R.drawable.close_chosen : R.drawable.close_other);
        closeAll.setImageTintList(android.content.res.ColorStateList.valueOf(chosen ? 0xff202226 : Color.WHITE));
        closeAll.animate().scaleX(chosen ? 1.25f : 1).scaleY(chosen ? 1.25f : 1).setDuration(120);
        strip.setActive(!chosen);
        if (chosen) root.announceForAccessibility(closeAll.getContentDescription());
    }

    private void say(int text) {
        message.setText(text);
        showControls(false);
    }

    // Loading

    @Override
    public void onLink() {
        if (isFinishing()) return;
        if (settings.isShown()) settings.showButtons();
        if (loading) return;
        loading = true;
        loader.execute(this::load);
    }

    private void load() {
        try {
            Link.Tasks tasks = Link.tasks();
            Apps apps = new Apps(this);
            List<Apps.App> found = new ArrayList<>();
            for (Link.Task task : tasks.list) {
                Apps.App app = apps.find(task);
                if (app != null && found.size() < MAX_CARDS) found.add(app);
            }
            // The app that the user comes from is the first one, so the one before it is wanted.
            int chosen = found.size() > 1 && found.get(0).task == tasks.front ? 1 : 0;
            List<Card> cards = new ArrayList<>();
            runOnUiThread(() -> {
                front = tasks.front;
                for (Apps.App app : found) cards.add(new Card(this, app));
                strip.show(cards, chosen);
                if (found.isEmpty()) say(R.string.empty);
                else showControls(true);
            });
            for (int step = 0; step < found.size() && !isFinishing(); step++) {
                // From the chosen card to both sides, because those are seen first.
                int place = Math.floorMod(chosen + (step % 2 == 0 ? -step / 2 : step / 2 + 1), found.size());
                Apps.App app = found.get(place);
                String label = app.label(this);
                Drawable icon = app.icon(this);
                Bitmap picture = picture(app.task);
                Drawable banner = picture == null ? app.banner(this) : null;
                runOnUiThread(() -> {
                    Card card = cards.get(place);
                    if (picture != null) card.setPicture(picture);
                    card.setApp(label, icon, banner);
                });
            }
        } catch (RemoteException | RuntimeException e) {
            Log.e(TAG, "Cannot load the recent apps", e);
            runOnUiThread(() -> {
                if (strip.isEmpty()) say(R.string.no_daemon);
            });
        }
    }

    private static Bitmap picture(int task) throws RemoteException {
        byte[] jpeg = Link.picture(task);
        if (jpeg == null) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
    }

    // The remote

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        boolean first = down && event.getRepeatCount() == 0;
        if (settings.isShown() && settings.choosing()) {
            if (first) settings.choose(event);
            return true;
        }
        if (code == held) {  // It opened the settings, which must not see the rest of the press.
            if (!down) held = 0;
            return true;
        }
        // Not every remote has a Menu button, so holding OK is the same.
        if (down && event.isLongPress() && pressed == code && isOk(code) && !settings.isShown() && !leaving) {
            pressed = 0;
            held = code;
            openSettings();
            return true;
        }
        // These act when they come up, so that the app that comes next does not get half a press.
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU || !settings.isShown() && isOk(code)) {
            if (first) pressed = code;
            else if (!down && pressed == code) {
                pressed = 0;
                if (!event.isCanceled()) press(code);
            }
            return true;
        }
        if (settings.isShown()) return super.dispatchKeyEvent(event);
        int previous = vertical() ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_LEFT;
        int next = vertical() ? KeyEvent.KEYCODE_DPAD_DOWN : KeyEvent.KEYCODE_DPAD_RIGHT;
        int close = vertical() ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_UP;
        int button = vertical() ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_DOWN;
        if (code != previous && code != next && code != close && code != button) return super.dispatchKeyEvent(event);
        if (!down || leaving || strip.isEmpty()) return true;
        if (onButton) {
            if (code == close && first) chooseButton(false);
        } else if (code == previous || code == next) {
            strip.move(code == next ? 1 : -1);
        } else if (first) {
            if (code == button) chooseButton(true);
            else closeChosen();
        }
        return true;
    }

    private static boolean isOk(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A;
    }

    private void press(int code) {
        if (leaving) return;
        if (settings.isShown()) {
            if (code == KeyEvent.KEYCODE_BACK) settings.back();
            else closeSettings();
        } else if (code == KeyEvent.KEYCODE_BACK) {
            leave();
        } else if (code == KeyEvent.KEYCODE_MENU) {
            openSettings();
        } else if (onButton) {
            closeAll();
        } else if (strip.chosen() != null) {
            open(strip.chosen().app);
        }
    }

    private void openSettings() {
        settings.open();
    }

    private void closeSettings() {
        settings.setVisibility(View.GONE);
        root.requestFocus();
    }

    // What the user wants

    private void open(Apps.App app) {
        leaving = true;
        if (app.task == front) {  // It is still there, right behind this.
            end();
            return;
        }
        commands.execute(() -> {
            boolean opened = false;
            try {
                opened = Link.open(app.task);
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "Cannot open the task", e);
            }
            boolean good = opened;
            runOnUiThread(() -> {
                if (!good) {
                    try {
                        startActivity(app.launch());
                    } catch (ActivityNotFoundException | SecurityException e) {
                        Log.w(TAG, "Cannot open the app", e);
                    }
                }
                end();
            });
        });
    }

    private void closeChosen() {
        Card card = strip.chosen();
        strip.closeChosen();
        close(card.app);
        if (strip.isEmpty()) goHome();
    }

    private void closeAll() {
        leaving = true;
        List<Card> cards = new ArrayList<>(strip.cards());
        for (Card card : cards) close(card.app);
        strip.closeAll(this::goHome);
    }

    private void close(Apps.App app) {
        if (app.task == front) frontClosed = true;
        commands.execute(() -> {
            try {
                Link.close(app.task);
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "Cannot close the task", e);
            }
        });
    }

    /** Back to where the user came from, unless that is closed. */
    private void leave() {
        if (frontClosed) goHome();
        else end();
    }

    private void goHome() {
        leaving = true;
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        end();
    }

    private void end() {
        leaving = true;
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }
}
