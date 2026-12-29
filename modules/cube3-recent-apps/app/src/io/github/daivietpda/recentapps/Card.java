package io.github.daivietpda.recentapps;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One app: its icon and name, and below them the picture of it. */
final class Card extends LinearLayout {
    final Apps.App app;

    private final LinearLayout header;
    private final ImageView icon;
    private final TextView label;
    private final FrameLayout frame;
    private final ImageView picture;
    private final ColorDrawable shade = new ColorDrawable(Color.BLACK);
    private boolean pictured;
    private boolean iconOnly;

    Card(Context context, Apps.App app) {
        super(context);
        this.app = app;
        setOrientation(VERTICAL);
        header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        icon = new ImageView(context);
        label = new TextView(context);
        label.setTextColor(Color.WHITE);
        label.setSingleLine();
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setIncludeFontPadding(false);
        label.setShadowLayer(6, 0, 1, 0x99000000);
        header.addView(icon);
        header.addView(label);
        addView(header);

        picture = new ImageView(context);
        frame = new FrameLayout(context);
        frame.setBackgroundColor(0xff23262e);
        frame.addView(picture, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        frame.setClipToOutline(true);
        frame.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), view.getWidth() / 50f);
            }
        });
        shade.setAlpha(0);
        frame.setForeground(shade);
        addView(frame);
    }

    /** Not larger than on a card of half the screen, or a large card would not fit. */
    private static int headerWidth(int width) {
        return Math.min(width, 900);
    }

    static int headerHeight(int width) {
        return headerWidth(width) * 14 / 100;
    }

    static int height(int width) {
        return headerHeight(width) + width * 9 / 16;
    }

    void resize(int width) {
        int size = headerWidth(width) * 11 / 100;
        header.setLayoutParams(new LayoutParams(width, headerHeight(width)));
        header.setPadding(0, 0, 0, headerHeight(width) - size);
        LayoutParams iconPlace = new LayoutParams(size, size);
        iconPlace.setMarginEnd(size / 5);
        icon.setLayoutParams(iconPlace);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * 0.72f);
        frame.setLayoutParams(new LayoutParams(width, width * 9 / 16));
        frame.invalidateOutline();
        setEdge();
    }

    /** Only an icon needs space around it. */
    private void setEdge() {
        int edge = iconOnly ? frame.getLayoutParams().height / 4 : 0;
        ((FrameLayout.LayoutParams) picture.getLayoutParams()).setMargins(edge, edge, edge, edge);
        picture.requestLayout();
    }

    void setApp(String name, Drawable image, Drawable banner) {
        label.setText(name);
        icon.setImageDrawable(image);
        setContentDescription(name);
        if (pictured) return;
        // Until there is a picture, the banner of the home screen or else the icon.
        if (banner != null) {
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setImageDrawable(banner);
        } else {
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconOnly = true;
            picture.setImageDrawable(image == null ? null : copy(image));
            setEdge();
        }
    }

    /** One drawable cannot have two sizes at once. */
    private Drawable copy(Drawable image) {
        Drawable.ConstantState state = image.getConstantState();
        return state == null ? image : state.newDrawable(getResources()).mutate();
    }

    void setPicture(Bitmap bitmap) {
        pictured = true;
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setImageBitmap(bitmap);
    }

    void setShade(float amount) {
        shade.setAlpha(Math.round(amount * 255));
        header.setAlpha(1 - amount);
    }
}
