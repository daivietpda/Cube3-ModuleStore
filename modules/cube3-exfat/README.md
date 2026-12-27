# Fire TV Cube 3 - USB exFAT

A Magisk module for the Fire TV Cube 3rd gen (`gazelle`) that lets Fire OS open exFAT USB drives and cards by itself, the way it opens FAT32 ones. exFAT holds files over 4 GB; FAT32 does not.

Install it, restart the Cube, plug in the drive. There is nothing to set.

## Tiếng Việt

Module Magisk cho Fire TV Cube 3 (`gazelle`), giúp Fire OS tự nhận USB và thẻ nhớ exFAT như với FAT32. exFAT chứa được file trên 4 GB, còn FAT32 thì không.

Cài module, khởi động lại Cube rồi cắm USB. Không cần cài đặt gì thêm.

- Module không tự sửa lỗi trên USB. Nếu USB bị rút đột ngột, hãy kiểm tra nó trên máy tính.
- Khi định dạng USB trên 32 GB trong Cài đặt của Cube, Fire OS sẽ chọn exFAT thay vì FAT32.
- Tắt: tắt hoặc gỡ module trong Magisk rồi khởi động lại.

## How it works

Fire OS 7 already has everything but two small programs. Its kernel has an exFAT driver (`CONFIG_EXFAT_FS=y`), and `vold`, the service that mounts drives, has exFAT code. Before it mounts an exFAT drive, `vold` looks for `/system/bin/fsck.exfat` and `/system/bin/mkfs.exfat`. Amazon left both out, so `vold` logs `unsupported filesystem exfat` and drops the drive.

The module adds those two files and nothing else. No script runs at start, no kernel module is loaded, and FAT32 and NTFS drives go the same way as before.

- **`fsck.exfat`** (`src/fsck_exfat.c`): `vold` runs it with `-y`, which means "repair". This one only looks: it opens the drive read-only, checks for an exFAT boot sector, and never repairs, so it cannot change your files. The kernel turns a drive read-only when it meets a serious error. Check a damaged drive on a computer.
- **`mkfs.exfat`**: the unchanged tool of [exfatprogs](https://github.com/exfatprogs/exfatprogs) 1.3.2. Fire OS runs it only when you choose to format a drive. With it there, Fire OS formats drives over about 32 GB as exFAT, smaller ones as FAT32.

The installer stops if the Cube's kernel or `vold` has no exFAT, or if the two files are already there.

## Turn it off

Turn off or remove the module in Magisk and restart. Fire OS is then as it was, and the drive's files stay on the drive. If the Cube ever fails to start with Magisk modules, `adb wait-for-device shell magisk --remove-modules` removes them all.

## Build and test

`./build.sh` makes `dist/`. `tests/run.sh` runs both tools on image files on a Linux PC. `tools/probe.sh` shows, read-only, what a Cube knows about exFAT.

`exfatprogs/` holds the source files of exfatprogs 1.3.2 that `mkfs.exfat` is built from.

## License

GPL-2.0-or-later. exfatprogs is by Namjae Jeon, Hyunchul Lee and others.
