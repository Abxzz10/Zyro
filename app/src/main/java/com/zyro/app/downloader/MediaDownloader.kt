package com.zyro.app.downloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.zyro.app.BuildConfig
import com.zyro.app.config.ApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Info + link video TikTok hasil fetch dari API downloader (Arisu).
 */
data class TikTokVideoInfo(
    val title: String,
    val author: String,
    val durationSeconds: Int,
    val thumbnailUrl: String,
    val videoUrl: String,
    val views: Long,
    val likes: Long,
    val comments: Long,
    val shares: Long
)

/**
 * Modul Media Downloader (TikTok, Instagram, dll).
 * Tidak berjalan di background - hanya aktif saat user submit link.
 * Memanggil API downloader (base URL/endpoint dari assets/config, API key dari BuildConfig),
 * lalu menyimpan file hasil unduhan ke penyimpanan lokal (folder Movies/Zyro).
 */
class MediaDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Ambil info + link video TikTok dari API Arisu, belum mengunduh file. */
    suspend fun fetchTikTokInfo(tiktokUrl: String): Result<TikTokVideoInfo> = withContext(Dispatchers.IO) {
        try {
            val config = ApiConfig.load(context)
            val encodedUrl = URLEncoder.encode(tiktokUrl, "UTF-8")
            val endpoint = "${config.downloaderBaseUrl}${config.tiktokEndpoint}?url=$encodedUrl"

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer ${BuildConfig.ARISU_API_KEY}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Gagal mengambil info video (${response.code})"))
                }

                val json = JSONObject(bodyString)
                if (!json.optBoolean("success", false)) {
                    val message = json.optString("message").ifBlank { "Link TikTok tidak valid atau tidak didukung" }
                    return@withContext Result.failure(IOException(message))
                }

                val data = json.getJSONObject("data")
                val videoUrl = data.optString("videoHDUrl").ifBlank { data.optString("videoUrl") }
                if (videoUrl.isBlank()) {
                    return@withContext Result.failure(IOException("Video tidak ditemukan pada respons API"))
                }

                Result.success(
                    TikTokVideoInfo(
                        title = data.optString("title").ifBlank { "TikTok Video" },
                        author = data.optString("author"),
                        durationSeconds = data.optInt("duration"),
                        thumbnailUrl = data.optString("thumbnail"),
                        videoUrl = videoUrl,
                        views = data.optLong("views"),
                        likes = data.optLong("likes"),
                        comments = data.optLong("comments"),
                        shares = data.optLong("shares")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Unduh file video TikTok dan simpan ke penyimpanan perangkat (Movies/Zyro).
     * [onProgress] dipanggil di Main thread: nilai 0-100 untuk persentase (saat ukuran file
     * diketahui dari header Content-Length), atau null jika ukurannya tidak diketahui
     * (indikator sebaiknya ditampilkan sebagai indeterminate).
     */
    suspend fun downloadVideo(
        info: TikTokVideoInfo,
        onProgress: (percent: Int?) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(info.videoUrl).get().build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Gagal mengunduh video (${response.code})"))
                }
                val body = response.body
                    ?: return@withContext Result.failure(IOException("Respons video kosong"))

                val fileName = buildFileName(info.title)
                val uri = createVideoEntry(fileName)
                    ?: return@withContext Result.failure(IOException("Gagal membuat file di penyimpanan perangkat"))

                val output = context.contentResolver.openOutputStream(uri)
                    ?: return@withContext Result.failure(IOException("Gagal menulis file di penyimpanan perangkat"))

                val contentLength = body.contentLength()
                withContext(Dispatchers.Main) { onProgress(if (contentLength > 0) 0 else null) }

                var bytesRead = 0L
                var lastPercent = 0
                val buffer = ByteArray(8 * 1024)

                output.use { out ->
                    body.byteStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            bytesRead += read

                            if (contentLength > 0) {
                                val percent = ((bytesRead * 100) / contentLength).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    withContext(Dispatchers.Main) { onProgress(percent) }
                                }
                            }
                        }
                    }
                }

                finalizePending(uri)
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildFileName(title: String): String {
        val safeTitle = title
            .replace(Regex("[^A-Za-z0-9 _-]"), "")
            .trim()
            .take(60)
            .ifBlank { "tiktok_video" }
            .replace(" ", "_")
        return "Zyro_${safeTitle}_${System.currentTimeMillis()}.mp4"
    }

    @Suppress("DEPRECATION")
    private fun createVideoEntry(fileName: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Zyro")
            values.put(MediaStore.Video.Media.IS_PENDING, 1)
            context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        } else {
            val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Zyro")
            if (!legacyDir.exists()) legacyDir.mkdirs()
            values.put(MediaStore.Video.Media.DATA, File(legacyDir, fileName).absolutePath)
            context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        }
    }

    private fun finalizePending(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            context.contentResolver.update(uri, values, null, null)
        }
    }
}
