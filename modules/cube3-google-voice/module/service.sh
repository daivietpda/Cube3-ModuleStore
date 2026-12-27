#!/system/bin/sh
MODDIR=${0%/*}
PKG=com.google.android.katniss
# Magisk runs this script twice on the Cube: one copy is enough.
exec 9>/dev/.cube3_google_voice.lock
flock -n 9 || exit 0

until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
# Fire OS keeps the microphone permission of system apps, but does not grant it.
# It also loads its security policy again just after booting, and pm can fail in that moment:
# try again, because without this script the button is the Alexa button.
tries=0
until pm path $PKG >/dev/null 2>&1 && pm grant $PKG android.permission.RECORD_AUDIO; do
  tries=$((tries + 1))
  [ $tries -lt 60 ] || exit 0
  sleep 5
done

sh "$MODDIR/unblock.sh"

# Listen to the settings app. Its folder is there from the first boot with the module.
(
  APPDIR=/data/user/0/io.github.daivietpda.voicesearch
  while [ -x "$MODDIR/settings.sh" ]; do
    [ -d $APPDIR ] && /data/adb/magisk/busybox inotifyd "$MODDIR/settings.sh" $APPDIR:w
    sleep 5
  done
) 9>&- </dev/null >/dev/null 2>&1 &

# Give the button back to Alexa whenever voicekey is not running.
while [ -x "$MODDIR/voicekey" ]; do
  "$MODDIR/voicekey"
  setprop debug.ignore.search_intent false
  sleep 5
done
