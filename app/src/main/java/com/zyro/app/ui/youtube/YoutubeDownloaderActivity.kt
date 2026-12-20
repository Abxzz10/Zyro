package com.zyro.app.ui.youtube

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import com.zyro.app.R
import com.zyro.app.databinding.ActivityYoutubeDownloaderBinding
import com.zyro.app.downloader.YoutubeDownloader
import com.zyro.app.downloader.YoutubeFormat
import com.zyro.app.downloader.YoutubeMediaResult
import com.zyro.app.ui.anim.applyPressScaleAnimation
import com.zyro.app.ui.anim.revealFadeUp
import kotlinx.coroutines.launch

/**
 * Halaman fitur Downloader YouTube.
 * Alur: user tempel link -> tekan "Download" -> tampil thumbnail + info video
 * (judul/channel/durasi) beserta 3 pilihan format (MP3 / MP4 / MP4 HD)
 * -> user pilih salah satu -> file diproses lalu diunduh & disimpan ke perangkat
 * (MP3 -> Music/Zyro, MP4 & MP4 HD -> Movies/Zyro).
 *
 * Endpoint /youtube/info (judul, channel, thumbnail) diperlakukan best-effort:
 * kalau gagal, halaman tetap lanjut ke pemilihan format dengan info seadanya,
 * karena endpoint ini pun tidak dipakai di bot WhatsApp penulis.
 */
class YoutubeDownloaderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityYoutubeDownloaderBinding
    private lateinit var youtubeDownloader: YoutubeDownloader

    private var currentLink: String = ""
    private var pendingDownloadResult: YoutubeMediaResult? = null

    private val requestStoragePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val result = pendingDownloadResult
            pendingDownloadResult = null
            if (granted && result != null) {
                startDownload(result)
            } else {
                Toast.makeText(this, getString(R.string.storage_permission_needed), Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityYoutubeDownloaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        youtubeDownloader = YoutubeDownloader(applicationContext)

        binding.btnBack.applyPressScaleAnimation()
        binding.btnFetchInfo.applyPressScaleAnimation()
        binding.btnMp3.applyPressScaleAnimation()
        binding.btnMp4.applyPressScaleAnimation()
        binding.btnMp4Hd.applyPressScaleAnimation()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnFetchInfo.setOnClickListener { onFetchInfoClicked() }
        binding.btnMp3.setOnClickListener { onFormatClicked(YoutubeFormat.MP3) }
        binding.btnMp4.setOnClickListener { onFormatClicked(YoutubeFormat.MP4) }
        binding.btnMp4Hd.setOnClickListener { onFormatClicked(YoutubeFormat.MP4_HD) }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
    }

    private fun onFetchInfoClicked() {
        val link = binding.etYoutubeLink.text?.toString()?.trim().orEmpty()
        if (link.isEmpty() || !link.contains("youtu", ignoreCase = true)) {
            binding.tilLink.error = getString(R.string.youtube_link_error)
            return
        }
        binding.tilLink.error = null
        hideKeyboard()
        currentLink = link

        binding.resultContainer.visibility = View.GONE
        binding.tvError.visibility = View.GONE
        binding.progressFetch.visibility = View.VISIBLE
        binding.btnFetchInfo.isEnabled = false

        lifecycleScope.launch {
            val result = youtubeDownloader.fetchInfo(link)
            binding.progressFetch.visibility = View.GONE
            binding.btnFetchInfo.isEnabled = true

            result.onSuccess { info ->
                binding.ivThumbnail.load(info.thumbnailUrl) {
                    crossfade(true)
                }
                binding.tvVideoTitle.text = info.title
                binding.tvChannel.text = info.channel.ifBlank { null }
                binding.tvChannel.visibility = if (info.channel.isBlank()) View.GONE else View.VISIBLE
                binding.tvStats.text = "⏱ ${formatDuration(info.durationSeconds)}"
                binding.tvStats.visibility = if (info.durationSeconds > 0) View.VISIBLE else View.GONE
                showFormatChoices()
            }.onFailure {
                // Info metadata gagal (best-effort) - tetap lanjut ke pemilihan format,
                // link divalidasi lebih lanjut saat salah satu format dipilih.
                binding.ivThumbnail.setImageDrawable(null)
                binding.tvVideoTitle.text = getString(R.string.youtube_downloader_title)
                binding.tvChannel.visibility = View.GONE
                binding.tvStats.visibility = View.GONE
                showFormatChoices()
            }
        }
    }

    private fun showFormatChoices() {
        binding.tvFormatStatus.visibility = View.GONE
        binding.downloadProgressGroup.visibility = View.GONE
        setFormatButtonsEnabled(true)
        binding.resultContainer.revealFadeUp()
    }

    private fun onFormatClicked(format: YoutubeFormat) {
        if (currentLink.isBlank()) return

        setFormatButtonsEnabled(false)
        binding.tvFormatStatus.text = getString(R.string.youtube_processing_format, format.label)
        binding.tvFormatStatus.visibility = View.VISIBLE

        lifecycleScope.launch {
            val result = youtubeDownloader.fetchMedia(currentLink, format)
            result.onSuccess { media ->
                val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(this@YoutubeDownloaderActivity, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                    PackageManager.PERMISSION_GRANTED

                if (needsLegacyPermission) {
                    pendingDownloadResult = media
                    binding.tvFormatStatus.visibility = View.GONE
                    setFormatButtonsEnabled(true)
                    requestStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    startDownload(media)
                }
            }.onFailure { e ->
                binding.tvFormatStatus.visibility = View.GONE
                setFormatButtonsEnabled(true)
                binding.tvError.text = e.message ?: getString(R.string.youtube_link_error)
                binding.tvError.revealFadeUp(8f)
            }
        }
    }

    private fun startDownload(media: YoutubeMediaResult) {
        setFormatButtonsEnabled(false)
        binding.tvFormatStatus.text = getString(R.string.youtube_processing_format, media.format.label)
        binding.tvFormatStatus.visibility = View.VISIBLE
        binding.downloadProgressGroup.visibility = View.VISIBLE
        binding.progressDownload.isIndeterminate = true
        binding.progressDownload.progress = 0
        binding.tvDownloadPercent.text = getString(R.string.btn_downloading)

        lifecycleScope.launch {
            val result = youtubeDownloader.downloadMedia(media) { percent ->
                if (percent == null) {
                    binding.progressDownload.isIndeterminate = true
                    binding.tvDownloadPercent.text = getString(R.string.btn_downloading)
                } else {
                    binding.progressDownload.isIndeterminate = false
                    binding.progressDownload.progress = percent
                    binding.tvDownloadPercent.text = "$percent%"
                }
            }
            binding.downloadProgressGroup.visibility = View.GONE
            binding.tvFormatStatus.visibility = View.GONE
            setFormatButtonsEnabled(true)

            result.onSuccess {
                val successMessage = if (media.format == YoutubeFormat.MP3) {
                    R.string.youtube_download_success_audio
                } else {
                    R.string.youtube_download_success_video
                }
                Toast.makeText(this@YoutubeDownloaderActivity, getString(successMessage), Toast.LENGTH_LONG).show()
            }.onFailure { e ->
                Toast.makeText(
                    this@YoutubeDownloaderActivity,
                    e.message ?: getString(R.string.youtube_link_error),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun setFormatButtonsEnabled(enabled: Boolean) {
        binding.btnMp3.isEnabled = enabled
        binding.btnMp4.isEnabled = enabled
        binding.btnMp4Hd.isEnabled = enabled
    }

    private fun formatDuration(totalSeconds: Int): String {
        if (totalSeconds <= 0) return "-"
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format("%d:%02d", minutes, seconds)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(currentFocus?.windowToken, 0)
    }
}
