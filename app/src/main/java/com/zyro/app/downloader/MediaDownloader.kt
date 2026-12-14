package com.zyro.app.downloader

/**
 * Modul Media Downloader (TikTok, Instagram, dll).
 * Tidak berjalan di background — hanya aktif saat user submit link.
 * TODO: panggil API downloader (konfigurasi endpoint dari assets/config).
 */
class MediaDownloader {
    suspend fun download(url: String): Result<String> {
        // TODO: implementasi pemanggilan API & penyimpanan file lokal
        return Result.failure(NotImplementedError("Belum diimplementasikan"))
    }
}
