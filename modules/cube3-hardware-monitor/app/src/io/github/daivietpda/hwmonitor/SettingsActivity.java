package io.github.daivietpda.hwmonitor;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

/** Only the panel at the right: the rest of the screen shows what is behind, and the window itself. */
public final class SettingsActivity extends Activity {
    private static final int WIDTH = 290;
    private static final long WAIT = 4000;

    private final Handler handler = new Handler();
    private SettingsPanel panel;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        panel = new SettingsPanel(this, new Prefs(this));
        FrameLayout screen = new FrameLayout(this);
        screen.addView(panel, new FrameLayout.LayoutParams(Math.round(WIDTH * getResources().getDisplayMetrics().density),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
        screen.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        setContentView(screen);
        panel.open();
        handler.postDelayed(() -> {
            if (!Link.ready()) Toast.makeText(this, R.string.no_daemon, Toast.LENGTH_LONG).show();
        }, WAIT);
    }

    @Override
    public void onBackPressed() {
        if (!panel.back()) finish();
    }

    /** Opened again, it is a new task, and that is when the daemon links. */
    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        if (!isChangingConfigurations()) finishAndRemoveTask();
    }
}
