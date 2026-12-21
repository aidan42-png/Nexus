package com.nexus.mobileagent

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class NexusAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen content is read only when the user taps the in-app scan button.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        isConnected = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set

        fun readCurrentScreen(): String {
            val service = activeService ?: return "NEXUS accessibility service is not connected."
            val root = service.rootInActiveWindow
                ?: return "No readable active screen. Open an app and try again."
            val lines = mutableListOf<String>()
            var visited = 0

            fun visit(node: AccessibilityNodeInfo?) {
                if (node == null || visited >= 100) return
                visited++
                if (!node.isPassword) {
                    val label = node.text?.toString()?.trim().orEmpty()
                    val description = node.contentDescription?.toString()?.trim().orEmpty()
                    val value = if (label.isNotEmpty()) label else description
                    if (value.isNotEmpty() && lines.size < 60 && value !in lines) {
                        lines.add(value.take(240))
                    }
                }
                for (i in 0 until node.childCount) {
                    if (visited >= 100) break
                    visit(node.getChild(i))
                }
            }

            visit(root)
            root.recycle()
            return if (lines.isEmpty()) {
                "The current screen did not expose readable text."
            } else {
                lines.joinToString("\n")
            }
        }

        @Volatile
        private var activeService: NexusAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
        isConnected = true
    }

    override fun onDestroy() {
        activeService = null
        isConnected = false
        super.onDestroy()
    }
}
