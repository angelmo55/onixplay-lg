"""Serves a partial series, fallback episodes, and generated playback fixtures."""
import json
import sys
import time
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import unquote

TITLE = {"id": "demo:100", "type": "series", "name": "Orbita Test Series", "imdb_id": "tt1234567"}
CATALOG = {"type": "series", "id": "demo", "name": "Series de prueba"}
MANIFEST = {
    "version": "1.0.0",
    "types": ["series"],
    "resources": ["catalog", "meta", "stream"],
    "catalogs": [CATALOG],
}
FALLBACK = {
    "meta": {
        "id": "tt1234567",
        "type": "series",
        "videos": [
            {"id": "tt1234567:1:1", "title": "Primer episodio"},
            {"id": "tt1234567:2:1", "title": "Una nueva temporada"},
        ],
    }
}
ROUTES = {
    "/primary/manifest.json": {**MANIFEST, "id": "test.primary", "name": "Primary", "idPrefixes": ["demo:"]},
    "/primary/catalog/series/demo.json": {"metas": [TITLE]},
    "/primary/meta/series/demo:100.json": {"meta": {**TITLE, "videos": []}},
    "/fallback/manifest.json": {**MANIFEST, "id": "test.fallback", "name": "Fallback", "idPrefixes": ["tt"]},
    "/fallback/meta/series/tt1234567.json": FALLBACK,
    "/fallback/catalog/series/demo.json": {"metas": []},
}


class Handler(SimpleHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/delayed/test-pattern.mp4":
            time.sleep(3)
            self.path = "/test-pattern.mp4"
        value = ROUTES.get(unquote(self.path))
        if value is None:
            return super().do_GET()
        body = json.dumps(value).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 8765), partial(Handler, directory=sys.argv[1])).serve_forever()
