[ "$BOOTMODE" = true ] || abort "! Install from the Magisk app"
# ViettelTV 4K BOX with Android 12.
[ "$(getprop ro.product.device)" = VTTV-SD4K-20 ] || abort "! DV8535 only"
# It uses hidden parts of Android that are different in other versions.
case $API in
  31) ;;
  *) abort "! Needs Android 12" ;;
esac

set_perm_recursive "$MODPATH/system" 0 0 0755 0644
for f in service action uninstall; do set_perm "$MODPATH/$f.sh" 0 0 0755; done

ui_print "- Restart the box, then press HOME twice"
ui_print "- Khoi dong lai box, roi bam HOME hai lan"
ui_print "- Left/Right: choose, OK: open, Up: close, Down then OK: close all, Menu or hold OK: settings"
ui_print "- Trai/Phai: chon, OK: mo, Len: dong app, Xuong roi OK: dong tat ca, Menu hoac giu OK: cai dat"
