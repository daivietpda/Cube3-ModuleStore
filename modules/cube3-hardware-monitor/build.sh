#!/usr/bin/env bash
# app/ + module/ -> dist/cube3-hardware-monitor-<version>.zip.
# Needs python3, and for app/ the Android SDK and a JDK (see app/build.sh).
set -euo pipefail
cd "$(dirname "$0")"
VER=$(sed -n 's/^version=//p' module/module.prop)
if grep -rlI $'\r' module app >/dev/null; then echo "CRLF line endings" >&2; exit 1; fi
rm -rf build dist; mkdir -p build/zip/system/priv-app/Cube3HardwareMonitor dist
bash app/build.sh
cp build/app/Cube3HardwareMonitor.apk build/zip/system/priv-app/Cube3HardwareMonitor/

python3 - "dist/cube3-hardware-monitor-$VER.zip" module build/zip <<'PY'
import os, sys, zipfile
out, *dirs = sys.argv[1:]
files = {os.path.relpath(os.path.join(r, f), d).replace(os.sep, "/"): os.path.join(r, f)
         for d in dirs for r, _, fs in os.walk(d) for f in fs}
with zipfile.ZipFile(out, "w") as z:
    for rel in sorted(files):
        info = zipfile.ZipInfo(rel, date_time=(2026, 1, 1, 0, 0, 0))
        info.external_attr = (0o100755 if rel.endswith(".sh") else 0o100644) << 16
        info.compress_type = zipfile.ZIP_DEFLATED
        with open(files[rel], "rb") as fh:
            z.writestr(info, fh.read(), compresslevel=9)
print(*sorted(files), sep="\n")
PY
sha256sum dist/*
