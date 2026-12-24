package cube3;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Runs as root through app_process. Asks Android's audio policy to send media to the Cube's own speaker, and puts
 * back what Fire OS had set. The idea (setForceUse FOR_MEDIA -> FORCE_SPEAKER on gazelle) was first documented by
 * larecrue701/firetv-cube-speaker-persistence (MIT); this is a separate implementation.
 */
public final class Speaker {
    /** AOSP values, used when Amazon's own constants cannot be read. */
    private static int forMedia = 1, forceSpeaker = 1;

    private static int get() throws Exception {
        return (Integer) Class.forName("android.media.AudioSystem")
            .getMethod("getForceUse", int.class).invoke(null, forMedia);
    }

    private static int set(int value) throws Exception {
        return (Integer) Class.forName("android.media.AudioSystem")
            .getMethod("setForceUse", int.class, int.class).invoke(null, forMedia, value);
    }

    private static int amazon(String field, int fallback) {
        try {
            return Class.forName("amazon.media.AmazonAudioManager").getField(field).getInt(null);
        } catch (Throwable t) {
            return fallback;
        }
    }

    public static void main(String[] a) throws Exception {
        forMedia = amazon("FOR_MEDIA", forMedia);
        forceSpeaker = amazon("FORCE_SPEAKER", forceSpeaker);
        String cmd = a.length > 0 ? a[0] : "";
        if (cmd.equals("get")) {
            System.out.println("for_media=" + forMedia + " force_speaker=" + forceSpeaker + " current=" + get());
        } else if (cmd.equals("try") && a.length == 2) {
            attempt(Integer.parseInt(a[1]));
        } else if (cmd.equals("daemon") && a.length == 3) {
            daemon(new File(a[1]), new File(a[2]));
        } else {
            System.err.println("Usage: get | try <seconds> | daemon <module dir> <state dir>");
            System.exit(2);
        }
    }

    /** One timed test: speaker for a few seconds, then back to the value that was there before. */
    private static void attempt(int seconds) throws Exception {
        final int before = get();
        Thread undo = new Thread() {
            @Override public void run() {
                try { set(before); } catch (Exception ignored) { }
            }
        };
        Runtime.getRuntime().addShutdownHook(undo);
        int rc = set(forceSpeaker);
        System.out.println("before=" + before + " set=" + rc + " now=" + get());
        Thread.sleep(seconds * 1000L);
        System.out.println("at_end=" + get());
        set(before);
        System.out.println("restored=" + get());
    }

    /**
     * Follows <state>/mode ("on" or "off"). While on, puts the speaker back when Fire OS changes the route (HDMI
     * replug, audioserver restart). While off it never touches the route. Leaves when the module is turned off or
     * removed.
     */
    private static void daemon(File module, File state) throws Exception {
        File mode = new File(state, "mode"), status = new File(state, "status");
        boolean ours = false;
        int stock = 0, resets = 0;
        String last = "";
        while (true) {
            boolean quit = new File(module, "disable").exists() || new File(module, "remove").exists();
            boolean on = !quit && read(mode).equals("on");
            String now;
            try {
                int current = get();
                if (on && current != forceSpeaker) {
                    if (ours) resets++;
                    stock = current;
                    int rc = set(forceSpeaker);
                    ours = true;
                    current = get();
                    now = current == forceSpeaker ? "on" : "failed rc=" + rc;
                } else if (!on && ours) {
                    if (current == forceSpeaker) set(stock);
                    ours = false;
                    current = get();
                    now = "off";
                } else {
                    now = on ? "on" : "off";
                }
                now += " force=" + current + " stock=" + stock + " resets=" + resets;
            } catch (Exception e) {
                now = "failed " + (e.getCause() != null ? e.getCause() : e);
            }
            if (!now.equals(last)) {
                write(status, now);
                last = now;
            }
            if (quit) return;
            Thread.sleep(1000);
        }
    }

    private static String read(File f) {
        try {
            return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "";
        }
    }

    private static void write(File f, String s) {
        try (FileOutputStream o = new FileOutputStream(f)) {
            o.write((s + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }
}
