#!/system/bin/sh
# Keeps the root half of the app running: app/src/.../Daemon.java.
MODDIR=${0%/*}
APK=$MODDIR/system/priv-app/Cube3HardwareMonitor/Cube3HardwareMonitor.apk
# Magisk runs this script twice on the Cube: one copy is enough.
exec 9>/dev/.cube3_hardware_monitor.lock
flock -n 9 || exit 0

ROOT="Magisk $(magisk -v | cut -d: -f1)"
while [ -f "$APK" ]; do
  # Also after Android's own process has restarted.
  until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
  CLASSPATH=$APK app_process -Xmx16m /system/bin --nice-name=cube3_hw_monitor \
    io.github.daivietpda.hwmonitor.Daemon serve "$ROOT" 9>&- </dev/null >/dev/null 2>&1
  sleep 5
done
