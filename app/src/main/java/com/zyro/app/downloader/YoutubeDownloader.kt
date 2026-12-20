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

/** Format unduhan YouTube yang didukung. */
enum class YoutubeFormat(val label: String) {
    MP3("MP3"),
    MP4("MP4"),
    MP4_HD("MP4 HD")
}

/** Info video YouTube (dari endpoint /youtube/info) - dipakai untuk ditampilkan di UI. */
data class YoutubeVideoInfo(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationSeconds: Int,
    val thumbnailUrl: String
)

/** Hasil fetch satu format (dari endpoint /youtube/mp3|mp4|mp4hd), siap diunduh. */
data class YoutubeMediaResult(
    val format: YoutubeFormat,
    val title: String,
    val durationSeconds: Int,
    val mediaUrl: String
)

/**
 * Modul Downloader YouTube (MP3 / MP4 / MP4 HD) via API Arisu.
 * Alurnya 2 tahap:
 *  1. fetchInfo(): ambil metadata (judul, channel, thumbnail) untuk ditampilkan di UI -
 *     endpoint ini TIDAK dipakai di bot WhatsApp penulis, jadi diperlakukan best-effort:
 *     kalau gagal/tidak ketemu, UI tetap lanjut ke pemilihan format tanpa thumbnail/channel.
 *  2. fetchMedia(format): dipanggil setelah user menekan salah satu dari 3 tombol format,
 *     mengembalikan link file (proxyUrl) yang lalu diunduh ke penyimpanan perangkat.
 */
class YoutubeDownloader(private val context: Context) {

    // Dipakai untuk /youtube/info - respons ringan & cepat.
    private val infoClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // Dipakai untuk /youtube/mp3|mp4|mp4hd & unduh file - proses konversi di sisi API
    // bisa cukup lama (lihat --max-time 300 pada contoh curl-nya), terutama mp4hd.
    private val mediaClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .build()

    /** Ambil metadata video (judul, channel, thumbnail, durasi). Best-effort, boleh gagal. */
    suspend fun fetchInfo(youtubeUrl: String): Result<YoutubeVideoInfo> = withContext(Dispatchers.IO) {
        try {
            val config = ApiConfig.load(context)
            val endpoint = buildEndpoint(config.downloaderBaseUrl, config.youtubeInfoEndpoint, youtubeUrl)
            val request = authorizedRequest(endpoint)

            infoClient.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Gagal mengambil info video (${response.code})"))
                }

                val json = JSONObject(bodyString)
                if (!json.optBoolean("success", false)) {
                    val message = json.optString("message").ifBlank { "Info video tidak ditemukan" }
                    return@withContext Result.failure(IOException(message))
                }

                // Respons /youtube/info bersarang dua kali: data.data.{...}
                val outer = json.getJSONObject("data")
                val data = outer.optJSONObject("data") ?: outer

                Result.success(
                    YoutubeVideoInfo(
                        videoId = data.optString("id"),
                        title = data.optString("title").ifBlank { "Video YouTube" },
                        channel = data.optString("channel"),
                        durationSeconds = data.optInt("duration"),
                        thumbnailUrl = data.optString("thumbnail")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Ambil link file untuk satu format terpilih (dipanggil setelah user menekan MP3/MP4/MP4 HD). */
    suspend fun fetchMedia(youtubeUrl: String, format: YoutubeFormat): Result<YoutubeMediaResult> =
        withContext(Dispatchers.IO) {
            try {
                val config = ApiConfig.load(context)
                val path = when (format) {
                    YoutubeFormat.MP3 -> config.youtubeMp3Endpoint
                    YoutubeFormat.MP4 -> config.youtubeMp4Endpoint
                    YoutubeFormat.MP4_HD -> config.youtubeMp4HdEndpoint
                }
                val endpoint = buildEndpoint(config.downloaderBaseUrl, path, youtubeUrl)
                val request = authorizedRequest(endpoint)

                mediaClient.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException("Gagal memproses ${format.label} (${response.code})")
                        )
                    }

                    val json = JSONObject(bodyString)
                    if (!json.optBoolean("success", false)) {
                        val message = json.optString("message")
                            .ifBlank { "Format ${format.label} tidak tersedia untuk video ini" }
                        return@withContext Result.failure(IOException(message))
                    }

                    val data = json.getJSONObject("data")
                    val mediaUrl = data.optString("proxyUrl")
                    if (mediaUrl.isBlank()) {
                        return@withContext Result.failure(IOException("Link file tidak ditemukan pada respons API"))
                    }

                    Result.success(
                        YoutubeMediaResult(
                            format = format,
                            title = data.optString("title").ifBlank { "Video YouTube" },
                            durationSeconds = data.optInt("duration"),
                            mediaUrl = mediaUrl
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Unduh file hasil [fetchMedia] dan simpan ke penyimpanan perangkat:
     * MP3 -> folder Music/Zyro, MP4/MP4 HD -> folder Movies/Zyro.
     * [onProgress] dipanggil di Main thread: 0-100 kalau ukuran file diketahui,
     * atau null kalau tidak (indikator sebaiknya indeterminate).
     */
    suspend fun downloadMedia(
        result: YoutubeMediaResult,
        onProgress: (percent: Int?) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(result.mediaUrl).get().build()

            mediaClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Gagal mengunduh file (${response.code})"))
                }
                val body = response.body
                    ?: return@withContext Result.failure(IOException("Respons file kosong"))

                val isAudio = result.format == YoutubeFormat.MP3
                val fileName = buildFileName(result.title, isAudio)
                val uri = createMediaEntry(fileName, isAudio)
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

                finalizePending(uri, isAudio)
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildEndpoint(baseUrl: String, path: String, youtubeUrl: String): String {
        val encodedUrl = URLEncoder.encode(youtubeUrl, "UTF-8")
        return "$baseUrl$path?url=$encodedUrl"
    }

    private fun authorizedRequest(endpoint: String): Request =
        Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${BuildConfig.ARISU_API_KEY}")
            .get()
            .build()

    private fun buildFileName(title: String, isAudio: Boolean): String {
        val safeTitle = title
            .replace(Regex("[^A-Za-z0-9 _-]"), "")
            .trim()
            .take(60)
            .ifBlank { "youtube_media" }
            .replace(" ", "_")
        val extension = if (isAudio) "mp3" else "mp4"
        return "Zyro_${safeTitle}_${System.currentTimeMillis()}.$extension"
    }

    @Suppress("DEPRECATION")
    private fun createMediaEntry(fileName: String, isAudio: Boolean): Uri? {
        return if (isAudio) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Zyro")
                values.put(MediaStore.Audio.Media.IS_PENDING, 1)
                context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            } else {
                val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Zyro")
                if (!legacyDir.exists()) legacyDir.mkdirs()
                values.put(MediaStore.Audio.Media.DATA, File(legacyDir, fileName).absolutePath)
                context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            }
        } else {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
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
    }

    private fun finalizePending(uri: Uri, isAudio: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                if (isAudio) put(MediaStore.Audio.Media.IS_PENDING, 0)
                else put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            context.contentResolver.update(uri, values, null, null)
        }
    }
}
