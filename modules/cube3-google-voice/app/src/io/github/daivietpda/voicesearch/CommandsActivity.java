package io.github.daivietpda.voicesearch;

import android.content.Intent;
import android.view.View;
import java.util.Map;

/** The user's own commands for opening apps. */
public final class CommandsActivity extends PageActivity {
    @Override
    protected void onStart() {
        super.onStart();
        showCommands();
        focusLine();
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
                startActivity(new Intent(CommandsActivity.this, PickActivity.class));
            }
        });
        heading(R.string.your_commands);
        Map<String, String> commands = Commands.all(this);
        if (commands.isEmpty()) note(R.string.no_commands);
        for (final Map.Entry<String, String> command : commands.entrySet()) {
            String name = AppList.name(this, command.getValue());
            Line line = add(new Line("“" + command.getKey() + "”", icon(AppList.pkg(command.getValue()))));
            line.detail.setText(name != null ? getString(R.string.opens, name)
                    : getString(R.string.not_installed, command.getValue()));
            line.show(null, "›");
            line.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(CommandsActivity.this, CommandActivity.class)
                            .putExtra(CommandActivity.TARGET, command.getValue())
                            .putExtra(CommandActivity.WORDS, command.getKey()));
                }
            });
        }
    }
}
