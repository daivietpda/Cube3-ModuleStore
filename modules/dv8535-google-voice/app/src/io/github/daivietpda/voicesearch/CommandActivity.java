package io.github.daivietpda.voicesearch;

import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

/** One command: the words that open an app or one of its screens, typed or said, see {@link Lesson}. */
public final class CommandActivity extends PageActivity {
    /** What it opens, see {@link AppList#start}. */
    static final String TARGET = "target";
    /** The command that is changed, or null for a new one. */
    static final String WORDS = "words";
    /** What was said while this screen was open. */
    static final String HEARD = "heard";

    private static final int MOST = 60;

    private String target;
    private String old;
    private EditText words;
    private Line save;
    private Line screen;
    /** Until then this screen is left for one that was opened here, and not for saying a command. */
    private long leaving;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        target = state != null ? state.getString(TARGET) : getIntent().getStringExtra(TARGET);
        old = getIntent().getStringExtra(WORDS);
        String said = state != null ? state.getString(WORDS) : old;
        if (target == null) {
            finish();
            return;
        }
        title(getString(R.string.command_for, name(AppList.pkg(target))));
        note(R.string.command_say);
        note(R.string.command_type);
        words = field(R.string.command_hint);
        words.setInputType(InputType.TYPE_CLASS_TEXT);
        words.setImeOptions(EditorInfo.IME_ACTION_DONE);
        if (said != null) words.setText(said);
        words.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int action, KeyEvent event) {
                if (action == EditorInfo.IME_ACTION_DONE) save.requestFocus();
                return false;
            }
        });
        save = button(R.string.save);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        screen = add(new Line(getString(R.string.command_screen)));
        screen.show(null, "›");
        showScreen();
        screen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                leaving = SystemClock.elapsedRealtime() + AppList.OPEN_MS;
                startActivityForResult(new Intent(CommandActivity.this, PickActivity.class)
                        .putExtra(PickActivity.APP, AppList.pkg(target)), 0);
            }
        });
        Line attempt = add(new Line(getString(R.string.try_out)));
        attempt.detail.setText(R.string.try_out_detail);
        attempt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                leaving = SystemClock.elapsedRealtime() + AppList.OPEN_MS;
                if (!AppList.start(CommandActivity.this, target)) {
                    leaving = 0;
                    Module.tell(CommandActivity.this, getString(R.string.open_failed));
                }
            }
        });
        if (old != null) {
            button(R.string.remove).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Commands.remove(CommandActivity.this, old);
                    finish();
                }
            });
        }
        save.requestFocus();
        if (state == null) hear(getIntent());
    }

    private void showScreen() {
        screen.detail.setText(target.indexOf('/') < 0 ? getString(R.string.main_screen) : name(target));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(TARGET, target);
        state.putString(WORDS, words.getText().toString());
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        target = data.getStringExtra(PickActivity.TARGET);
        showScreen();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (words != null) hear(intent);
    }

    private void hear(Intent intent) {
        String heard = intent.getStringExtra(HEARD);
        if (heard == null) return;
        words.setText(heard);
        save.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        leaving = 0;
        Lesson.pause();
    }

    @Override
    protected void onPause() {
        if (!isFinishing() && SystemClock.elapsedRealtime() >= leaving) Lesson.begin(this);
        super.onPause();
    }

    private void save() {
        String said = words.getText().toString().trim();
        if (said.length() > MOST) said = said.substring(0, MOST).trim();
        if (Query.plain(said).replace(" ", "").length() < 2) {
            Module.tell(this, getString(R.string.command_short));
            words.requestFocus();
            return;
        }
        if (old != null) Commands.remove(this, old);
        // The same words for another app would never get their turn.
        String same = AppNames.command(Commands.all(this), said);
        if (same != null && AppNames.isSame(same, said)) {
            String other = Commands.all(this).get(same);
            Commands.remove(this, same);
            if (!target.equals(other)) Module.tell(this, getString(R.string.command_moved, name(other)));
        }
        Commands.put(this, said, target);
        // Not back to the choice of apps.
        startActivity(new Intent(this, CommandsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private String name(String target) {
        String name = AppList.name(this, target);
        return name != null ? name : target;
    }
}
