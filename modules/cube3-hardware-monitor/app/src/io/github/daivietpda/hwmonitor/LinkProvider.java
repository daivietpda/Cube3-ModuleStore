package io.github.daivietpda.hwmonitor;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/** The daemon talks to the app through this. The answer is always {@link Link#state}. */
public final class LinkProvider extends ContentProvider {
    static final String LINK = "link", VALUES = "values", MESSAGE = "message", TOGGLE = "toggle";
    static final String BINDER = "binder";

    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    public Bundle call(String method, String argument, Bundle extras) {
        if (Binder.getCallingUid() != 0) throw new SecurityException("root only");
        Prefs prefs = new Prefs(getContext());
        switch (method) {
            case LINK:
                if (extras != null) Link.set(extras.getBinder(BINDER));
                break;
            case VALUES:
                main.post(() -> Overlay.of(getContext()).show(extras));
                break;
            case MESSAGE:
                main.post(() -> Message.of(getContext()).show(extras));
                break;
            case TOGGLE:
                prefs.toggleShown();
                main.post(() -> Overlay.of(getContext()).settingsChanged());
                break;
            default:
                return null;
        }
        return Link.state(prefs);
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {
        // Such as another language.
        Overlay.of(getContext()).settingsChanged();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String where, String[] values, String order) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String where, String[] values) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String where, String[] arguments) {
        return 0;
    }
}
