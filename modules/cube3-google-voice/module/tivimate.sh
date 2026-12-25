#!/system/bin/sh
# TiviMate has no way in for other apps.
# tivimate.sh list     writes its channels to tivimate.tsv: names, logos and numbers, no addresses
# tivimate.sh open ID  opens TiviMate and types the channel's number, as a user would
MODDIR=${0%/*}
PKG=ar.tvplayer.tv
DATA=/data/user/0/$PKG
DB=$DATA/databases/TvPlayer.db
PREFS=$DATA/shared_prefs/${PKG}_preferences.xml
LIST=$MODDIR/tivimate.tsv
JOB=/dev/.cube3_tivimate
tmp=
trap '[ -z "$tmp" ] || rm -rf "$tmp"' EXIT

list() {
  [ -f $DB ] || return 1
  [ -s "$LIST" ] && [ "$LIST" -nt $DB ] && { [ ! -f $DB-wal ] || [ "$LIST" -nt $DB-wal ]; } && return 0
  # On a copy in memory, because opening the database itself could lock TiviMate out of it.
  touch "$tmp/before"
  cp $DB "$tmp/db" && { [ ! -f $DB-wal ] || cp $DB-wal "$tmp/db-wal"; } &&
    CLASSPATH=$MODDIR/system/app/Cube3VoiceSearch/Cube3VoiceSearch.apk app_process /system/bin \
      io.github.daivietpda.voicesearch.TiviMateList "$tmp/db" > "$tmp/list" 2>/dev/null &&
    touch -r "$tmp/before" "$tmp/list" && cp -p "$tmp/list" "$LIST.new" && mv "$LIST.new" "$LIST"
}

# A newer request takes over from this one.
newest() { [ "$(cat $JOB)" = $$ ] || exit 0; }

# Whether TiviMate says that it plays this channel. Waits up to $1 tenths of a second.
playing() {
  t=$1
  while :; do
    newest
    now=$(dumpsys media_session | grep -A 14 "PlayerMediaSession $PKG" | sed -n 's/.*description=//p' | head -n 1)
    case ", $now, " in *", $name, "*) return 0 ;; *", $last, "*) now=$last ;; esac
    [ "$t" -gt 0 ] || return 1
    t=$((t - 3)); sleep 0.2
  done
}

# TiviMate counts the channels of the group that was open last. Makes that "All channels" while
# TiviMate is stopped. Its settings are replaced in one go, and only by a complete copy of them.
all_channels() {
  [ -f "$PREFS" ] && [ ! -f "$PREFS.bak" ] || return
  cp "$PREFS" "$tmp/prefs"
  for key in lastGroupTypeId:int:2 lastGroupId:long:0 lastGroupPlaylistId:long:"$playlist"; do
    value=${key##*:}; key=${key%:*}; type=${key#*:}; key=${key%:*}
    if grep -q "name=\"$key\"" "$tmp/prefs"; then
      sed -i "s/\(name=\"$key\" value=\"\)[^\"]*/\1$value/" "$tmp/prefs"
    else
      sed -i "s|^</map>|    <$type name=\"$key\" value=\"$value\" />\n</map>|" "$tmp/prefs"
    fi
  done
  cmp -s "$tmp/prefs" "$PREFS" && return
  new=$PREFS.cube3
  label=$(ls -Z "$PREFS" | grep -oE '^u:object_r:[^ ]+') || return
  [ "$(tail -n 1 "$tmp/prefs")" = '</map>' ] && [ "$(wc -l < "$tmp/prefs")" -ge "$(wc -l < "$PREFS")" ] &&
    cp "$tmp/prefs" "$new" && chown "$(stat -c %u:%g "$PREFS")" "$new" && chmod "$(stat -c %a "$PREFS")" "$new" &&
    chcon "$label" "$new" && mv "$new" "$PREFS"
  rm -f "$new"
}

open_channel() {
  tab=$(printf '\t')
  line=$(grep -m 1 "^$1$tab" "$LIST") || return 1
  # The logo may be missing, so no IFS=tab, which joins empty fields.
  name=$(echo "$line" | cut -f 2); playlist=$(echo "$line" | cut -f 5)
  number=$(echo "$line" | cut -f 6); own=$(echo "$line" | cut -f 7)
  [ "$own" -gt 0 ] || own=
  # What TiviMate plays when it starts with the last channel, as playing() finds it.
  last=$(sed -n 's/.*name="lastChannelId" value="\([0-9]*\)".*/\1/p' "$PREFS")
  last=$(grep -m 1 "^$last$tab" "$LIST" | cut -f 2)

  # It is never stopped while it records.
  if ! dumpsys activity services $PKG | grep -q 'isForeground=true'; then
    newest
    am force-stop $PKG
    all_channels
  fi
  am start --user 0 -W -n $PKG/.ui.MainActivity >/dev/null 2>&1
  sleep 0.8
  for try in $number $own $number; do
    playing 0 && return 0
    # TiviMate can be set to start with the last channel, where it ignores numbers: back to the guide.
    [ -n "$now" ] && [ "$now" = "$last" ] && { input keyevent BACK; sleep 0.5; }
    # The number moves the TV guide to the channel, OK plays it there, OK again fills the screen.
    newest
    input keyevent $(echo "$try" | sed 's/./KEYCODE_& /g')
    sleep 0.7
    newest
    input keyevent DPAD_CENTER
    playing 25 && { input keyevent DPAD_CENTER; return 0; }
    sleep 1
  done
  return 1
}

case "$1" in
  list) ;;
  open) echo $$ > $JOB ;;
  *) echo "Usage: tivimate.sh list|open ID"; exit 2 ;;
esac
# One at a time: two of them would type into each other's TiviMate and settings.
# This shell keeps 9 from the commands that it starts, so flock gets a copy.
exec 9> $JOB.$1.lock
flock 8 8>&9 || exit 1
tmp=$(mktemp -d $JOB.XXXXXX) || exit 1
if [ "$1" = list ]; then
  list
else
  newest
  sh "$0" list
  open_channel "$2" ||
    content call --user 0 --uri content://io.github.daivietpda.voicesearch --method missed >/dev/null
fi
