#!/system/bin/sh
# The settings app has no root permission. It writes what it wants to a file, inotifyd (see
# service.sh) runs this as EVENT FOLDER FILE, and the state of the sound goes back to the app.
MODDIR=${0%/*}
[ "$3" = request ] || exit 0
case "$(head -c 8 "$2/request")" in
  on) sh "$MODDIR/action.sh" on ;;
  off) sh "$MODDIR/action.sh" off ;;
  status) ;;
  *) exit 0 ;;
esac
content call --user 0 --uri content://io.github.daivietpda.voicesearch --method sound \
  --arg "$(sh "$MODDIR/action.sh" status)" >/dev/null
