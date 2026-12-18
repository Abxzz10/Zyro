# Zyro

Aplikasi Android: Media Downloader + Sticker Maker WhatsApp (termasuk sound sticker via Node.js + Baileys tertanam).

Lihat PRD lengkap di `docs/PRD.md`.

## Struktur Project

```
zyro/
├── app/                                  # Modul Android (Kotlin)
│   ├── src/main/java/com/zyro/app/
│   │   ├── ZyroApplication.kt
│   │   ├── ui/              # Activity & UI
│   │   ├── downloader/      # Media Downloader (TikTok, Instagram, dll)
│   │   ├── sticker/         # Sticker biasa via Intent resmi WhatsApp
│   │   └── bridge/          # Jembatan native <-> Node.js (sound sticker)
│   ├── src/main/assets/
│   │   ├── config/           # Konfigurasi API (endpoint, dll) - non-sensitif
│   │   └── nodejs-project/   # Hasil build nodejs-src/ dibundel di sini
│   └── src/main/jniLibs/     # Binary ffmpeg/ffprobe per-arsitektur ARM
├── nodejs-src/                # Source Node.js (Baileys + konversi media)
│   └── src/
│       ├── whatsapp/          # Linking device & pengiriman sound sticker
│       └── media/             # Konversi gambar/video/audio -> WebP+Opus
├── .github/workflows/         # CI/CD build APK otomatis
└── docs/PRD.md
```

## Status

Skeleton sudah bisa di-build (debug APK, UI kosong) via GitHub Actions. Fitur downloader, sticker, dan sound sticker masih kosong (`TODO`).

### Catatan build
- `gradle-wrapper.jar` **belum** ada di repo ini (perlu akses internet untuk digenerate). Untuk build lokal, jalankan `gradle wrapper` sekali di root project (butuh Gradle terinstal di mesin), lalu commit hasilnya.
- Workflow CI (`.github/workflows/build.yml`) untuk sementara memakai Gradle yang diinstal langsung oleh `gradle/actions/setup-gradle`, bukan `./gradlew`, supaya tidak butuh wrapper jar dulu.
- Dependency `nodejs-mobile-android` (untuk sound sticker) masih di-comment — build APK dasar tidak butuh ini.
