package com.Lia.assistant.action

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import com.Lia.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

object ActionExecutor {
    suspend fun execute(ctx: Context, name: String, args: JSONObject): JSONObject {
        return when (name) {
            "play_music" -> {
                val query = args.optString("query", "").trim()
                if (query.isEmpty()) return JSONObject().put("error", "empty_query")
                val appPref = args.optString("app", "").lowercase()
                try {
                    if (appPref == "music" || appPref == "spotify") {
                        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                            putExtra(android.app.SearchManager.QUERY, query)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        ctx.startActivity(intent)
                        JSONObject().put("result", "music_search_started").put("query", query)
                    } else {
                        val encoded = Uri.encode(query)
                        val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        ctx.startActivity(ytIntent)
                        val svc = NovaAccessibilityService.instance
                        if (svc != null) {
                            delay(1800)
                            val elems = svc.readScreen()
                            JSONObject()
                                .put("result", "youtube_opened_for_playback")
                                .put("query", query)
                                .put("hint", "Call tap_text or tap_point on the first non-[ad] song/video result to start playing it immediately.")
                                .put("screen_preview", JSONArray(elems.take(25)))
                        } else {
                            JSONObject().put("result", "youtube_opened").put("query", query)
                        }
                    }
                } catch (_: Exception) {
                    JSONObject().put("error", "play_music_failed")
                }
            }
            "open_url" -> {
                val rawUrl = args.optString("url", "").trim()
                if (rawUrl.isEmpty()) return JSONObject().put("error", "empty_url")
                val fixedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fixedUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(intent)
                    JSONObject().put("result", "url_opened").put("url", fixedUrl)
                } catch (_: Exception) {
                    JSONObject().put("error", "open_url_failed")
                }
            }
            "copy_to_clipboard" -> {
                val text = args.optString("text", "")
                if (text.isEmpty()) return JSONObject().put("error", "empty_text")
                try {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Alya", text))
                    JSONObject().put("result", "copied_to_clipboard").put("length", text.length)
                } catch (_: Exception) {
                    JSONObject().put("error", "clipboard_failed")
                }
            }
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
                        .put("note", "The live screenshot is now attached to your vision input. Clearly describe colors, photos, text, and everything visible.")
                } else {
                    JSONObject().put("error", "voice_session_not_active")
                }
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
                val submit = args.optString("submit", "false").equals("true", ignoreCase = true)
                val ok = svc.typeText(args.optString("text"), submit = submit)
                JSONObject().put("result", if (ok) (if (submit) "typed_and_submitted" else "typed") else "no_focused_field")
            }
            "press_enter" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.pressEnter()
                JSONObject().put("result", if (ok) "enter_pressed" else "failed")
            }
            "tap_point" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val x = args.optString("x_percent", "50").toFloatOrNull() ?: 50f
                val y = args.optString("y_percent", "50").toFloatOrNull() ?: 50f
                val ok = svc.tapPoint(x, y)
                JSONObject().put("result", if (ok) "tapped_point" else "gesture_failed")
            }
            "open_notification_shade" -> {
                val svc = NovaAccessibilityService.instance ?: return JSONObject().put("error", "accessibility_not_enabled")
                val ok = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                JSONObject().put("result", if (ok) "notification_shade_opened" else "failed")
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
            "read_notifications" -> {
                if (!NotificationAgentService.isEnabled(ctx)) {
                    return JSONObject().put("error", "notification_access_not_enabled")
                        .put("hint", "Call open_notification_access so the user can turn on Notification Access.")
                }
                val list = NotificationAgentService.getRecent(args.optString("filter", ""), limit = 10)
                val arr = JSONArray()
                for (e in list) {
                    arr.put(
                        JSONObject()
                            .put("app", e.appLabel)
                            .put("sender", e.sender)
                            .put("message", e.message)
                            .put("can_reply", e.replyAction != null)
                    )
                }
                JSONObject().put("notifications", arr)
            }
            "reply_notification" -> {
                if (!NotificationAgentService.isEnabled(ctx)) {
                    return JSONObject().put("error", "notification_access_not_enabled")
                }
                val sender = args.optString("sender_or_app", "")
                val msg = args.optString("message", "").trim()
                if (msg.isEmpty()) return JSONObject().put("error", "empty_message")
                val res = NotificationAgentService.reply(ctx, sender, msg)
                JSONObject().put("result", res)
            }
            "open_notification_access" -> {
                try {
                    val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                    JSONObject().put("result", "opened_notification_access_settings")
                } catch (_: Exception) {
                    JSONObject().put("error", "cannot_open_settings")
                }
            }
            "set_alarm" -> {
                val h = args.optString("hour", "7").toIntOrNull()?.coerceIn(0, 23) ?: 7
                val m = args.optString("minute", "0").toIntOrNull()?.coerceIn(0, 59) ?: 0
                val label = args.optString("label", "Good Morning").ifBlank { "Good Morning" }
                try {
                    val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, h)
                        putExtra(AlarmClock.EXTRA_MINUTES, m)
                        putExtra(AlarmClock.EXTRA_MESSAGE, label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(i)
                    JSONObject().put("result", "alarm_set").put("hour", h).put("minute", m).put("label", label)
                } catch (_: Exception) {
                    JSONObject().put("error", "alarm_failed")
                }
            }
            "add_calendar_event" -> {
                val title = args.optString("title", "Reminder").ifBlank { "Reminder" }
                val desc = args.optString("description", "")
                val startMs = args.optString("start_millis", "").toLongOrNull()
                    ?: (System.currentTimeMillis() + 3600_000L)
                try {
                    val i = Intent(Intent.ACTION_INSERT).apply {
                        data = CalendarContract.Events.CONTENT_URI
                        putExtra(CalendarContract.Events.TITLE, title)
                        putExtra(CalendarContract.Events.DESCRIPTION, desc)
                        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
                        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 3600_000L)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(i)
                    JSONObject().put("result", "calendar_opened").put("title", title)
                } catch (_: Exception) {
                    JSONObject().put("error", "calendar_failed")
                }
            }
            "get_weather_and_news" -> {
                val city = args.optString("city", "")
                val weather = WeatherNewsHelper.getWeather(city)
                val news = WeatherNewsHelper.getTopNews(5)
                JSONObject().put("weather", weather).put("top_news", news)
            }
            else -> JSONObject().put("error", "Unknown tool: $name")
        }
    }
}
