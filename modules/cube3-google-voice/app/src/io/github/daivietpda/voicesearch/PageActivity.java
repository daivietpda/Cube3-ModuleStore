package io.github.daivietpda.voicesearch;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** The look of the app's screens: a page of lines for the remote. */
abstract class PageActivity extends Activity {
    private static final int PAGE = 0xff11142f;
    private static final int LINE = 0xff1d2145;
    private static final int LINE_FOCUSED = 0xffe8eaff;
    private static final int TEXT = 0xffffffff;
    private static final int TEXT_FOCUSED = 0xff11142f;
    private static final int DIM = 0xffaeb4d9;
    private static final int DIM_FOCUSED = 0xff464c78;
    private static final int ON = 0xff8c9eff;
    private static final int ON_FOCUSED = 0xff303f9f;

    private LinearLayout page;

    /** One setting: name and detail on the left, its value on the right. */
    final class Line extends LinearLayout {
        final TextView detail = text(14, false);
        private final TextView name = text(20, true);
        private final TextView value = text(18, true);
        /** Null for a line that only opens something. */
        private Boolean on;

        Line(String title) {
            this(title, null);
        }

        Line(String title, Drawable icon) {
            super(PageActivity.this);
            name.setText(title);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(20), dp(10), dp(20), dp(10));
            setMinimumHeight(dp(68));
            setFocusable(true);
            setClickable(true);
            if (icon != null) {
                ImageView picture = new ImageView(PageActivity.this);
                picture.setImageDrawable(icon);
                LayoutParams at = new LayoutParams(dp(40), dp(40));
                at.setMarginEnd(dp(18));
                addView(picture, at);
            }
            LinearLayout words = new LinearLayout(PageActivity.this);
            words.setOrientation(VERTICAL);
            words.addView(name);
            words.addView(detail);
            addView(words, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            addView(value);
            paint();
        }

        void show(Boolean state, String text) {
            on = state;
            value.setText(text);
            paint();
        }

        private void paint() {
            boolean focused = isFocused();
            setBackground(shape(focused));
            name.setTextColor(focused ? TEXT_FOCUSED : TEXT);
            detail.setTextColor(focused ? DIM_FOCUSED : DIM);
            boolean bright = on == null || on;
            value.setTextColor(bright ? (focused ? ON_FOCUSED : ON) : (focused ? DIM_FOCUSED : DIM));
        }

        @Override
        protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect from) {
            super.onFocusChanged(focused, direction, from);
            paint();
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (on == null) return;
            info.setClassName(Switch.class.getName());
            info.setCheckable(true);
            info.setChecked(on);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(56), dp(32), dp(56), dp(32));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(PAGE);
        scroll.addView(page);
        setContentView(scroll);
    }

    final void clear() {
        page.removeAllViews();
    }

    final void title(String words) {
        TextView title = text(30, true);
        title.setTextColor(TEXT);
        title.setText(words);
        page.addView(title);
    }

    /** The first line, unless one that is still there has the focus. */
    final void focusLine() {
        if (getCurrentFocus() instanceof Line) return;
        for (int i = 0; i < page.getChildCount(); i++) {
            if (page.getChildAt(i) instanceof Line && page.getChildAt(i).requestFocus()) return;
        }
    }

    final Line add(Line line) {
        page.addView(line, below(8));
        return line;
    }

    /** A line that has only a name. */
    final Line button(int name) {
        Line line = add(new Line(getString(name)));
        line.detail.setVisibility(View.GONE);
        return line;
    }

    /** A line to write in. */
    final EditText field(int hint) {
        final EditText field = new EditText(this);
        field.setTextSize(20);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setPadding(dp(20), dp(10), dp(20), dp(10));
        field.setMinimumHeight(dp(68));
        paint(field, false);
        field.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean focused) {
                paint(field, focused);
            }
        });
        page.addView(field, below(16));
        return field;
    }

    private void paint(EditText field, boolean focused) {
        field.setBackground(shape(focused));
        field.setTextColor(focused ? TEXT_FOCUSED : TEXT);
        field.setHintTextColor(focused ? DIM_FOCUSED : DIM);
    }

    private GradientDrawable shape(boolean focused) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(10));
        shape.setColor(focused ? LINE_FOCUSED : LINE);
        return shape;
    }

    private LinearLayout.LayoutParams below(int space) {
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.topMargin = dp(space);
        return at;
    }

    final View note(int words) {
        TextView t = text(14, false);
        t.setTextColor(DIM);
        t.setText(words);
        t.setPadding(dp(20), dp(8), dp(20), 0);
        page.addView(t);
        return t;
    }

    final View heading(int words) {
        TextView t = text(16, true);
        t.setTextColor(ON);
        t.setText(words);
        t.setPadding(dp(20), dp(20), 0, 0);
        page.addView(t);
        return t;
    }

    final Drawable icon(String pkg) {
        try {
            return getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return getPackageManager().getDefaultActivityIcon();
        }
    }

    private TextView text(int size, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
