# Test on a real Cube

The drive in the Cube is the owner's. Never format, repair, rename or delete anything on it that these steps did not make. All test files go in one new folder, `cube3-exfat-test`, which is deleted at the end. Do not print the names of the owner's files. Anything that fails: stop, print the output, leave the drive alone. If the test itself is at fault and not the module (a label, a missing command, a path), work around it inside the test folders, write down how, and go on.

`U` is the drive's UUID, from `sm list-volumes all`.

1. **Before.** `sm list-volumes all` shows the drive as `unmountable`. Note `ls -Z /system/bin/fsck_msdos` and what `magisk --list` or `/data/adb/modules` holds.
2. **Tools alone** (nothing installed yet). Push the two files of `module/system/bin` to `/data/local/tmp/x/`. Run `fsck.exfat -y` on the drive: it must answer 0. Make a 64 MB file in `/data/local/tmp/x/`, run `mkfs.exfat -n External` on that file only, then `fsck.exfat -y` on it: 0. Give the image the label `u:object_r:vold_data_file:s0` with `chcon`, because SELinux lets the kernel read no file labelled `shell_data_file`. Mount it with `mount -t exfat -o loop`, write and read a small file, unmount. Delete `/data/local/tmp/x/`.
3. **Install** `dist/cube3-exfat-v1.0.0.zip` with `magisk --install-module`, then restart the Cube with the drive in it.
4. **After the restart**, with no command typed: the volume is `mounted`; `/system/bin/fsck.exfat` has label `fsck_exec` and `mkfs.exfat` has `system_file`; `mount` shows exfat on `/mnt/media_rw/U` and sdcardfs on `/storage/U`; no `avc: denied` for exfat, vold, fsck or sdcardd in `dmesg` and `logcat`; the other modules are still active.
5. **As an app sees it.** Take a running file manager or player that has the storage permission. In its mount namespace, with its uid and group 9997 (Magisk: `su -t <pid> -g <uid> -G 9997 <uid> -c ...`), list `/storage/U` (print only the count) and read the first megabyte of one file. If the card has no file, do the reading after step 6. `dumpsys mount` lists the volume.
6. **Small file.** Write one through `/storage/U`, with a Vietnamese name, read it back, compare the checksum.
7. **File over 4 GB**, only if the drive has 6 GB free: write a 4.5 GB file whose content is known, `sync`, drop the caches, read it back, compare the checksum. Note the speeds. Delete it.
8. **Unmount and mount** with `sm unmount` and `sm mount`. The small file is still right.
9. **Unplug and plug in by software:** `sm unmount` first, then write 0 and after 5 seconds 1 to the `authorized` file of the drive's USB device. The drive comes back by itself.
10. **FAT32 still works:** `sm set-virtual-disk true` gives a 512 MB test disk in the Cube's own memory. `sm partition <that disk> public`, check it becomes `vfat` and `mounted`, write and read a file, then `sm set-virtual-disk false`. If this Fire OS cannot make a virtual disk, write "not tested" and go on.
11. **Clean up.** Delete `cube3-exfat-test`. The number of the owner's entries in the top folder is the same as in step 5.
