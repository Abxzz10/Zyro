# PRD: Aplikasi Media Downloader & Sticker Maker (dengan Sound Sticker WhatsApp)

## 1. Ringkasan

Aplikasi Android yang menggabungkan dua fitur utama:
1. **Media Downloader** — mengunduh konten dari platform media sosial (TikTok, Instagram, dll).
2. **Sticker Maker** — membuat sticker WhatsApp, termasuk sticker statis/animasi (via Intent resmi) dan **sound sticker** (via Node.js + Baileys tertanam, karena WhatsApp belum punya API resmi untuk audio sticker pihak ketiga).

Latar belakang: pembuat sebelumnya menjalankan bot WhatsApp (downloader + sticker) di Termux, yang menguras baterai & CPU karena harus jalan 24 jam. Aplikasi ini dirancang agar proses hanya aktif saat dibutuhkan (on-demand), bukan berjalan terus-menerus.

## 2. Tujuan

- Menyediakan fitur downloader & sticker maker dalam satu aplikasi mandiri (tanpa bot WhatsApp 24 jam).
- Meminimalkan konsumsi baterai/CPU dengan proses on-demand.
- Mendukung fitur sound sticker yang belum didukung resmi oleh WhatsApp, dengan risiko yang dipahami dan dimitigasi.

## 3. Target Pengguna

- Pengguna umum yang ingin mengunduh video/gambar dari medsos dan membuat sticker WhatsApp dengan cepat.
- Pengguna yang menginginkan sticker dengan audio (fitur yang jarang tersedia di aplikasi sticker maker mainstream).

## 4. Fitur

### 4.1 Media Downloader
- Input: link dari platform medsos (TikTok, Instagram, dll).
- Proses: memanggil API downloader (API pihak ketiga atau buatan sendiri) saat user submit link.
- Output: file video/gambar tersimpan di penyimpanan lokal, bisa dibagikan langsung.
- Tidak ada proses background yang berjalan di luar permintaan user.

### 4.2 Sticker Maker — Sticker Biasa (Statis & Animasi)
- Input: gambar/GIF dari galeri atau hasil download.
- Proses: generate file WebP (512x512 untuk sticker, 96x96 untuk tray icon) sesuai spesifikasi resmi WhatsApp.
- Output: dikirim ke WhatsApp melalui **Intent resmi** (`ContentProvider` + action `com.whatsapp.intent.action.ENABLE_STICKER_PACK`), sesuai kontrak third-party sticker app WhatsApp.
- Tidak memerlukan koneksi/login WhatsApp apa pun — murni lokal di device.

### 4.3 Sticker Maker — Sound Sticker (Sticker dengan Audio)
- **Latar belakang teknis**: WhatsApp belum menyediakan API resmi untuk third-party sticker dengan audio. Satu-satunya cara yang diketahui adalah dengan mengonstruksi pesan secara langsung melalui protokol WhatsApp Web (multi-device), menggunakan library tidak resmi **Baileys**.
- **Input**: gambar/video pendek + file audio (atau video dengan audio bawaan), diedit/dipilih oleh user di dalam aplikasi.
- **Proses**:
  1. User menautkan akun WhatsApp mereka ke aplikasi (scan QR, mirip WhatsApp Web) — dilakukan sekali di awal (linked device).
  2. Saat user membuat sound sticker, aplikasi native mengirim path file ke **Node.js runtime yang tertanam di dalam aplikasi** (via `nodejs-mobile-android`).
  3. Node.js menjalankan proses konversi (ffmpeg untuk audio/video, sharp/jimp untuk gambar) menghasilkan WebP 512x512 dengan EXIF `0x5741` + file Ogg/Opus 48kHz mono.
  4. Node.js (via Baileys) melakukan koneksi on-demand ke WhatsApp menggunakan sesi yang sudah ditautkan, mengirim sticker menggunakan struktur protobuf field `134` (`audioStickerMessage`).
  5. Setelah pengiriman selesai, koneksi Baileys ditutup (tidak idle/menyala terus).
  6. Status pengiriman dikembalikan ke UI native.
- **Penyimpanan sesi**: kredensial sesi WhatsApp (hasil linking) disimpan **lokal di perangkat pengguna**, tidak dikirim atau disimpan di server manapun.

## 5. Arsitektur Teknis

### 5.1 Komponen Utama
- **Aplikasi Android native** (Kotlin) — UI, penyimpanan file lokal, Intent untuk sticker biasa.
- **Node.js runtime tertanam** (`nodejs-mobile-android`) — menjalankan Baileys, ffmpeg, dan logic konversi sound sticker, sebagai proses background yang tersembunyi dari user (bukan terminal yang bisa diakses/dikonfigurasi).
- **Bridge/Channel komunikasi** — menghubungkan kode native dan Node.js untuk mengirim perintah & menerima status.

### 5.2 Alur Sound Sticker (Diagram Alur)
```
User pilih gambar/video + audio di UI
        -> Native simpan file ke storage lokal
        -> Native kirim path file ke Node.js via channel
        -> Node.js proses (ffmpeg + sharp/jimp)
        -> Node.js (Baileys) connect ke WhatsApp pakai sesi tersimpan
        -> Kirim sound sticker ke akun WhatsApp utama user
        -> Node.js disconnect
        -> Status dikirim balik ke Native -> UI update
```

### 5.3 Dependency Teknis
| Komponen | Keterangan |
|---|---|
| `nodejs-mobile-android` | Runtime Node.js tertanam dalam APK |
| Baileys 7.x | Library WhatsApp Web (multi-device) tidak resmi |
| `ffmpeg` / `ffprobe` | Binary dikompilasi untuk arsitektur ARM Android |
| `sharp` atau `jimp` | Image processing (perlu validasi kompatibilitas native binding di Android) |

## 6. Konfigurasi API & Endpoint

- Aplikasi akan menyimpan konfigurasi API (base URL, endpoint per-platform downloader, dan parameter terkait Baileys/Node.js runtime) dalam satu file konfigurasi terpisah yang diletakkan di `assets/` (bukan hardcoded di kode).
- **Detail API key dan endpoint spesifik (downloader medsos, dll) akan ditentukan/dikirim menyusul oleh pemilik produk** — baik saat fitur terkait mulai dikerjakan, atau setelah fitur tersebut berhasil diuji dan siap diintegrasikan. Dokumen ini tidak memuat nilai API key atau endpoint final.
- API key sensitif sebaiknya tidak disimpan sebagai plain text di file assets (rawan diekstrak dari APK) — pertimbangkan injeksi saat build (misal via `BuildConfig` dari GitHub Secrets) untuk versi production.

## 7. Risiko & Mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Baileys adalah library tidak resmi (reverse-engineered) | Akun WhatsApp user berpotensi diblokir/di-ban | Informasikan risiko secara eksplisit ke user sebelum linking; batasi frekuensi pengiriman otomatis |
| WhatsApp mengubah protokol internal | Fitur sound sticker berhenti berfungsi tiba-tiba | Pisahkan fitur ini sebagai modul independen agar mudah dinonaktifkan/diperbaiki tanpa mengganggu fitur lain |
| Kompatibilitas `sharp`/ffmpeg di lingkungan Android | Proses konversi gagal di beberapa device | Proof-of-concept & testing lebih dulu sebelum pengembangan fitur lengkap; siapkan fallback library |
| Ukuran APK membesar signifikan | Instalasi lebih berat bagi user | Pertimbangkan modularisasi (download komponen Node.js saat fitur sound sticker pertama kali dipakai, bukan dibundel semua di awal) |
| Battery optimization/Doze mode Android | Proses Node.js tidak terpanggil saat dibutuhkan | Gunakan mekanisme foreground service singkat saat proses berlangsung |

## 8. Tahapan Pengembangan

1. **Proof-of-concept**: validasi `nodejs-mobile-android` + Baileys bisa connect & mengirim sound sticker dari Android.
2. Validasi `ffmpeg` dan `sharp`/`jimp` berjalan dalam lingkungan tersebut.
3. Bangun UI & logic fitur downloader (independen dari Node.js/Baileys).
4. Bangun UI & logic sticker maker biasa (via Intent, tanpa audio).
5. Integrasikan fitur sound sticker (Node.js + Baileys) setelah proof-of-concept stabil.
6. Setup CI/CD build APK otomatis melalui GitHub Actions.

## 9. Di Luar Cakupan (Out of Scope)

- Dukungan platform selain Android (iOS tidak direncanakan di versi awal).
- Sinkronisasi sticker pack antar-device.
- Fitur edit audio/video tingkat lanjut (hanya trimming/crop dasar).

## 10. Metrik Keberhasilan

- Fitur downloader berhasil mengunduh dari platform yang ditargetkan dengan tingkat keberhasilan tinggi.
- Sticker biasa berhasil ditambahkan ke WhatsApp via Intent tanpa error.
- Sound sticker berhasil terkirim ke WhatsApp dengan audio yang terdengar (tervalidasi di beberapa device Android).
- Tidak ada laporan akun user ter-ban dalam penggunaan wajar (perlu dipantau pasca-rilis).
