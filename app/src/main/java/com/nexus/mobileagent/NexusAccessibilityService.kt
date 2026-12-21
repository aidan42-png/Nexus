package com.nexus.mobileagent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class NexusAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
        isConnected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (activeService === this) activeService = null
        isConnected = activeService != null
        super.onDestroy()
    }

    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long): Boolean {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile var isConnected: Boolean = false
            private set
        @Volatile private var activeService: NexusAccessibilityService? = null

        fun tap(x: Float, y: Float): Boolean =
            activeService?.gesture(x, y, x, y, 80) ?: false

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float): Boolean =
            activeService?.gesture(x1, y1, x2, y2, 450) ?: false

        fun back(): Boolean =
            activeService?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false

        fun home(): Boolean =
            activeService?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false

        fun typeText(value: String): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            fun findFocused(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null) return null
                if (node.isFocused && node.isEditable && !node.isPassword) return node
                for (i in 0 until node.childCount) {
                    val found = findFocused(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = findFocused(root)
            val result = target?.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                android.os.Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
                }
            ) ?: false
            target?.recycle()
            root.recycle()
            return result
        }

        fun readCurrentScreen(): String {
            val service = activeService ?: return "NEXUS accessibility service is not connected."
            val root = service.rootInActiveWindow
                ?: return "No readable active screen. Open an app and try again."
            val lines = mutableListOf<String>()
            var visited = 0
            fun visit(node: AccessibilityNodeInfo?) {
                if (node == null || visited >= 120) return
                visited++
                if (!node.isPassword) {
                    val label = node.text?.toString()?.trim().orEmpty()
                    val description = node.contentDescription?.toString()?.trim().orEmpty()
                    val value = if (label.isNotEmpty()) label else description
                    if (value.isNotEmpty() && lines.size < 70 && value !in lines) lines.add(value.take(240))
                }
                for (i in 0 until node.childCount) {
                    if (visited >= 120) break
                    visit(node.getChild(i))
                }
            }
            visit(root)
            root.recycle()
            return if (lines.isEmpty()) "The current screen did not expose readable text."
            else lines.joinToString("\n")
        }
    }
}
