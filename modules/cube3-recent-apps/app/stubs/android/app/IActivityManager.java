package android.app;

import android.content.pm.ParceledListSlice;
import android.os.Bundle;
import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

import java.util.List;

/** As in Android 9. */
public interface IActivityManager extends IInterface {
    List<ActivityManager.RunningTaskInfo> getTasks(int max) throws RemoteException;

    ParceledListSlice<ActivityManager.RecentTaskInfo> getRecentTasks(int max, int flags, int user) throws RemoteException;

    int startActivityFromRecents(int task, Bundle options) throws RemoteException;

    boolean removeTask(int task) throws RemoteException;

    boolean isUserRunning(int user, int flags) throws RemoteException;

    void registerTaskStackListener(ITaskStackListener listener) throws RemoteException;

    ContentProviderHolder getContentProviderExternal(String authority, int user, IBinder token) throws RemoteException;

    void removeContentProviderExternal(String authority, IBinder token) throws RemoteException;

    abstract class Stub {
        public static IActivityManager asInterface(IBinder binder) {
            throw new RuntimeException();
        }
    }
}
