#!/system/bin/sh
# Read-only: what this Cube knows about exFAT, kernel modules and USB drives.
# Run as root. It installs nothing, changes nothing and lists no file on a drive.
s() { echo; echo "=== $1"; }
s build
for p in ro.product.device ro.product.model ro.build.version.name ro.build.version.fireos ro.build.version.release \
  ro.build.version.sdk ro.build.version.incremental ro.product.cpu.abilist ro.board.platform persist.sys.sdcardfs; do
  echo "$p=$(getprop $p)"
done
s kernel; uname -a; cat /proc/version
s root; id; magisk -v; magisk -V; getenforce; ls /data/adb/modules
s filesystems; cat /proc/filesystems
s modules; cut -d' ' -f1-3 /proc/modules
for d in /vendor /odm /system /lib/modules /data/adb/modules; do find $d -name '*.ko' 2>/dev/null; done | head -120
s signing; cat /proc/sys/kernel/modules_disabled /sys/module/module/parameters/sig_enforce 2>&1
s kallsyms; echo "exfat symbols: $(grep -ic exfat /proc/kallsyms)"; grep -iE ' (exfat|ntfs|tntfs|ufsd)' /proc/kallsyms | head
s fuse; ls -lZ /dev/fuse
ls -lZ /system/bin/*fat* /system/bin/*ntfs* /system/bin/*fuse* /system/bin/fsck* /system/bin/mkfs* /system/bin/sdcard \
  /vendor/bin/*fat* /vendor/bin/*ntfs* 2>/dev/null
s vold; ls -lZ /system/bin/vold /system/bin/blkid
strings -n 5 /system/bin/vold 2>/dev/null | grep -iE 'exfat|ntfs|vfat|fsck|mkfs|mount\.|unsupported|iso9660|texfat|tuxera|fmask|/proc/filesystems' | head -80
s sepolicy; grep -aoE 'exfat|sdcard_external|fsck_untrusted' /sys/fs/selinux/policy 2>/dev/null | sort | uniq -c
s fstab; cat /vendor/etc/fstab.* /fstab.* /odm/etc/fstab.* 2>/dev/null | grep -iE 'usb|voldmanaged'
s usb; for d in /sys/bus/usb/devices/*/product; do echo "$d: $(cat $d)"; done
grep -E ' sd' /proc/partitions
for b in /dev/block/sd* /dev/block/vold/public*; do [ -e "$b" ] && ls -lZ $b && blkid $b; done
s volumes; sm list-disks; sm list-volumes all
s mounts; grep -E 'sdcardfs|media_rw|/storage|fuse|vfat' /proc/mounts
s log; logcat -d -v time -s vold:V Vold:V | tail -40
dmesg | grep -iE 'usb-storage|scsi|sd [0-9]|exfat|fat-fs|uas' | tail -30
s space; df -h /data | tail -1
