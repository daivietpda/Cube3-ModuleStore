#!/system/bin/sh
MODDIR=${0%/*}
# One copy is enough.
exec 9>/dev/.dv8535_google_voice.lock
flock -n 9 || exit 0

until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
sh "$MODDIR/unblock.sh"
# Google is in front while the app opens a channel or a video, and Android 12 allows that only with this.
appops set io.github.daivietpda.voicesearch SYSTEM_ALERT_WINDOW allow

# Listen to the settings app. Its folder is there from the first boot with the module.
APPDIR=/data/user/0/io.github.daivietpda.voicesearch
while [ -x "$MODDIR/settings.sh" ]; do
  [ -d $APPDIR ] && /data/adb/magisk/busybox inotifyd "$MODDIR/settings.sh" $APPDIR:w
  sleep 5
done
