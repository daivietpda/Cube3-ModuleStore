#!/system/bin/sh
# Keeps the root half of the app running: app/src/.../Daemon.java.
MODDIR=${0%/*}
APK=$MODDIR/system/app/SEI500VTRecentApps/SEI500VTRecentApps.apk
# One copy is enough.
exec 9>/dev/.sei500vt_recent_apps.lock
flock -n 9 || exit 0

# Android 10 would give this program a copy of all of Android's classes: 10 MB of memory.
SHARE=
[ "$(getprop ro.build.version.sdk)" -ge 29 ] && SHARE=-Xnorelocate

while [ -f "$APK" ]; do
  # Also after Android's own process has restarted.
  until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
  CLASSPATH=$APK app_process -Xmx24m $SHARE /system/bin --nice-name=sei500vt_recent_apps \
    io.github.daivietpda.recentapps.Daemon serve 9>&- </dev/null >/dev/null 2>&1
  sleep 5
done
