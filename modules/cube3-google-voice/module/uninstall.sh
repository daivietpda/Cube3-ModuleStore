#!/system/bin/sh
# Takes the microphone back from the apps that got it in the settings. Magisk runs this while the
# Cube starts, before Android is there, and then deletes this folder: so wait with a copy of the app.
WORK=/data/local/tmp/cube3_google_voice
mkdir -p $WORK && cp "${0%/*}/system/app/Cube3VoiceSearch/Cube3VoiceSearch.apk" $WORK/app.apk || exit 0
(
  until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done
  tries=0
  until apps=$(pm list packages -3 | cut -d: -f2) && [ -n "$apps" ] || [ $tries -ge 30 ]; do
    tries=$((tries + 1))
    sleep 2
  done
  CLASSPATH=$WORK/app.apk /system/bin/app_process /system/bin io.github.daivietpda.voicesearch.MicPermission off $apps
  rm -rf $WORK
) </dev/null >/dev/null 2>&1 &
