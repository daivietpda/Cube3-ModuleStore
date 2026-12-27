package io.github.daivietpda.voicesearch;

import android.Manifest;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Which other apps may use the microphone, for the voice button that they have on their screen. */
public final class MicAppsActivity extends PageActivity {
    /** The module's file, see settings.sh. */
    private static final String WISH = "microphone";
    private static final int ANSWER_MS = 10000;

    private boolean busy;

    /** The apps that ask for the microphone. Fire OS lets system apps have it. */
    static List<AppList.App> all(Context context) {
        PackageManager manager = context.getPackageManager();
        List<AppList.App> asking = new ArrayList<>();
        for (AppList.App app : AppList.all(context)) {
            try {
                PackageInfo info = manager.getPackageInfo(app.pkg, PackageManager.GET_PERMISSIONS);
                if ((info.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        || app.pkg.equals(context.getPackageName()) || info.requestedPermissions == null) continue;
                if (Arrays.asList(info.requestedPermissions).contains(Manifest.permission.RECORD_AUDIO)) asking.add(app);
            } catch (PackageManager.NameNotFoundException e) {
                // Just removed.
            }
        }
        return asking;
    }

    static boolean isOn(Context context, AppList.App app) {
        return context.getPackageManager().checkPermission(Manifest.permission.RECORD_AUDIO, app.pkg)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(getString(R.string.mic_apps));
        note(R.string.mic_apps_note);
        for (final AppList.App app : all(this)) {
            final Line line = add(new Line(app.name, icon(app.pkg)));
            line.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    turn(app, line);
                }
            });
            show(app, line);
        }
        focusLine();
    }

    private void show(AppList.App app, Line line) {
        boolean on = isOn(this, app);
        line.detail.setText(on ? R.string.mic_app_on : R.string.mic_app_off);
        line.show(on, getString(on ? R.string.on : R.string.off));
    }

    private void turn(final AppList.App app, final Line line) {
        if (busy) return;
        busy = true;
        final boolean on = !isOn(this, app);
        line.show(null, "…");
        new Thread("microphone") {
            @Override
            public void run() {
                final Context context = getApplicationContext();
                Module.askAndWait(context, WISH, (on ? "on " : "off ") + app.pkg, ANSWER_MS);
                if (isOn(context, app) != on) Module.tell(context, context.getString(R.string.sound_failed));
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        show(app, line);
                    }
                });
            }
        }.start();
    }
}
