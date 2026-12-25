package io.github.daivietpda.voicesearch;

import android.app.Activity;
import android.os.Bundle;

/** Passes a chosen card on to its app. */
public final class OpenActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Row row = Row.byComponent(this, getIntent().getComponent());
        if (row != null && getIntent().getData() != null && !row.open(this, getIntent().getData())) {
            Module.tell(this, getString(R.string.not_installed, getString(row.label)));
        }
        finish();
    }
}
