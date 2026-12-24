#!/system/bin/sh
# Turns the sound Google Voice Search makes when it opens off or on.
# No argument: the other way round. Also: on, off, status.
CONF=${0%/*}/sound.conf
now=$(cat "$CONF" 2>/dev/null)
[ "$now" = off ] || now=on

case "$1" in
  status) echo "$now"; exit 0 ;;
  on|off) want=$1 ;;
  '') if [ "$now" = on ]; then want=off; else want=on; fi ;;
  *) echo "Usage: action.sh [on|off|status]"; exit 2 ;;
esac
if ! echo "$want" > "$CONF"; then
  echo "Could not save the setting."
  echo "Không lưu được cài đặt."
  exit 1
fi

# The app loads its sounds when it starts, so let it start again next time.
pid=$(pidof com.google.android.katniss) && kill $pid

if [ "$want" = on ]; then
  echo "Opening sound: ON"
  echo "Tiếng khi mở Google: BẬT"
else
  echo "Opening sound: OFF"
  echo "Tiếng khi mở Google: TẮT"
fi
