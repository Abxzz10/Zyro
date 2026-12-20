package com.zyro.app.config

import android.content.Context
import org.json.JSONObject

/**
 * Konfigurasi non-sensitif downloader (base URL & endpoint per-platform),
 * dibaca dari assets/config/api_config.json. API key sensitif TIDAK ada di sini -
 * lihat BuildConfig.ARISU_API_KEY (disuntikkan dari gradle.properties).
 */
data class ApiConfig(
    val downloaderBaseUrl: String,
    val tiktokEndpoint: String,
    val youtubeInfoEndpoint: String,
    val youtubeMp3Endpoint: String,
    val youtubeMp4Endpoint: String,
    val youtubeMp4HdEndpoint: String
) {
    companion object {
        private const val CONFIG_PATH = "config/api_config.json"

        fun load(context: Context): ApiConfig {
            val raw = context.assets.open(CONFIG_PATH).bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val downloader = root.getJSONObject("downloader")
            val endpoints = downloader.getJSONObject("endpoints")
            return ApiConfig(
                downloaderBaseUrl = downloader.optString("baseUrl"),
                tiktokEndpoint = endpoints.optString("tiktok"),
                youtubeInfoEndpoint = endpoints.optString("youtubeInfo"),
                youtubeMp3Endpoint = endpoints.optString("youtubeMp3"),
                youtubeMp4Endpoint = endpoints.optString("youtubeMp4"),
                youtubeMp4HdEndpoint = endpoints.optString("youtubeMp4Hd")
            )
        }
    }
}
