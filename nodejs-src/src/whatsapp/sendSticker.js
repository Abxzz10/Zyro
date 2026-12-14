/**
 * Kirim sound sticker ke akun WhatsApp user sendiri, menggunakan sesi
 * yang sudah ditautkan (lihat link.js). Connect on-demand, lalu disconnect
 * setelah pengiriman selesai — tidak idle/menyala terus (lihat PRD §4.3).
 *
 * TODO: gunakan struktur protobuf field 134 (audioStickerMessage) via Baileys.
 */

async function sendSoundSticker(stickerFile) {
  // TODO: connect ke WhatsApp pakai sesi tersimpan, kirim, lalu disconnect
  throw new Error('Belum diimplementasikan');
}

module.exports = { sendSoundSticker };
