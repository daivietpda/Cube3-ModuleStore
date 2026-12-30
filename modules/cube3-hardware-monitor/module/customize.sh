[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the Cube3 Module Store"
[ "$(getprop ro.product.device)" = gazelle ] || abort "! Fire TV Cube 3rd gen (gazelle) only"
# It uses parts of Android 9 that are different in other versions.
[ "$API" = 28 ] || abort "! Needs Fire OS 7"

set_perm_recursive "$MODPATH/system" 0 0 0755 0644
for f in service action; do set_perm "$MODPATH/$f.sh" 0 0 0755; done

ui_print "- Restart the Cube, then the window is at the left of the screen"
ui_print "- Khoi dong lai Cube, cua so thong so se hien ben trai man hinh"
ui_print "- Menu 3 times: show or hide. Menu twice: display and sound"
ui_print "- Bam Menu 3 lan: an/hien. Bam 2 lan: xem hinh anh va am thanh"
