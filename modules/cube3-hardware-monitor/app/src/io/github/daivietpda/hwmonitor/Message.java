package io.github.daivietpda.hwmonitor;

import android.content.Context;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** For some seconds, right across the screen: what goes to the TV now. Only for the main thread. */
final class Message {
    static final int[] COLORS = {0xff7fd3f0, 0xffffffff, 0xff8be28b, 0xffffd766, 0xffff9d5c};
    static final int[] COLOR_NAMES = {R.string.blue, R.string.white, R.string.green, R.string.yellow, R.string.orange};

    private static Message instance;

    private final Context context;
    private final WindowManager windows;
    private final Prefs prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private View view;

    private Message(Context context) {
        this.context = context.getApplicationContext();
        windows = this.context.getSystemService(WindowManager.class);
        prefs = new Prefs(this.context);
    }

    static Message of(Context context) {
        if (instance == null) instance = new Message(context);
        return instance;
    }

    void show(Bundle values) {
        remove();
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        String display = Overlay.display(values, locale), color = values.getString(Sensors.COLOR),
                audio = Overlay.audio(context, values);
        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Overlay.shade(prefs.get(Prefs.MESSAGE_OPACITY)));
        int across = dp(28), down = dp(14);
        bar.setPadding(across, down, across, down);
        bar.addView(text((display == null ? "–" : display) + (color == null ? "" : "  " + color)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(text(audio));

        WindowManager.LayoutParams place = Overlay.window(WindowManager.LayoutParams.MATCH_PARENT, "HardwareMonitorMessage");
        if (!prefs.is(Prefs.MESSAGE_TOP)) {
            Point screen = new Point();
            windows.getDefaultDisplay().getRealSize(screen);
            bar.measure(View.MeasureSpec.makeMeasureSpec(screen.x, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
            place.y = screen.y - bar.getMeasuredHeight();
        }
        try {
            windows.addView(bar, place);
        } catch (RuntimeException e) {
            Log.e(Daemon.TAG, "No message", e);
            return;
        }
        view = bar;
        main.postDelayed(remove, prefs.get(Prefs.MESSAGE_TIME) * 1000L);
    }

    private final Runnable remove = this::remove;

    private void remove() {
        main.removeCallbacks(remove);
        if (view == null) return;
        windows.removeViewImmediate(view);
        view = null;
    }

    private TextView text(String value) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextColor(COLORS[prefs.get(Prefs.MESSAGE_COLOR)]);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, prefs.get(Prefs.MESSAGE_SIZE));
        text.setSingleLine();
        text.setShadowLayer(4, 1, 1, 0xff000000);
        return text;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
