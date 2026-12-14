/**
 * Konversi gambar/video + audio menjadi:
 *   - WebP 512x512 dengan EXIF 0x5741 (metadata sticker WhatsApp)
 *   - Ogg/Opus 48kHz mono (audio sticker)
 * Menggunakan ffmpeg (binary ARM terpisah, dipanggil via child_process)
 * dan sharp/jimp untuk pemrosesan gambar.
 *
 * TODO: implementasi pipeline ffmpeg + sharp, validasi kompatibilitas
 * native binding sharp di lingkungan Android (lihat PRD §7 - Risiko).
 */

async function convertToSticker({ imageOrVideoPath, audioPath }) {
  // TODO: jalankan ffmpeg untuk audio/video, sharp/jimp untuk gambar
  throw new Error('Belum diimplementasikan');
}

module.exports = { convertToSticker };
