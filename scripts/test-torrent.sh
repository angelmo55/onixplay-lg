#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
test_root="$(mktemp -d)"
peer_pid=""
cleanup() {
  if [[ -n "$peer_pid" ]]; then kill "$peer_pid" 2>/dev/null || true; fi
  rm -rf "$test_root"
}
trap cleanup EXIT
./scripts/torrent-deps.sh --linux
deps="${ORBITA_TORRENT_DEPS:-$PWD/build/torrent-deps}"
mkdir -p "$test_root/classes" "$test_root/fixture" "$test_root/native"
unzip -q "$deps/libtorrent4j-linux.jar" 'lib/x86_64/*.so' -d "$test_root/native"
ffmpeg -loglevel error -f lavfi -i 'testsrc2=s=320x180:r=24' -t 4 -c:v libx264 \
  -preset ultrafast -pix_fmt yuv420p -movflags +faststart -threads 2 "$test_root/fixture/episode-a.mp4"
ffmpeg -loglevel error -f lavfi -i 'testsrc2=s=480x270:r=24' -t 8 -c:v libx264 \
  -preset ultrafast -pix_fmt yuv420p -movflags +faststart -threads 2 "$test_root/fixture/episode-b.mp4"
python3 tests/make_torrent_fixture.py "$test_root"
python3 tests/fixture_peer.py "$test_root" &
peer_pid=$!
for i in $(seq 1 50); do
  if [[ -s "$test_root/peer.port" ]]; then break; fi
  sleep .1
done
src=(app/src/main/java/tv/orbita/app/TorrentBufferPlan.java app/src/main/java/tv/orbita/app/TorrentStream.java tests/TorrentEngineSmoke.java)
if [[ -n "${ORBITA_ECJ_JAR:-}" ]]; then
  java -jar "$ORBITA_ECJ_JAR" -nowarn -encoding UTF-8 -8 -cp "$deps/libtorrent4j.jar" -d "$test_root/classes" "${src[@]}"
else
  javac -encoding UTF-8 --release 8 -cp "$deps/libtorrent4j.jar" -d "$test_root/classes" "${src[@]}"
fi
java -Djava.library.path="$test_root/native/lib/x86_64" \
  -cp "$test_root/classes:$deps/libtorrent4j.jar" tv.orbita.app.TorrentEngineSmoke "$test_root"
