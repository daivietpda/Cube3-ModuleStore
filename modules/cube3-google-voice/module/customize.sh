[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the Cube3 Module Store"
[ "$(getprop ro.product.device)" = gazelle ] || abort "! Fire TV Cube 3rd gen (gazelle) only"
[ "$API" -ge 28 ] || abort "! Needs Fire OS 7 or newer"

# Google's app is not in this zip. Use the user's own copy of exactly version 2.2:
# from the module that is already installed, or from the Download folder.
PKG=com.google.android.katniss
APK_SIZE=28859021
APK_SHA256=afdfc6adf679dc094a24285c85b7bcd1f3bed7b11f04fc037332c320af85fa4e

case "$(pm path $PKG 2>/dev/null)" in
  *:/data/*)
    ui_print "! Google Voice Search is installed as a normal app, which gets no microphone."
    ui_print "! Uninstall it, keep its APK in the Download folder, then install this module again."
    ui_print "! Hay go app Google Voice Search, giu file APK trong thu muc Download, roi cai lai module."
    abort "! Google Voice Search must be uninstalled first" ;;
esac

APK=
for f in /data/adb/modules/cube3_google_voice/system/app/Katniss/Katniss.apk \
         /data/media/0/Download/*.apk /data/media/0/Downloader/*.apk /data/media/0/*.apk; do
  [ -f "$f" ] && [ "$(stat -c %s "$f")" = $APK_SIZE ] || continue
  [ "$(sha256sum "$f" | cut -d' ' -f1)" = $APK_SHA256 ] || continue
  APK=$f
  break
done
if [ -z "$APK" ]; then
  ui_print "! Put the Google Voice Search 2.2 APK ($PKG 2.2.0.138699360)"
  ui_print "! in the Cube's Download folder, without installing it, then try again."
  ui_print "! Hay tai APK Google Voice Search 2.2 vao thu muc Download cua Cube (khong can cai), roi cai lai module."
  abort "! Google Voice Search 2.2 APK not found"
fi
ui_print "- Using $APK"

# As a system app it keeps the microphone; its libraries must then sit next to it.
APP=$MODPATH/system/app/Katniss
mkdir -p "$APP/lib/arm"
cp "$APK" "$APP/Katniss.apk" || abort "! Could not copy the APK"
unzip -qoj "$APK" 'lib/armeabi-v7a/*' -d "$APP/lib/arm" || abort "! Could not unpack the APK's libraries"
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/voicekey" 0 0 0755

ui_print "- Restart the Cube, then hold the Alexa button and talk into the remote"
ui_print "- Khoi dong lai Cube, roi giu nut Alexa va noi vao remote"
