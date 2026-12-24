#!/system/bin/sh
# One timed test of the internal speaker, without installing anything. Play something on the Cube first. Run as root:
#   adb push speaker.dex try.sh /data/local/tmp/ && adb shell su -c "sh /data/local/tmp/try.sh 20"
# The speaker is asked for during that many seconds (20 by default), then the earlier route comes back by itself.
# Nothing is kept after a restart.
D=/data/local/tmp/speaker.dex
S=${1:-20}
devices() { dumpsys media.audio_flinger | grep -iE 'output device|standby: no|sample rate' | sort | uniq -c; }
spk() { CLASSPATH=$D app_process /system/bin cube3.Speaker "$@"; }
echo "== before"; spk get; devices
spk try "$S" & P=$!
sleep 5
echo "== while on (listen now)"; devices
for f in /proc/asound/card*/pcm*/sub*/status; do s=$(head -n 1 "$f"); [ "$s" = closed ] || echo "$f $s"; done
command -v tinymix >/dev/null && tinymix | grep -iE 'mute|spk|speaker|amp'
wait $P
echo "== after"; spk get; devices
