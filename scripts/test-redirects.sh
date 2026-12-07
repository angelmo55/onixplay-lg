#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
jar="${ORBITA_ANDROID_JAR:-$sdk/platforms/android-35/android.jar}"
media="${ORBITA_MEDIA3_DEPS:-$PWD/build/media3-deps}"
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
unzip -p "$media/media3-datasource.aar" classes.jar > "$temp/datasource.jar"
unzip -p "$media/media3-common.aar" classes.jar > "$temp/common.jar"
classpath="$jar:$temp/datasource.jar:$temp/common.jar:$media/guava-33.3.1-android.jar"
sources=(app/src/main/java/tv/orbita/app/PlaybackHttp.java tests/RedirectRegression.java)
if [[ -n "${ORBITA_ECJ_JAR:-}" ]]; then
  java -jar "$ORBITA_ECJ_JAR" -nowarn -8 -classpath "$classpath" -d "$temp" "${sources[@]}"
else
  javac --release 8 -classpath "$classpath" -d "$temp" "${sources[@]}"
fi
java -cp "$temp:$classpath" tv.orbita.app.RedirectRegression
