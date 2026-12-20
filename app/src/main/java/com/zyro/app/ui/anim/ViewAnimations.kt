package com.zyro.app.ui.anim

import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Kumpulan animasi ringan untuk membuat permukaan Neumorphism terasa hidup
 * dan responsif terhadap sentuhan, alih-alih diam/statis.
 */

private const val PRESS_SCALE = 0.95f
private const val PRESS_DURATION = 90L
private const val RELEASE_DURATION = 220L
private const val REVEAL_DURATION = 280L
private const val SELECT_BOUNCE_DURATION = 260L

/**
 * Menambahkan efek "tekan": permukaan menyusut sedikit saat disentuh,
 * lalu memantul kembali (overshoot) saat dilepas. Dipasang lewat
 * setOnTouchListener dan mengembalikan false agar OnClickListener yang
 * sudah ada (dan selector drawable raised/pressed) tetap berjalan normal.
 */
fun View.applyPressScaleAnimation(pressedScale: Float = PRESS_SCALE) {
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.animate().cancel()
                view.animate()
                    .scaleX(pressedScale)
                    .scaleY(pressedScale)
                    .setDuration(PRESS_DURATION)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                view.animate().cancel()
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(RELEASE_DURATION)
                    .setInterpolator(OvershootInterpolator(2.2f))
                    .start()
            }
        }
        false
    }
}

/**
 * Animasi "muncul": elemen memudar masuk sambil bergeser naik tipis.
 * Dipakai saat sebuah panel yang tadinya GONE ditampilkan, agar tidak
 * muncul begitu saja secara kaku.
 */
fun View.revealFadeUp(distanceDp: Float = 16f) {
    val distancePx = distanceDp * resources.displayMetrics.density
    animate().cancel()
    alpha = 0f
    translationY = distancePx
    visibility = View.VISIBLE
    animate()
        .alpha(1f)
        .translationY(0f)
        .setDuration(REVEAL_DURATION)
        .setInterpolator(DecelerateInterpolator())
        .start()
}

/**
 * Animasi "pantul" kecil, dipakai saat sebuah item (mis. ikon navigasi bawah)
 * baru saja terpilih, agar perpindahan tab terasa responsif.
 */
fun View.playSelectBounce() {
    animate().cancel()
    scaleX = 0.8f
    scaleY = 0.8f
    animate()
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(SELECT_BOUNCE_DURATION)
        .setInterpolator(OvershootInterpolator(3f))
        .start()
}
