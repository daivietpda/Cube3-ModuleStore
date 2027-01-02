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

    /** Android 12. */
    public static ScreenshotHardwareBuffer captureDisplay(DisplayCaptureArgs args) {
        throw new RuntimeException();
    }

    /** Android 12. */
    public static class ScreenshotHardwareBuffer {
        public android.hardware.HardwareBuffer getHardwareBuffer() {
            throw new RuntimeException();
        }

        public android.graphics.ColorSpace getColorSpace() {
            throw new RuntimeException();
        }
    }

    /** Android 12. */
    public abstract static class CaptureArgs {
        public abstract static class Builder<T extends Builder<T>> {
        }
    }

    /** Android 12. */
    public static class DisplayCaptureArgs extends CaptureArgs {
        public static class Builder extends CaptureArgs.Builder<Builder> {
            public Builder(android.os.IBinder display) {
                throw new RuntimeException();
            }

            public Builder setSize(int width, int height) {
                throw new RuntimeException();
            }

            public DisplayCaptureArgs build() {
                throw new RuntimeException();
            }
        }
    }
}
