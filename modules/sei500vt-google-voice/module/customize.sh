[ "$BOOTMODE" = true ] || abort "! Install from the Magisk app"
# With the Android 10 of its sister SEI500C the box calls itself tai, as that one does.
case "$(getprop ro.product.device)" in SEI500VT|tai) ;; *) abort "! SEI500VT only" ;; esac
[ "$API" -ge 28 ] || abort "! Needs Android 9 or newer"

# The ROM brings Google's app, Android 10 in /product. As an update in /data it may be a version that
# asks no rows.
PKG=com.google.android.katniss
[ -f /system/priv-app/Katniss/Katniss.apk ] || [ -f /product/priv-app/Katniss/Katniss.apk ] ||
  abort "! Google Voice Search is missing in this ROM"
case "$(pm path $PKG 2>/dev/null)" in
  *:/system/*|*:/product/*) ;;
  *) ui_print "! Google Voice Search was updated or is off: remove its updates if rows are missing."
     ui_print "! Google Voice Search da bi cap nhat hoac tat: hay go ban cap nhat neu khong thay hang ket qua." ;;
esac

set_perm_recursive "$MODPATH/system" 0 0 0755 0644
for f in service action settings open tivimate mytv unblock; do set_perm "$MODPATH/$f.sh" 0 0 0755; done

ui_print "- Restart the box, then hold the voice button and talk into the remote"
ui_print "- Khoi dong lai box, roi giu nut giong noi va noi vao remote"
ui_print "- Settings: this module's action in Magisk, or the Voice Search app"
ui_print "- Cai dat: nut Action cua module trong Magisk, hoac app Tim kiem giong noi"
