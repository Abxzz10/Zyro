package com.zyro.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.zyro.app.R

/**
 * Activity utama: entry point UI untuk fitur Downloader dan Sticker Maker.
 * TODO: setup navigasi antar fitur (downloader, sticker biasa, sound sticker).
 */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
    }
}
