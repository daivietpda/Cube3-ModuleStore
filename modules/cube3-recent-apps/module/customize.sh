[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the Cube3 Module Store"
[ "$(getprop ro.product.device)" = gazelle ] || abort "! Fire TV Cube 3rd gen (gazelle) only"
# It uses parts of Android 9 that are different in other versions.
[ "$API" = 28 ] || abort "! Needs Fire OS 7"

set_perm_recursive "$MODPATH/system" 0 0 0755 0644
for f in service action uninstall; do set_perm "$MODPATH/$f.sh" 0 0 0755; done

ui_print "- Restart the Cube, then press the Recents button of the remote"
ui_print "- Khoi dong lai Cube, roi bam phim Recents tren remote"
ui_print "- Left/Right: choose, OK: open, Up: close, Down then OK: close all, Menu: settings"
ui_print "- Trai/Phai: chon, OK: mo, Len: dong app, Xuong roi OK: dong tat ca, Menu: cai dat"
