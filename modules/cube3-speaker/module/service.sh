#!/system/bin/sh
MODDIR=${0%/*}
STATE=/data/adb/cube3_speaker

until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
mkdir -p "$STATE"
chmod 700 "$STATE"
[ -f "$STATE/mode" ] || echo off > "$STATE/mode"

# The loop only matters if the process dies; on disable or remove it puts the stock route back and leaves.
(
  while [ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ]; do
    CLASSPATH="$MODDIR/bin/speaker.dex" app_process /system/bin --nice-name=cube3_speaker \
      cube3.Speaker daemon "$MODDIR" "$STATE"
    sleep 5
  done
) >/dev/null 2>&1 &
