package android.media;

import java.nio.file.*;

/** JVM stand-in: keeps the value in a file so a test can play the part of Fire OS. */
public class AudioSystem {
    private static final Path F = Paths.get(System.getProperty("force.file"));
    public static int getForceUse(int usage) throws Exception { return Integer.parseInt(new String(Files.readAllBytes(F)).trim()); }
    public static int setForceUse(int usage, int v) throws Exception { Files.write(F, ("" + v).getBytes()); return 0; }
}
