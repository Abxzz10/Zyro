/**
 * Proses linking akun WhatsApp user ke aplikasi (scan QR), sekali di awal.
 * Sesi hasil linking disimpan lokal di perangkat (bukan di server).
 * TODO: implementasi dengan @whiskeysockets/baileys (makeWASocket, useMultiFileAuthState
 * diarahkan ke folder penyimpanan lokal app, bukan default path).
 */

async function linkDevice() {
  // TODO: inisialisasi socket Baileys, keluarkan QR ke native untuk ditampilkan di UI
  throw new Error('Belum diimplementasikan');
}

module.exports = { linkDevice };
