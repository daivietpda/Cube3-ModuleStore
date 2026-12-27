#!/system/bin/sh
# The Voice Search app has no root permission. It writes what it wants to a file, inotifyd (see
# service.sh) runs this as EVENT FOLDER FILE, and removing the file tells the app that it is done.
MODDIR=${0%/*}
case "$3" in
  request)
    # The sound of Google Voice Search; its state goes back to the app.
    case "$(head -c 8 "$2/request")" in
      on) sh "$MODDIR/action.sh" on ;;
      off) sh "$MODDIR/action.sh" off ;;
      status) ;;
      *) exit 0 ;;
    esac
    content call --user 0 --uri content://io.github.daivietpda.voicesearch --method sound \
      --arg "$(sh "$MODDIR/action.sh" status)" >/dev/null ;;
  channels)
    # The app has made the file, so it stays the app's own.
    list=$2/files/tivimate.tsv
    sh "$MODDIR/tivimate.sh" list && ! cmp -s "$MODDIR/tivimate.tsv" "$list" && cat "$MODDIR/tivimate.tsv" > "$list"
    rm -f "$2/channels" ;;
  wake)
    # "OK Google": the microphone for the app, and Google when the words were heard.
    case "$(head -c 8 "$2/wake")" in
      open) "$MODDIR/voicekey" open >/dev/null 2>&1 ;;
      mic) pm grant io.github.daivietpda.voicesearch android.permission.RECORD_AUDIO ;;
    esac
    rm -f "$2/wake" ;;
  microphone)
    # Another app may use the microphone, or no longer: "on com.nuvio.tv".
    set -f
    set -- "$2" $(head -c 200 "$2/microphone")
    case "$2" in on|off)
      CLASSPATH=$(pm path io.github.daivietpda.voicesearch | cut -d: -f2) app_process /system/bin \
        io.github.daivietpda.voicesearch.MicPermission "$2" "$3" >/dev/null 2>&1 ;;
    esac
    rm -f "$1/microphone" ;;
  open)
    set -f
    set -- "$2" $(head -c 40 "$2/open")
    rm -f "$1/open"
    # In the background, because TiviMate takes a few seconds.
    sh "$MODDIR/open.sh" "$2" "$3" "$4" & ;;
esac
