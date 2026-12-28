#!/usr/bin/env bash
# app/ + module/ -> dist/sei500vt-google-voice-<version>.zip. Needs the Android SDK, a JDK and python3.
# Every version must be signed with the same key, or Android drops the app's settings: keep ../keys.
set -euo pipefail
cd "$(dirname "$0")"
if [ -z "${APP_KEYSTORE:-}" ]; then
  export APP_KEYSTORE=$PWD/../keys/voicesearch.p12 PASS=$PWD/../keys/voicesearch.pass
  if [ ! -f "$APP_KEYSTORE" ]; then
    mkdir -p ../keys
    python3 -c "import secrets; print(secrets.token_hex(16), end='')" > "$PASS"
    APP_KEYSTORE_PASS=$(cat "$PASS"); export APP_KEYSTORE_PASS
    keytool -genkeypair -keystore "$APP_KEYSTORE" -storetype PKCS12 -storepass:env APP_KEYSTORE_PASS \
      -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=SEI500VT voice search" 2>/dev/null
  fi
  APP_KEYSTORE_PASS=$(cat "$PASS"); export APP_KEYSTORE_PASS
fi
VER=$(sed -n 's/^version=//p' module/module.prop)
if grep -rlI $'\r' module app >/dev/null; then echo "CRLF line endings" >&2; exit 1; fi
bash app/build.sh
mkdir -p build/zip/system/app/VoiceSearch dist
cp build/app/VoiceSearch.apk build/zip/system/app/VoiceSearch/
python3 - "dist/sei500vt-google-voice-$VER.zip" module build/zip <<'PY'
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
