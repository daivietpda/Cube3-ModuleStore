#!/system/bin/sh
# Google Voice Search never again asks an app for results that has failed once, and keeps a note of
# that in its settings. This removes the note about ours, so that the rows are back.
FILE=/data/user/0/com.google.android.katniss/shared_prefs/com.google.android.katniss.setting.xml
NOTE=unstable:io.github.daivietpda.voicesearch
grep -q "$NOTE" "$FILE" 2>/dev/null || exit 0
kept=$(grep -v "$NOTE" "$FILE")
# Google has read its settings already, so it must start again.
pid=$(pidof com.google.android.katniss) && kill $pid
[ -z "$kept" ] || printf '%s\n' "$kept" > "$FILE"
