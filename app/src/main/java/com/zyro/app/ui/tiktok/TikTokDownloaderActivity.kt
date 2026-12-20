package com.zyro.app.ui.tiktok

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
import com.zyro.app.databinding.ActivityTiktokDownloaderBinding
import com.zyro.app.downloader.MediaDownloader
import com.zyro.app.downloader.TikTokVideoInfo
import com.zyro.app.ui.anim.applyPressScaleAnimation
import com.zyro.app.ui.anim.revealFadeUp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/**
 * Halaman fitur Downloader TikTok.
 * Alur: user tempel link -> tekan "Download" -> tampil thumbnail + info video
 * -> tekan "Download Video" -> video diunduh & tersimpan ke Movies/Zyro di perangkat.
 */
class TikTokDownloaderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTiktokDownloaderBinding
    private lateinit var mediaDownloader: MediaDownloader

    private var currentInfo: TikTokVideoInfo? = null
    private var pendingDownloadInfo: TikTokVideoInfo? = null

    private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale("in", "ID"))

    private val requestStoragePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val info = pendingDownloadInfo
            pendingDownloadInfo = null
            if (granted && info != null) {
                startDownload(info)
            } else {
                Toast.makeText(this, getString(R.string.storage_permission_needed), Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTiktokDownloaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        mediaDownloader = MediaDownloader(applicationContext)

        binding.btnBack.applyPressScaleAnimation()
        binding.btnFetchInfo.applyPressScaleAnimation()
        binding.btnDownloadVideo.applyPressScaleAnimation()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnFetchInfo.setOnClickListener { onFetchInfoClicked() }
        binding.btnDownloadVideo.setOnClickListener { onDownloadVideoClicked() }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
    }

    private fun onFetchInfoClicked() {
        val link = binding.etTiktokLink.text?.toString()?.trim().orEmpty()
        if (link.isEmpty() || !link.contains("tiktok", ignoreCase = true)) {
            binding.tilLink.error = getString(R.string.tiktok_link_error)
            return
        }
        binding.tilLink.error = null
        hideKeyboard()

        binding.resultContainer.visibility = View.GONE
        binding.tvError.visibility = View.GONE
        binding.progressFetch.visibility = View.VISIBLE
        binding.btnFetchInfo.isEnabled = false

        lifecycleScope.launch {
            val result = mediaDownloader.fetchTikTokInfo(link)
            binding.progressFetch.visibility = View.GONE
            binding.btnFetchInfo.isEnabled = true

            result.onSuccess { info ->
                currentInfo = info
                showInfo(info)
            }.onFailure { e ->
                binding.tvError.text = e.message ?: getString(R.string.tiktok_link_error)
                binding.tvError.revealFadeUp(8f)
            }
        }
    }

    private fun showInfo(info: TikTokVideoInfo) {
        binding.ivThumbnail.load(info.thumbnailUrl) {
            crossfade(true)
        }
        binding.tvVideoTitle.text = info.title
        binding.tvAuthor.text = "@${info.author}"
        binding.tvStats.text = buildString {
            append("⏱ ${info.durationSeconds}d")
            append("   👁 ${numberFormat.format(info.views)}")
            append("   ❤ ${numberFormat.format(info.likes)}")
            append("   💬 ${numberFormat.format(info.comments)}")
            append("   🔁 ${numberFormat.format(info.shares)}")
        }
        binding.resultContainer.revealFadeUp()
    }

    private fun onDownloadVideoClicked() {
        val info = currentInfo ?: return
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

        if (needsLegacyPermission) {
            pendingDownloadInfo = info
            requestStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        startDownload(info)
    }

    private fun startDownload(info: TikTokVideoInfo) {
        binding.btnDownloadVideo.isEnabled = false
        binding.btnDownloadVideo.text = getString(R.string.btn_downloading)
        binding.downloadProgressGroup.visibility = View.VISIBLE
        binding.progressDownload.isIndeterminate = true
        binding.progressDownload.progress = 0
        binding.tvDownloadPercent.text = getString(R.string.btn_downloading)

        lifecycleScope.launch {
            val result = mediaDownloader.downloadVideo(info) { percent ->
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
            binding.btnDownloadVideo.isEnabled = true
            binding.btnDownloadVideo.text = getString(R.string.btn_download_video)

            result.onSuccess {
                Toast.makeText(
                    this@TikTokDownloaderActivity,
                    getString(R.string.tiktok_download_success),
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { e ->
                Toast.makeText(
                    this@TikTokDownloaderActivity,
                    e.message ?: getString(R.string.tiktok_link_error),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(currentFocus?.windowToken, 0)
    }
}
