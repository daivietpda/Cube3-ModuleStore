package io.github.daivietpda.recentapps;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;

/** The picture behind the cards, drawn here: soft colours with slanted bands and thin lights. */
final class Backdrop extends View {
    static final int COUNT = 3;

    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;
    /** From the top left to the bottom right corner. */
    private static final int[][] COLORS = {
            {0xff7a2456, 0xff43298f, 0xff1f3fb0, 0xff1b6fc4, 0xff27a0d8},
            {0xff3b1a78, 0xff6b2bb0, 0xff9a35b8, 0xffc0489f, 0xffd96a8f},
            {0xffc7353f, 0xffd98a2b, 0xff4fa84a, 0xff2389c9, 0xff7a3fc0},
    };
    private static final int[] LIGHT = {0xff5cc8ff, 0xffff9df0, 0xffffffff};
    /** Where the bands start at the bottom edge, and their widths. */
    private static final float[][] BANDS = {{-420, 150}, {-90, 230}, {260, 110}, {520, 260}, {900, 90}};
    /** The lights: the middle's x and y, the length and the width. */
    private static final float[][] LIGHTS = {
            {205, 70, 190, 5}, {120, 160, 330, 2}, {440, 95, 150, 2}, {800, 75, 260, 5}, {745, 180, 420, 1.6f},
            {930, 150, 90, 3}, {830, 440, 300, 4}, {600, 470, 260, 1.6f}, {60, 420, 220, 2}, {905, 420, 170, 1.6f},
    };
    private static final float SLANT = 0.8f;  // to the right for each step up

    private static final Bitmap[] DRAWN = new Bitmap[COUNT];

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect place = new Rect();
    private int picture;
    private int opacity;
    private int tint;

    Backdrop(Context context) {
        super(context);
    }

    void show(Prefs prefs) {
        picture = prefs.background;
        opacity = prefs.opacity * 255 / 100;
        tint = prefs.tint * 255 / 100;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        place.set(0, 0, getWidth(), getHeight());
        paint.setAlpha(opacity);
        canvas.drawBitmap(drawn(picture), null, place, paint);
        canvas.drawColor(Color.argb(tint, 0, 0, 0));
    }

    private static Bitmap drawn(int which) {
        if (DRAWN[which] == null) DRAWN[which] = draw(which);
        return DRAWN[which];
    }

    private static Bitmap draw(int which) {
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, 0, WIDTH, HEIGHT, COLORS[which], null, Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);

        // Every band is dark on one side and clear on the other, so that it looks like an edge.
        for (float[] band : BANDS) {
            float left = band[0], width = band[1], rise = HEIGHT * SLANT;
            Path path = new Path();
            path.moveTo(left, HEIGHT);
            path.lineTo(left + width, HEIGHT);
            path.lineTo(left + width + rise, 0);
            path.lineTo(left + rise, 0);
            path.close();
            // Across the band, at a right angle to its edges.
            float across = width / (1 + SLANT * SLANT);
            paint.setShader(new LinearGradient(left, HEIGHT, left + across, HEIGHT + across * SLANT,
                    0x66000020, 0x00000020, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
        }

        for (float[] light : LIGHTS) {
            float half = light[2] / 2;
            float x = half * SLANT / (float) Math.hypot(1, SLANT);
            float y = half / (float) Math.hypot(1, SLANT);
            int color = LIGHT[which];
            int clear = color & 0xffffff;
            Path path = new Path();
            path.moveTo(light[0] - x, light[1] + y);
            path.quadTo(light[0] - light[3], light[1] - light[3], light[0] + x, light[1] - y);
            path.quadTo(light[0] + light[3], light[1] + light[3], light[0] - x, light[1] + y);
            path.close();
            paint.setShader(new LinearGradient(light[0] - x, light[1] + y, light[0] + x, light[1] - y,
                    new int[]{clear, color, clear}, null, Shader.TileMode.CLAMP));
            paint.setMaskFilter(new BlurMaskFilter(light[3] * 2.5f, BlurMaskFilter.Blur.NORMAL));
            canvas.drawPath(path, paint);
            paint.setMaskFilter(null);
            canvas.drawPath(path, paint);
        }
        return bitmap;
    }
}
