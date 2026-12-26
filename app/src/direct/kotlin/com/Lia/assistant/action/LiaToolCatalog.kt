package com.Lia.assistant.action

import org.json.JSONArray

object LiaToolCatalog {
    fun declarations(): JSONArray = JSONArray().apply {
        put(ToolDeclHelper.functionDecl("open_app", "Open an installed Android app by name.", mapOf("app_name" to "App name to open"), listOf("app_name")))
        put(ToolDeclHelper.functionDecl("play_music", "Search and play a song, music, or video directly on YouTube or the phone music app.", mapOf("query" to "Song, artist, or video name", "app" to "Optional: youtube or music"), listOf("query")))
        put(ToolDeclHelper.functionDecl("open_url", "Open any website URL (like GitHub, Google, YouTube, etc.) directly in the browser.", mapOf("url" to "Full website URL starting with https://"), listOf("url")))
        put(ToolDeclHelper.functionDecl("copy_to_clipboard", "Copy text, code, or a command to the phone clipboard so it can be pasted into Termux, GitHub, or any app.", mapOf("text" to "Text, code, or command to copy"), listOf("text")))
        put(ToolDeclHelper.functionDecl("call_contact", "Call a contact name or phone number.", mapOf("contact" to "Contact name or number"), listOf("contact")))
        put(ToolDeclHelper.functionDecl("message_contact", "Send a WhatsApp or SMS message to a contact.", mapOf("contact" to "Contact name or number", "message" to "Message text", "platform" to "whatsapp or sms"), listOf("contact", "message")))
        put(ToolDeclHelper.functionDecl("read_screen", "Read full visible text, messages, buttons, @(x%,y%) coordinates, [ad] tags, and [skip_ad] controls on the current phone screen.", emptyMap()))
        put(ToolDeclHelper.functionDecl("look_at_screen", "Take a live screenshot of the current phone screen to visually see colors, photos, images, icons, games, buttons, search bars, and ads.", emptyMap()))
        put(ToolDeclHelper.functionDecl("tap_text", "Tap a visible button, song, video, or text on screen while automatically skipping sponsored ads.", mapOf("text" to "Visible label to tap"), listOf("text")))
        put(ToolDeclHelper.functionDecl("skip_ad", "Dismiss or skip any visible advertisement (Skip Ad, Close, Dismiss, No thanks) on the screen.", emptyMap()))
        put(ToolDeclHelper.functionDecl("type_text", "Type text into the focused input field. Set submit=true to automatically press Search/Enter after typing.", mapOf("text" to "Text to type", "submit" to "true or false to press Search/Enter"), listOf("text")))
        put(ToolDeclHelper.functionDecl("press_enter", "Press the keyboard Search, Enter, Go, or Done button to open search results or run a command.", emptyMap()))
        put(ToolDeclHelper.functionDecl("tap_point", "Tap an exact position on screen using percentage coordinates (0-100) from read_screen @(x%,y%) or look_at_screen.", mapOf("x_percent" to "Horizontal % 0-100", "y_percent" to "Vertical % 0-100"), listOf("x_percent", "y_percent")))
        put(ToolDeclHelper.functionDecl("open_notification_shade", "Pull down the Android notification bar / shade so you can view alerts.", emptyMap()))
        put(ToolDeclHelper.functionDecl("scroll_screen", "Scroll the current screen up or down.", mapOf("direction" to "down or up"), listOf("direction")))
        put(ToolDeclHelper.functionDecl("go_back", "Press the Android Back button.", emptyMap()))
        put(ToolDeclHelper.functionDecl("go_home", "Return to the Android Home screen.", emptyMap()))
        put(ToolDeclHelper.functionDecl("read_notifications", "Read recent incoming messages from WhatsApp, Instagram, Telegram, or SMS notifications (shows sender name, app, and message).", mapOf("filter" to "Optional sender or app name to filter"), emptyList()))
        put(ToolDeclHelper.functionDecl("reply_notification", "Reply directly to a recent WhatsApp, Instagram, Telegram, or SMS notification without opening the app.", mapOf("sender_or_app" to "Sender name or app name", "message" to "Reply text to send"), listOf("message")))
        put(ToolDeclHelper.functionDecl("open_notification_access", "Open Android Notification Access settings so the user can enable message reading for the assistant.", emptyMap()))
        put(ToolDeclHelper.functionDecl("set_alarm", "Set a morning or custom alarm on the phone (e.g. Good Morning wake-up).", mapOf("hour" to "Hour in 24h format 0-23", "minute" to "Minute 0-59", "label" to "Alarm label"), listOf("hour", "minute")))
        put(ToolDeclHelper.functionDecl("add_calendar_event", "Open the Calendar app pre-filled to save a new event or post reminder.", mapOf("title" to "Event title", "description" to "Optional notes", "start_millis" to "Optional start time in epoch ms"), listOf("title")))
        put(ToolDeclHelper.functionDecl("get_weather_and_news", "Get current weather and top India news headlines.", mapOf("city" to "Optional city name for weather"), emptyList()))
        put(ToolDeclHelper.functionDecl("build_website", "Open the 3D Website Forge and build an animated website.", mapOf("prompt" to "Website description"), listOf("prompt")))
    }
}
