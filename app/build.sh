#!/bin/bash
# Film Sim CN, 2026-12-27. API 10, Android 2.3.7, legacy v1 APK signing.
set -euo pipefail
cd "$(dirname "$0")"
python3 ../tools/cn/pack_films.py unpack
SDK=${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}
BT=${BT:-$SDK/build-tools/36.0.0}
ANDROID_JAR=$SDK/platforms/android-10/android.jar
STUBS=${SONY_STUBS:-$PWD/../tools/sony-sdk/sony-stubs.jar}
VERSION=$(sed -nE 's/^[[:space:]]*android:versionName="([^"]+)".*/\1/p' AndroidManifest.xml)
test -n "$VERSION" || { echo "Missing versionName in AndroidManifest.xml" >&2; exit 1; }
NAME=FilmSim-CN-$VERSION
KEYDIR=${FILMSIM_KEYS:-"$HOME/.local/share/filmsim-cn/signing"}
KEYSTORE="$KEYDIR/filmsim-cn.p12"
for f in "$ANDROID_JAR" "$STUBS" "$BT/aapt" "$BT/d8" "$BT/zipalign" "$BT/apksigner" assets/FinderSC.ttf assets/NOTICE.txt assets/target-body.txt; do
  test -s "$f" || { echo "Missing $f" >&2; exit 1; }
done
# Use a private key specific to this fork. Never put it inside the source or distribution.
(
  umask 077
  mkdir -p "$KEYDIR"
  if [ ! -f "$KEYSTORE" ]; then
    if [ ! -s "$KEYDIR/pass" ]; then openssl rand -hex 32 > "$KEYDIR/pass"; fi
    keytool -genkeypair -storetype PKCS12 -alias filmsim-cn -keyalg RSA -keysize 2048 -validity 10000 \
      -keystore "$KEYSTORE" -storepass:file "$KEYDIR/pass" -dname "CN=Film Sim CN local build"
  fi
)
mkdir -p build
WORK=$(mktemp -d build/cn.XXXXXXXX)
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/gen" "$WORK/classes" "$WORK/dex"
cp -R assets "$WORK/assets"
cp ../LICENSE "$WORK/assets/COPYING.txt"
"$BT/aapt" package -f -m -J "$WORK/gen" -M AndroidManifest.xml -S res -A "$WORK/assets" -I "$ANDROID_JAR" -F "$WORK/unsigned.apk"
find "$WORK/gen" src -name '*.java' | LC_ALL=C sort > "$WORK/sources.txt"
javac -source 8 -target 8 -Xlint:-options -nowarn -encoding UTF-8 \
  -bootclasspath "$ANDROID_JAR" -cp "$STUBS" -d "$WORK/classes" @"$WORK/sources.txt"
"$BT/d8" --min-api 10 --release --lib "$ANDROID_JAR" --classpath "$STUBS" \
  --output "$WORK/dex" $(find "$WORK/classes" -name '*.class' | LC_ALL=C sort)
(cd "$WORK/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$WORK/unsigned.apk" "$WORK/aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "file:$KEYDIR/pass" \
  --v1-signing-enabled true --v2-signing-enabled false --v3-signing-enabled false --v4-signing-enabled false \
  --min-sdk-version 10 --out "$WORK/signed.apk" "$WORK/aligned.apk"
"$BT/zipalign" -c 4 "$WORK/signed.apk"
"$BT/apksigner" verify --verbose --min-sdk-version 10 --max-sdk-version 10 "$WORK/signed.apk"
mv "$WORK/signed.apk" "$NAME.apk"
echo "Built $NAME.apk ($(wc -c < "$NAME.apk") bytes)"
