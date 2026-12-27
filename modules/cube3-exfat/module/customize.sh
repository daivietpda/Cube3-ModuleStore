[ "$BOOTMODE" = true ] || abort "! Install from Magisk or the Cube3 Module Store"
[ "$(getprop ro.product.device)" = gazelle ] || abort "! Fire TV Cube 3rd gen (gazelle) only"

# The module only adds two small tools. The rest must already be in Fire OS, so look before installing.
grep -qw exfat /proc/filesystems || abort "! This Fire OS has no exFAT in its kernel"
tr '\0' '\n' < /system/bin/vold | grep -q /system/bin/fsck.exfat || abort "! This Fire OS cannot mount exFAT drives"
if [ -e /system/bin/fsck.exfat ] && [ ! -d /data/adb/modules/cube3_exfat ]; then
  abort "! This Fire OS or another module already has the exFAT tools"
fi

# Same owner, mode and SELinux label as Fire OS's own fsck_msdos and newfs_msdos.
set_perm "$MODPATH/system/bin/fsck.exfat" 0 2000 0755 u:object_r:fsck_exec:s0
set_perm "$MODPATH/system/bin/mkfs.exfat" 0 2000 0755 u:object_r:system_file:s0

ui_print "- Restart the Cube, then plug in an exFAT drive"
ui_print "- Khoi dong lai Cube, roi cam USB exFAT"
