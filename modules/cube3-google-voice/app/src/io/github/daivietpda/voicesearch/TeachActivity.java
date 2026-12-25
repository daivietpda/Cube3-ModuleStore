package io.github.daivietpda.voicesearch;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Has the user say "OK Google" a few times and sets the listening by it. Keeps the scores, not the sound. */
public final class TeachActivity extends Activity implements WakeWordService.Pupil {
    private static final int CALLS = 5;
    private static final int TRIES = 15;
    private static final int SILENT_MS = 15000;
    private static final int LEAVE_MS = 180000;

    private final List<Integer> lengths = new ArrayList<>();
    private final List<float[]> tops = new ArrayList<>();
    private final Handler handler = new Handler();
    private final Runnable silent = new Runnable() {
        @Override
        public void run() {
            show(R.string.teach_silent);
        }
    };
    private final Runnable leave = new Runnable() {
        @Override
        public void run() {
            finish();
        }
    };
    private final Runnable changed = new Runnable() {
        @Override
        public void run() {
            show(hint);
        }
    };
    private TextView text;
    private int tries;
    private boolean over;
    private int hint = R.string.teach_first;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        text = new TextView(this);
        text.setGravity(Gravity.CENTER);
        text.setTextSize(28);
        text.setTextColor(0xffffffff);
        text.setBackgroundColor(0xff11142f);
        int edge = Math.round(56 * getResources().getDisplayMetrics().density);
        text.setPadding(edge, edge, edge, edge);
        setContentView(text);
    }

    @Override
    protected void onStart() {
        super.onStart();
        WakeWordService.listen(changed);
        WakeWordService.teach(this);
        WakeWordService.follow(this);
        wait(R.string.teach_first);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacksAndMessages(null);
        WakeWordService.unlisten(changed);
        WakeWordService.teach(null);
        super.onStop();
        finish();
    }

    private void wait(int words) {
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(silent, SILENT_MS);
        handler.postDelayed(leave, LEAVE_MS);
        show(words);
    }

    private void show(int words) {
        if (over) return;
        hint = words;
        switch (WakeWordService.state()) {
            case LISTENING:
                text.setText(getString(R.string.teach_say) + "\n\n"
                        + getString(R.string.teach_count, lengths.size(), CALLS) + "\n\n" + getString(words));
                break;
            case NO_MODULE: text.setText(R.string.sound_failed); break;
            case NO_LIBRARY: text.setText(R.string.wake_no_library); break;
            case NO_MICROPHONE: text.setText(R.string.wake_no_microphone); break;
            default: text.setText(R.string.teach_starting);
        }
    }

    @Override
    public void heard(int length, float[] scores) {
        if (over) return;
        tries++;
        boolean like = Hearing.isLike(scores);
        if (like) {
            lengths.add(length);
            tops.add(scores);
        }
        if (lengths.size() == CALLS) {
            Hearing voice = Hearing.learn(lengths, tops);
            WakeWordService.learnt(this, voice);
            end(getString(R.string.teach_done, voice.count(lengths, tops), CALLS));
        } else if (tries == TRIES) {
            end(getString(R.string.teach_failed));
        } else {
            wait(like ? R.string.teach_good : R.string.teach_unclear);
        }
    }

    private void end(String words) {
        over = true;
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(leave, LEAVE_MS);
        WakeWordService.teach(null);
        text.setText(words + "\n\n" + getString(R.string.teach_leave));
    }

    @Override
    public boolean onKeyUp(int key, KeyEvent event) {
        if (over && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER)) {
            finish();
            return true;
        }
        return super.onKeyUp(key, event);
    }
}
