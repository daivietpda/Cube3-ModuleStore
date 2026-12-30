package android.view;

import android.graphics.Bitmap;
import android.graphics.Rect;

public class SurfaceControl {
    /** Android 10. */
    public static android.os.IBinder getInternalDisplayToken() {
        throw new RuntimeException();
    }

    /** Android 10. */
    public static ScreenshotGraphicBuffer screenshotToBuffer(android.os.IBinder display, Rect crop, int width, int height, boolean identity, int rotation) {
        throw new RuntimeException();
    }

    /** Android 10. */
    public static class ScreenshotGraphicBuffer {
        public android.graphics.GraphicBuffer getGraphicBuffer() {
            throw new RuntimeException();
        }
    }

    public static Bitmap screenshot(Rect crop, int width, int height, int rotation) {
        throw new RuntimeException();
    }
}
