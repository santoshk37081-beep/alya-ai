package com.Lia.assistant.action

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.Lia.assistant.voice.ConversationMemory
import com.Lia.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

object ActionExecutor {
    suspend fun execute(ctx: Context, name: String, args: JSONObject): JSONObject {
        return when (name) {
            "open_app" -> {
                val res = AppLauncher.launch(ctx, args.optString("app_name"))
                JSONObject().put("result", res)
            }
            "call_contact" -> {
                when (val r = ContactResolver.lookup(ctx, args.optString("contact"))) {
                    is ContactLookupResult.Found -> JSONObject().put("result", CommIntents.call(ctx, r.number)).put("contact", r.name)
                    ContactLookupResult.NoPermission -> JSONObject().put("error", "contacts_permission_missing")
                    ContactLookupResult.NotFound -> JSONObject().put("error", "contact_not_found")
                }
            }
            "message_contact" -> {
                val contact = args.optString("contact")
                val msg = args.optString("message")
                val platform = args.optString("platform", "whatsapp").lowercase()
                when (val r = ContactResolver.lookup(ctx, contact)) {
                    is ContactLookupResult.Found -> {
                        val opened = if (platform == "sms") CommIntents.openSmsComposer(ctx, r.number, msg)
                        else CommIntents.openWhatsAppComposer(ctx, r.number, msg) || CommIntents.openSmsComposer(ctx, r.number, msg)
                        if (!opened) return JSONObject().put("error", "composer_failed")
                        val svc = NovaAccessibilityService.instance
                        if (svc != null && platform != "sms") {
                            repeat(12) {
                                delay(400)
                                svc.tapText("Continue to chat", avoidAds = false)
                                if (svc.tapText("Send", avoidAds = false)) {
                                    return JSONObject().put("result", "sent").put("contact", r.name)
                                }
                            }
                            JSONObject().put("result", "composer_opened_send_not_found")
                        } else {
                            JSONObject().put("result", "composer_opened")
                        }
                    }
                    ContactLookupResult.NoPermission -> JSONObject().put("error", "contacts_permission_missing")
                    ContactLookupResult.NotFound -> JSONObject().put("error", "contact_not_found")
                }
            }
            "read_screen" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val items = svc.readScreen()
                JSONObject().put("elements", JSONArray(items))
            }
            "look_at_screen" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val b64 = svc.captureScreenBase64()
                    ?: return JSONObject().put("error", "screenshot_failed_or_android_below_11")
                val sent = VoiceSessionManager.sendScreenImageBase64(b64)
                if (sent) {
                    JSONObject()
                        .put("result", "screenshot_sent")
                        .put("note", "The live screenshot is now attached to your vision input. Describe what you see clearly.")
                } else {
                    JSONObject().put("error", "voice_session_not_active")
                }
            }
            "recall_memory" -> {
                ConversationMemory.init(ctx)
                val q = args.optString("query", "")
                val hits = ConversationMemory.search(q, limit = 20)
                JSONObject()
                    .put("total_saved_turns", ConversationMemory.totalCount())
                    .put("matches", JSONArray(hits))
            }
            "open_play_store" -> {
                val appName = args.optString("app_name", "").trim()
                val uri = Uri.parse("market://search?q=" + Uri.encode(appName))
                val webUri = Uri.parse("https://play.google.com/store/search?q=" + Uri.encode(appName))
                try {
                    val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                } catch (_: Exception) {
                    val i = Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                }
                JSONObject().put("result", "play_store_opened").put("app", appName)
            }
            "tap_text" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.tapText(args.optString("text"), avoidAds = true)
                JSONObject().put("result", if (ok) "tapped" else "element_not_found_or_was_ad")
            }
            "skip_ad" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.skipAd()
                JSONObject().put("result", if (ok) "ad_skipped" else "no_skip_button_visible")
            }
            "type_text" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.typeText(args.optString("text"))
                JSONObject().put("result", if (ok) "typed" else "no_focused_field")
            }
            "scroll_screen" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val down = args.optString("direction", "down").lowercase() != "up"
                val ok = svc.scrollScreen(down)
                JSONObject().put("result", if (ok) "scrolled" else "nothing_scrollable")
            }
            "go_back" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                JSONObject().put("result", if (ok) "done" else "failed")
            }
            "go_home" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                JSONObject().put("result", if (ok) "done" else "failed")
            }
            else -> JSONObject().put("error", "Unknown tool: $name")
        }
    }
}
