#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
source_root="app/src/main/java/tv/orbita/app"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
android_jar="${ORBITA_ANDROID_JAR:-$sdk/platforms/android-35/android.jar}"
json_jar="${ORBITA_JSON_JAR:-$OUT/json.jar}"
if [[ ! -f "$json_jar" ]]; then
  curl -fsSL 'https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar' -o "$json_jar"
fi
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json_jar" | sha256sum -c -
classpath="$json_jar:$android_jar"
sources=("$source_root/TorrentEndpoint.java" "$source_root/TorrentBufferPlan.java" "$source_root/SubtitleCues.java" "$source_root/EpisodeData.java"
  "$source_root/PlaybackRoutes.java" "$source_root/Ui.java" "$source_root/Store.java" "$source_root/AddonDirectory.java"
  "$source_root/I18n.java" "$source_root/Api.java" "$source_root/SaimoCatalog.java" "$source_root/SaimoGuide.java"
  tests/{RegressionTests,MetadataRegression,SaimoRegression}.java)
if [[ -n "${ORBITA_ECJ_JAR:-}" ]]; then
  java -jar "$ORBITA_ECJ_JAR" -nowarn -encoding UTF-8 -8 -classpath "$classpath" -d "$OUT" "${sources[@]}"
else
  javac -encoding UTF-8 --release 8 -classpath "$classpath" -d "$OUT" "${sources[@]}"
fi
java -cp "$OUT:$classpath" tv.orbita.app.RegressionTests "$@"
