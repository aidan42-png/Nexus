package com.nexus.mobileagent

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var screenText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 40, 28, 28)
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
            textSize = 15f
            setTextColor(0xFFE0E6F0.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 20)
        }
        val enable = Button(this).apply {
            text = "SET UP PHONE ACCESS"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val scan = Button(this).apply {
            text = "READ CURRENT SCREEN"
            isEnabled = NexusAccessibilityService.isConnected
            setOnClickListener {
                screenText.text = NexusAccessibilityService.readCurrentScreen()
            }
        }
        val resultTitle = TextView(this).apply {
            text = "SCREEN TEXT (READS ONLY WHEN YOU TAP)"
            textSize = 11f
            setTextColor(0xFF8FA7C7.toInt())
            setPadding(0, 22, 0, 8)
        }
        screenText = TextView(this).apply {
            text = "Nothing read yet."
            textSize = 14f
            setTextColor(0xFFE0E6F0.toInt())
            setPadding(12, 12, 12, 12)
            setBackgroundColor(0xFF1B2230.toInt())
        }
        val resultScroll = ScrollView(this).apply {
            addView(screenText)
        }
        val note = TextView(this).apply {
            text = "Prototype only: screen text stays on this device in this build. It is not sent to an AI. Accessibility access can expose on-screen information, so enable it only if you understand and trust this app."
            textSize = 12f
            setTextColor(0xFF9AA7B8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }

        root.addView(title, match())
        root.addView(subtitle, match())
        root.addView(status, match())
        root.addView(enable, match())
        root.addView(scan, match())
        root.addView(resultTitle, match())
        root.addView(resultScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(note, match())
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        val connected = NexusAccessibilityService.isConnected
        status.text = if (connected) {
            "Phone access is enabled. Tap READ CURRENT SCREEN to inspect visible text."
        } else {
            "Phone access is not enabled. You control whether NEXUS receives access."
        }
    }

    private fun match() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
