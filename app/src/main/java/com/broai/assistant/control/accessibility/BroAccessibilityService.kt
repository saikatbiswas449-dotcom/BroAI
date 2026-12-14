
package com.broai.assistant.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle

class BroAccessibilityService : AccessibilityService() {

    companion object {

        @Volatile
        private var instance: BroAccessibilityService? = null

        fun isConnected(): Boolean {
            return instance != null
        }

        fun getInstance(): BroAccessibilityService? {
            return instance
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(
        event: AccessibilityEvent?
    ) {
        // No automatic screen monitoring.
    }

    override fun onInterrupt() {
        // Stop ongoing accessibility feedback.
    }

    fun goHome(): Boolean {
        return performGlobalAction(
            GLOBAL_ACTION_HOME
        )
    }

    fun goBack(): Boolean {
        return performGlobalAction(
            GLOBAL_ACTION_BACK
        )
    }

    fun openRecentApps(): Boolean {
        return performGlobalAction(
            GLOBAL_ACTION_RECENTS
        )
    }

    fun openNotifications(): Boolean {
        return performGlobalAction(
            GLOBAL_ACTION_NOTIFICATIONS
        )
    }

    fun clickText(text: String): Boolean {

        if (text.isBlank()) return false

        val root = rootInActiveWindow
            ?: return false

        val nodes = root
            .findAccessibilityNodeInfosByText(text)

        for (node in nodes) {

            if (!node.isVisibleToUser) continue

            if (node.isPassword) continue

            val exactMatch =
                node.text?.toString()
                    ?.equals(text, true) == true ||
                node.contentDescription?.toString()
                    ?.equals(text, true) == true

            if (!exactMatch) continue

            var current: AccessibilityNodeInfo? = node

            while (current != null) {

                if (
                    current.isClickable &&
                    current.isEnabled &&
                    !current.isPassword
                ) {

                    return current.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK
                    )
                }

                current = current.parent
            }
        }

        return false
    }

    fun typeText(text: String): Boolean {

        val root = rootInActiveWindow
            ?: return false

        val focused = root.findFocus(
            AccessibilityNodeInfo.FOCUS_INPUT
        ) ?: return false

        if (
            focused.isPassword ||
            !focused.isEditable ||
            !focused.isEnabled
        ) {
            return false
        }

        val arguments = Bundle().apply {

            putCharSequence(
                AccessibilityNodeInfo
                    .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text
            )
        }

        return focused.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            arguments
        )
    }

    fun scrollDown(): Boolean {

        val root = rootInActiveWindow
            ?: return false

        return scrollNode(
            root,
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        )
    }

    fun scrollUp(): Boolean {

        val root = rootInActiveWindow
            ?: return false

        return scrollNode(
            root,
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        )
    }

    private fun scrollNode(
        node: AccessibilityNodeInfo,
        action: Int
    ): Boolean {

        if (
            node.isVisibleToUser &&
            node.isScrollable &&
            node.performAction(action)
        ) {
            return true
        }

        for (i in 0 until node.childCount) {

            val child = node.getChild(i)
                ?: continue

            if (scrollNode(child, action)) {
                return true
            }
        }

        return false
    }

    override fun onDestroy() {

        if (instance === this) {
            instance = null
        }

        super.onDestroy()
    }
}
