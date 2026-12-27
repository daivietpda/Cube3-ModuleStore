#!/bin/bash
# Builds dist/cube3-exfat-<version>.zip. Needs python3 with the ziglang package (0.17.1 was used) and zip.
set -euo pipefail
cd "$(dirname "$0")"
VER=$(sed -n 's/^version=//p' module/module.prop)
CC="python3 -m ziglang cc -target arm-linux-musleabihf -Os -s -static -Wall"
X=exfatprogs
$CC -o module/system/bin/fsck.exfat src/fsck_exfat.c
$CC -D_GNU_SOURCE -D_FILE_OFFSET_BITS=64 -I$X/include -I$X/mkfs -fno-common -o module/system/bin/mkfs.exfat \
  $X/mkfs/mkfs.c $X/mkfs/upcase.c $X/lib/libexfat.c $X/lib/exfat_fs.c $X/lib/exfat_dir.c
cp LICENSE module/LICENSE
rm -f dist/*.zip
mkdir -p dist
( cd module && find . -type f | LC_ALL=C sort | TZ=UTC xargs touch -d 2026-01-01T00:00:00Z &&
  find . -type f | LC_ALL=C sort | TZ=UTC zip -X -9 -q "../dist/cube3-exfat-$VER.zip" -@ )
ls -l module/system/bin dist
sha256sum dist/*.zip
