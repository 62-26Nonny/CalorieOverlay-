package com.calorieoverlay

import android.accessibilityservice.AccessibilityService
import android.graphics.RectF
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class CalorieAccessibilityService : AccessibilityService() {

    companion object {
        var instance: CalorieAccessibilityService? = null

        fun isServiceEnabled(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // We don't need to handle events proactively
    }

    override fun onInterrupt() {}

    /**
     * Collects all text nodes from the current window that intersect with the given screen rect.
     * Returns a combined string of all matching text.
     */
    fun getTextInRect(screenRect: RectF): String {
        val rootNode = rootInActiveWindow ?: return ""
        val texts = mutableListOf<String>()
        collectTextInRect(rootNode, screenRect, texts)
        rootNode.recycle()
        return texts.joinToString(" ")
    }

    private fun collectTextInRect(
        node: AccessibilityNodeInfo?,
        rect: RectF,
        texts: MutableList<String>
    ) {
        node ?: return

        val nodeBounds = android.graphics.Rect()
        node.getBoundsInScreen(nodeBounds)
        val nodeRectF = RectF(nodeBounds)

        // Check if this node's bounds intersect with selection rect
        if (RectF.intersects(nodeRectF, rect)) {
            val text = node.text?.toString()
            val contentDesc = node.contentDescription?.toString()

            if (!text.isNullOrBlank()) {
                texts.add(text.trim())
            } else if (!contentDesc.isNullOrBlank()) {
                texts.add(contentDesc.trim())
            }

            // Recurse into children
            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                collectTextInRect(child, rect, texts)
                child?.recycle()
            }
        }
    }
}
