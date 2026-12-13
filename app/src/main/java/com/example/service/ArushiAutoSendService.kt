package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ArushiAutoSendService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        val pending = WhatsAppAutoSendCoordinator.peekArmed() ?: return
        val root = rootInActiveWindow ?: return

        // Safety check: confirm WhatsApp's chat input already holds our pre-filled text
        // before attempting to click Send (never click Send when input is empty = Voice Note button).
        if (!isExpectedTextPresentInInput(root, pkg, pending.expectedMessage)) {
            return
        }

        val sendButton = findWhatsAppSendButton(root, pkg) ?: return
        WhatsAppAutoSendCoordinator.disarm()

        val clicked = clickNodeOrParent(sendButton)
        if (clicked) {
            WhatsAppAutoSendCoordinator.onAutoSent?.invoke(pending.recipient)
        }
    }

    override fun onInterrupt() {
        WhatsAppAutoSendCoordinator.disarm()
    }

    private fun isExpectedTextPresentInInput(
        root: AccessibilityNodeInfo,
        pkg: String,
        expectedText: String
    ): Boolean {
        val expectedPrefix = expectedText.trim().take(12).lowercase()
        if (expectedPrefix.isEmpty()) return false

        val entryNodes = root.findAccessibilityNodeInfosByViewId("$pkg:id/entry").orEmpty()
        for (node in entryNodes) {
            val txt = node.text?.toString()?.trim()?.lowercase().orEmpty()
            if (txt.isNotEmpty() && (txt.contains(expectedPrefix) || expectedText.lowercase().contains(txt))) {
                return true
            }
        }

        // Fallback: check any editable node
        return containsEditableMatchingText(root, expectedPrefix, expectedText.lowercase())
    }

    private fun containsEditableMatchingText(
        node: AccessibilityNodeInfo,
        expectedPrefix: String,
        expectedLower: String
    ): Boolean {
        if (node.isEditable) {
            val txt = node.text?.toString()?.trim()?.lowercase().orEmpty()
            if (txt.isNotEmpty() && (txt.contains(expectedPrefix) || expectedLower.contains(txt))) {
                return true
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (containsEditableMatchingText(child, expectedPrefix, expectedLower)) {
                return true
            }
        }
        return false
    }

    private fun findWhatsAppSendButton(
        root: AccessibilityNodeInfo,
        pkg: String
    ): AccessibilityNodeInfo? {
        val byId = root.findAccessibilityNodeInfosByViewId("$pkg:id/send").orEmpty()
        for (node in byId) {
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            if (!desc.contains("voice") && !desc.contains("record") && node.isVisibleToUser && node.isEnabled) {
                return node
            }
        }
        return findSendByDescription(root)
    }

    private fun findSendByDescription(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
        if ((desc == "send" || desc == "भेजें" || desc == "send message") &&
            node.isVisibleToUser &&
            node.isEnabled
        ) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findSendByDescription(child)
            if (match != null) return match
        }
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 4) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = current.parent
            depth++
        }
        return false
    }
}
