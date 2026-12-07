"""Build a deterministic two-video v1 torrent from local synthetic clips."""
import hashlib
import sys
from pathlib import Path


def bencode(value):
    if isinstance(value, int):
        return f"i{value}e".encode()
    if isinstance(value, bytes):
        return str(len(value)).encode() + b":" + value
    if isinstance(value, list):
        return b"l" + b"".join(bencode(item) for item in value) + b"e"
    return b"d" + b"".join(bencode(key) + bencode(value[key]) for key in sorted(value)) + b"e"


root = Path(sys.argv[1])
folder = root / "fixture"
names = ["episode-a.mp4", "episode-b.mp4"]
content = [folder.joinpath(name).read_bytes() for name in names]
piece = 32 * 1024
payload = b"".join(content)
info = {
    b"files": [
        {b"length": len(data), b"path": [name.encode()]}
        for name, data in zip(names, content)
    ],
    b"name": b"fixture",
    b"piece length": piece,
    b"pieces": b"".join(
        hashlib.sha1(payload[i : i + piece]).digest()
        for i in range(0, len(payload), piece)
    ),
}
root.joinpath("fixture.torrent").write_bytes(bencode({b"info": info}))
root.joinpath("info.bencode").write_bytes(bencode(info))
