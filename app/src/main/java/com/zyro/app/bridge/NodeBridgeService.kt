package com.zyro.app.bridge

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Foreground service singkat yang menjalankan runtime Node.js tertanam
 * (nodejs-mobile-android) untuk proses sound sticker:
 *   1. Terima path file (gambar/video + audio) dari native.
 *   2. Teruskan ke Node.js (ffmpeg + sharp/jimp + Baileys).
 *   3. Node.js connect on-demand ke WhatsApp, kirim sticker, lalu disconnect.
 *   4. Kembalikan status ke UI.
 *
 * TODO: integrasi nodejs-mobile-android (startNodeWithArguments) dan channel
 * komunikasi (mis. local socket/IPC) ke nodejs-src/src/index.js.
 */
class NodeBridgeService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // TODO: start foreground notification + start Node.js runtime
        return START_NOT_STICKY
    }
}
