# Server Status untuk C-Kom Monitor

Server kecil (Python stdlib saja, tanpa dependensi luar) yang dibaca
aplikasi C-Kom Monitor di HP. Server ini **hanya menyajikan status**
(CPU, RAM, disk, uptime, proses teratas) — bukan file manager, jadi
tidak ada browsing file, upload, atau download.

Jalan di Debian / Ubuntu / Raspberry Pi (Linux umum).

## Install

1. Salin file server:

   ```bash
   sudo mkdir -p /opt/ckom-status
   sudo cp ckom-status-server.py /opt/ckom-status/
   sudo chmod +x /opt/ckom-status/ckom-status-server.py
   ```

2. Pasang sebagai service:

   ```bash
   sudo cp ckom-status.service /etc/systemd/system/
   ```

3. Isi password — buka file service, hapus tanda `#` di baris
   `Environment=CKOM_PASSWORD=...`, dan isi dengan password yang kuat
   (jangan pakai placeholder contoh — server menolak start bila
   password masih berupa placeholder contoh):

   ```bash
   sudo nano /etc/systemd/system/ckom-status.service
   # cari baris: # Environment=CKOM_PASSWORD=password-yang-kuat
   ```

4. Jalankan:

   ```bash
   sudo systemctl daemon-reload
   sudo systemctl enable --now ckom-status
   sudo systemctl status ckom-status
   ```

Server jalan di port **8080** (ubah lewat `CKOM_PORT` di file service).
Password wajib diisi — server menolak start bila `CKOM_PASSWORD` kosong
atau masih berupa placeholder contoh. Login dibatasi: 5 kali gagal dari
satu IP akan memblokir IP itu selama 5 menit.

## Cek dengan curl

```bash
# Health check (tanpa login)
curl http://localhost:8080/

# Login (ganti PASSWORD dengan password yang dipasang)
curl -c cookies.txt -X POST http://localhost:8080/api/login \
  -H 'Content-Type: application/json' \
  -d '{"password":"PASSWORD"}'

# Status server (pakai cookie login)
curl -b cookies.txt http://localhost:8080/api/status
```

Bila `curl /api/status` mengembalikan JSON berisi `cpu`, `mem`,
`uptime`, dan `disks`, server sudah benar.

## Isi alamat di aplikasi

Di aplikasi C-Kom Monitor: **Pengaturan** -> isi:

- **Alamat server**: alamat server ini, mis. `http://192.168.1.10:8080`
  (IP LAN server + port 8080)
- **Password**: password yang sama dengan `CKOM_PASSWORD` di atas
- **Alamat server cadangan (opsional)**: alamat lain menuju server yang
  sama, dicoba bila alamat utama tidak terjangkau (mis. alamat Tailscale)

Lalu tekan **Simpan & Uji Koneksi**.

## Akses dari luar jaringan rumah

Alamat `http://192.168.1.10:8080` hanya bisa dijangkau dari Wi-Fi yang
sama. Untuk memantau dari luar, pilih salah satu:

| Cara | Cocok bila | Catatan |
|---|---|---|
| **Tailscale** (disarankan) | HP dan server sama-sama install Tailscale | Paling mudah dan aman; isi alamat Tailscale server (mis. `http://100.x.x.x:8080`) sebagai alamat utama/cadangan di aplikasi. Tidak perlu buka port. |
| **Cloudflare Tunnel** | Ingin alamat `https://namadomain` tanpa buka port router | Install `cloudflared` di server, arahkan ke `localhost:8080`. Gratis untuk penggunaan pribadi. |
| **Domain + port forwarding** | Punya domain/IP publik dan paham jaringan | Forward port 8080 di router ke server. Paling tidak aman — pastikan password kuat dan perbarui server. |

Jangan membuka port 8080 ke internet dengan password lemah.

## Menjalankan tanpa systemd (uji cepat)

```bash
CKOM_PASSWORD='password-yang-kuat' python3 ckom-status-server.py
# port lain: CKOM_PORT=9090 CKOM_PASSWORD='...' python3 ckom-status-server.py
```

Tekan `Ctrl+C` untuk berhenti.
