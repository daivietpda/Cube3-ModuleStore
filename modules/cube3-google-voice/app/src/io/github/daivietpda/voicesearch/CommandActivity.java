package io.github.daivietpda.voicesearch;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

/** One command: the words that open an app, typed or said, see {@link Lesson}. */
public final class CommandActivity extends PageActivity {
    static final String APP = "app";
    /** The command that is changed, or null for a new one. */
    static final String WORDS = "words";
    /** What was said while this screen was open. */
    static final String HEARD = "heard";

    private static final int MOST = 60;

    private String pkg;
    private String old;
    private EditText words;
    private Line save;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        pkg = getIntent().getStringExtra(APP);
        old = getIntent().getStringExtra(WORDS);
        if (pkg == null) {
            finish();
            return;
        }
        title(getString(R.string.command_for, name(pkg)));
        note(R.string.command_say);
        note(R.string.command_type);
        words = field(R.string.command_hint);
        words.setInputType(InputType.TYPE_CLASS_TEXT);
        words.setImeOptions(EditorInfo.IME_ACTION_DONE);
        if (old != null) words.setText(old);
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
        hear(getIntent());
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
        Lesson.pause();
    }

    @Override
    protected void onPause() {
        if (!isFinishing()) Lesson.begin();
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
            if (!pkg.equals(other)) Module.tell(this, getString(R.string.command_moved, name(other)));
        }
        Commands.put(this, said, pkg);
        finish();
    }

    private String name(String pkg) {
        AppList.App app = AppList.of(this, pkg);
        return app != null ? app.name : pkg;
    }
}
