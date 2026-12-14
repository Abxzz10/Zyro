package com.zyro.app.sticker

/**
 * Sticker biasa (statis/animasi) — generate WebP 512x512 + tray icon 96x96,
 * lalu dikirim ke WhatsApp via Intent resmi (ENABLE_STICKER_PACK).
 * Murni lokal, tidak perlu koneksi/login WhatsApp.
 */
class StickerMaker {
    fun createStickerPack(sourceImagePaths: List<String>): Result<String> {
        // TODO: konversi ke WebP sesuai spesifikasi WhatsApp
        return Result.failure(NotImplementedError("Belum diimplementasikan"))
    }
}
