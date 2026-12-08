#!/usr/bin/env python3
"""ckom-status-server — server status mandiri untuk aplikasi C-Kom Monitor.

Python stdlib SAJA, tanpa dependensi luar. Hanya tiga endpoint yang
dibutuhkan aplikasi (tanpa file manager, tanpa browsing/upload/download):

  POST /api/login   -> {"ok": true} + cookie fm_session (bila password benar)
  GET  /api/status  -> {"ok": true, cpu, mem, uptime, disks, top_cpu, top_mem}
  GET/POST /api/logout -> hapus sesi
  GET  /              -> {"ok": true, "service": "ckom-status-server"} (health check)

Bentuk JSON /api/status SAMA PERSIS dengan yang dibaca aplikasi
C-Kom Monitor (cpu pct/cores/count/load, mem total/used/free/available/
swap, uptime detik, disks, top_cpu/top_mem). Metrik dibaca read-only
dari /proc + ps — server ini tidak pernah menulis ke disk.

Konfigurasi lewat environment:
  CKOM_PASSWORD  (WAJIB) — password login; server menolak start bila kosong.
  CKOM_PORT      (opsional) — port listen, default 8080.
  CKOM_HOST      (opsional) — alamat bind, default 0.0.0.0.

Jalan di Debian/Ubuntu/Raspberry Pi (Linux umum). Lihat README.md
di folder ini untuk cara install sebagai systemd service.
"""
import json
import os
import secrets
import shutil
import subprocess
import sys
import threading
import time
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("CKOM_PORT", "8080"))
HOST = os.environ.get("CKOM_HOST", "0.0.0.0")
PASSWORD = os.environ.get("CKOM_PASSWORD", "")
SESSION_TIMEOUT = 86400  # 24 jam

SESSIONS = {}  # token -> expiry epoch


# ---------- status server (CPU/RAM/disk, read-only dari /proc) ----------
_CPU_PREV = None
_CPU_LOCK = threading.Lock()


def _read_cpu_stat():
    """Baca /proc/stat -> {nama_cpu: (total_jiffies, idle_jiffies)}."""
    cpus = {}
    try:
        with open("/proc/stat") as f:
            for line in f:
                if line.startswith("cpu"):
                    parts = line.split()
                    vals = [int(x) for x in parts[1:]]
                    cpus[parts[0]] = (sum(vals), vals[3] + vals[4])  # total, idle+iowait
    except OSError:
        pass
    return cpus


def cpu_percent():
    """% CPU dari delta sejak panggilan sebelumnya. Panggilan pertama -> 0."""
    global _CPU_PREV
    with _CPU_LOCK:
        cur = _read_cpu_stat()
        if not cur or "cpu" not in cur:
            return {"total": 0.0, "cores": []}
        if _CPU_PREV is None:
            _CPU_PREV = cur
            return {"total": 0.0, "cores": []}
        prev = _CPU_PREV
        _CPU_PREV = cur

        def pct(name):
            if name not in prev or name not in cur:
                return 0.0
            dt = cur[name][0] - prev[name][0]
            di = cur[name][1] - prev[name][1]
            return round((1 - di / dt) * 100, 1) if dt > 0 else 0.0

        cores = [pct(k) for k in sorted(x for x in cur if x != "cpu")]
        return {"total": pct("cpu"), "cores": cores}


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    server_version = "CkomStatus/1.0"

    # ---------- util ----------
    def log_message(self, *args):
        pass  # diam, biar journal bersih

    def send_json(self, obj, status=200):
        data = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def authenticated(self):
        cookie = self.headers.get("Cookie", "")
        for part in cookie.split(";"):
            part = part.strip()
            if part.startswith("fm_session="):
                tok = part[len("fm_session="):]
                exp = SESSIONS.get(tok)
                if exp and exp > time.time():
                    return True
                SESSIONS.pop(tok, None)
        return False

    def read_body(self):
        n = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(n) if n > 0 else b""

    # ---------- routing ----------
    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path

        if path == "/":
            return self.send_json(
                {"ok": True, "service": "ckom-status-server", "version": "1.0"})
        if path == "/api/login":
            return self.send_json({"ok": True})
        if path.startswith("/api/"):
            if not self.authenticated():
                return self.send_json({"ok": False, "error": "belum login"}, 401)
            if path == "/api/status":
                return self.api_status()
            if path == "/api/logout":
                return self.api_logout()
            return self.send_json({"ok": False, "error": "endpoint tidak dikenal"}, 404)
        return self.send_json({"ok": False, "error": "tidak ditemukan"}, 404)

    def do_POST(self):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path
        if path == "/api/login":
            return self.api_login()
        if not self.authenticated():
            return self.send_json({"ok": False, "error": "belum login"}, 401)
        if path == "/api/logout":
            return self.api_logout()
        return self.send_json({"ok": False, "error": "endpoint tidak dikenal"}, 404)

    # ---------- auth ----------
    def api_login(self):
        try:
            body = json.loads(self.read_body() or b"{}")
        except Exception:
            body = {}
        if body.get("password") == PASSWORD:
            tok = secrets.token_hex(16)
            SESSIONS[tok] = time.time() + SESSION_TIMEOUT
            data = json.dumps({"ok": True}).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header(
                "Set-Cookie",
                f"fm_session={tok}; HttpOnly; SameSite=Lax; Path=/; "
                f"Max-Age={SESSION_TIMEOUT}")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        else:
            self.send_json({"ok": False, "error": "password salah"}, 401)

    def api_logout(self):
        cookie = self.headers.get("Cookie", "")
        for part in cookie.split(";"):
            part = part.strip()
            if part.startswith("fm_session="):
                SESSIONS.pop(part[len("fm_session="):], None)
        data = json.dumps({"ok": True}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header(
            "Set-Cookie", "fm_session=; HttpOnly; SameSite=Lax; Path=/; Max-Age=0")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    # ---------- status server ----------
    def api_status(self):
        cpu = cpu_percent()
        try:
            load1, load5, load15 = os.getloadavg()
        except OSError:
            load1 = load5 = load15 = 0.0
        mem = {"total": 0, "free": 0, "available": 0, "swap_total": 0, "swap_free": 0}
        try:
            with open("/proc/meminfo") as f:
                for line in f:
                    k, _, v = line.partition(":")
                    num = int(v.split()[0]) * 1024  # kB -> byte
                    if k == "MemTotal":
                        mem["total"] = num
                    elif k == "MemFree":
                        mem["free"] = num
                    elif k == "MemAvailable":
                        mem["available"] = num
                    elif k == "SwapTotal":
                        mem["swap_total"] = num
                    elif k == "SwapFree":
                        mem["swap_free"] = num
        except OSError:
            pass
        mem_used = mem["total"] - mem["available"] if mem["total"] else 0
        swap_used = mem["swap_total"] - mem["swap_free"]
        uptime = 0
        try:
            with open("/proc/uptime") as f:
                uptime = int(float(f.read().split()[0]))
        except OSError:
            pass
        disks = []
        seen = set()
        try:
            with open("/proc/mounts") as f:
                mounts = [line.split() for line in f]
        except OSError:
            mounts = []
        for parts in mounts:
            if len(parts) < 3:
                continue
            dev, mp, fstype = parts[0], parts[1], parts[2]
            if not dev.startswith("/dev/"):
                continue
            if fstype not in ("ext4", "ext3", "ext2", "ntfs", "ntfs3", "fuseblk",
                              "vfat", "exfat", "xfs", "btrfs"):
                continue
            mp = urllib.parse.unquote(mp.replace("\\040", " "))
            if mp in seen:
                continue
            seen.add(mp)
            try:
                u = shutil.disk_usage(mp)
            except OSError:
                continue
            disks.append({
                "device": dev, "mount": mp, "fstype": fstype,
                "total": u.total, "used": u.used, "free": u.free,
                "pct": round(u.used / u.total * 100, 1) if u.total else 0,
            })
        disks.sort(key=lambda d: d["mount"])
        top_cpu, top_mem = [], []
        for sort_key, dest in (("-%cpu", top_cpu), ("-%mem", top_mem)):
            try:
                out = subprocess.run(
                    ["ps", "-eo", "pid,comm,%cpu,%mem", "--sort=" + sort_key],
                    capture_output=True, text=True, timeout=5).stdout
                for line in out.strip().split("\n")[1:6]:
                    p = line.split(None, 3)
                    if len(p) == 4:
                        dest.append({"pid": int(p[0]), "name": p[1],
                                     "cpu": float(p[2]), "mem": float(p[3])})
            except Exception:
                pass
        return self.send_json({
            "ok": True,
            "cpu": {"pct": cpu["total"], "cores": cpu["cores"],
                    "count": os.cpu_count() or 1,
                    "load1": round(load1, 2), "load5": round(load5, 2),
                    "load15": round(load15, 2)},
            "mem": {"total": mem["total"], "used": mem_used, "free": mem["free"],
                    "available": mem["available"],
                    "swap_total": mem["swap_total"], "swap_used": swap_used},
            "uptime": uptime,
            "disks": disks,
            "top_cpu": top_cpu,
            "top_mem": top_mem,
        })


if __name__ == "__main__":
    if not PASSWORD:
        print("ERROR: CKOM_PASSWORD belum diisi.", file=sys.stderr)
        print("Jalankan dengan password, contoh:", file=sys.stderr)
        print("  CKOM_PASSWORD='password-yang-kuat' python3 ckom-status-server.py",
              file=sys.stderr)
        sys.exit(1)
    print(f"ckom-status-server jalan di http://{HOST}:{PORT}", flush=True)
    print("Endpoint: POST /api/login, GET /api/status, GET/POST /api/logout",
          flush=True)
    ThreadingHTTPServer((HOST, PORT), Handler).serve_forever()
