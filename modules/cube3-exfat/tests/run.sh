#!/bin/bash
# Runs both tools on image files on a Linux PC. Usage: tests/run.sh [folder with fsck.exfat and mkfs.exfat]
# With no folder it builds them for this PC. Set EMU="qemu-arm-static" to run the ARM files of the module.
# If FSCK_REF names a real fsck.exfat (exfatprogs), it also judges what mkfs.exfat made.
set -eu
cd "$(dirname "$0")/.."
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
B=${1:-$T}; X=exfatprogs
if [ $# = 0 ]; then
  cc -Wall -o "$B/fsck.exfat" src/fsck_exfat.c
  cc -D_GNU_SOURCE -D_FILE_OFFSET_BITS=64 -I$X/include -I$X/mkfs -o "$B/mkfs.exfat" $X/mkfs/*.c $X/lib/*.c
fi
fsck() { ${EMU:-} "$B/fsck.exfat" "$@"; }
mkfs() { ${EMU:-} "$B/mkfs.exfat" "$@"; }
want() { local w=$1 r=0; shift; "$@" >"$T/out" 2>&1 || r=$?; [ "$r" = "$w" ] || { echo "FAIL ($r, not $w): $*"; cat "$T/out"; exit 1; }; }

for size in 64M 40G 2T; do
  truncate -s $size "$T/$size.img"
  want 0 mkfs -n External "$T/$size.img"          # exactly how Fire OS calls it
  sum=$(head -c 4M "$T/$size.img" | sha256sum)
  want 0 fsck -y "$T/$size.img"                   # exactly how Fire OS calls it
  [ "$sum" = "$(head -c 4M "$T/$size.img" | sha256sum)" ] || { echo "FAIL: fsck changed $size"; exit 1; }
  if [ -n "${FSCK_REF:-}" ]; then want 0 "$FSCK_REF" -n "$T/$size.img"; fi
done
chmod a-w "$T/64M.img"; want 0 fsck -y "$T/64M.img"; chmod u+w "$T/64M.img"
printf '\2' | dd of="$T/64M.img" bs=1 seek=106 conv=notrunc status=none
want 0 fsck -y "$T/64M.img"; grep -q 'not ejected cleanly' "$T/out"
truncate -s 1M "$T/empty.img"; want 8 fsck -y "$T/empty.img"
truncate -s 100 "$T/short.img"; want 8 fsck -y "$T/short.img"
want 8 fsck -y "$T/missing.img"
want 16 fsck -y
echo "All tests passed"
