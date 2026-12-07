#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
BT="${ORBITA_BUILD_TOOLS:-$SDK/build-tools/35.0.0}"
JAR="${ORBITA_ANDROID_JAR:-$SDK/platforms/android-35/android.jar}"
if [[ ! -f "$JAR" || ! -x "$BT/aapt2" ]]; then echo 'Instala Android SDK Platform 35 y Build Tools 35.0.0. Define ANDROID_HOME.'; exit 1; fi
./scripts/torrent-deps.sh
./scripts/media3-deps.sh
MEDIA_DEPS="${ORBITA_MEDIA3_DEPS:-$ROOT/build/media3-deps}"
TORRENT_DEPS="${ORBITA_TORRENT_DEPS:-$ROOT/build/torrent-deps}"
TORRENT_JAR="$TORRENT_DEPS/libtorrent4j.jar"
rm -rf build/native build/compiled build/classes build/dex build/generated build/media3-libs
mkdir -p build/{compiled,classes,dex,native,media3-libs} artifacts signing
rm -f build/resources.apk build/classes.jar build/unsigned.apk build/aligned.apk
resources=()
packages=()
jars=()
for dependency in "$MEDIA_DEPS"/*.jar; do
  # Prefer the classes extracted below for AndroidX Media3 AARs.
  [[ "${dependency##*/}" == media3-* || "${dependency##*/}" == listenablefuture-* ]] || jars+=("$dependency")
done
for dependency in "$MEDIA_DEPS"/*.aar; do
  name="${dependency##*/}"
  directory="$ROOT/build/media3-libs/${name%.aar}"
  mkdir -p "$directory"
  unzip -q "$dependency" -d "$directory"
  jars+=("$directory/classes.jar")
  if [[ -d "$directory/res" && -s "$directory/R.txt" ]]; then
    "$BT/aapt2" compile --dir "$directory/res" -o "$directory/resources.zip"
    resources+=(-R "$directory/resources.zip")
    package="$(sed -n 's/.*package="\([^"]*\)".*/\1/p' "$directory/AndroidManifest.xml" | head -1)"
    if [[ -n "$package" ]]; then packages+=("$package"); fi
  fi
done
"$BT/aapt2" compile --dir app/src/main/res -o build/compiled
sed 's/<manifest /<manifest package="com.onixplay.app" /' app/src/main/AndroidManifest.xml > build/AndroidManifest.xml
extra_packages="$(IFS=:; echo "${packages[*]}")"
"$BT/aapt2" link -o build/resources.apk -I "$JAR" --manifest build/AndroidManifest.xml --java build/generated --min-sdk-version 23 --target-sdk-version 34 --version-code 9 --version-name 1.8.0 --custom-package tv.orbita.app --auto-add-overlay --extra-packages "$extra_packages" -A app/src/main/assets "${resources[@]}" build/compiled/*.flat
classpath="$JAR:$TORRENT_JAR:$(IFS=:; echo "${jars[*]}")"
find app/src/main/java build/generated -name '*.java' > build/sources.txt
if [[ -n "${ORBITA_ECJ_JAR:-}" ]]; then
  java -jar "$ORBITA_ECJ_JAR" -nowarn -encoding UTF-8 -8 -classpath "$classpath" -d build/classes @build/sources.txt
else
  javac -encoding UTF-8 --release 8 -classpath "$classpath" -d build/classes @build/sources.txt
fi
rm -f build/classes.jar
(cd build/classes && zip -qr ../classes.jar .)
./scripts/d8.sh --min-api 23 --lib "$JAR" --output build/dex build/classes.jar "$TORRENT_JAR" "${jars[@]}"
cp build/resources.apk build/unsigned.apk
(cd build/dex && zip -q -u ../unsigned.apk classes*.dex)
for artifact in "$TORRENT_DEPS"/libtorrent4j-android-*.jar; do
  unzip -q -o "$artifact" 'lib/*/*.so' -d build/native
done
(cd build/native && zip -q -r ../unsigned.apk lib)
zip -q build/unsigned.apk docs/LICENSE-*.txt docs/TERCEROS.txt gradle/LICENSE
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [[ ! -f signing/development.jks ]]; then keytool -genkeypair -keystore signing/development.jks -storepass orbita-dev -keypass orbita-dev -alias orbita -keyalg RSA -keysize 3072 -validity 3650 -dname 'CN=Orbita TV Development,O=Independent Project,C=ES' -noprompt; fi
"$BT/apksigner" sign --ks "${ONIX_SIGNING_KEY:-signing/development.jks}" --ks-key-alias "${ONIX_SIGNING_ALIAS:-orbita}" --ks-pass "pass:${ONIX_SIGNING_PASS:-orbita-dev}" --key-pass "pass:${ONIX_SIGNING_PASS:-orbita-dev}" --out artifacts/OnixPlay-1.8.0-TV-Mobile.apk build/aligned.apk
"$BT/apksigner" verify --verbose artifacts/OnixPlay-1.8.0-TV-Mobile.apk
echo "APK: $ROOT/artifacts/OnixPlay-1.8.0-TV-Mobile.apk"
