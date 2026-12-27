#!/system/bin/sh
# Opens the settings app on the TV. With an argument it turns the sound that Google Voice
# Search makes when it opens on or off, or prints its state: on, off, status.
CONF=${0%/*}/sound.conf
APP=io.github.daivietpda.voicesearch/.SettingsActivity
now=$(cat "$CONF" 2>/dev/null)
[ "$now" = off ] || now=on

case "$1" in
  '')
    sh "${0%/*}/unblock.sh"
    if am start --user 0 -n $APP 2>&1 | grep -q Error; then
      echo "The settings app is missing. Restart the Cube."
      echo "Không thấy app cài đặt. Hãy khởi động lại Cube."
      exit 1
    fi
    echo "Settings opened on the TV."
    echo "Đã mở trang cài đặt trên TV."
    exit 0 ;;
  status) echo "$now"; exit 0 ;;
  on|off) ;;
  *) echo "Usage: action.sh [on|off|status]"; exit 2 ;;
esac
[ "$1" = "$now" ] && exit 0
if ! echo "$1" > "$CONF"; then
  echo "Could not save the setting."
  exit 1
fi
# The app loads its sounds when it starts, so let it start again next time.
pid=$(pidof com.google.android.katniss) && kill $pid
exit 0
