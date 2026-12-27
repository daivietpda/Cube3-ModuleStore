package io.github.daivietpda.voicesearch;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Lets other apps use the microphone, or no longer: "on|off PACKAGE...". This does not run in the
 * app but in a process of root, started by the module's settings.sh and uninstall.sh.
 *
 * Fire OS refuses this permission to every app that is not Amazon's or a system app, without asking
 * the user, and takes it away again at every boot. It cannot take away a permission that a device's
 * policy has fixed, so it gets that mark.
 */
public final class MicPermission {
    private static final String RECORD_AUDIO = "android.permission.RECORD_AUDIO";
    // From PackageManager, where they are hidden.
    private static final int USER_SET = 1;
    private static final int USER_FIXED = 2;
    private static final int POLICY_FIXED = 4;
    private static final int USER = 0;

    private final Class<?> type = Class.forName("android.content.pm.IPackageManager");
    private final Object packages;

    private MicPermission() throws ReflectiveOperationException {
        Object binder = Class.forName("android.os.ServiceManager").getMethod("getService", String.class)
                .invoke(null, "package");
        packages = Class.forName("android.content.pm.IPackageManager$Stub")
                .getMethod("asInterface", Class.forName("android.os.IBinder")).invoke(null, binder);
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        MicPermission permission = new MicPermission();
        boolean good = true;
        for (int i = 1; i < args.length; i++) {
            try {
                if ("on".equals(args[0])) permission.give(args[i]);
                else permission.take(args[i]);
            } catch (InvocationTargetException e) {
                // This app is not there or never asks for the microphone.
                System.err.println(args[i] + ": " + e.getCause());
                good = false;
            }
        }
        System.exit(good ? 0 : 1);
    }

    private void give(String app) throws ReflectiveOperationException {
        call("grantRuntimePermission", app, RECORD_AUDIO, USER);
        call("updatePermissionFlags", RECORD_AUDIO, app, POLICY_FIXED | USER_SET | USER_FIXED, POLICY_FIXED, USER);
    }

    /** Only what was given here. An app that is running is closed by Android. */
    private void take(String app) throws ReflectiveOperationException {
        if (((Integer) call("getPermissionFlags", RECORD_AUDIO, app, USER) & POLICY_FIXED) == 0) return;
        call("updatePermissionFlags", RECORD_AUDIO, app, POLICY_FIXED, 0, USER);
        call("revokeRuntimePermission", app, RECORD_AUDIO, USER);
    }

    private Object call(String name, Object... values) throws ReflectiveOperationException {
        Class<?>[] types = new Class<?>[values.length];
        for (int i = 0; i < types.length; i++) types[i] = values[i] instanceof Integer ? int.class : String.class;
        Method method = type.getMethod(name, types);
        return method.invoke(packages, values);
    }
}
