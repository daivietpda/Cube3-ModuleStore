#!/system/bin/sh
# Prints how audio is set up on a Fire TV Cube 3. Read-only: it changes nothing and writes no file. Run as root:
#   adb push probe.sh /data/local/tmp/ && adb shell su -c "sh /data/local/tmp/probe.sh" > probe.txt
h() { echo; echo "##### $*"; }
h device; for p in ro.product.device ro.build.version.name ro.build.version.sdk ro.product.cpu.abi; do echo "$p=$(getprop $p)"; done; magisk -V; uname -r
h modules; for m in /data/adb/modules/*; do echo "${m##*/} $(sed -n 's/^version=//p' "$m/module.prop") $([ -e "$m/disable" ] && echo disabled)"; done
h audio props; getprop | grep -iE 'audio|speaker|hdmi|\[af\.|dualmode' | grep -viE 'serial|mac|token'
h audio settings; for n in global secure system; do settings list $n | grep -iE 'audio|speaker|hdmi|surround|volume|passthrough' | sed "s/^/$n /"; done
h cards; cat /proc/asound/cards /proc/asound/devices /proc/asound/pcm
h open pcm; for f in /proc/asound/card*/pcm*/sub*/status; do s=$(head -n 1 "$f"); [ "$s" = closed ] || { echo "$f $s"; cat "${f%status}hw_params"; }; done
h hdmi; for f in hpd_state rxsense_state disp_mode aud_mute; do echo "$f=$(cat /sys/class/amhdmitx/amhdmitx0/$f 2>/dev/null)"; done
h mixer; if command -v tinymix >/dev/null; then tinymix; else echo "no tinymix"; fi
h aparam; aparam get 0 hdmi_format 2>&1; ls -l /system/bin/aparam /system/bin/tiny* /vendor/bin/tiny* 2>/dev/null
h audio policy; dumpsys media.audio_policy
h audio service; dumpsys audio | head -n 260
h audio flinger; dumpsys media.audio_flinger | head -n 400
h amazon packages; pm list packages | grep -iE 'audio|devicecontrol|dualmode|ssm|speaker|hdmi'
h files; ls -l /vendor/etc/*audio* /vendor/etc/*mixer* /system/etc/*audio* /vendor/lib/hw/audio* /vendor/lib64/hw/audio* 2>/dev/null
for f in /vendor/etc/audio_policy_configuration.xml /vendor/etc/audio_policy.conf /vendor/etc/mixer_paths*.xml; do [ -f "$f" ] && { h "$f"; cat "$f"; }; done
h end
