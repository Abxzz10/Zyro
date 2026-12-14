/**
 * Entry point Node.js yang dijalankan embedded (nodejs-mobile-android).
 * Menerima perintah dari native (Kotlin) via channel/IPC, lalu:
 *   - menautkan akun WhatsApp (linking/QR) — sekali di awal
 *   - memproses sound sticker: konversi media + kirim via Baileys on-demand
 *
 * TODO: implementasi channel komunikasi ke native (lihat NodeBridgeService.kt)
 */

const { linkDevice } = require('./whatsapp/link');
const { sendSoundSticker } = require('./whatsapp/sendSticker');
const { convertToSticker } = require('./media/convert');

// Placeholder command handler — akan digantikan oleh jembatan native-Node.js
async function handleCommand(command) {
  switch (command.type) {
    case 'LINK_DEVICE':
      return linkDevice();
    case 'SEND_SOUND_STICKER':
      // command.payload: { imageOrVideoPath, audioPath }
      const media = await convertToSticker(command.payload);
      return sendSoundSticker(media);
    default:
      throw new Error(`Unknown command: ${command.type}`);
  }
}

module.exports = { handleCommand };
