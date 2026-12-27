[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the Cube3 Module Store"
[ "$(getprop ro.product.device)" = gazelle ] || abort "! Fire TV Cube 3rd gen (gazelle) only"
[ "$API" -ge 28 ] || abort "! Needs Fire OS 7 or newer"

# Google's app is not in this zip. Use the user's own copy of exactly version 2.2:
# from the module that is already installed, or from any folder of the storage
# (the Downloader app saves to Download/Downloader).
PKG=com.google.android.katniss
CODE=7088764  # Downloader app code for its APKMirror page, see README.md
APK_SIZE=28859021
APK_SHA256=afdfc6adf679dc094a24285c85b7bcd1f3bed7b11f04fc037332c320af85fa4e

case "$(pm path $PKG 2>/dev/null)" in
  *:/data/*)
    ui_print "! Google Voice Search is installed as a normal app, which gets no microphone."
    ui_print "! Uninstall it, keep its APK on the Cube, then install this module again."
    ui_print "! No APK left? Get it with code $CODE in the Downloader app."
    ui_print "! Hay go app Google Voice Search, giu lai file APK tren Cube, roi cai lai module."
    ui_print "! Neu khong con file APK: nhap ma $CODE trong app Downloader de tai lai."
    abort "! Google Voice Search must be uninstalled first" ;;
esac

OLD=/data/adb/modules/cube3_google_voice
APK=$(find $OLD/system/app/Katniss /data/media/0 -type f -size ${APK_SIZE}c 2>/dev/null | while IFS= read -r f; do
  [ "$(sha256sum < "$f" | cut -d' ' -f1)" = $APK_SHA256 ] || continue
  echo "$f"
  break
done)
if [ -z "$APK" ]; then
  ui_print "! This module needs the Google Voice Search 2.2 APK on the Cube."
  ui_print "! 1. In the Downloader app, enter code $CODE and download the APK (from APKMirror)."
  ui_print "! 2. Do not install it and do not delete it."
  ui_print "! 3. Install this module again."
  ui_print "! Can co file APK Google Voice Search 2.2 tren Cube."
  ui_print "! 1. Mo app Downloader, nhap ma $CODE, tai APK (tu APKMirror)."
  ui_print "! 2. Khong cai va khong xoa file do."
  ui_print "! 3. Cai lai module nay."
  abort "! Google Voice Search 2.2 APK not found"
fi
ui_print "- Using $APK"

# As a system app it keeps the microphone; its libraries must then sit next to it.
APP=$MODPATH/system/app/Katniss
mkdir -p "$APP/lib/arm"
cp "$APK" "$APP/Katniss.apk" || abort "! Could not copy the APK"
unzip -qoj "$APK" 'lib/armeabi-v7a/*' -d "$APP/lib/arm" || abort "! Could not unpack the APK's libraries"
# An update keeps the settings.
for f in mic.conf sound.conf; do
  [ -f "$OLD/$f" ] && cp "$OLD/$f" "$MODPATH/$f"
done
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
for f in settings open tivimate mytv unblock uninstall; do set_perm "$MODPATH/$f.sh" 0 0 0755; done
set_perm "$MODPATH/voicekey" 0 0 0755

ui_print "- Restart the Cube, then hold the Alexa button and talk into the remote"
ui_print "- Khoi dong lai Cube, roi giu nut Alexa va noi vao remote"
ui_print "- The results have films for Nuvio and Netflix, if installed,"
ui_print "  and TV channels for TiviMate, FPT Play, TV360 and MyTV"
ui_print "- Ket qua co them hang phim Nuvio, Netflix va kenh TV cua TiviMate,"
ui_print "  FPT Play, TV360, MyTV, neu da cai app do. Co the bat Mo luon kenh trong cai dat"
ui_print "- A tap on the button listens through the Cube; OK Google can be switched on in the settings"
ui_print "- Bam nhanh thi nghe bang micro tren Cube; co the bat goi OK Google trong cai dat"
ui_print "- Settings: this module's action, in the Cube3 Module Store or Magisk"
ui_print "- Cai dat: thao tac (Action) cua module, trong Cube3 Module Store hoac Magisk"
