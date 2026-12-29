package android.os;

public interface IPowerManager {
    boolean isInteractive() throws RemoteException;

    abstract class Stub {
        public static IPowerManager asInterface(IBinder binder) {
            throw new RuntimeException();
        }
    }
}
