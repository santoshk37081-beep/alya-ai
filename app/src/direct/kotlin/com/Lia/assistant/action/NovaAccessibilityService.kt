package com.Lia.assistant.action

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import android.view.Display
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class NovaAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile
        var instance: NovaAccessibilityService? = null

        private val AD_MARKERS = listOf(
            "sponsored", "promoted", "advertisement", "ad ·", "ad •", "install now",
            "download now", "play store", "visit advertiser", "learn more · ad"
        )

        private val SKIP_AD_LABELS = listOf(
            "skip ad", "skip ads", "skip", "close ad", "dismiss", "no thanks",
            "not now", "close", "×", "✕", "छोड़ें", "हटाएं"
        )

        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(
                ctx.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = ComponentName(ctx, NovaAccessibilityService::class.java).flattenToString()
            return enabled.split(':').any { it.equals(me, ignoreCase = true) }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    fun readScreen(maxElements: Int = 120, maxLabelLength: Int = 600): List<String> {
        val root = rootInActiveWindow ?: return emptyList()
        val out = LinkedHashSet<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && out.size < maxElements) {
            val node = queue.removeFirst()
            val label = (node.text ?: node.contentDescription)?.toString()?.trim()?.take(maxLabelLength)
            if (!label.isNullOrEmpty()) {
                val lower = label.lowercase()
                val tag = when {
                    SKIP_AD_LABELS.any { lower == it || (it.length >= 4 && lower.contains(it) && lower.contains("ad")) } -> "[skip_ad]"
                    isInsideAdContainer(node) -> "[ad]"
                    node.isEditable -> "[input]"
                    node.isClickable -> "[button]"
                    else -> "[text]"
                }
                out.add("$tag $label")
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return out.toList()
    }

    fun tapText(query: String, avoidAds: Boolean = true): Boolean {
        val root = rootInActiveWindow ?: return false
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false

        val matches = mutableListOf<Pair<AccessibilityNodeInfo, Boolean>>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val t = node.text?.toString()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.lowercase().orEmpty()
            if (t.contains(q) || d.contains(q)) {
                val isAd = isInsideAdContainer(node)
                matches.add(node to isAd)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        // Prefer exact non-ad match, then non-ad contains match, and only fall back to ad if avoidAds is false
        val ordered = if (avoidAds) {
            matches.filter { !it.second }
        } else {
            matches.sortedBy { if (it.second) 1 else 0 }
        }
        val finalTargets = if (ordered.isNotEmpty()) ordered else if (!avoidAds) matches else emptyList()

        for ((node, _) in finalTargets) {
            var cur: AccessibilityNodeInfo? = node
            while (cur != null && !cur.isClickable) cur = cur.parent
            if (cur != null && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        return false
    }

    fun skipAd(): Boolean {
        val root = rootInActiveWindow ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val t = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            val matched = SKIP_AD_LABELS.any { label ->
                t == label || d == label ||
                    (label.length >= 4 && (t.contains(label) || d.contains(label)))
            } || id.contains("skip_ad") || id.contains("ad_skip") || id.contains("close_button")
            if (matched) {
                candidates.add(node)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        for (node in candidates) {
            var cur: AccessibilityNodeInfo? = node
            while (cur != null && !cur.isClickable) cur = cur.parent
            if (cur != null && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        return false
    }

    private fun isInsideAdContainer(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 4) {
            val id = cur.viewIdResourceName?.lowercase().orEmpty()
            if (id.contains("ad_badge") || id.contains("sponsored") || id.contains("ad_attribution") ||
                id.contains("promoted") || id.contains("advertiser")
            ) {
                return true
            }
            val combined = ((cur.text?.toString().orEmpty()) + " " + (cur.contentDescription?.toString().orEmpty())).lowercase()
            if (AD_MARKERS.any { combined.contains(it) }) {
                return true
            }
            cur = cur.parent
            depth++
        }
        return false
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findEditable(root) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findEditable(it) }
            if (found != null) return found
        }
        return null
    }

    suspend fun captureScreenBase64(maxDim: Int = 1024, quality: Int = 80): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            try {
                                val hwBuffer = screenshot.hardwareBuffer
                                val colorSpace = screenshot.colorSpace
                                val hwBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                                hwBuffer.close()
                                if (hwBitmap == null) {
                                    if (cont.isActive) cont.resume(null)
                                    return
                                }
                                val swBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                hwBitmap.recycle()
                                val longest = max(swBitmap.width, swBitmap.height)
                                val scaled = if (longest > maxDim) {
                                    val ratio = maxDim.toFloat() / longest.toFloat()
                                    val w = (swBitmap.width * ratio).toInt().coerceAtLeast(1)
                                    val h = (swBitmap.height * ratio).toInt().coerceAtLeast(1)
                                    Bitmap.createScaledBitmap(swBitmap, w, h, true).also {
                                        if (it !== swBitmap) swBitmap.recycle()
                                    }
                                } else {
                                    swBitmap
                                }
                                val baos = ByteArrayOutputStream()
                                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                                scaled.recycle()
                                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                                if (cont.isActive) cont.resume(b64)
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }

                        override fun onFailure(errorCode: Int) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                )
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    fun scrollScreen(down: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isScrollable && node.performAction(action)) return true
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }
}
