package io.github.daivietpda.hwmonitor;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The window with the values, over all apps. Only for the main thread. */
final class Overlay {
    private static final int ACCENT = 0xff7fd3f0;

    /** One line of the window. */
    private enum Line {
        DOWN(Item.NETWORK, R.string.network, R.drawable.down),
        UP(Item.NETWORK, R.string.network, R.drawable.up),
        WIFI(Item.WIFI, R.string.network, R.drawable.wifi, true),
        IP(Item.IP, R.string.network, R.drawable.ip),
        MAC(Item.MAC, R.string.network, R.drawable.mac),
        TEMPERATURE(Item.TEMPERATURE, R.string.processor, R.drawable.temperature),
        FREQUENCY(Item.FREQUENCY, R.string.processor, R.drawable.frequency),
        LOAD(Item.LOAD, R.string.processor, R.drawable.load),
        RAM(Item.RAM, R.string.processor, R.drawable.ram),
        APP(Item.APP, R.string.processor, R.drawable.app, true),
        APP_MEMORY(Item.APP, R.string.processor, R.drawable.app_memory, true),
        INPUT(Item.INPUT, R.string.other, R.drawable.input, true),
        DELAY(Item.DELAY, R.string.other, R.drawable.delay, true),
        DISPLAY(Item.DISPLAY, R.string.other, R.drawable.display),
        COLOR(Item.COLOR, R.string.other, R.drawable.color),
        AUDIO(Item.AUDIO, R.string.other, R.drawable.audio),
        HDCP(Item.HDCP, R.string.other, R.drawable.hdcp),
        VIDEO(Item.VIDEO, R.string.other, R.drawable.video, true),
        DROPPED(Item.DROPPED, R.string.other, R.drawable.dropped, true),
        DOLBY(Item.DOLBY, R.string.other, R.drawable.dolby, true),
        UPTIME(Item.UPTIME, R.string.other, R.drawable.uptime),
        ROOT(Item.ROOT, R.string.other, R.drawable.root);

        final int item, header, icon;
        /** Often there is nothing to tell, such as when no film plays, and then no line for it either. */
        final boolean comesAndGoes;

        Line(int item, int header, int icon) {
            this(item, header, icon, false);
        }

        Line(int item, int header, int icon, boolean comesAndGoes) {
            this.item = item;
            this.header = header;
            this.icon = icon;
            this.comesAndGoes = comesAndGoes;
        }

        /** Null when the value is not known, at least not yet. */
        String text(Context context, Bundle values, Locale locale, boolean bytes) {
            switch (this) {
                case DOWN:
                    return values.containsKey(Sensors.DOWN) ? Reading.speed(locale, values.getLong(Sensors.DOWN), bytes) : null;
                case UP:
                    return values.containsKey(Sensors.UP) ? Reading.speed(locale, values.getLong(Sensors.UP), bytes) : null;
                case IP:
                    return values.getString(Sensors.IP);
                case MAC:
                    return values.getString(Sensors.MAC);
                case TEMPERATURE:
                    return values.containsKey(Sensors.TEMPERATURE) ? values.getInt(Sensors.TEMPERATURE) + "°C" : null;
                case FREQUENCY:
                    int[] clocks = values.getIntArray(Sensors.FREQUENCY);
                    return clocks == null ? null : Reading.frequency(clocks);
                case LOAD:
                    return values.containsKey(Sensors.LOAD) ? values.getInt(Sensors.LOAD) + "%" : null;
                case RAM:
                    return values.containsKey(Sensors.TOTAL)
                            ? Reading.memory(locale, values.getLong(Sensors.USED), values.getLong(Sensors.TOTAL)) : null;
                case APP:
                    return values.getString(Sensors.APP);
                case APP_MEMORY:
                    return values.containsKey(Sensors.APP_MEMORY) ? Reading.memory(locale, values.getLong(Sensors.APP_MEMORY)) : null;
                case INPUT:
                    return Overlay.input(context, values, locale);
                case DELAY:
                    return values.containsKey(Sensors.DELAY) ? context.getString(R.string.delay_time, values.getInt(Sensors.DELAY)) : null;
                case DISPLAY:
                    return Overlay.display(values, locale);
                case COLOR:
                    return values.getString(Sensors.COLOR);
                case WIFI:
                    return values.containsKey(Sensors.WIFI) ? values.getInt(Sensors.WIFI) + " dBm" : null;
                case HDCP:
                    return values.getString(Sensors.HDCP);
                case VIDEO:
                    return values.containsKey(Sensors.VIDEO_CODEC) ? Video.text(locale, values.getString(Sensors.VIDEO_CODEC),
                            values.getInt(Sensors.VIDEO_WIDTH), values.getInt(Sensors.VIDEO_HEIGHT),
                            values.getDouble(Sensors.VIDEO_RATE)) : null;
                case DROPPED:
                    return values.containsKey(Sensors.DROPPED)
                            ? context.getString(R.string.dropped_count, values.getInt(Sensors.DROPPED)) : null;
                case DOLBY:
                    return Overlay.dolby(context, values);
                case AUDIO:
                    return Overlay.audio(context, values);
                case UPTIME:
                    return values.containsKey(Sensors.UPTIME) ? Reading.uptime(values.getLong(Sensors.UPTIME)) : null;
                default:
                    return values.getString(Sensors.ROOT);
            }
        }
    }

    private static Overlay instance;

    private final Context context;
    private final WindowManager windows;
    private final Prefs prefs;
    private final List<Line> lines = new ArrayList<>();
    private final List<TextView> texts = new ArrayList<>();
    private Bundle values = new Bundle();
    private LinearLayout view;
    private WindowManager.LayoutParams place;

    private Overlay(Context context) {
        this.context = context.getApplicationContext();
        windows = this.context.getSystemService(WindowManager.class);
        prefs = new Prefs(this.context);
    }

    static Overlay of(Context context) {
        if (instance == null) instance = new Overlay(context);
        return instance;
    }

    static String display(Bundle values, Locale locale) {
        String resolution = values.getString(Sensors.RESOLUTION);
        return resolution == null ? null : Reading.display(locale, resolution, values.getDouble(Sensors.RATE));
    }

    /** Null when the input is not on the screen. */
    private static String input(Context context, Bundle values, Locale locale) {
        String resolution = values.getString(Sensors.INPUT_RESOLUTION);
        return resolution == null ? null : context.getString(R.string.input_signal, Input.text(locale, resolution,
                values.getDouble(Sensors.INPUT_RATE), values.getString(Sensors.INPUT_COLOR)));
    }

    static String audio(Context context, Bundle values) {
        String audio = values.getString(Sensors.AUDIO);
        return audio == null ? context.getString(R.string.silent) : audio;
    }

    /** Null when no Dolby Vision film plays. */
    static String dolby(Context context, Bundle values) {
        String output = values.getString(Sensors.DOLBY_OUTPUT);
        return output == null ? null : Dolby.text(values.getInt(Sensors.DOLBY_PROFILE), values.getInt(Sensors.DOLBY_LAYER),
                values.getInt(Sensors.DOLBY_COMPOSED), output, context.getString(R.string.base_only));
    }

    static WindowManager.LayoutParams window(int width, String title) {
        WindowManager.LayoutParams window = new WindowManager.LayoutParams(width, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        window.gravity = Gravity.TOP | Gravity.START;
        window.setTitle(title);
        return window;
    }

    /** Black with this opacity in percent. */
    static int shade(int percent) {
        return Color.argb(percent * 255 / 100, 0x16, 0x18, 0x1c);
    }

    void show(Bundle values) {
        this.values = values;
        // The window may have been hidden while these values were on their way.
        if (!prefs.is(Prefs.SHOWN)) return;
        if (view == null) build();
        else fill();
    }

    void settingsChanged() {
        remove();
        // Without any value yet, the first ones are on their way.
        if (prefs.is(Prefs.SHOWN) && !values.isEmpty()) build();
    }

    private void remove() {
        if (view == null) return;
        windows.removeViewImmediate(view);
        view = null;
    }

    private void build() {
        lines.clear();
        texts.clear();
        int size = prefs.get(Prefs.SIZE);
        boolean headers = prefs.is(Prefs.HEADERS);
        Resources resources = context.getResources();
        int unit = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, resources.getDisplayMetrics()));
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(unit / 2, unit / 4, unit / 2, unit / 4);
        list.setBackgroundColor(shade(prefs.get(Prefs.OPACITY)));
        int header = 0;
        for (Line line : Line.values()) {
            if (!prefs.has(line.item)) continue;
            if (headers && header != line.header) {
                TextView title = text(size, ACCENT);
                title.setText(line.header);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                title.setPadding(0, unit / 6, 0, unit / 12);
                list.addView(title, wrap());
            }
            header = line.header;
            TextView text = text(size, Color.WHITE);
            Drawable icon = context.getDrawable(line.icon);
            icon.setBounds(0, 0, unit * 5 / 4, unit * 5 / 4);
            text.setCompoundDrawablesRelative(icon, null, null, null);
            text.setCompoundDrawablePadding(unit * 2 / 5);
            text.setGravity(Gravity.CENTER_VERTICAL);
            text.setPadding(0, unit / 10, 0, unit / 10);
            list.addView(text, wrap());
            lines.add(line);
            texts.add(text);
        }
        if (lines.isEmpty()) return;
        view = list;
        place = window(0, "HardwareMonitor");
        fill();
        try {
            windows.addView(view, place);
        } catch (RuntimeException e) {
            Log.e(Daemon.TAG, "No window", e);
            view = null;
        }
    }

    /** Not the list's own kind, as wide as the list: then a longer text would not make it wider. */
    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private TextView text(int size, int color) {
        TextView text = new TextView(context);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setSingleLine();
        text.setShadowLayer(3, 1, 1, Color.BLACK);
        return text;
    }

    private void fill() {
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        boolean bytes = prefs.is(Prefs.BYTES), changed = false;
        for (int i = 0; i < texts.size(); i++) {
            String text = lines.get(i).text(context, values, locale, bytes);
            if (lines.get(i).comesAndGoes) {
                int visible = text == null ? View.GONE : View.VISIBLE;
                if (texts.get(i).getVisibility() != visible) {
                    texts.get(i).setVisibility(visible);
                    // It may have been the longest.
                    place.width = 0;
                    changed = true;
                }
            }
            if (text == null) text = "…";
            if (text.contentEquals(texts.get(i).getText())) continue;
            texts.get(i).setText(text);
            // The name of another app can be a lot shorter.
            if (lines.get(i) == Line.APP) place.width = 0;
            changed = true;
        }
        if (!changed) return;
        view.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        // It only gets wider, or its right edge would move with every number.
        int width = Math.max(place.width, view.getMeasuredWidth()), height = view.getMeasuredHeight();
        Point screen = new Point();
        windows.getDefaultDisplay().getRealSize(screen);
        int x = Math.max(0, screen.x - width) * prefs.get(Prefs.ACROSS) / 100;
        int y = Math.max(0, screen.y - height) * prefs.get(Prefs.DOWN) / 100;
        if (x == place.x && y == place.y && width == place.width && height == place.height) return;
        // Android would not make a window that finds its own size wider than a dialog.
        place.width = width;
        place.height = height;
        place.x = x;
        place.y = y;
        if (view.isAttachedToWindow()) windows.updateViewLayout(view, place);
    }
}
