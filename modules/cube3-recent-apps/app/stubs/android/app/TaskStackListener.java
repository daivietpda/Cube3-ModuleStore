package android.app;

import android.content.ComponentName;
import android.os.RemoteException;

public abstract class TaskStackListener extends ITaskStackListener.Stub {
    public void onTaskCreated(int task, ComponentName activity) throws RemoteException {
    }

    public void onTaskMovedToFront(int task) throws RemoteException {
    }

    public void onTaskRemoved(int task) throws RemoteException {
    }
}
