[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the SEI500VT Module Store"
# The box with its own Android 9, or with the Android 10 of the SEI500CC.
case $(getprop ro.product.device) in
  SEI500VT | tai) ;;
  *) abort "! SEI500VT only" ;;
esac
# It uses hidden parts of Android that are different in other versions.
case $API in
  28 | 29) ;;
  *) abort "! Needs Android 9 or 10" ;;
esac

set_perm_recursive "$MODPATH/system" 0 0 0755 0644
for f in service action uninstall; do set_perm "$MODPATH/$f.sh" 0 0 0755; done

ui_print "- Restart the box, then press HOME twice"
ui_print "- Khoi dong lai box, roi bam HOME hai lan"
ui_print "- Left/Right: choose, OK: open, Up: close, Down then OK: close all, Menu or hold OK: settings"
ui_print "- Trai/Phai: chon, OK: mo, Len: dong app, Xuong roi OK: dong tat ca, Menu hoac giu OK: cai dat"
