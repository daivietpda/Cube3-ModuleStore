package android.service.dreams;

import android.os.IBinder;
import android.os.RemoteException;

public interface IDreamManager {
    boolean isDreaming() throws RemoteException;

    abstract class Stub {
        public static IDreamManager asInterface(IBinder binder) {
            throw new RuntimeException();
        }
    }
}
