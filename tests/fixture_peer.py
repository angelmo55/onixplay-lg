"""Tiny local BitTorrent seed for the two-video fixture. Implements BEP 9 and BEP 10."""
import hashlib
import re
import socketserver
import struct
import sys
from pathlib import Path

root = Path(sys.argv[1])
piece_size = 32 * 1024
data = (root / "fixture/episode-a.mp4").read_bytes() + (root / "fixture/episode-b.mp4").read_bytes()
metadata = (root / "info.bencode").read_bytes()
info_hash = hashlib.sha1(metadata).digest()
peer_id = b"-OR2200-TESTFIXTURE1"


class Peer(socketserver.StreamRequestHandler):
    def send(self, kind, payload=b""):
        self.connection.sendall(struct.pack(">IB", len(payload) + 1, kind) + payload)

    def handle(self):
        self.connection.settimeout(25)
        try:
            self.read_messages()
        except (OSError, EOFError):
            return

    def read_messages(self):
        handshake = self.rfile.read(68)
        if len(handshake) != 68 or handshake[28:48] != info_hash:
            return
        print("Fixture peer accepted a BitTorrent handshake", file=sys.stderr, flush=True)
        flags = b"\x00\x00\x00\x00\x00\x10\x00\x00"
        self.connection.sendall(b"\x13BitTorrent protocol" + flags + info_hash + peer_id)
        pieces = (len(data) + piece_size - 1) // piece_size
        self.send(5, bytes([0xff] * (pieces // 8) + ([0xff << (8 - pieces % 8) & 0xff] if pieces % 8 else [])))
        self.send(20, b"\x00d1:md11:ut_metadatai3ee13:metadata_sizei" + str(len(metadata)).encode() + b"ee")
        remote_extension = None
        while True:
            header = self.rfile.read(4)
            if len(header) != 4:
                return
            length = struct.unpack(">I", header)[0]
            if not length:
                continue
            if length > 1024 * 1024:
                return
            message = self.rfile.read(length)
            if len(message) != length:
                return
            if message[:2] == b"\x14\x00":
                match = re.search(rb"11:ut_metadatai(\d+)e", message)
                if match:
                    remote_extension = int(match[1])
            elif message[:2] == b"\x14\x03" and remote_extension:
                match = re.search(rb"5:piecei(\d+)e", message)
                if match:
                    part = int(match[1])
                    start = part * 16 * 1024
                    response = f"d8:msg_typei1e5:piecei{part}e10:total_sizei{len(metadata)}ee".encode()
                    self.send(20, bytes([remote_extension]) + response + metadata[start:start + 16 * 1024])
            elif message[0] == 2:
                self.send(1)
            elif message[0] == 6 and len(message) == 13:
                index, begin, length = struct.unpack(">III", message[1:])
                offset = index * piece_size + begin
                self.send(7, message[1:9] + data[offset:offset + length])


with socketserver.ThreadingTCPServer(("127.0.0.1", 0), Peer) as server:
    server.daemon_threads = True
    (root / "peer.port").write_text(str(server.server_address[1]))
    server.serve_forever()
