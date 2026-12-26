#!/system/bin/sh
# Opens a channel or a film in an app that lets no other app do so.
# open.sh tv360 live|film NUMBER, open.sh tivimate channel ID,
# open.sh mytv live NUMBER
case "$3" in ''|*[!0-9]*) exit 2 ;; esac
case "$1 $2" in
  'tv360 live') screen=LIVE_DETAIL ;;
  'tv360 film') screen=FILM_DETAIL ;;
  'tivimate channel') exec sh "${0%/*}/tivimate.sh" open "$3" ;;
  'mytv live') exec sh "${0%/*}/mytv.sh" "$3" ;;
  *) exit 2 ;;
esac
# NEW_TASK and CLEAR_TASK: an open TV360 would only come to the front.
am start --user 0 -f 0x10008000 -n com.viettel.tv360.tv/.screen.container.ContainerActivity \
  --es SCREEN_TYPE $screen --es ITEM_ID "$3" >/dev/null 2>&1
