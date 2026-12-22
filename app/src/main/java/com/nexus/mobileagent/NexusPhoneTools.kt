package com.nexus.mobileagent

import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import com.nexus.mobileagent.NexusAccessibilityService

/** Narrow, safety-filtered Android actions exposed to Qwen as native function tools. */
class NexusPhoneTools(private val context: Context) : ToolSet {
    @Tool(description = "Read text currently exposed by the active Android screen. Use this to inspect the current screen before acting.")
    fun readScreen(): String = NexusAccessibilityService.readCurrentScreen()

    @Tool(description = "Tap a visible accessible control by its exact or partial visible label. Never use this for purchases, payments, sending messages, deleting data, changing account/security settings, or confirming consequential actions.")
    fun tapVisibleText(
        @ToolParam(description = "Visible label of the safe navigation control to tap") label: String
    ): String {
        val blocked = listOf("buy", "purchase", "pay", "transfer", "send", "delete", "remove",
            "erase", "confirm", "submit", "order", "subscribe", "install", "allow", "accept",
            "sign out", "log out", "revoke", "reset")
        if (blocked.any { label.contains(it, ignoreCase = true) }) {
            return "Blocked for safety. Ask the user to perform or explicitly confirm this action manually."
        }
        val ok = NexusAccessibilityService.clickByText(label)
        return if (ok) "Tapped visible control: $label" else "No visible clickable control matched: $label"
    }

    @Tool(description = "Scroll the current Android screen up or down.")
    fun scrollScreen(
        @ToolParam(description = "Direction must be up or down") direction: String
    ): String {
        val down = when (direction.lowercase()) {
            "down" -> true
            "up" -> false
            else -> return "Invalid direction. Use up or down."
        }
        return if (NexusAccessibilityService.scroll(down)) "Scrolled $direction."
            else "Scroll failed; the active screen may not be scrollable."
    }

    @Tool(description = "Type ordinary non-sensitive text into the currently focused editable field. Password fields are blocked by the accessibility service. Never enter passwords, one-time codes, payment details, or private credentials.")
    fun typeIntoFocusedField(
        @ToolParam(description = "Ordinary text to enter into the already focused field") value: String
    ): String {
        if (value.length > 2000) return "Text too long; limit is 2000 characters."
        val ok = NexusAccessibilityService.typeText(value)
        return if (ok) "Text entered." else "No safe focused editable field was available."
    }

    @Tool(description = "Open an installed Android app by its launcher display name.")
    fun openInstalledApp(
        @ToolParam(description = "Installed app name, for example Chrome or Settings") appName: String
    ): String {
        fun normalize(value: String) = value.lowercase()
            .replace(Regex("[^a-z0-9]"), "").removeSuffix("app")
        val wanted = normalize(appName)
        val aliases = when (wanted) {
            "chatgpt", "chatgptopenai", "openai" -> setOf("chatgpt", "openai")
            "googlechrome" -> setOf("chrome", "googlechrome")
            else -> setOf(wanted)
        }
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val matches = context.packageManager.queryIntentActivities(launcher, 0)
        val match = matches.firstOrNull {
            normalize(it.loadLabel(context.packageManager).toString()) in aliases
        } ?: matches.firstOrNull {
            val label = normalize(it.loadLabel(context.packageManager).toString())
            aliases.any { alias -> label.contains(alias) || alias.contains(label) }
        } ?: return "No installed app matched $appName."
        val launch = context.packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "App cannot be launched."
        return try {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Opened $appName."
        } catch (error: Exception) {
            "Could not open $appName: ${error.message ?: "unknown error"}"
        }
    }

    @Tool(description = "Navigate back one screen in Android. Do not use to confirm or submit a transaction.")
    fun pressBack(): String =
        if (NexusAccessibilityService.back()) "Navigated back." else "Back action unavailable."

    @Tool(description = "Return to the Android home screen.")
    fun goHome(): String =
        if (NexusAccessibilityService.home()) "Returned to home screen." else "Home action unavailable."
}
