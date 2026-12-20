package com.zyro.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import com.zyro.app.R
import com.zyro.app.ui.anim.applyPressScaleAnimation
import com.zyro.app.ui.tiktok.TikTokDownloaderActivity
import com.zyro.app.ui.youtube.YoutubeDownloaderActivity

/**
 * Halaman Beranda: header "Zyro" + daftar kartu fitur.
 * Untuk sekarang ada dua kartu: Downloader TikTok & Downloader YouTube.
 */
class HomeFragment : Fragment(R.layout.fragment_home) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val cardTiktokDownloader = view.findViewById<MaterialCardView>(R.id.cardTiktokDownloader)
        cardTiktokDownloader.applyPressScaleAnimation()
        cardTiktokDownloader.setOnClickListener {
            startActivity(Intent(requireContext(), TikTokDownloaderActivity::class.java))
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }

        val cardYoutubeDownloader = view.findViewById<MaterialCardView>(R.id.cardYoutubeDownloader)
        cardYoutubeDownloader.applyPressScaleAnimation()
        cardYoutubeDownloader.setOnClickListener {
            startActivity(Intent(requireContext(), YoutubeDownloaderActivity::class.java))
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }
    }
}
