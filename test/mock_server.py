#!/usr/bin/env python3
"""Mock server peniru API file manager myserver.local (untuk unit test ApiClient).

Penggunaan: python3 mock_server.py <port>
  POST /api/login  {"password": "test123"} -> 200 {"ok": true} + Set-Cookie fm_session=mocktoken123
                   password lain -> 401
  GET  /api/status Cookie: fm_session=mocktoken123 -> 200 JSON status contoh
                   tanpa/cookie salah -> 401
Log hanya method+path+status (tidak pernah mencetak password).
"""
import json
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 18080
GOOD_PASSWORD = "test123"
GOOD_TOKEN = "mocktoken123"

STATUS = {
    "ok": True,
    "cpu": {"pct": 2.0, "cores": [1.5, 2.5, 3.9, 0.0], "count": 4,
            "load1": 0.17, "load5": 0.22, "load15": 0.15},
    "mem": {"total": 4000000000, "used": 2100000000, "free": 500000000,
            "available": 1900000000, "swap_total": 7000000000, "swap_used": 700000000},
    "uptime": 27454,
    "disks": [
        {"device": "/dev/sda1", "mount": "/", "fstype": "ext4",
         "total": 46000000000, "used": 27000000000, "free": 17000000000, "pct": 58.7},
        {"device": "/dev/sda3", "mount": "/home", "fstype": "ext4",
         "total": 181000000000, "used": 150000000000, "free": 23000000000, "pct": 82.9},
        {"device": "/dev/sdb1", "mount": "/mnt/external", "fstype": "fuseblk",
         "total": 298000000000, "used": 284000000000, "free": 14000000000, "pct": 95.3},
    ],
    "top_cpu": [
        {"pid": 1234, "name": "chrome", "cpu": 12.5, "mem": 20.1},
        {"pid": 2345, "name": "python3", "cpu": 6.0, "mem": 5.5},
    ],
    "top_mem": [
        {"pid": 1234, "name": "chrome", "cpu": 12.5, "mem": 20.1},
        {"pid": 3456, "name": "hermes", "cpu": 1.2, "mem": 6.0},
    ],
}


class H(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        sys.stderr.write("[mock %d] %s\n" % (PORT, fmt % args))

    def _json(self, code, obj, cookie=None):
        body = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        if cookie:
            self.send_header("Set-Cookie", cookie)
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        if self.path != "/api/login":
            self._json(404, {"ok": False, "error": "not found"})
            return
        length = int(self.headers.get("Content-Length", 0))
        raw = self.rfile.read(length) if length else b"{}"
        try:
            body = json.loads(raw.decode())
        except Exception:
            body = {}
        if body.get("password") == GOOD_PASSWORD:
            self._json(200, {"ok": True},
                       cookie="fm_session=%s; HttpOnly; Path=/" % GOOD_TOKEN)
        else:
            self._json(401, {"ok": False, "error": "unauthorized"})

    def do_GET(self):
        if self.path != "/api/status":
            self._json(404, {"ok": False, "error": "not found"})
            return
        cookie = self.headers.get("Cookie", "")
        if "fm_session=%s" % GOOD_TOKEN in cookie:
            self._json(200, STATUS)
        else:
            self._json(401, {"ok": False, "error": "unauthorized"})


if __name__ == "__main__":
    print("mock server di port %d" % PORT, flush=True)
    ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
