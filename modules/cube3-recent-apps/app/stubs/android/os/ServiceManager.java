package android.os;

/** Only for the compiler, as everything in this folder: Android has these classes but hides them. */
public final class ServiceManager {
    public static IBinder getService(String name) {
        throw new RuntimeException();
    }
}
