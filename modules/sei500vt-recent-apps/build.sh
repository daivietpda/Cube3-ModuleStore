#!/usr/bin/env bash
# app/ + module/ -> dist/sei500vt-recent-apps-<version>.zip.
# Needs python3, and for app/ the Android SDK and a JDK (see app/build.sh).
set -euo pipefail
cd "$(dirname "$0")"
KEYS=$PWD/../keys  # the key of the other modules for this box
if [ -z "${APP_KEYSTORE:-}" ] && [ -f "$KEYS/voicesearch.p12" ]; then
  APP_KEYSTORE_PASS=$(cat "$KEYS/voicesearch.pass"); export APP_KEYSTORE_PASS APP_KEYSTORE=$KEYS/voicesearch.p12
fi
VER=$(sed -n 's/^version=//p' module/module.prop)
if grep -rlI $'\r' module app >/dev/null; then echo "CRLF line endings" >&2; exit 1; fi
rm -rf build dist; mkdir -p build/zip/system/app/SEI500VTRecentApps dist
bash app/build.sh
cp build/app/SEI500VTRecentApps.apk build/zip/system/app/SEI500VTRecentApps/

python3 - "dist/sei500vt-recent-apps-$VER.zip" module build/zip <<'PY'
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
