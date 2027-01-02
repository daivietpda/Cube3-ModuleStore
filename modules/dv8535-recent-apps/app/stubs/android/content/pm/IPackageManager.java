package android.content.pm;

import android.os.IBinder;
import android.os.RemoteException;

public interface IPackageManager {
    ParceledListSlice<ResolveInfo> queryIntentActivities(android.content.Intent intent, String type, int flags, int user) throws RemoteException;

    int getPackageUid(String app, int flags, int user) throws RemoteException;

    abstract class Stub {
        public static IPackageManager asInterface(IBinder binder) {
            throw new RuntimeException();
        }
    }
}
