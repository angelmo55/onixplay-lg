#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
output="${ORBITA_MEDIA3_DEPS:-$PWD/build/media3-deps}"
mkdir -p "$output"
google=https://dl.google.com/dl/android/maven2
central=https://repo.maven.apache.org/maven2
fetch() {
  local base="$1" path="$2" name="$3"
  if [[ ! -s "$output/$name" ]]; then
    curl -fLsS --retry 2 --max-time 75 "$base/$path" -o "$output/$name.download"
    mv "$output/$name.download" "$output/$name"
  fi
}
lib() {
  local base="$1" group="$2" artifact="$3" version="$4" extension="$5"
  fetch "$base" "$group/$artifact/$version/$artifact-$version.$extension" "$artifact-$version.$extension"
}
pids=()
for module in common container datasource decoder exoplayer exoplayer-dash exoplayer-hls extractor database; do
  fetch "$google" "androidx/media3/media3-$module/1.5.1/media3-$module-1.5.1.aar" "media3-$module.aar" &
  pids+=("$!")
done
while read -r group artifact version extension; do
  lib "$google" "$group" "$artifact" "$version" "$extension" &
  pids+=("$!")
done <<'DEPS'
androidx/annotation annotation-jvm 1.6.0 jar
androidx/annotation annotation-experimental 1.3.1 aar
androidx/collection collection 1.2.0 jar
androidx/core core 1.8.0 aar
androidx/exifinterface exifinterface 1.3.6 aar
androidx/concurrent concurrent-futures 1.0.0 jar
androidx/lifecycle lifecycle-runtime 2.3.1 aar
androidx/lifecycle lifecycle-common 2.3.1 jar
androidx/arch/core core-common 2.1.0 jar
androidx/arch/core core-runtime 2.1.0 aar
androidx/versionedparcelable versionedparcelable 1.1.1 aar
DEPS
lib "$central" com/google/guava guava 33.3.1-android jar &
pids+=("$!")
lib "$central" com/google/guava failureaccess 1.0.2 jar &
pids+=("$!")
for pid in "${pids[@]}"; do wait "$pid"; done
