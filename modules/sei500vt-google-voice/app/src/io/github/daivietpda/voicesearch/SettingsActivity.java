package io.github.daivietpda.voicesearch;

import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

/** Opening apps by voice, which rows Google shows, opening channels at once and YouTube. Opened by the module's action. */
public final class SettingsActivity extends PageActivity {
    private Line apps;
    private Line commands;
    private Line[] rows;
    private View noRows;
    private View channels;
    private Line direct;
    private Line karaoke;
    private View videos;
    private Line video;
    private Line videoApp;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(getString(R.string.app_name));

        heading(Row.APPS.label);
        apps = add(new Line(getString(R.string.open_apps)));
        apps.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Row.APPS.turn(SettingsActivity.this, !Row.APPS.isOn(SettingsActivity.this));
                showApps();
            }
        });
        commands = add(new Line(getString(R.string.commands)));
        commands.detail.setText(R.string.commands_detail);
        commands.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, CommandsActivity.class));
            }
        });

        heading(R.string.results);
        noRows = note(R.string.no_rows);
        rows = new Line[Row.ALL.length];
        for (int i = 0; i < rows.length; i++) {
            final Row row = Row.ALL[i];
            final Line line = rows[i] = add(new Line(getString(row.label)));
            line.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    row.turn(SettingsActivity.this, !row.isOn(SettingsActivity.this));
                    showRow(row, line);
                    showDirect();
                }
            });
        }
        final Intent google = new Intent(SearchManager.INTENT_ACTION_SEARCH_SETTINGS)
                .setPackage("com.google.android.katniss");
        Line others = add(new Line(getString(R.string.others)));
        others.detail.setText(R.string.others_detail);
        others.show(null, "›");
        others.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(google);
                } catch (ActivityNotFoundException e) {
                    // The module always brings Google's app, so there is nothing to explain.
                }
            }
        });
        note(R.string.youtube_note);

        channels = heading(R.string.channels);
        direct = add(new Line(getString(R.string.direct)));
        direct.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Direct.chooseNext(SettingsActivity.this);
                showDirect();
            }
        });

        heading(Row.KARAOKE.label);
        karaoke = add(new Line(getString(R.string.karaoke)));
        karaoke.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Row.KARAOKE.chooseNext(SettingsActivity.this);
                showKaraoke();
            }
        });

        videos = heading(Row.VIDEO.label);
        video = add(new Line(getString(R.string.video)));
        video.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Row.VIDEO.chooseNext(SettingsActivity.this);
                showVideo();
            }
        });
        videoApp = add(new Line(getString(R.string.video_app)));
        videoApp.detail.setText(R.string.video_app_detail);
        videoApp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                VideoRow.otherApp(SettingsActivity.this);
                showVideo();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        showApps();
        // An app may have been installed or removed since.
        boolean any = false;
        for (int i = 0; i < rows.length; i++) {
            boolean there = Row.ALL[i].app(this) != null;
            rows[i].setVisibility(there ? View.VISIBLE : View.GONE);
            if (!there) continue;
            showRow(Row.ALL[i], rows[i]);
            any = true;
        }
        noRows.setVisibility(any ? View.GONE : View.VISIBLE);
        channels.setVisibility(Direct.hasApp(this) ? View.VISIBLE : View.GONE);
        direct.setVisibility(channels.getVisibility());
        showDirect();
        videos.setVisibility(Row.VIDEO.app(this) != null ? View.VISIBLE : View.GONE);
        video.setVisibility(videos.getVisibility());
        videoApp.setVisibility(VideoRow.hasBoth(this) ? View.VISIBLE : View.GONE);
        showVideo();
        showKaraoke();
        focusLine();
    }

    private void showApps() {
        showRow(Row.APPS, apps);
        commands.setVisibility(Row.APPS.isOn(this) ? View.VISIBLE : View.GONE);
        int count = Commands.all(this).size();
        commands.show(null, count == 0 ? "›" : count + " ›");
    }

    private void showRow(Row row, Line line) {
        boolean on = row.isOn(this);
        line.detail.setText(row.detail(this));
        line.show(on, getString(on ? R.string.on : R.string.off));
    }

    private void showDirect() {
        ChannelRow app = Direct.chosen(this);
        String other = Direct.other(this);
        direct.detail.setText(app == null
                ? getString(Direct.possible(this) ? R.string.direct_off : R.string.direct_none)
                : other == null ? getString(R.string.direct_on)
                : getString(R.string.direct_on) + " " + getString(R.string.direct_other, other));
        direct.show(app != null, app != null ? app.app(this) : getString(R.string.off));
    }

    private void showKaraoke() {
        karaoke.detail.setText(Row.KARAOKE.detail(this));
        karaoke.show(Row.KARAOKE.isOn(this), Row.KARAOKE.value(this));
    }

    private void showVideo() {
        video.detail.setText(Row.VIDEO.detail(this));
        video.show(Row.VIDEO.isOn(this), Row.VIDEO.value(this));
        videoApp.show(null, Row.VIDEO.app(this));
    }
}
