package com.nexus.mobileagent

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var screenText: TextView
    private lateinit var xField: EditText
    private lateinit var yField: EditText
    private lateinit var commandText: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF10131B.toInt())
        }
        val title = TextView(this).apply {
            text = "NEXUS"
            textSize = 34f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "MOBILE AGENT  •  DEVICE CONTROL"
            textSize = 12f
            setTextColor(0xFF8FA7C7.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFE0E6F0.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 16)
        }
        val setup = button("ENABLE ACCESSIBILITY ACCESS") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        val scan = button("READ CURRENT SCREEN") {
            screenText.text = NexusAccessibilityService.readCurrentScreen()
        }
        val appsTitle = section("QUICK LAUNCH")
        val apps = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        apps.addView(button("OPEN BROWSER") {
            val intent = packageManager.getLaunchIntentForPackage("com.android.chrome")
                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            startActivity(intent)
        }, weighted())
        apps.addView(button("SETTINGS") {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }, weighted())

        val controlTitle = section("DEVICE CONTROLS")
        val coords = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        xField = numberField("X coordinate")
        yField = numberField("Y coordinate")
        coords.addView(xField, weighted())
        coords.addView(yField, weighted())
        val tap = button("TAP AT X / Y") {
            val x = xField.text.toString().toFloatOrNull()
            val y = yField.text.toString().toFloatOrNull()
            showResult(if (x != null && y != null && NexusAccessibilityService.tap(x, y))
                "Tap gesture sent." else "Tap failed. Enable NEXUS accessibility and enter valid screen coordinates.")
        }
        val swipe = button("SWIPE UP") {
            showResult(if (NexusAccessibilityService.swipe(540f, 1500f, 540f, 500f))
                "Swipe gesture sent." else "Swipe failed. Enable NEXUS accessibility first.")
        }
        commandText = EditText(this).apply {
            hint = "Text to enter into the focused field"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF8190A5.toInt())
            setSingleLine(false)
            setPadding(12, 10, 12, 10)
        }
        val type = button("TYPE INTO FOCUSED FIELD") {
            val value = commandText.text.toString()
            showResult(if (value.isNotEmpty() && NexusAccessibilityService.typeText(value))
                "Text entered." else "Could not enter text. Tap an editable field in the other app first.")
        }
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        nav.addView(button("BACK") {
            showResult(if (NexusAccessibilityService.back()) "Back action sent." else "Accessibility service unavailable.")
        }, weighted())
        nav.addView(button("HOME") {
            showResult(if (NexusAccessibilityService.home()) "Home action sent." else "Accessibility service unavailable.")
        }, weighted())

        val resultTitle = section("SCREEN CONTENT / ACTION RESULT")
        screenText = TextView(this).apply {
            text = "Ready. Enable accessibility access to use device controls."
            textSize = 13f
            setTextColor(0xFFE0E6F0.toInt())
            setPadding(12, 12, 12, 12)
            setBackgroundColor(0xFF1B2230.toInt())
        }
        val note = TextView(this).apply {
            text = "NEXUS uses Android Accessibility. Actions happen only when you tap a control here. Coordinates are physical screen pixels. Text entry targets the currently focused, non-password field. Review actions before using them; this prototype has no connected AI model."
            textSize = 11f
            setTextColor(0xFF9AA7B8.toInt())
            setPadding(4, 14, 4, 12)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title, match())
            addView(subtitle, match())
            addView(status, match())
            addView(setup, match())
            addView(scan, match())
            addView(appsTitle, match())
            addView(apps, match())
            addView(controlTitle, match())
            addView(coords, match())
            addView(tap, match())
            addView(swipe, match())
            addView(commandText, match())
            addView(type, match())
            addView(nav, match())
            addView(resultTitle, match())
            addView(screenText, match())
            addView(note, match())
        }
        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        status.text = if (NexusAccessibilityService.isConnected)
            "ACCESSIBILITY CONNECTED" else "ACCESSIBILITY NOT ENABLED"
    }

    private fun showResult(message: String) {
        screenText.text = message
    }

    private fun section(label: String) = TextView(this).apply {
        text = label
        textSize = 11f
        setTextColor(0xFF8FA7C7.toInt())
        setPadding(2, 18, 2, 8)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun numberField(hintText: String) = EditText(this).apply {
        hint = hintText
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
        setTextColor(0xFFFFFFFF.toInt())
        setHintTextColor(0xFF8190A5.toInt())
    }

    private fun match() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun weighted() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
}
