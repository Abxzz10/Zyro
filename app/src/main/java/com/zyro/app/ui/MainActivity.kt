package com.zyro.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.zyro.app.R
import com.zyro.app.ui.anim.playSelectBounce
import com.zyro.app.ui.home.HomeFragment

/**
 * Activity utama: host BottomNavigationView dan fragment-fragment fitur.
 * Untuk sekarang hanya ada satu tab: Beranda.
 */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, HomeFragment())
                .commit()
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_beranda -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.fragmentContainer, HomeFragment())
                        .commit()
                    bottomNav.findViewById<android.view.View>(item.itemId)?.playSelectBounce()
                    true
                }
                else -> false
            }
        }
    }
}
