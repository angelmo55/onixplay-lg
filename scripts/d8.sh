#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
r8="${ORBITA_D8_JAR:-$root/build/torrent-deps/r8-8.7.18.jar}"
if [[ ! -f "$r8" ]]; then
  mkdir -p "$(dirname "$r8")"
  curl -fLsS --retry 2 --max-time 90 \
    https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.7.18/r8-8.7.18.jar \
    -o "$r8.download"
  printf '%s  %s\n' '58366f77067207c39a17d469de7b05701d2877212a9c55201bcb0af43e59e903' "$r8.download" | sha256sum --check --status
  mv "$r8.download" "$r8"
fi
exec java -cp "$r8" com.android.tools.r8.D8 "$@"
