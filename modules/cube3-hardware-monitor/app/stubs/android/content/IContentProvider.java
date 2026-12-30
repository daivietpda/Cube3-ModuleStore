package android.content;

import android.os.Bundle;
import android.os.RemoteException;

public interface IContentProvider {
    Bundle call(String caller, String method, String argument, Bundle extras) throws RemoteException;
}
