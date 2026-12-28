#!/system/bin/sh
# The Voice Search app has no root permission. It writes what it wants to a file, inotifyd (see
# service.sh) runs this as EVENT FOLDER FILE, and removing the file tells the app that it is done.
MODDIR=${0%/*}
case "$3" in
  channels)
    # The app has made the file, so it stays the app's own.
    list=$2/files/tivimate.tsv
    sh "$MODDIR/tivimate.sh" list && ! cmp -s "$MODDIR/tivimate.tsv" "$list" && cat "$MODDIR/tivimate.tsv" > "$list"
    rm -f "$2/channels" ;;
  screen)
    # A screen that Android lets no other app open: "com.android.tv.settings/com.android.tv.settings.MainSettings".
    # The file stays when that fails, and then the app tells the user.
    screen=$(head -c 400 "$2/screen")
    case "$screen" in -*|*[!A-Za-z0-9_.\$/]*|*/*/*) exit 0 ;; ?*/?*) ;; *) exit 0 ;; esac
    am start --user 0 -a android.intent.action.MAIN -n "$screen" 2>&1 | grep -Eq "Error|Exception" || rm -f "$2/screen" ;;
  open)
    set -f
    set -- "$2" $(head -c 40 "$2/open")
    rm -f "$1/open"
    # In the background, because TiviMate takes a few seconds.
    sh "$MODDIR/open.sh" "$2" "$3" "$4" & ;;
esac
