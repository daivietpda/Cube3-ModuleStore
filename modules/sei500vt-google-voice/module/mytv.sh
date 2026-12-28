#!/system/bin/sh
# mytv.sh NUMBER opens a channel in MyTV.
# MyTV has no link for one, but takes the channel numbers that its own phone remote sends after
# someone spoke to it. It hears them only while its main screen shows without a dialog and once it
# has the list of channels. It never answers, but shows its loading dialog as soon as it has taken
# one. So this sends the number until that shows, and again only when no player came of it.
PKG=vn.mytvnet.b2cott
VIEWS=vn.vnptmedia.mytvb2c.views
MAIN=$PKG/$VIEWS.main.MainActivity
JOB=/dev/.sei500vt_mytv
case "$1" in ''|*[!0-9]*|????*) exit 2 ;; esac
number=$1

# A newer request takes over from this one.
newest() { [ "$(cat $JOB)" = $$ ] || exit 0; }

shown() { dumpsys activity activities 2>/dev/null | grep -m 1 mResumedActivity; }

# The user has gone elsewhere: leave it at that. Between two screens another one, or none, may show
# for a moment.
still_there() {
  for t in 1 2 3 4; do
    case "$(shown)" in *" $PKG/"*) return ;; esac
    sleep 0.4
  done
  exit 0
}

send() {
  am broadcast --user 0 -a SOCKET_RECEIVER -p $PKG --ei callback_action 105 \
    --es data "{\"result\":0,\"data\":{\"action_id\":1,\"content_id\":\"$number\"}}" >/dev/null 2>&1
}

# Looks at MyTV. now is the number of the channel that the player was opened with, or empty; after a
# change of channel MyTV still names that one.
look() {
  state=$(dumpsys activity $PKG)
  now= player= loading= dialog=
  case "$state" in *ChannelPlayerFragment{*) player=1 ;; esac
  case "$state" in *tag=LoadingDialog*) loading=1 ;; esac
  if [ "$player" ]; then
    now=$(echo "$state" | grep -o 'sortOrder=[0-9]*' | head -n 1)
    now=${now#*=}
  fi
  # A dialog is a second window of the main screen, and so is the loading one.
  [ "$loading" ] || [ "$(windows)" -lt 2 ] || dialog=1
}

windows() { dumpsys window windows | grep -c "Window #.*$MAIN}"; }

# An advertisement or an error. Back closes it and chooses nothing. It may take MyTV seconds, and
# a second Back would leave the main screen. In the question whether to leave MyTV, Back only moves
# from "no" to "yes", so there, and wherever else Back does not help, MyTV starts anew.
close_dialog() {
  case "$state" in
    *tag=ConfirmCloseAppDialog*) ;;
    *)
      input keyevent BACK
      t=10
      while [ $t -gt 0 ]; do
        newest
        [ "$(windows)" -gt 1 ] || return 0
        t=$((t - 1))
        sleep 0.3
      done ;;
  esac
  restart
}

# Once only.
restart() {
  [ -z "$restarted" ] || return 1
  restarted=1
  newest
  still_there
  am force-stop $PKG
  start_mytv
}

# Sends the number. False when MyTV did not take it. On a fast network the loading dialog is gone
# again after a third of a second.
sent() {
  send
  for t in 1 2 3 4 5 6 7 8; do
    look
    [ -z "$loading" ] || return 0
    [ -z "$player" ] || [ "$1" = change ] || return 0
    sleep 0.05
  done
  return 1
}

# Brings MyTV's main screen up. On a slow network its first screen alone can take half a minute.
start_mytv() {
  end=$((SECONDS + 60))
  case "$(shown)" in
    *" $MAIN "*) ;;
    *)
      # In the background it only has to come back. Its first screen would load everything again.
      if pidof $PKG >/dev/null && dumpsys activity activities 2>/dev/null | grep -q "ActivityRecord{.* $MAIN "; then
        am start --user 0 -n $MAIN >/dev/null 2>&1
      else
        am start --user 0 -n $PKG/$VIEWS.splash.SplashScreenActivity >/dev/null 2>&1
      fi
      sleep 1
      until case "$(shown)" in *" $MAIN "*) true ;; *) false ;; esac; do
        newest
        still_there
        [ $SECONDS -lt $end ] || return 1
        sleep 0.3
      done ;;
  esac
  patience=$((SECONDS + 15))
  end=$((SECONDS + 30))
}

open_channel() {
  restarted=
  start_mytv || return 1
  asked= changes=0
  while [ $SECONDS -lt $end ]; do
    newest
    still_there
    look
    if [ "$loading" ]; then
      sleep 0.3
    elif [ "$dialog" ]; then
      close_dialog || return 1
      asked=
    elif [ "$player" ]; then
      case "$asked" in
        change) return 0 ;;
        # Another number is the last channel, which MyTV starts by itself after a while.
        open) [ "${now:-$number}" != "$number" ] || return 0 ;;
      esac
      [ $changes -lt 3 ] || return 0
      changes=$((changes + 1))
      if sent change; then asked=change; else asked=; fi
    elif [ "$asked" = open ]; then
      # Between the loading dialog and the player.
      sleep 0.7
      look
      [ "$player$loading$dialog" ] || asked=
    elif sent; then
      asked=open
    elif [ $SECONDS -ge $patience ] && [ -z "$restarted" ]; then
      # Left while it was starting, MyTV can come back without its channels and takes none.
      restart || return 1
    fi
  done
  # As a user would, on the remote's number keys.
  look
  [ -z "$dialog$loading" ] || return 1
  input keyevent $(echo "$number" | sed 's/./KEYCODE_& /g')
  sleep 6
  look
  [ "$player" ]
}

echo $$ > $JOB
open_channel ||
  content call --user 0 --uri content://io.github.daivietpda.voicesearch --method missed --arg MyTV >/dev/null
