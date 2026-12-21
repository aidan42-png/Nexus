package com.nexus.mobileagent

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var conversation: TextView
    private lateinit var command: EditText
    private lateinit var scroll: ScrollView
    private val localAi = LocalAiEngine()
    private val aiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF10131B.toInt()
        window.navigationBarColor = 0xFF10131B.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
            setBackgroundColor(0xFF10131B.toInt())
        }
        root.addView(TextView(this).apply {
            text = "NEXUS"
            textSize = 32f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
        }, match())
        root.addView(TextView(this).apply {
            text = "MOBILE AGENT  •  PRIVATE DEVICE COMMANDS"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(0xFF8FA7C7.toInt())
        }, match())
        status = TextView(this).apply {
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFB9C7D9.toInt())
            setPadding(0, 14, 0, 12)
        }
        root.addView(status, match())
        root.addView(button("ENABLE ACCESSIBILITY") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, match())

        conversation = TextView(this).apply {
            text = "NEXUS is ready. Try:\n• Open Chrome\n• Read the screen\n• Tap Settings\n• Scroll down\n• Type hello into the focused field\n• Go back"
            textSize = 14f
            setTextColor(0xFFE5EAF2.toInt())
            setPadding(14, 16, 14, 16)
            setBackgroundColor(0xFF1B2230.toInt())
        }
        scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(conversation)
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        command = EditText(this).apply {
            hint = "Tell NEXUS what to do…"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF8190A5.toInt())
            textSize = 15f
            setSingleLine(false)
            maxLines = 3
            setPadding(12, 12, 12, 12)
        }
        root.addView(command, match())
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(button("VOICE") { listen() }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(button("RUN") { runCommand() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions, match())
        root.addView(button("READ CURRENT SCREEN") {
            reply("Screen contents:\n" + NexusAccessibilityService.readCurrentScreen())
        }, match())
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        status.text = if (NexusAccessibilityService.isConnected)
            "● ACCESSIBILITY CONNECTED" else "○ ACCESSIBILITY NOT ENABLED"
    }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command for NEXUS")
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, SPEECH_REQUEST)
        } catch (_: Exception) {
            reply("Voice recognition is not available on this device.")
        }
    }

    @Deprecated("Uses the system speech recognizer activity for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SPEECH_REQUEST && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                command.setText(spoken)
                runCommand()
            }
        }
    }

    private fun runCommand() {
        val raw = command.text.toString().trim()
        if (raw.isEmpty()) return
        command.setText("")
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(command.windowToken, 0)
        reply("You: $raw")
        val text = raw.lowercase(Locale.ROOT)
        when {
            text == "read" || text == "read screen" || text == "read the screen" ||
                text == "what is on my screen" ->
                reply("NEXUS: " + NexusAccessibilityService.readCurrentScreen())

            text == "back" || text == "go back" || text == "press back" ->
                reply(actionResult(NexusAccessibilityService.back(), "Back pressed.", "Back action failed. Enable accessibility."))

            text == "home" || text == "go home" || text == "press home" ->
                reply(actionResult(NexusAccessibilityService.home(), "Home pressed.", "Home action failed. Enable accessibility."))

            text.startsWith("scroll down") ->
                reply(actionResult(NexusAccessibilityService.scroll(true), "Scrolled down.", "Could not scroll. Enable accessibility."))

            text.startsWith("scroll up") ->
                reply(actionResult(NexusAccessibilityService.scroll(false), "Scrolled up.", "Could not scroll. Enable accessibility."))

            text.startsWith("tap ") || text.startsWith("click ") -> {
                val target = raw.substringAfter(' ').trim()
                val ok = NexusAccessibilityService.clickByText(target)
                reply(actionResult(ok, "Tapped “$target”.", "I couldn't find a visible, clickable item named “$target”."))
            }

            text.startsWith("type ") || text.startsWith("enter text ") -> {
                val value = if (text.startsWith("type ")) raw.substring(5).trim()
                    else raw.substring("enter text ".length).trim()
                val ok = value.isNotEmpty() && NexusAccessibilityService.typeText(value)
                reply(actionResult(ok, "Entered the text.", "Couldn't type. First focus an editable field in the other app. Password fields are blocked."))
            }

            text.startsWith("open ") || text.startsWith("launch ") -> {
                val appName = raw.substringAfter(' ').trim()
                val ok = openApp(appName)
                reply(actionResult(ok, "Opening $appName.", "Couldn't find an installed app named “$appName”."))
            }

            else -> reply("NEXUS: I don't know that command yet. Try: open [app], tap [visible button text], type [text], scroll down/up, read screen, back, or home.")
        }
    }

    private fun openApp(name: String): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val matches = packageManager.queryIntentActivities(intent, 0)
        val match = matches.firstOrNull {
            it.loadLabel(packageManager).toString().equals(name, true)
        } ?: matches.firstOrNull {
            it.loadLabel(packageManager).toString().contains(name, true)
        } ?: return false
        val launch = packageManager.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        return try { startActivity(launch); true } catch (_: Exception) { false }
    }

    private fun actionResult(ok: Boolean, yes: String, no: String) =
        if (ok) "NEXUS: $yes" else "NEXUS: $no"

    private fun reply(message: String) {
        conversation.append("\n\n$message")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun match() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    override fun onDestroy() {\n        localAi.close()\n        aiScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()\n        super.onDestroy()\n    }\n\n    companion object { private const val SPEECH_REQUEST = 501; private const val MODEL_REQUEST = 502 }
}
