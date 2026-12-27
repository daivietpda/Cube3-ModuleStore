package io.github.daivietpda.voicesearch;

import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import java.util.List;

/** Opening apps by voice, which rows Google shows, opening channels at once, dictation, the microphone for other apps, "OK Google" and the opening sound. Opened by the module's action. */
public final class SettingsActivity extends PageActivity implements Sound.Listener {
    private Line apps;
    private Line commands;
    private Line[] rows;
    private View noRows;
    private View channels;
    private Line direct;
    private View videos;
    private Line video;
    private Line videoApp;
    private Line dictation;
    private Line microphones;
    private Line wake;
    private Line level;
    private Line teach;
    private Line sound;
    private final Runnable wakeChanged = new Runnable() {
        @Override
        public void run() {
            showWake();
        }
    };
    private Boolean soundOn;
    private boolean soundAsked;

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

        heading(R.string.general);
        dictation = add(new Line(getString(R.string.dictation)));
        dictation.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DictationService.turn(SettingsActivity.this, !DictationService.isOn(SettingsActivity.this));
                showDictation();
            }
        });
        microphones = add(new Line(getString(R.string.mic_apps)));
        microphones.detail.setText(R.string.mic_apps_detail);
        microphones.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, MicAppsActivity.class));
            }
        });
        wake = add(new Line(getString(R.string.wake)));
        wake.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WakeWordService.turn(SettingsActivity.this, !WakeWordService.isOn(SettingsActivity.this));
                showWake();
            }
        });
        level = add(new Line(getString(R.string.level)));
        level.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Hearing.Level now = WakeWordService.level(SettingsActivity.this);
                WakeWordService.set(SettingsActivity.this, now.next(WakeWordService.voice(SettingsActivity.this) != null));
                showWake();
            }
        });
        teach = add(new Line(getString(R.string.teach)));
        teach.detail.setText(R.string.teach_detail);
        teach.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, TeachActivity.class));
            }
        });
        sound = add(new Line(getString(R.string.sound)));
        sound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (soundAsked) return;
                askSound(soundOn == null ? "status" : soundOn ? "off" : "on");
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
        showDictation();
        showMicrophones();
        focusLine();
        WakeWordService.listen(wakeChanged);
        // It starts with the Cube; this is for when Android or something else has ended it.
        WakeWordService.follow(this);
        showWake();
        Sound.listen(this);
        askSound("status");
    }

    @Override
    protected void onStop() {
        Sound.listen(null);
        WakeWordService.unlisten(wakeChanged);
        super.onStop();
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

    private void showVideo() {
        video.detail.setText(Row.VIDEO.detail(this));
        video.show(Row.VIDEO.isOn(this), Row.VIDEO.value(this));
        videoApp.show(null, Row.VIDEO.app(this));
    }

    private void showDictation() {
        boolean on = DictationService.isOn(this);
        dictation.detail.setText(on ? R.string.dictation_on : R.string.dictation_off);
        dictation.show(on, getString(on ? R.string.on : R.string.off));
    }

    private void showMicrophones() {
        List<AppList.App> apps = MicAppsActivity.all(this);
        int count = 0;
        for (AppList.App app : apps) if (MicAppsActivity.isOn(this, app)) count++;
        microphones.setVisibility(apps.isEmpty() ? View.GONE : View.VISIBLE);
        microphones.show(null, count == 0 ? "›" : count + " ›");
    }

    private void showWake() {
        boolean on = WakeWordService.isOn(this);
        int detail = on ? R.string.wake_on : R.string.wake_off;
        if (on) {
            switch (WakeWordService.state()) {
                case NO_MODULE: detail = R.string.sound_failed; break;
                case NO_LIBRARY: detail = R.string.wake_no_library; break;
                case NO_MICROPHONE: detail = R.string.wake_no_microphone; break;
                default:
            }
        }
        wake.detail.setText(detail);
        wake.show(on, getString(on ? R.string.on : R.string.off));
        level.setVisibility(on ? View.VISIBLE : View.GONE);
        teach.setVisibility(level.getVisibility());
        switch (WakeWordService.level(this)) {
            case VOICE:
                level.detail.setText(R.string.level_voice_detail);
                level.show(null, getString(R.string.level_voice));
                break;
            case HIGH:
                level.detail.setText(R.string.level_high_detail);
                level.show(null, getString(R.string.level_high));
                break;
            default:
                level.detail.setText(R.string.level_normal_detail);
                level.show(null, getString(R.string.level_normal));
        }
        teach.show(null, getString(WakeWordService.voice(this) != null ? R.string.taught : R.string.not_taught));
    }

    private void askSound(String request) {
        soundAsked = true;
        sound.detail.setText(R.string.sound_detail);
        sound.show(null, "…");
        Sound.ask(this, request);
    }

    @Override
    public void onSound(Boolean on) {
        soundAsked = false;
        soundOn = on;
        sound.detail.setText(on == null ? R.string.sound_failed : R.string.sound_detail);
        sound.show(on, on == null ? "?" : getString(on ? R.string.on : R.string.off));
    }
}
