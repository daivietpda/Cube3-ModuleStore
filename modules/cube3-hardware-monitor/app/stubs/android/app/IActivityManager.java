package android.app;

import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

import java.util.List;

/** As in Android 9. */
public interface IActivityManager extends IInterface {
    void registerTaskStackListener(ITaskStackListener listener) throws RemoteException;

    ContentProviderHolder getContentProviderExternal(String authority, int user, IBinder token) throws RemoteException;

    void removeContentProviderExternal(String authority, IBinder token) throws RemoteException;

    List<ActivityManager.RunningTaskInfo> getTasks(int most) throws RemoteException;

    List<ActivityManager.RunningAppProcessInfo> getRunningAppProcesses() throws RemoteException;

    abstract class Stub {
        public static IActivityManager asInterface(IBinder binder) {
            throw new RuntimeException();
        }
    }
}
