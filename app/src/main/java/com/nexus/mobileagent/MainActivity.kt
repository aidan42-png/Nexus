package com.nexus.mobileagent

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var conversation: TextView
    private lateinit var command: EditText
    private lateinit var scroll: ScrollView
    private lateinit var localAi: LocalAiEngine
    private val aiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        localAi = LocalAiEngine(NexusPhoneTools(this))
        window.statusBarColor = 0xFF10131B.toInt()
        window.navigationBarColor = 0xFF10131B.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 12)
            setBackgroundColor(0xFF10131B.toInt())
        }
        root.addView(TextView(this).apply {
            text = "OPTIMUS"
            textSize = 32f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
        }, match())
        root.addView(TextView(this).apply {
            text = "QWEN ON-DEVICE AGENT"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(0xFF8FA7C7.toInt())
        }, match())
        status = TextView(this).apply {
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFB9C7D9.toInt())
            setPadding(0, 10, 0, 10)
        }
        root.addView(status, match())
        root.addView(button("ENABLE OPTIMUS WAKE WORD") { enableWakeWord() }, match())
        root.addView(button("DISABLE OPTIMUS WAKE WORD") {
            getSharedPreferences("nexus", MODE_PRIVATE).edit().putBoolean("wake_enabled", false).apply()
            stopService(Intent(this, OptimusWakeService::class.java))
            reply("OPTIMUS wake-word listening disabled.")
        }, match())
        root.addView(button("ENABLE PHONE CONTROL") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, match())
        root.addView(button("DOWNLOAD QWEN3.5-4B  •  2.75 GB") {
            downloadQwenModel()
        }, match())
        root.addView(button("IMPORT A .LITERTLM MODEL") {
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(picker, MODEL_REQUEST)
        }, match())

        conversation = TextView(this).apply {
            text = "OPTIMUS is ready. Download Qwen3.5-4B or import a compatible .litertlm model. Then ask questions or give phone commands.\n\nExamples: open Chrome • read screen • tap Settings • scroll down • type hello • back"
            textSize = 14f
            setTextColor(0xFFE5EAF2.toInt())
            setPadding(14, 16, 14, 16)
            setBackgroundColor(0xFF1B2230.toInt())
        }
        scroll = ScrollView(this).apply { addView(conversation) }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        command = EditText(this).apply {
            hint = "Ask Qwen or tell OPTIMUS what to do…"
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
        actions.addView(button("SEND") { runCommand() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions, match())
        root.addView(button("READ CURRENT SCREEN") {
            reply("Screen contents:\n" + NexusAccessibilityService.readCurrentScreen())
        }, match())
        setContentView(root)
        refreshStatus()
        intent?.getStringExtra("nexus_voice_command")?.takeIf { it.isNotBlank() }?.let { spoken ->
            command.setText(spoken)
            command.postDelayed({ runCommand() }, 500)
        }
        val savedModel = File(filesDir, MODEL_FILE)
        if (savedModel.exists() && savedModel.length() > 1_000_000_000L) loadModel(savedModel)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent?.getStringExtra("nexus_voice_command")?.takeIf { it.isNotBlank() }?.let { spoken ->
            command.setText(spoken)
            command.postDelayed({ runCommand() }, 500)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        val control = if (NexusAccessibilityService.isConnected) "PHONE CONTROL ON" else "PHONE CONTROL OFF"
        val brain = if (localAi.isReady) "QWEN READY" else "QWEN NOT LOADED"
        status.text = "$control  •  $brain"
    }

    private fun enableWakeWord() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), WAKE_PERMISSION_REQUEST)
            return
        }
        getSharedPreferences("nexus", MODE_PRIVATE).edit().putBoolean("wake_enabled", true).apply()
        startWakeService()
    }

    private fun startWakeService() {
        try {
            startForegroundService(Intent(this, OptimusWakeService::class.java))
            reply("OPTIMUS is listening in the background while your screen is on. You can leave this app and use other apps. Say Optimus followed by your command.")
        } catch (error: Exception) {
            reply("Could not start wake-word listening: " + (error.message ?: "Android permission restriction"))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == WAKE_PERMISSION_REQUEST && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            getSharedPreferences("nexus", MODE_PRIVATE).edit().putBoolean("wake_enabled", true).apply()
            startWakeService()
        } else if (requestCode == WAKE_PERMISSION_REQUEST) {
            reply("Microphone permission is required for the Optimus wake word.")
        }
    }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to OPTIMUS")
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, SPEECH_REQUEST)
        } catch (_: Exception) {
            reply("Voice recognition is not available on this device.")
        }
    }

    @Deprecated("Uses Android's system speech recognizer for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        if (requestCode == MODEL_REQUEST) {
            data?.data?.let { importModel(it) }
        } else if (requestCode == SPEECH_REQUEST) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                command.setText(spoken)
                runCommand()
            }
        }
    }

    private fun runCommand() {
        val entered = command.text.toString().trim()
        if (entered.isEmpty()) return
        // Remove the wake word whether it came from the wake listener or the Voice button.
        val raw = entered.replace(Regex("""(?i)^\s*optimus\b[,:;.!?\s-]*"""), "").trim()
        if (raw.isEmpty()) {
            command.setText("")
            reply("OPTIMUS: I'm awake. What would you like me to do?")
            return
        }
        command.setText("")
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(command.windowToken, 0)
        reply("You: $raw")
        val steps = splitMultiStepCommand(raw)
        if (steps.size > 1) { executeMultiStepCommand(steps); return }
        try {
        val text = raw.lowercase(Locale.ROOT)
        when {
            text == "read" || text == "read screen" || text == "read the screen" ||
                text == "what is on my screen" ->
                reply("OPTIMUS: " + NexusAccessibilityService.readCurrentScreen())

            text == "back" || text == "go back" || text == "press back" ->
                reply(actionResult(NexusAccessibilityService.back(), "Back pressed.", "Back failed. Enable phone control."))

            text == "home" || text == "go home" || text == "press home" ->
                reply(actionResult(NexusAccessibilityService.home(), "Home pressed.", "Home failed. Enable phone control."))

            text.startsWith("scroll down") ->
                reply(actionResult(NexusAccessibilityService.scroll(true), "Scrolled down.", "Could not scroll."))

            text.startsWith("scroll up") ->
                reply(actionResult(NexusAccessibilityService.scroll(false), "Scrolled up.", "Could not scroll."))

            text.startsWith("tap ") || text.startsWith("click ") -> {
                val target = raw.substringAfter(' ').trim()
                reply(actionResult(NexusAccessibilityService.clickByText(target),
                    "Tapped $target.", "I couldn't find a visible clickable item named $target."))
            }

            Regex("(?i)^type (.+) into (?:the )?(.+)$").matches(raw) -> {
                val match = Regex("(?i)^type (.+) into (?:the )?(.+)$").matchEntire(raw)!!
                val value = match.groupValues[1].trim().trim('"', '\'')
                val field = match.groupValues[2].trim()
                val ok = value.isNotEmpty() && NexusAccessibilityService.typeTextInto(field, value)
                reply(actionResult(ok, "Entered text into $field.", "I couldn't identify an editable field named $field. Say 'read screen' to see the fields OPTIMUS can access."))
            }

            text.startsWith("type ") || text.startsWith("enter text ") -> {
                val value = if (text.startsWith("type ")) raw.substring(5).trim()
                    else raw.substring("enter text ".length).trim()
                val ok = value.isNotEmpty() && NexusAccessibilityService.typeText(value)
                reply(actionResult(ok, "Entered the text.", "I couldn't find a focused editable text field. Say 'read screen' to inspect available fields. Password fields are blocked."))
            }

            isOpenAppCommand(text) -> {
                val appName = extractAppName(raw)
                val opened = openApp(appName)
                reply(actionResult(opened, "Opening $appName.", "Couldn't find installed app $appName."))
            }

            text.startsWith("search ") -> handleSearchCommand(raw)

            localAi.isReady -> askQwen(raw)
            else -> reply("OPTIMUS: Qwen isn't loaded yet. Tap DOWNLOAD QWEN3.5-4B (2.75 GB), or import a compatible .litertlm model.")
        }
        refreshStatus()
        } catch (error: Throwable) {
            reply("OPTIMUS recovered from a command error: \${error.message ?: error.javaClass.simpleName}. You can try that command again.")
        }
    }

    private fun splitMultiStepCommand(raw: String): List<String> {
        val withoutWakeWord = raw.trim().replace(Regex("""(?i)^\s*optimus\b[,:;.!?\s-]*"""), "").trim()
        val separator = Regex("(?i),\\s*(?:and\\s+)?|\\s+then\\s+|\\s+and\\s+(?=(?:open|launch|start|switch|search|tap|click|scroll|go|press|like|subscribe|type)\\b)")
        return withoutWakeWord.split(separator)
            .map { it.trim().replace(Regex("""(?i)^optimus\b[,:;.!?\s-]*"""), "").trim().trimEnd('.', ' ') }
            .filter { it.isNotBlank() }
    }

    private fun executeMultiStepCommand(steps: List<String>) {
        aiScope.launch {
            reply("OPTIMUS: I understood ${steps.size} actions. Running them in order.")
            for ((index, step) in steps.withIndex()) {
                reply("Step ${index + 1}/${steps.size}: $step")
                val lower = step.lowercase(Locale.ROOT)
                val result = when {
                    lower.startsWith("search ") -> executeSearchCommand(step)
                    isOpenAppCommand(lower) -> {
                        val app = extractAppName(step)
                        if (openApp(app)) { delay(1400); "Opened $app." } else "Stopped: couldn't find installed app $app."
                    }
                    lower == "open the first result" || lower == "open first result" || lower == "tap the first result" || lower == "click the first result" ->
                        if (NexusAccessibilityService.clickFirstResult()) { delay(900); "Opened the first visible result." } else "Stopped: couldn't identify a first result."
                    lower == "like it" || lower == "like the video" || lower == "tap like" ->
                        if (NexusAccessibilityService.clickByText("Like")) "Tapped Like." else "Stopped: couldn't find Like."
                    lower.startsWith("subscribe") ->
                        if (NexusAccessibilityService.clickByText("Subscribe")) "Tapped Subscribe." else "Stopped: couldn't find Subscribe."
                    lower.startsWith("tap ") || lower.startsWith("click ") -> {
                        val target = step.substringAfter(' ').trim()
                        if (NexusAccessibilityService.clickByText(target)) "Tapped $target." else "Stopped: couldn't find $target."
                    }
                    lower.startsWith("scroll down") -> if (NexusAccessibilityService.scroll(true)) "Scrolled down." else "Stopped: scroll failed."
                    lower.startsWith("scroll up") -> if (NexusAccessibilityService.scroll(false)) "Scrolled up." else "Stopped: scroll failed."
                    lower == "back" || lower == "go back" || lower == "press back" -> if (NexusAccessibilityService.back()) "Went back." else "Stopped: Back failed."
                    lower == "home" || lower == "go home" -> if (NexusAccessibilityService.home()) "Went home." else "Stopped: Home failed."
                    Regex("(?i)^type (.+) into (?:the )?(.+)$").matches(step) -> {
                        val match = Regex("(?i)^type (.+) into (?:the )?(.+)$").matchEntire(step)!!
                        val value = match.groupValues[1].trim().trim('"', '\'')
                        val field = match.groupValues[2].trim()
                        if (NexusAccessibilityService.typeTextInto(field, value)) "Entered text into $field."
                        else "Stopped: couldn't find editable field $field."
                    }
                    lower.startsWith("type ") -> if (NexusAccessibilityService.typeText(step.substring(5).trim())) "Entered text." else "Stopped: no focused text field."
                    else -> "Stopped: unsupported action '$step'."
                }
                reply("OPTIMUS: $result")
                if (result.startsWith("Stopped:")) { reply("Remaining actions were not run."); return@launch }
                delay(450)
            }
            reply("OPTIMUS: Finished the action sequence.")
        }
    }

    private suspend fun executeSearchCommand(raw: String): String {
        val inMatch = Regex("^search (.+?) in (.+)$", RegexOption.IGNORE_CASE).matchEntire(raw.trim())
        val forMatch = Regex("^search (.+?) for (.+)$", RegexOption.IGNORE_CASE).matchEntire(raw.trim())
        val simpleForMatch = Regex("^search for (.+)$", RegexOption.IGNORE_CASE).matchEntire(raw.trim())
        val appName: String?
        val query: String
        when {
            inMatch != null -> { query = inMatch.groupValues[1].trim(); appName = inMatch.groupValues[2].trim() }
            forMatch != null -> { appName = forMatch.groupValues[1].trim(); query = forMatch.groupValues[2].trim() }
            simpleForMatch != null -> { appName = null; query = simpleForMatch.groupValues[1].trim() }
            else -> { appName = null; query = raw.trim().removePrefix("search").trim() }
        }
        if (query.isBlank()) return "Stopped: search query is empty."
        if (!NexusAccessibilityService.isConnected) return "Stopped: enable OPTIMUS screen interaction in Accessibility settings."
        if (!appName.isNullOrBlank()) {
            if (!openApp(appName)) return "Stopped: couldn't find installed app $appName."
            delay(1500)
        }
        if (!NexusAccessibilityService.focusSearchField()) return "Stopped: couldn't open the app's search control."
        // Some apps (including YouTube) reveal the text box only after tapping
        // the magnifying-glass button, so inspect the updated screen again.
        delay(650)
        if (!NexusAccessibilityService.focusSearchField()) return "Stopped: search opened, but no editable search box was exposed."
        delay(200)
        if (!NexusAccessibilityService.typeText(query)) return "Stopped: search box opened but I couldn't enter the query."
        delay(250)
        if (!NexusAccessibilityService.submitFocusedText()) return "Stopped: query entered but Android did not submit it."
        delay(1100)
        return "Searched for '$query'."
    }

    private fun handleSearchCommand(raw: String) {
        aiScope.launch { reply("OPTIMUS: " + executeSearchCommand(raw)) }
    }


    private fun askQwen(prompt: String) {
        reply("OPTIMUS / QWEN: ")
        aiScope.launch {
            try {
                localAi.ask(prompt) { chunk ->
                    conversation.append(chunk)
                    scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
                }
            } catch (error: Exception) {
                reply("Qwen error: ${error.message ?: "unknown error"}")
            }
        }
    }

    private fun downloadQwenModel() {
        val target = File(filesDir, MODEL_FILE)
        val partial = File(filesDir, "$MODEL_FILE.part")
        if (target.exists() && target.length() > 1_000_000_000L) {
            loadModel(target)
            return
        }
        if (filesDir.usableSpace < 3_500_000_000L) {
            reply("Not enough free app storage. Qwen3.5-4B needs about 2.75 GB plus working space.")
            return
        }
        reply("Downloading the official LiteRT-converted Qwen3.5-4B model. The file is about 2.75 GB; keep OPTIMUS open and on Wi-Fi.")
        aiScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val url = URL(QWEN_MODEL_URL)
                    val connection = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 30000
                        readTimeout = 120000
                        instanceFollowRedirects = true
                        requestMethod = "GET"
                    }
                    try {
                        val code = connection.responseCode
                        check(code == HttpURLConnection.HTTP_OK) { "Download server returned HTTP $code" }
                        val total = connection.contentLengthLong
                        var copied = 0L
                        var lastReport = 0L
                        connection.inputStream.use { input ->
                            FileOutputStream(partial).use { output ->
                                val buffer = ByteArray(1024 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                    copied += count
                                    if (copied - lastReport >= 100L * 1024L * 1024L) {
                                        lastReport = copied
                                        val percent = if (total > 0) (copied * 100 / total).toInt() else -1
                                        withContext(Dispatchers.Main) {
                                            reply("Qwen download: ${if (percent >= 0) "$percent%" else "${copied / (1024 * 1024)} MB"}")
                                        }
                                    }
                                }
                            }
                        }
                        check(partial.length() > 2_000_000_000L) { "Downloaded file is incomplete (${partial.length()} bytes)." }
                        if (target.exists()) target.delete()
                        check(partial.renameTo(target)) { "Could not finalize model file." }
                    } finally {
                        connection.disconnect()
                    }
                }
                reply("Qwen3.5-4B downloaded. Preparing the model with the compatibility CPU backend…")
                loadModel(target)
            } catch (error: Exception) {
                partial.delete()
                reply("Qwen download failed: ${error.message ?: "unknown error"}. You can retry on Wi-Fi.")
            }
        }
    }

    private fun importModel(uri: Uri) {
        reply("Copying selected model into OPTIMUS storage…")
        aiScope.launch {
            try {
                val target = withContext(Dispatchers.IO) {
                    val file = File(filesDir, MODEL_FILE)
                    contentResolver.openInputStream(uri).use { input ->
                        requireNotNull(input) { "Could not open selected file." }
                        FileOutputStream(file).use { output -> input.copyTo(output) }
                    }
                    file
                }
                loadModel(target)
            } catch (error: Exception) {
                reply("Model import failed: ${error.message ?: "unknown error"}")
            }
        }
    }

    private fun loadModel(file: File) {
        aiScope.launch {
            try {
                reply("Loading Qwen3.5-4B on the CPU compatibility backend. Keep OPTIMUS open…")
                localAi.load(file.absolutePath, cacheDir.absolutePath)
                reply("QWEN3.5-4B IS READY. Your chat model runs locally; no paid API key or cloud AI account is used.")
                refreshStatus()
            } catch (error: Exception) {
                reply("Model load failed: ${error.message ?: "unknown error"}. Check that the model file is valid and your phone has enough free memory.")
                refreshStatus()
            }
        }
    }

    private fun normalizeAppName(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "").removeSuffix("app")

    private fun isOpenAppCommand(text: String): Boolean =
        Regex("(?i)^(?:please\\s+)?(?:open|launch|start|switch to|go to)(?:\\s+up)?\\s+.+$").matches(text.trim())

    private fun extractAppName(raw: String): String =
        raw.trim().replace(Regex("(?i)^(?:please\\s+)?(?:open|launch|start|switch to|go to)(?:\\s+up)?\\s+"), "")
            .trim().removeSuffix(" app").removeSuffix(" application").trim()

    private fun openApp(name: String): Boolean {
        val wanted = normalizeAppName(name)
        if (wanted.isBlank()) return false
        val aliases = when (wanted) {
            "chatgpt", "chatgptopenai", "openai" -> setOf("chatgpt", "openai")
            "googlechrome" -> setOf("chrome", "googlechrome")
            else -> setOf(wanted)
        }
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = packageManager.queryIntentActivities(intent, 0)
            val match = matches.firstOrNull {
                normalizeAppName(it.loadLabel(packageManager).toString()) in aliases
            } ?: matches.firstOrNull {
                val label = normalizeAppName(it.loadLabel(packageManager).toString())
                aliases.any { alias -> label.contains(alias) || alias.contains(label) }
            } ?: return false
            val launch = packageManager.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
            startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) { false }
    }

    private fun actionResult(ok: Boolean, yes: String, no: String) =
        if (ok) "OPTIMUS: $yes" else "OPTIMUS: $no"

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

    override fun onDestroy() {
        aiScope.cancel()
        try { localAi.close() } catch (_: Exception) { }
        super.onDestroy()
    }

    companion object {
        private const val WAKE_PERMISSION_REQUEST = 503
        private const val SPEECH_REQUEST = 501
        private const val MODEL_REQUEST = 502
        private const val MODEL_FILE = "Qwen3.5-4B_mixed_int4.litertlm"
        private const val QWEN_MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3.5-4B/resolve/main/Qwen3.5-4B_mixed_int4.litertlm"
    }
}
