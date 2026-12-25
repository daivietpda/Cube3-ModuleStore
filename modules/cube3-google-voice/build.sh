#!/usr/bin/env bash
# jni/ + app/ + module/ -> dist/cube3-google-voice-<version>.zip.
# Needs the Android NDK and python3, and for app/ the Android SDK and a JDK (see app/build.sh).
# The binaries are 32-bit only, because Cube 3 has no 64-bit apps.
set -euo pipefail
cd "$(dirname "$0")"
NDK=${NDK:-${ANDROID_NDK_HOME:-$( (ls -d /c/Android-SDK/ndk/* "$HOME"/android-ndk/* 2>/dev/null || true) | sort -V | tail -1)}}
[ -d "$NDK" ] || { echo "Android NDK not found, set NDK=..." >&2; exit 1; }
TC=$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/bin | head -1)
CXX=$TC/clang++; [ -x "$CXX" ] || CXX=$TC/clang++.exe
VER=$(sed -n 's/^version=//p' module/module.prop)
if grep -rlI $'\r' module jni app >/dev/null; then echo "CRLF line endings" >&2; exit 1; fi
rm -rf build dist; mkdir -p build/zip/zygisk build/zip/system/app/Cube3VoiceSearch dist
FLAGS=(--target=armv7a-linux-androideabi28 -std=c++17 -O2 -fvisibility=hidden -fno-exceptions -fno-rtti
  -ffile-prefix-map="$PWD"=. -static-libstdc++ -Wall -Wextra -Werror
  -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-s)
"$CXX" "${FLAGS[@]}" -fPIC -shared jni/google_voice.cpp -o build/zip/zygisk/armeabi-v7a.so -llog
"$CXX" "${FLAGS[@]}" -fPIE -pie jni/voicekey.cpp -o build/zip/voicekey -llog
bash app/build.sh
cp build/app/Cube3VoiceSearch.apk build/zip/system/app/Cube3VoiceSearch/

python3 - "dist/cube3-google-voice-$VER.zip" module build/zip <<'PY'
import os, sys, zipfile
out, *dirs = sys.argv[1:]
files = {os.path.relpath(os.path.join(r, f), d).replace(os.sep, "/"): os.path.join(r, f)
         for d in dirs for r, _, fs in os.walk(d) for f in fs}
with zipfile.ZipFile(out, "w") as z:
    for rel in sorted(files):
        info = zipfile.ZipInfo(rel, date_time=(2026, 1, 1, 0, 0, 0))
        info.external_attr = (0o100755 if rel.endswith(".sh") or rel == "voicekey" else 0o100644) << 16
        info.compress_type = zipfile.ZIP_DEFLATED
        with open(files[rel], "rb") as fh:
            z.writestr(info, fh.read(), compresslevel=9)
print(*sorted(files), sep="\n")
PY
sha256sum dist/*
