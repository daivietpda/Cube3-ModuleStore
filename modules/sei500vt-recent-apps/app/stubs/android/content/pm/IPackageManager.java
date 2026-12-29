package android.content.pm;

import android.os.IBinder;
import android.os.RemoteException;

public interface IPackageManager {
    int getPackageUid(String app, int flags, int user) throws RemoteException;

    abstract class Stub {
        public static IPackageManager asInterface(IBinder binder) {
            throw new RuntimeException();
        }
    }
}
