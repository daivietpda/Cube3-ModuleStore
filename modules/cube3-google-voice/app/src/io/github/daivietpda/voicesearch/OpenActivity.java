package io.github.daivietpda.voicesearch;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** Passes a chosen card on to its app. */
public final class OpenActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Row row = Row.byComponent(this, getIntent().getComponent());
        if (row != null && getIntent().getData() != null) open(row);
        finish();
    }

    private void open(Row row) {
        Intent intent = row.open(this, getIntent().getData());
        if (intent != null) {
            try {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (ActivityNotFoundException e) {
                // The app does not know this kind of link.
            }
        }
        Toast.makeText(this, getString(R.string.not_installed, getString(row.label)), Toast.LENGTH_LONG).show();
    }
}
