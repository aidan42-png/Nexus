package com.nexus.mobileagent

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 48, 32, 48)
            setBackgroundColor(0xFF10131B.toInt())
        }
        val title = TextView(this).apply {
            text = "NEXUS"
            textSize = 34f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "MOBILE AGENT  •  EARLY ACCESS"
            textSize = 12f
            setTextColor(0xFF8FA7C7.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Phone interaction is not enabled. You control when NEXUS receives access."
            textSize = 15f
            setTextColor(0xFFE0E6F0.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 36, 0, 28)
        }
        val enable = Button(this).apply {
            text = "SET UP PHONE ACCESS"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val note = TextView(this).apply {
            text = "NEXUS is an early prototype. No AI provider is connected yet. Never enable accessibility access for an app you do not trust."
            textSize = 12f
            setTextColor(0xFF9AA7B8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }
        root.addView(title, match())
        root.addView(subtitle, match())
        root.addView(status, match())
        root.addView(enable, match())
        root.addView(note, match())
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) {
            status.text = if (NexusAccessibilityService.isConnected) {
                "Phone access is enabled. NEXUS is waiting for your instructions."
            } else {
                "Phone interaction is not enabled. You control when NEXUS receives access."
            }
        }
    }

    private fun match() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
