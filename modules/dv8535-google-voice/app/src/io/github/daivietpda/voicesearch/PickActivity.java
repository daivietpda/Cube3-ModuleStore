package io.github.daivietpda.voicesearch;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Chooses what a command opens: an app, or one screen of an app. Goes on to CommandActivity with
 * it, or back when that has asked.
 */
public final class PickActivity extends PageActivity {
    /** The app whose screens to choose from, or null for the apps. */
    static final String APP = "app";
    /** Shows the apps without an icon in place of those with one. */
    static final String OTHERS = "others";
    /** What was chosen, see {@link AppList#start}. */
    static final String TARGET = "target";

    private static final class Choice {
        final String name;
        final String detail;
        final Intent next;

        Choice(String name, String detail, Intent next) {
            this.name = name;
            this.detail = detail;
            this.next = next;
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String pkg = getIntent().getStringExtra(APP);
        if (pkg == null && !getIntent().getBooleanExtra(OTHERS, false)) {
            showApps();
            return;
        }
        title(getString(pkg == null ? R.string.pick_other : R.string.pick_screen));
        note(R.string.loading);
        final Context context = getApplicationContext();
        new Thread("choices") {
            @Override
            public void run() {
                final List<Choice> choices = pkg == null ? others(context) : screens(context, pkg);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isDestroyed()) show(pkg, choices);
                    }
                });
            }
        }.start();
    }

    private static Intent command(Context context, String target) {
        return new Intent(context, CommandActivity.class).putExtra(CommandActivity.TARGET, target);
    }

    private void showApps() {
        title(getString(R.string.pick_app));
        Line others = add(new Line(getString(R.string.other_apps)));
        others.detail.setText(R.string.other_apps_detail);
        others.show(null, "›");
        choose(others, new Intent(this, PickActivity.class).putExtra(OTHERS, true));
        for (AppList.App app : AppList.all(this)) {
            Line line = add(new Line(app.name, icon(app.pkg)));
            line.detail.setText(app.pkg);
            choose(line, command(this, app.pkg));
        }
        focusLine();
    }

    private static List<Choice> others(Context context) {
        List<Choice> choices = new ArrayList<>();
        for (AppList.App app : AppList.others(context)) {
            choices.add(new Choice(app.name, app.pkg, new Intent(context, PickActivity.class).putExtra(APP, app.pkg)));
        }
        return choices;
    }

    private static List<Choice> screens(Context context, String pkg) {
        List<Choice> choices = new ArrayList<>();
        if (AppList.main(context, pkg) != null) {
            choices.add(new Choice(context.getString(R.string.main_screen), pkg, command(context, pkg)));
        }
        String app = AppList.name(context, pkg);
        for (ActivityInfo screen : AppList.screens(context, pkg)) {
            choices.add(new Choice(AppList.name(context, screen, app), screen.name,
                    command(context, pkg + "/" + screen.name)));
        }
        return choices;
    }

    private void show(String pkg, List<Choice> choices) {
        clear();
        String app = pkg == null ? null : AppList.name(this, pkg);
        title(app == null ? getString(R.string.pick_other) : getString(R.string.screens_of, app));
        note(pkg == null ? R.string.pick_other_note : R.string.pick_screen_note);
        final List<Line> lines = new ArrayList<>();
        final List<String> words = new ArrayList<>();
        field(R.string.filter).addTextChangedListener(new TextWatcher() {
            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                String part = Query.plain(text.toString());
                for (int i = 0; i < lines.size(); i++) {
                    lines.get(i).setVisibility(words.get(i).contains(part) ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void afterTextChanged(Editable text) {}
        });
        for (Choice choice : choices) {
            Line line = add(new Line(choice.name));
            line.detail.setText(choice.detail);
            choose(line, choice.next);
            lines.add(line);
            words.add(Query.plain(choice.name + " " + choice.detail));
        }
        focusLine();
    }

    private void choose(Line line, final Intent next) {
        line.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String target = next.getStringExtra(CommandActivity.TARGET);
                if (target != null && getCallingActivity() != null) {
                    setResult(RESULT_OK, new Intent().putExtra(TARGET, target));
                } else {
                    startActivity(next);
                    // Back leads from the screens to the apps again.
                    if (target == null) return;
                }
                finish();
            }
        });
    }
}
