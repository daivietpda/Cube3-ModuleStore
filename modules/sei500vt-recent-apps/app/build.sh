#!/usr/bin/env bash
# app/ -> build/app/SEI500VTRecentApps.apk. Needs the Android SDK (platform 28 or newer) and a JDK.
# Signs with $APP_KEYSTORE and $APP_KEYSTORE_PASS; without them, with a throwaway key.
set -euo pipefail
cd "$(dirname "$0")/.."
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/c/Android-SDK}}
BT=${BUILD_TOOLS:-$(ls -d "$SDK"/build-tools/3[0-9].* | sort -V | tail -1)}
JAR=${ANDROID_JAR:-$(ls "$SDK"/platforms/android-3[0-9]/android.jar | sort -V | tail -1)}
AAPT2=$BT/aapt2; [ -x "$AAPT2" ] || AAPT2=$BT/aapt2.exe
ALIGN=$BT/zipalign; [ -x "$ALIGN" ] || ALIGN=$BT/zipalign.exe
native() { if command -v cygpath >/dev/null; then cygpath -m "$1"; else echo "$1"; fi; }
JAR=$(native "$JAR"); LIB=$(native "$BT/lib")
VER=$(sed -n 's/^version=v//p' module/module.prop)
CODE=$(sed -n 's/^versionCode=//p' module/module.prop)
OUT=build/app
rm -rf "$OUT"; mkdir -p "$OUT"/{gen,stubs,classes,test,dex}

"$AAPT2" compile --dir app/res -o "$OUT/res.zip"
"$AAPT2" link -I "$JAR" --manifest app/AndroidManifest.xml --java "$OUT/gen" \
  --version-name "$VER" --version-code "$CODE" -o "$OUT/raw.apk" "$OUT/res.zip"
SRC=$(find app/src "$OUT/gen" -name '*.java')
SEP=:; case "$(uname -s)" in MINGW*|MSYS*) SEP=';'; export MSYS2_ARG_CONV_EXCL='*' ;; esac  # it would change a path after ;
# Hidden parts of Android, only so that the compiler knows them.
javac -nowarn -encoding UTF-8 --release 8 -Xlint:-options -cp "$JAR" -d "$OUT/stubs" $(find app/stubs -name '*.java')
javac -nowarn -encoding UTF-8 --release 8 -Xlint:-options -cp "$OUT/stubs$SEP$JAR" -d "$OUT/classes" $SRC
javac -nowarn -encoding UTF-8 --release 8 -Xlint:-options -cp "$OUT/classes" -d "$OUT/test" $(find app/test -name '*.java')
for test in GeometryTest DoublePressTest LayoutTest ButtonsTest; do
  java -cp "$OUT/test$SEP$OUT/classes" io.github.daivietpda.recentapps.$test
done
java -cp "$LIB/d8.jar" com.android.tools.r8.D8 --release --min-api 28 --lib "$JAR" --classpath "$OUT/stubs" \
  --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
python3 - "$OUT/raw.apk" "$OUT/dex/classes.dex" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1], "a") as z:
    info = zipfile.ZipInfo("classes.dex", date_time=(1981, 1, 1, 1, 1, 2))
    info.compress_type = zipfile.ZIP_DEFLATED
    z.writestr(info, open(sys.argv[2], "rb").read())
PY
"$ALIGN" -f 4 "$OUT/raw.apk" "$OUT/aligned.apk"

KEY=${APP_KEYSTORE:-}; export APP_KEYSTORE_PASS=${APP_KEYSTORE_PASS:-throwaway}
if [ -z "$KEY" ]; then
  echo "No APP_KEYSTORE: signing with a throwaway key" >&2
  KEY=$OUT/throwaway.p12
  keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass:env APP_KEYSTORE_PASS \
    -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=SEI500VT recent apps" 2>/dev/null
fi
java -jar "$LIB/apksigner.jar" sign --ks "$(native "$KEY")" --ks-pass env:APP_KEYSTORE_PASS \
  --v4-signing-enabled false --out "$OUT/SEI500VTRecentApps.apk" "$OUT/aligned.apk"
java -jar "$LIB/apksigner.jar" verify "$OUT/SEI500VTRecentApps.apk"
ls -l "$OUT/SEI500VTRecentApps.apk"
