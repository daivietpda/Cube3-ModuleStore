#!/usr/bin/env bash
# src/ + module/ -> dist/cube3-speaker-<version>.zip and dist/speaker.dex. Needs a JDK, python3 and d8 (or dx).
set -euo pipefail
cd "$(dirname "$0")"
VER=$(sed -n 's/^version=//p' module/module.prop)
if grep -rlI $'\r' module >/dev/null; then echo "CRLF line endings in module/" >&2; exit 1; fi
rm -rf build dist; mkdir -p build/classes dist
javac --release 8 -Xlint:-options -d build/classes src/cube3/*.java
D8=$(command -v d8 || ls "${ANDROID_HOME:-/none}"/build-tools/*/d8 2>/dev/null | sort -V | tail -n 1 || true)
if [ -n "$D8" ]; then
  "$D8" --release --min-api 28 --output build $(find build/classes -name '*.class')
else
  dalvik-exchange --dex --min-sdk-version=28 --output=build/classes.dex build/classes
fi
cp build/classes.dex dist/speaker.dex
python3 - module dist/speaker.dex "dist/cube3-speaker-$VER.zip" <<'PY'
import os, sys, zipfile
src, dex, out = sys.argv[1:]
files = {os.path.relpath(os.path.join(r, f), src).replace(os.sep, "/"): os.path.join(r, f)
         for r, _, fs in os.walk(src) for f in fs}
files["bin/speaker.dex"] = dex
with zipfile.ZipFile(out, "w") as z:
    for rel in sorted(files):
        info = zipfile.ZipInfo(rel, date_time=(2026, 1, 1, 0, 0, 0))
        info.external_attr = (0o100755 if rel.endswith((".sh", "update-binary")) else 0o100644) << 16
        info.compress_type = zipfile.ZIP_DEFLATED
        with open(files[rel], "rb") as fh:
            z.writestr(info, fh.read(), compresslevel=9)
PY
sha256sum dist/*
