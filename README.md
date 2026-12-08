# C-Kom Monitor — APK pemantau status server (universal)

Aplikasi Android untuk memantau status server Linux dari HP: CPU, RAM,
swap, disk, uptime, dan proses teratas — lewat dasbor di aplikasi dan
widget di layar utama. Server pendampingnya kecil (Python stdlib saja)
dan bisa dipasang di Debian, Ubuntu, atau Raspberry Pi.

**Gratis / open source.** Dibangun manual tanpa Gradle
(aapt2 + javac + d8 + zipalign + apksigner). Cocok untuk siapa saja yang
punya server Linux di rumah dan ingin memantaunya dari HP.

> **English (short):** C-Kom Monitor is a free Android app that monitors
> a Linux server (CPU, RAM, swap, disks, uptime, top processes) from
> your phone, with a home-screen widget. It talks to a tiny Python
> stdlib status server (see `server/`). Built without Gradle.

> **Catatan versi:** repo ini adalah **versi universal v2.0** — kode
> yang dibersihkan dari alamat/nama spesifik supaya bisa dipakai siapa
> saja. Repo ini **bukan** kode personal terbaru: fitur **sandi tamu**
> (dan pengaturan sandi admin dari aplikasi) hanya ada di aplikasi
> personal penulis dan **tidak ada di repo ini**. Jangan berharap
> menemukan kolom "Sandi tamu" di aplikasi hasil build repo ini.

## Yang baru di v2.0 (universal)

- **Tidak ada lagi alamat server bawaan.** Pengguna baru mengisi alamat
  servernya sendiri di Pengaturan (sebelumnya terikat ke satu server).
- **Alamat server cadangan (opsional)** di Pengaturan — dicoba bila
  alamat utama tidak terjangkau (mis. alamat Tailscale dari luar rumah).
- **Pesan setup bila alamat belum diisi**: layar utama menampilkan
  "Alamat server belum diisi. Buka Pengaturan untuk mengisi alamat
  server dan password." — bukan sekadar error koneksi.
- **Kartu disk ketiga generik**: bukan lagi satu mount tertentu, tapi
  disk paling penuh selain `/` dan `/home` — jadi cocok di server mana
  pun (disk data/eksternal).
- **Server standalone** di folder `server/` (lihat bawah) — tidak perlu
  file manager, cukup server status saja.
- Tidak ada lagi alamat/IP/nama spesifik siapa pun di kode, APK, maupun
  server. Keystore release **tidak** disertakan di repo (lihat
  `.gitignore`); `build.sh` memakai keystore dari luar folder ini.

## Cara pasang

### 1. Pasang server di Linux

Ikuti [server/README.md](server/README.md) — salin
`ckom-status-server.py`, isi `CKOM_PASSWORD`, jalankan sebagai systemd
service (port default 8080). Cek dengan curl:

```bash
curl -c cookies.txt -X POST http://localhost:8080/api/login \
  -H 'Content-Type: application/json' -d '{"password":"PASSWORD"}'
curl -b cookies.txt http://localhost:8080/api/status
```

### 2. Pasang aplikasi di HP

1. Salin `C-Kom-Monitor.apk` ke HP (mis. lewat Drive).
2. Di HP: izinkan "Install aplikasi tidak dikenal" untuk aplikasi yang
   membuka file APK (Chrome/Files).
3. Buka file APK -> Install.
4. Buka aplikasi -> Pengaturan -> isi **Alamat server**
   (mis. `http://192.168.1.10:8080`) dan **Password** (sama dengan
   `CKOM_PASSWORD` di server) -> Simpan -> Uji Koneksi.
   Alamat cadangan boleh dikosongkan.
5. Untuk widget: tekan lama layar HP -> Widget -> C-Kom Monitor ->
   letakkan di layar. Widget memakai pengaturan yang sama.

Dari luar jaringan rumah, isi alamat Tailscale/domain server (lihat
bagian akses luar di [server/README.md](server/README.md)).

Tutorial lengkap akses dari luar rumah dengan domain sendiri
(Cloudflare Tunnel + domain, dengan screenshot):
[docs/tutorial-cloudflare/tutorial-cloudflare-tunnel.md](docs/tutorial-cloudflare/tutorial-cloudflare-tunnel.md).

## Fitur

- Dasbor aplikasi: gauge lingkaran (CPU/RAM/Swap/Root/Home/disk ketiga)
  + detail per-inti + load 1/5/15 + 5 proses teratas CPU dan RAM.
  Tombol Segarkan + auto-refresh 30 detik saat aplikasi terbuka; jam
  tengah gauge berjalan tiap detik. Pesan ramah bila offline.
- 3 tema di Pengaturan: "Gelap (Gauge)", "Terang (Sebelumnya)",
  "Papan Dasbor" (grid kartu; otomatis gelap/terang mengikuti mode HP).
- Widget: MENGIKUTI tema aplikasi — gauge bundar gelap transparan
  (tema Gelap), gauge bundar terang (tema Terang), atau grid kartu
  dasbor transparan (tema Papan Dasbor, varian gelap/terang ikut mode
  HP). Sejak v1.5 widget FLEKSIBEL: bitmap mengikuti ukuran panel
  sebenarnya (ditarik memanjang/tegak) dan render ulang saat ukuran
  diubah; tema Dasbor jadi 4 kolom memanjang, gauge jadi gauge-kiri +
  daftar metrik kanan. Update berkala 30 menit via AlarmManager
  (setInexactRepeating, bukan exact alarm), ketuk widget untuk
  menyegarkan, jadwal dipasang ulang setelah reboot
  (RECEIVE_BOOT_COMPLETED), render ulang saat tema diganti di Pengaturan
  atau mode gelap sistem berubah. Bila offline: data terakhir + label
  "offline".
- Koneksi: coba URL utama dulu, lalu URL cadangan (bila diisi). Login
  POST /api/login, token fm_session disimpan; bila status 401, login
  ulang otomatis. Password salah tidak dicoba ke URL lain.
- Ikon: vector drawable server (hijau/putih), tanpa aset unduhan.

## Hasil build v2.0

- APK: `C-Kom-Monitor.apk` — 87.187 byte (v2.0, versionCode 7)
- Package: `id.ckom.monitor`, nama: C-Kom Monitor
- minSdk 24, targetSdk 34, compileSdk 34
- Keystore release TIDAK ada di repo ini (lihat `.gitignore`).
  `build.sh` memakai keystore dari `KEYSTORE_DIR` (default
  `~/workspace/ckom-monitor/keystore/`) — pakai keystore yang sama
  untuk update APK berikutnya supaya update menimpa bisa jalan.
- Tanda tangan: v2 + v3 terverifikasi (`apksigner verify`).
  File tanda tangan v1 (MANIFEST.MF/CKOM.SF/CKOM.RSA) ada dan digest
  MANIFEST.MF cocok dengan yang diklaim CKOM.SF, tapi `apksigner verify`
  melaporkan v1: false (kuirk verifier; tidak berpengaruh karena
  minSdk 24 memakai skema v2/v3 saat install).
- `aapt2 dump badging`: package, sdk 24/34, izin INTERNET /
  ACCESS_NETWORK_STATE / RECEIVE_BOOT_COMPLETED, `provides-component:
  app-widget` — widget terdaftar.
- Cek string APK: tidak ada password hardcoded dan tidak ada alamat/IP
  spesifik siapa pun; yang ada hanya nama kunci (`password`,
  `fm_session`, `server_url`, `session_token`). Verifikasi sendiri
  pada APK hasil build Anda (bukan klaim yang harus dipercaya begitu
  saja):

```bash
# Ekstrak semua string dari classes.dex di dalam APK:
unzip -p C-Kom-Monitor.apk classes.dex | strings | grep -iE 'password|fm_session|server_url|session_token'
# Yang muncul seharusnya hanya NAMA KUNCI di atas — bukan nilai
# password dan bukan alamat/IP server siapa pun. Bila ada baris
# mencurigakan (mis. alamat IP/hostname), periksa sumbernya di src/.
```

## Build dari source

Prasyarat build:

- **JDK 17** (`JAVA_HOME` menunjuk ke JDK 17; default `$HOME/jdk17`).
- **Android SDK**: platform `android-34` dan build-tools `34.0.0`
  (`ANDROID_HOME` menunjuk ke folder SDK; default
  `$HOME/Android/sdk`). Bila SDK Anda di tempat lain, isi
  `ANDROID_HOME` (dan `JAVA_HOME` bila JDK di tempat lain) sebelum
  build, mis. `ANDROID_HOME=/opt/android-sdk JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./build.sh`.
- Keystore release sendiri (lihat bawah) — keystore **tidak** disertakan
  di repo ini.

Cara build manual tanpa Gradle (aapt2 compile -> aapt2 link -> javac ->
d8 -> zipalign -> apksigner) sudah dirangkum di `build.sh`; panduan
lengkap langkah demi langkah ada di skill
[android-apk-build](https://github.com/budiman22/android-apk-build-skill).

```bash
./build.sh   # memakai JDK 17 + Android SDK (platform android-34,
             # build-tools 34.0.0) — lihat skill android-apk-build
```

```bash
KEYSTORE_DIR=/path/ke/keystore ./build.sh
```

Keystore berisi `ckom-release.keystore` (alias `ckom`) dan `README.txt`
dengan baris `Password: ...`. Jangan pernah commit keystore ke repo.

## Pengujian

- Uji offline (JVM, tanpa jaringan): **163/163 lolos** — parsing JSON
  status, format byte/persen/uptime/tanggal/jam, normalisasi URL,
  15 uji gauge (pemetaan mount -> sektor, swap, jepit 0-100, data
  kosong), visual mini, ThemePicker, 25 uji v1.4 (widgetStyleFor,
  detail GaugeData, tata letak kartu dasbor), 55 uji v1.5 (clampSize,
  colsFor, geometri sel memanjang/sedang/tegak, cellScale/subFits,
  layout gauge memanjang), dan 16 uji v2.0 (basesFor, URL kosong,
  disk ketiga generik, konstanta Prefs).
  (`test/TestOffline.java` + shim org.json minimal di `test/org/json/`,
  hanya untuk uji; di HP dipakai org.json framework Android yang asli.)
  Jalankan dengan `./run-tests.sh` (membuat `gen/R.java` sendiri bila
  belum ada).
- Uji live login/status/fallback (`test/TestClient.java` + mock server
  `test/mock_server.py`): mock-nya benar (curl dan Python ke mock yang
  sama berhasil 200); alur HTTP di kode mengikuti kontrak API persis
  (endpoint, header Cookie, JSON). Di sebagian sandbox, koneksi TCP
  dari proses Java diblokir — itu batasan sandbox, bukan bug kode.
- Cek geometri label gauge (Python): semua label muat di dalam tepi
  dalam cincin (jarak terjauh 128 < 140 pada kanvas 360px).

## Belum teruji

- BELUM diuji di HP sungguhan: tampilan gauge lingkaran (aplikasi +
  widget), login asli ke server, update berkala widget 30 menit,
  perilaku setelah reboot, dan fallback URL cadangan. Uji pertama di HP:
  install APK -> buka aplikasi -> isi alamat server + password di
  Pengaturan -> periksa gauge -> pasang widget di layar HP.
  Catatan: render Canvas Android tidak bisa diuji di JVM (method
  android.graphics di android.jar hanya stub yang melempar
  "Stub!"); yang diuji offline hanya logika data + format.

---

## Riwayat versi

### v1.5 — widget fleksibel mengikuti ukuran panel (2026-12-08)

- APK: `C-Kom-Monitor.apk` — 87.187 byte (v1.5, versionCode 6).
- Masalah yang diperbaiki: widget v1.4 sudah bisa ditarik (resizeMode
  horizontal|vertical), tapi gambarnya selalu persegi (gauge 512px,
  dasbor 640px), jadi widget yang ditarik memanjang hanya menampilkan
  bitmap persegi di tengah dengan sisi kosong — terlihat kaku.
  Sejak v1.5 widget membaca ukurannya sendiri lewat
  `AppWidgetManager.getAppWidgetOptions` (MAX_WIDTH/MAX_HEIGHT, dp ->
  px) dan me-render Bitmap persegi panjang yang mengisi panel:
  rasio aspek dijepit ke [0.5, 3.0], sisi panjang maks 1024px, sisi
  pendek min 160px, fallback persegi bila options tidak tersedia.
- `MonitorWidgetProvider.onAppWidgetOptionsChanged` (baru): saat
  pengguna menarik widget, widget langsung render ulang dari cache di
  ukuran baru — tanpa menunggu update 30 menit.
- Tema "Papan Dasbor" adaptif (jumlah kolom dari rasio aspek w/h):
  - Memanjang (aspek >= 1.6): grid 2 baris x 4 kolom = 8 sel —
    baris 1: CPU, RAM, Swap, Jam; baris 2: Root, Home, Xternal,
    Uptime ("Nyala X" + "offline" bila offline). Seperti pita
    "Papan dasbor" sistem di HP.
  - Sedang (aspek >= 1.15): 6 kartu metrik 2 baris x 3 kolom +
    kartu jam lebar penuh di bawah.
  - Persegi/tegak (aspek < 1.15): tata letak LAMA persis (3 baris x
    2 kolom + kartu jam lebar penuh), hanya geometrinya mengikuti
    tinggi kanvas.
  Skala isi kartu mengikuti ukuran sel; sub-label disembunyikan bila
  sel terlalu pendek. Warna, palet, varian gelap/terang, dan latar
  transparan tidak berubah.
- Tema Gauge (Gelap/Terang) adaptif: memanjang (aspek > 1.4) ->
  gauge persegi di KIRI (sisi = tinggi kanvas) + daftar ringkas 6
  metrik di KANAN (titik warna + label + persen + bar tipis; 2 kolom
  x 3 baris bila panel cukup lebar, 1 kolom x 6 baris bila sempit).
  Persegi/tegak -> gauge dipusatkan seperti v1.4.
- Uji offline: 148/148 lolos (93 lama + 55 baru: clampSize, colsFor,
  geometri sel memanjang/sedang/tegak, cellScale/subFits, layout gauge
  memanjang). Kanvas persegi memakai jalur gambar LAMA yang tidak
  diubah, jadi tampilan widget persegi v1.4 tetap sama.
- Tampilan aplikasi TIDAK berubah (3 tema sudah benar). Update menimpa
  v1.4 kemungkinan TIDAK jalan di HP (seperti v1.1) — harus uninstall
  dulu baru install ulang; widget lama di layar utama mungkin perlu
  dihapus dan dipasang ulang supaya memakai tampilan baru.

### v1.4 — widget MENGIKUTI tema aplikasi (2026-12-08)

- Masalah yang diperbaiki: aplikasi sudah memakai tema "Papan Dasbor",
  tapi widget di layar utama masih menampilkan gauge bundar gelap.
  Sejak v1.4 widget me-render Bitmap SESUAI tema yang dipilih di
  Pengaturan (WidgetUpdater membaca `theme` + mode malam sistem):
  - "Gelap (Gauge)" -> gauge bundar gelap transparan (tidak berubah).
  - "Terang (Sebelumnya)" -> gauge bundar TERANG (teks gelap + bayangan
    putih, trek terang, warna sektor palet dasbor; tetap transparan).
  - "Papan Dasbor" -> grid kartu dasbor di Bitmap transparan
    (`DashboardWidgetRenderer`): CPU speedometer, RAM/Swap bar,
    Root/Home/Xternal pie donat, kartu jam/tanggal + uptime; sub-label
    sama seperti aplikasi (beban, "Terpakai X dari Y", "X / Y") —
    cache widget diperluas dengan beban + byte (Prefs KEY_W_* baru).
    Varian gelap/terang kartu OTOMATIS mengikuti mode malam HP.
- Ganti tema di Pengaturan -> widget langsung render ulang dari cache
  (`WidgetUpdater.applyThemeNow`, tanpa ambil data baru). Ganti mode
  gelap sistem -> widget dasbor ikut berubah (receiver
  CONFIGURATION_CHANGED di manifest, render ulang dari cache).
  Update 30 menit, ketuk untuk segarkan, jadwal ulang setelah reboot —
  tidak berubah. Latar widget tetap transparan (Bitmap ARGB_8888).
- Uji offline: 93/93 lolos (68 lama + 25 baru: widgetStyleFor 6
  kombinasi tema x mode malam, detail GaugeData beban+byte, tata letak
  kartu dasbor 640/512).
- Tampilan aplikasi TIDAK berubah (3 tema sudah benar). Update menimpa
  v1.0 TIDAK jalan di HP untuk v1.1 — harus uninstall dulu baru
  install ulang; kemungkinan v1.2-v1.4 juga begitu. Setelah install
  ulang, widget lama di layar utama mungkin perlu dihapus dan dipasang
  ulang supaya memakai tampilan baru.

### v1.3 — tema "Papan Dasbor" + varian gelap/terang otomatis (2026-12-08)

- Tema ketiga "Papan Dasbor" (dipilih di Pengaturan, pilihan ketiga):
  latar terang, grid kartu putih membulat 2 kolom ala widget referensi
  ("Papan dasbor"): tiap kartu satu metrik dengan angka besar + label
  kecil + visual mini — CPU speedometer, RAM bar, Swap bar, Root/Home/
  Xternal pie (donat); kartu jam/tanggal + uptime lebar penuh; di bawahnya
  detail per-inti + beban dan proses teratas CPU/RAM, tombol Segarkan +
  Pengaturan. Disk dicari berdasarkan mount (bukan urutan).
  `MiniVisualView` (mode ARC/BAR/PIE) menggambar visual mini;
  matematikanya (sweep/fraksi) murni dan teruji offline.
- Varian gelap/terang OTOMATIS: tema "Papan Dasbor" mengikuti mode
  gelap/terang HP (Configuration.uiMode & UI_MODE_NIGHT_MASK, bukan
  pilihan manual). HP mode gelap -> layout gelap (latar #121417, kartu
  abu gelap #23272E, teks terang, trek visual gelap); HP mode terang ->
  layout terang seperti widget referensi. Di Pengaturan tetap satu
  pilihan "Papan Dasbor". `ThemePicker` (murni, teruji offline) memilih
  layout dari tema + mode malam; bila mode sistem diganti saat aplikasi
  berjalan, Android me-recreate activity otomatis (tanpa configChanges).
- Widget TIDAK berubah: tetap gauge lingkaran transparan. Dua tema lama
  (Gelap/Gauge dan Terang/Sebelumnya) tetap berfungsi.
- Uji offline: 68/68 lolos (50 lama + 10 visual mini + 8 ThemePicker).
  Catatan: org.json di android.jar ternyata stub di SDK ini — uji memakai
  shim minimal di test/org/json/ (dikompilasi ke test-classes, didahulukan
  di classpath).
- Update menimpa v1.0 TIDAK jalan di HP untuk v1.1 — harus uninstall
  dulu baru install ulang; kemungkinan v1.2/v1.3 juga begitu.

### v1.2 — widget transparan + pilihan tema (2026-12-08)

- Widget TRANSPARAN: gauge di-render ke Bitmap ARGB_8888 tanpa latar
  gelap/bintang; layout widget tanpa background, jadi hanya cincin, segmen,
  label, dan teks tengah yang melayang di atas wallpaper. Teks/label diberi
  bayangan gelap supaya terbaca di wallpaper apa pun. `widget_bg.xml`
  (tidak terpakai) dihapus. Update 30 menit, ketuk untuk segarkan, jadwal
  ulang setelah reboot — tidak berubah.
- Pilihan tema di Pengaturan (RadioGroup "Tema tampilan"):
  "Gelap (Gauge)" = v1.1 (default), "Terang (Sebelumnya)" = layout teks
  v1.0 (latar putih, header hijau, CPU besar, RAM, swap, disk, uptime,
  proses teratas). Pilihan tersimpan di SharedPreferences (`theme`);
  MainActivity memuat layout sesuai tema dan me-recreate saat kembali
  dari Pengaturan bila tema diganti. Data tampil benar di kedua layout
  (helper teks terang di FormatUtil: cpuDetail, ramSummary, swapSummary,
  disksSummary — teruji offline). Widget TIDAK ikut tema.
- Update menimpa v1.0 TIDAK jalan di HP untuk v1.1 — harus uninstall
  dulu baru install ulang; kemungkinan v1.2 juga begitu.

### v1.1 — gauge lingkaran (2026-12-08)

- Gauge lingkaran ala gambar referensi: latar gelap berbintang, cincin
  tebal 6 sektor warna (arc terisi sebanding persen), label persen di
  sekeliling, tanggal + jam + uptime di tengah.
- 6 metrik: CPU (cyan), RAM (lavender), Swap (ungu), Root (hijau),
  Home (oranye), Xternal (biru muda). Disk dicari berdasarkan mount
  (`/`, `/home`, dan disk eksternal), bukan urutan.
- Tengah: tanggal Bahasa Indonesia ("Selasa, 8 Desember"), jam
  HH:MM:SS yang berjalan tiap detik, "Nyala X jam Y mnt".
- `GaugeRenderer` (satu kode gambar untuk aplikasi dan widget),
  `CircularGaugeView` (View aplikasi), `GaugeData` (model 6 nilai).
- Widget me-render gauge yang sama ke Bitmap 512x512 (RGB_565,
  fallback 320px) lalu dipasang ke ImageView; persegi 180dp.
  Jam tengah widget = waktu render terakhir; bila offline tampil
  label "offline" di tengah gauge.
- Aplikasi: gauge di atas, di bawahnya detail inti + load, lalu
  5 proses teratas CPU dan RAM, tombol Segarkan + Pengaturan.
  Tema gelap penuh (latar #0A0E14).
- Tema bisa diganti di Pengaturan: "Gelap (Gauge)", "Terang (Sebelumnya)",
  atau "Papan Dasbor" (grid kartu; otomatis gelap/terang mengikuti mode HP).

### v1.0 — layout teks terang

- Layout teks terang: CPU besar, RAM, swap, disk, uptime, proses
  teratas. Latar putih, header hijau. Widget gauge lingkaran.
