package io.github.daivietpda.hwmonitor;

import android.app.ActivityManager;
import android.app.IActivityManager;
import android.os.Debug;
import android.os.RemoteException;
import android.os.SystemClock;

import java.util.List;

/** Part of the daemon: the app in front, and the memory of its processes. */
final class Front {
    /** To add it up, the kernel goes through all memory of the app, which has to wait for that. */
    private static final long EVERY = 5000;

    private final IActivityManager activities;
    /** Null when it is not known. */
    String name;
    /** In kB, 0 when it is not known. */
    long memory;
    private long measured;

    Front(IActivityManager activities) {
        this.activities = activities;
    }

    /** Null when it is not known. */
    String app() throws RemoteException {
        List<ActivityManager.RunningTaskInfo> tasks = activities.getTasks(1);
        return tasks == null || tasks.isEmpty() || tasks.get(0).topActivity == null ? null
                : tasks.get(0).topActivity.getPackageName();
    }

    void look() {
        try {
            String now = app();
            long time = SystemClock.elapsedRealtime();
            if (now != null && now.equals(name) && memory > 0 && time - measured < EVERY) return;
            name = now;
            memory = now == null ? 0 : memory(now);
            measured = time;
        } catch (RemoteException e) {
            name = null;
        }
    }

    private long memory(String name) throws RemoteException {
        List<ActivityManager.RunningAppProcessInfo> processes = activities.getRunningAppProcesses();
        if (processes == null) return 0;
        long sum = 0;
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (!Reading.belongs(process.processName, name)) continue;
            // What is swapped out is already in it, so it is the TOTAL of "dumpsys meminfo".
            sum += Debug.getPss(process.pid, null, null);
        }
        return sum;
    }
}
