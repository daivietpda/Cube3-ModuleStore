[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the Cube3 Module Store"
[ "$(getprop ro.product.device)" = gazelle ] || abort "! Fire TV Cube 3rd gen (gazelle) only"
[ "$API" -ge 28 ] || abort "! Needs Fire OS 7 or newer"

set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755

ui_print "- Restart the Cube, then run this module's action to switch the speaker on or off"
ui_print "- Khoi dong lai Cube, roi chay thao tac cua module de bat hoac tat loa trong"
