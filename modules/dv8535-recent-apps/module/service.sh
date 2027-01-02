#!/system/bin/sh
# Keeps the root half of the app running: app/src/.../Daemon.java.
MODDIR=${0%/*}
APK=$MODDIR/system/app/DV8535RecentApps/DV8535RecentApps.apk
# One copy is enough.
exec 9>/dev/.dv8535_recent_apps.lock
flock -n 9 || exit 0

while [ -f "$APK" ]; do
  # Also after Android's own process has restarted.
  until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
  # Without -Xnorelocate this program would get its own copy of all of Android's classes: 10 MB of memory.
  CLASSPATH=$APK app_process -Xmx24m -Xnorelocate /system/bin --nice-name=dv8535_recent_apps \
    io.github.daivietpda.recentapps.Daemon serve 9>&- </dev/null >/dev/null 2>&1
  sleep 5
done
