package com.nexus.mobileagent

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class NexusAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally passive in this first build: no taps, typing, or navigation
        // occur without a later, explicit user-requested task execution layer.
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
    }
}
