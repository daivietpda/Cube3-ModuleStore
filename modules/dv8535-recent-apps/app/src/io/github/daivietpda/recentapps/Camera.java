package io.github.daivietpda.recentapps;

import android.graphics.Bitmap;
import android.graphics.GraphicBuffer;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.SurfaceControl;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Set;

/**
 * Part of the daemon. Android keeps a picture of every app for the recent apps, but not on a TV, so
 * this takes them. They are in a folder that only root can read, and go when their app is closed.
 */
final class Camera {
    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;
    private static final int QUALITY = 80;

    private static ImageReader reader;

    private final File folder;

    Camera(File folder) {
        this.folder = folder;
        folder.mkdirs();
        try {
            Os.chmod(folder.getPath(), 0700);
        } catch (ErrnoException e) {
            Log.w(Daemon.TAG, "No folder for the pictures", e);
        }
    }

    static Bitmap look() {
        return read(screen());
    }

    /** What is on the screen now, or null. */
    static Bitmap screen() {
        // In Android 9 only the graphics chip can read this, and its driver needs 10 MB of memory.
        if (Build.VERSION.SDK_INT < 29) return SurfaceControl.screenshot(new Rect(), WIDTH, HEIGHT, 0);
        if (reader == null) reader = ImageReader.newInstance(WIDTH, HEIGHT, PixelFormat.RGBA_8888, 2);
        if (Build.VERSION.SDK_INT >= 31) return screen12();
        // SurfaceControl.screenshot() with a surface does the same, but leaves the 900 KB of every picture to the garbage
        // collector, which has nothing else to do here and hardly ever comes.
        GraphicBuffer shot = SurfaceControl.screenshotToBuffer(SurfaceControl.getInternalDisplayToken(), new Rect(), WIDTH, HEIGHT, false, 0).getGraphicBuffer();
        try {
            reader.getSurface().attachAndQueueBuffer(shot);
        } finally {
            shot.destroy();
        }
        return picture();
    }

    /** Android 12 and 12L, where the same has other names. */
    private static Bitmap screen12() {
        SurfaceControl.ScreenshotHardwareBuffer shot = SurfaceControl.captureDisplay(
                new SurfaceControl.DisplayCaptureArgs.Builder(SurfaceControl.getInternalDisplayToken()).setSize(WIDTH, HEIGHT).build());
        if (shot == null) return null;
        try (HardwareBuffer buffer = shot.getHardwareBuffer()) {
            reader.getSurface().attachAndQueueBufferWithColorSpace(buffer, shot.getColorSpace());
        }
        return picture();
    }

    private static Bitmap picture() {
        try (Image image = reader.acquireLatestImage()) {
            if (image == null) return null;
            Image.Plane pixels = image.getPlanes()[0];
            // There may be some space at the end of each line.
            Bitmap picture = Bitmap.createBitmap(pixels.getRowStride() / pixels.getPixelStride(), HEIGHT, Bitmap.Config.ARGB_8888);
            picture.copyPixelsFromBuffer(pixels.getBuffer());
            if (picture.getWidth() == WIDTH) return picture;
            Bitmap cut = Bitmap.createBitmap(picture, 0, 0, WIDTH, HEIGHT);
            picture.recycle();
            return cut;
        }
    }

    /** A picture that this program can read, or null when there is nothing on it: a film is black, because it is protected. */
    static Bitmap read(Bitmap screen) {
        if (screen == null) return null;
        Bitmap picture = screen;
        if (screen.getConfig() == Bitmap.Config.HARDWARE) {
            picture = screen.copy(Bitmap.Config.ARGB_8888, false);
            screen.recycle();
        }
        if (picture == null || !blank(picture)) return picture;
        picture.recycle();
        return null;
    }

    private static boolean blank(Bitmap picture) {
        int[] low = {255, 255, 255};
        int[] high = {0, 0, 0};
        for (int y = HEIGHT / 40; y < HEIGHT; y += HEIGHT / 20) {
            for (int x = WIDTH / 64; x < WIDTH; x += WIDTH / 32) {
                int color = picture.getPixel(x, y);
                for (int i = 0; i < 3; i++) {
                    int value = color >> (8 * i) & 255;
                    low[i] = Math.min(low[i], value);
                    high[i] = Math.max(high[i], value);
                }
            }
        }
        return high[0] - low[0] < 12 && high[1] - low[1] < 12 && high[2] - low[2] < 12;
    }

    static byte[] jpeg(Bitmap picture) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
        picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, out);
        return out.toByteArray();
    }

    /** The app's name is in the file's name, because Android may give a number to another app later. */
    private File file(int task, String app) {
        return new File(folder, task + "-" + app + ".jpg");
    }

    synchronized void save(int task, String app, Bitmap picture) {
        File temporary = new File(folder, "new");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(jpeg(picture));
        } catch (IOException e) {
            Log.w(Daemon.TAG, "Cannot save a picture: " + e.getMessage());
            return;
        }
        temporary.renameTo(file(task, app));
    }

    synchronized byte[] load(int task, String app) {
        try {
            return Files.readAllBytes(file(task, app).toPath());
        } catch (IOException e) {
            return null;
        }
    }

    /** Forgets the pictures of all other tasks. */
    synchronized void keepOnly(Set<Integer> tasks) {
        String[] names = folder.list();
        if (names == null) return;
        for (String name : names) {
            int dash = name.indexOf('-');
            if (dash > 0 && tasks.contains(Integer.valueOf(name.substring(0, dash)))) continue;
            new File(folder, name).delete();
        }
    }
}
