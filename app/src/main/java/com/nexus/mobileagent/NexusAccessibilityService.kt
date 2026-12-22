package com.nexus.mobileagent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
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
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val description = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration)).build()
        return dispatchGesture(description, null, null)
    }

    companion object {
        @Volatile var isConnected: Boolean = false
            private set
        @Volatile private var activeService: NexusAccessibilityService? = null

        fun tap(x: Float, y: Float): Boolean =
            activeService?.gesture(x, y, x, y, 80) ?: false

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float): Boolean =
            activeService?.gesture(x1, y1, x2, y2, 450) ?: false

        fun scroll(down: Boolean): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null) return null
                if (node.isScrollable) return node
                for (i in 0 until node.childCount) {
                    val found = findScrollable(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = findScrollable(root)
            val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            val result = target?.performAction(action) ?: false
            target?.recycle()
            root.recycle()
            return result || service.gesture(540f, if (down) 1450f else 500f,
                540f, if (down) 500f else 1450f, 450)
        }

        fun clickByText(query: String): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            val targetText = query.trim()
            fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null) return null
                val label = node.text?.toString().orEmpty()
                val description = node.contentDescription?.toString().orEmpty()
                if (node.isVisibleToUser &&
                    (label.equals(targetText, true) || description.equals(targetText, true) ||
                     label.contains(targetText, true) || description.contains(targetText, true))) {
                    if (node.isClickable) return node
                    val parent = node.parent
                    if (parent?.isClickable == true) return parent
                    parent?.recycle()
                }
                for (i in 0 until node.childCount) {
                    val found = find(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = find(root)
            val result = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
            target?.recycle()
            root.recycle()
            return result
        }

        fun clickFirstResult(): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            val excluded = listOf("home", "shorts", "subscriptions", "library", "search", "menu", "back", "like", "share", "settings")
            fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null || !node.isVisibleToUser) return null
                val label = (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim()
                val looksLikeResult = label.length >= 8 &&
                    excluded.none { label.equals(it, true) } &&
                    !node.isPassword
                if (node.isClickable && looksLikeResult) return node
                for (i in 0 until node.childCount) {
                    val found = find(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = find(root)
            val result = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
            target?.recycle()
            root.recycle()
            return result
        }

        fun back(): Boolean =
            activeService?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false

        fun home(): Boolean =
            activeService?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false

        fun focusSearchField(): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            fun findEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null || !node.isVisibleToUser) return null
                if (node.isEditable && !node.isPassword && node.isEnabled) return node
                for (i in 0 until node.childCount) {
                    val found = findEditable(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            fun findSearchButton(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null || !node.isVisibleToUser) return null
                val labels = listOf(
                    node.text?.toString().orEmpty(),
                    node.contentDescription?.toString().orEmpty(),
                    node.hintText?.toString().orEmpty(),
                    node.viewIdResourceName.orEmpty()
                ).joinToString(" ").lowercase()
                val isSearchControl = labels.contains("search") || labels.contains("find")
                if (isSearchControl && node.isEnabled && !node.isEditable) {
                    if (node.isClickable) return node
                    val parent = node.parent
                    if (parent?.isClickable == true) return parent
                    parent?.recycle()
                }
                for (i in 0 until node.childCount) {
                    val found = findSearchButton(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }

            // Apps such as YouTube show a magnifying-glass button first and only
            // create the editable search box after that button is opened.
            val editable = findEditable(root)
            if (editable != null) {
                val clicked = editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                val focused = editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                editable.recycle()
                root.recycle()
                return clicked || focused
            }
            val searchButton = findSearchButton(root)
            val opened = searchButton?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
            searchButton?.recycle()
            root.recycle()
            return opened
        }

        fun submitFocusedText(): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null) return null
                if (node.isFocused && node.isEditable && !node.isPassword) return node
                for (i in 0 until node.childCount) {
                    val found = find(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = find(root)
            val result = target?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                ?: false
            target?.recycle()
            root.recycle()
            return result
        }

        private fun setNodeText(target: AccessibilityNodeInfo?, value: String): Boolean {
            if (target == null || target.isPassword || !target.isEditable || !target.isEnabled) return false
            return target.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
                }
            )
        }

        fun typeText(value: String): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            fun findFocused(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null) return null
                if (node.isVisibleToUser && node.isFocused && node.isEditable && !node.isPassword) return node
                for (i in 0 until node.childCount) {
                    val found = findFocused(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = findFocused(root)
            val result = setNodeText(target, value)
            target?.recycle()
            root.recycle()
            return result
        }

        fun typeTextInto(fieldLabel: String?, value: String): Boolean {
            val service = activeService ?: return false
            val root = service.rootInActiveWindow ?: return false
            val wanted = fieldLabel?.trim()?.lowercase().orEmpty()
            fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null || !node.isVisibleToUser) return null
                if (node.isEditable && !node.isPassword && node.isEnabled) {
                    val labels = listOf(node.text?.toString().orEmpty(), node.hintText?.toString().orEmpty(),
                        node.contentDescription?.toString().orEmpty(), node.viewIdResourceName.orEmpty())
                        .joinToString(" ").lowercase()
                    if (wanted.isEmpty() && node.isFocused) return node
                    if (wanted.isNotEmpty() && labels.contains(wanted)) return node
                }
                for (i in 0 until node.childCount) {
                    val found = find(node.getChild(i))
                    if (found != null) return found
                }
                return null
            }
            val target = find(root)
            val result = setNodeText(target, value)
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
                if (node == null || visited >= 160) return
                visited++
                if (!node.isPassword) {
                    val label = node.text?.toString()?.trim().orEmpty()
                    val description = node.contentDescription?.toString()?.trim().orEmpty()
                    val hint = node.hintText?.toString()?.trim().orEmpty()
                    val value = if (label.isNotEmpty()) label else if (description.isNotEmpty()) description else hint
                    if (value.isNotEmpty() && lines.size < 80 && value !in lines)
                        lines.add((if (node.isEditable) "Text field: " else "") + value.take(240))
                    else if (node.isEditable && lines.size < 80)
                        lines.add("Editable text field" + if (hint.isNotEmpty()) ": $hint" else "")
                }
                for (i in 0 until node.childCount) {
                    if (visited >= 160) break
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
