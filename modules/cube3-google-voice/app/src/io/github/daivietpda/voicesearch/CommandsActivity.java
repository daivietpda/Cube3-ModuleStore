package io.github.daivietpda.voicesearch;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import java.util.Map;

/** The user's own commands for opening apps, and with PICK the list of apps to make one for. */
public final class CommandsActivity extends PageActivity {
    static final String PICK = "pick";

    private boolean pick;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        pick = getIntent().getBooleanExtra(PICK, false);
        if (pick) showApps();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!pick) showCommands();
        focusLine();
    }

    private void showApps() {
        title(getString(R.string.pick_app));
        for (final AppList.App app : AppList.all(this)) {
            Line line = add(new Line(app.name, icon(app.pkg)));
            line.detail.setText(app.pkg);
            line.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    edit(app.pkg, null);
                    finish();
                }
            });
        }
    }

    private void showCommands() {
        clear();
        title(getString(R.string.commands));
        Line more = add(new Line(getString(R.string.add_command)));
        more.detail.setText(R.string.add_command_detail);
        more.show(null, "+");
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(CommandsActivity.this, CommandsActivity.class).putExtra(PICK, true));
            }
        });
        heading(R.string.your_commands);
        Map<String, String> commands = Commands.all(this);
        if (commands.isEmpty()) note(R.string.no_commands);
        for (final Map.Entry<String, String> command : commands.entrySet()) {
            AppList.App app = AppList.of(this, command.getValue());
            Line line = add(new Line("“" + command.getKey() + "”", icon(command.getValue())));
            line.detail.setText(app != null ? getString(R.string.opens, app.name)
                    : getString(R.string.not_installed, command.getValue()));
            line.show(null, "›");
            line.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    edit(command.getValue(), command.getKey());
                }
            });
        }
    }

    private void edit(String pkg, String words) {
        startActivity(new Intent(this, CommandActivity.class)
                .putExtra(CommandActivity.APP, pkg).putExtra(CommandActivity.WORDS, words));
    }

    private Drawable icon(String pkg) {
        try {
            return getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return getPackageManager().getDefaultActivityIcon();
        }
    }
}
