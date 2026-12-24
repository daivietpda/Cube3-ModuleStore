#!/system/bin/sh
# Switches the internal speaker. No argument: the other way round. Also: on, off, status.
STATE=/data/adb/cube3_speaker
mode=$(cat "$STATE/mode" 2>/dev/null)
status() { cat "$STATE/status" 2>/dev/null; }

if ! pgrep -f 'cube3.Speaker daemon' >/dev/null && ! pidof cube3_speaker >/dev/null; then
  echo "Not running yet. Restart the Cube, then try again."
  echo "Chưa chạy. Hãy khởi động lại Cube rồi thử lại."
  exit 1
fi

case "$1" in
  status) echo "mode=$mode $(status)"; exit 0 ;;
  on|off) want=$1 ;;
  '') if [ "$mode" = on ]; then want=off; else want=on; fi ;;
  *) echo "Usage: action.sh [on|off|status]"; exit 2 ;;
esac
echo "$want" > "$STATE/mode"

i=0
while [ "$i" -lt 6 ]; do
  sleep 1
  case "$(status)" in
    "$want "*)
      if [ "$want" = on ]; then
        echo "Internal speaker: ON"
        echo "Loa trong: BẬT"
      else
        echo "Internal speaker: OFF, sound goes to the TV as before"
        echo "Loa trong: TẮT, âm thanh ra TV như cũ"
      fi
      exit 0 ;;
  esac
  i=$((i + 1))
done
echo "Could not switch: $(status)"
echo "Không chuyển được: $(status)"
exit 1
