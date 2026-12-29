package android.view;

import android.graphics.Bitmap;
import android.graphics.Rect;

public class SurfaceControl {
    /** Android 10. */
    public static android.os.IBinder getInternalDisplayToken() {
        throw new RuntimeException();
    }

    /** Android 10. */
    public static void screenshot(android.os.IBinder display, Surface to, Rect crop, int width, int height, boolean identity, int rotation) {
        throw new RuntimeException();
    }

    public static Bitmap screenshot(Rect crop, int width, int height, int rotation) {
        throw new RuntimeException();
    }
}
