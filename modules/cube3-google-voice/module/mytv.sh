#!/system/bin/sh
# mytv.sh NUMBER opens a channel in MyTV.
# MyTV has no link for one, but takes the channel numbers that its own phone remote sends after
# someone spoke to it. It hears them only while its main screen shows without a dialog and once it
# has the list of channels, and never answers. So this sends the number until the player is there.
PKG=vn.mytvnet.b2cott
VIEWS=vn.vnptmedia.mytvb2c.views
MAIN=$PKG/$VIEWS.main.MainActivity
JOB=/dev/.cube3_mytv
case "$1" in ''|*[!0-9]*|????*) exit 2 ;; esac
number=$1

# A newer request takes over from this one.
newest() { [ "$(cat $JOB)" = $$ ] || exit 0; }

shown() { dumpsys activity activities | grep -m 1 mResumedActivity; }

# The user has gone elsewhere: leave it at that.
still_there() { case "$(shown)" in *" $PKG/"*) ;; *) exit 0 ;; esac; }

send() {
  am broadcast --user 0 -a SOCKET_RECEIVER -p $PKG --ei callback_action 105 \
    --es data "{\"result\":0,\"data\":{\"action_id\":1,\"content_id\":\"$number\"}}" >/dev/null 2>&1
}

# Whether the player is open. Sets now to the number of the channel that it was opened with; after
# a change of channel MyTV still names that one.
player() {
  state=$(dumpsys activity $PKG)
  case "$state" in *ChannelPlayerFragment{*) ;; *) return 1 ;; esac
  now=$(echo "$state" | grep -o 'sortOrder=[0-9]*' | head -n 1)
  now=${now#*=}
}

# An advertisement is a second window of the main screen. Back closes it and chooses nothing.
close_dialog() {
  [ "$(dumpsys window windows | grep -c "Window #.*$MAIN}")" -gt 1 ] && input keyevent BACK && sleep 0.4
}

# Waits up to $1 tenths of a second for the player and makes sure of the channel.
opened() {
  t=$1
  while :; do
    newest
    if player; then
      # MyTV starts the last channel by itself after a while.
      [ -z "$now" ] || [ "$now" = "$number" ] || { sleep 0.5; send; }
      return 0
    fi
    [ "$t" -gt 0 ] || return 1
    t=$((t - 4)); sleep 0.3
  done
}

open_channel() {
  case "$(shown)" in
    *" $MAIN "*) ;;
    *)
      # In the background it only has to come back. Its first screen would load everything again.
      if pidof $PKG >/dev/null && dumpsys activity activities | grep -q "ActivityRecord{.* $MAIN "; then
        am start --user 0 -n $MAIN >/dev/null 2>&1
      else
        am start --user 0 -n $PKG/$VIEWS.splash.SplashScreenActivity >/dev/null 2>&1
      fi
      t=60
      until case "$(shown)" in *" $MAIN "*) true ;; *) false ;; esac; do
        newest
        [ $t -gt 0 ] || return 1
        t=$((t - 1)); sleep 0.4
      done ;;
  esac
  if player; then
    # It changes the channel, but nothing shows when it has: once has to do.
    close_dialog
    send
    return 0
  fi
  for try in 1 2 3 4 5 6 7 8 9 10 11 12; do
    newest
    still_there
    close_dialog
    send
    opened 10 && return 0
  done
  # As a user would, on the remote's number keys.
  still_there
  input keyevent $(echo "$number" | sed 's/./KEYCODE_& /g')
  opened 70
}

echo $$ > $JOB
open_channel ||
  content call --user 0 --uri content://io.github.daivietpda.voicesearch --method missed --arg MyTV >/dev/null
