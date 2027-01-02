package android.content;

import android.os.Bundle;
import android.os.RemoteException;

public interface IContentProvider {
    /** Android 9. */
    Bundle call(String caller, String method, String argument, Bundle extras) throws RemoteException;

    /** Android 10. */
    Bundle call(String caller, String authority, String method, String argument, Bundle extras) throws RemoteException;

    /** Android 12. */
    Bundle call(AttributionSource caller, String authority, String method, String argument, Bundle extras) throws RemoteException;
}
