#!/system/bin/sh
# Keeps the root half of the app running: app/src/.../Daemon.java.
MODDIR=${0%/*}
APK=$MODDIR/system/priv-app/Cube3RecentApps/Cube3RecentApps.apk
# Magisk runs this script twice on the Cube: one copy is enough.
exec 9>/dev/.cube3_recent_apps.lock
flock -n 9 || exit 0

while [ -f "$APK" ]; do
  # Also after Android's own process has restarted.
  until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
  CLASSPATH=$APK app_process -Xmx24m /system/bin --nice-name=cube3_recent_apps \
    io.github.daivietpda.recentapps.Daemon serve 9>&- </dev/null >/dev/null 2>&1
  sleep 5
done
