#!/usr/bin/env bash
# Fetch the pinned JVM classes and native builds published by libtorrent4j.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
destination="${ORBITA_TORRENT_DEPS:-$root/build/torrent-deps}"
version=2.1.0-39
mkdir -p "$destination"
fetch() {
  local artifact="$1" expected="$2" output
  output="$destination/$artifact.jar"
  if [[ -f "$output" ]] && printf '%s  %s\n' "$expected" "$output" | sha256sum --check --status; then
    return
  fi
  curl -fLsS --retry 2 --max-time 90 \
    "https://repo.maven.apache.org/maven2/org/libtorrent4j/$artifact/$version/$artifact-$version.jar" \
    -o "$output.download"
  printf '%s  %s\n' "$expected" "$output.download" | sha256sum --check --status
  mv "$output.download" "$output"
}
fetch libtorrent4j f3cc58c318c7bcb680c9e20fd69695dd149602f33ccd953f932790dc771a4e35
if [[ "${1:-}" == "--linux" ]]; then
  fetch libtorrent4j-linux 4b68d9fcc4e7a7599daec660e87382ea4edb958e19ddda791ca8e7d6c119e835
else
  fetch libtorrent4j-android-arm 914157778f514661aabe4d3e72451c1d3004401ce6659407ab7ce94a3f273fbc
  fetch libtorrent4j-android-arm64 59aa4c32c0dc62c95e24c2e3fdf805624625a1f8214e2442fae492e381ecbbdc
  fetch libtorrent4j-android-x86 f25b3b60f3ad59c20e45adad0d161d3fc36d34dc32df33518b6330b79ac570bb
  fetch libtorrent4j-android-x86_64 07ed97a0cbffbd8573a838e42549aa139b04d00ae2769eeef1a6a5402aba0cf3
fi
