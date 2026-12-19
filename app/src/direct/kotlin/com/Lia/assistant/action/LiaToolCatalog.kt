package com.Lia.assistant.action

import org.json.JSONArray

object LiaToolCatalog {
    fun declarations(): JSONArray = JSONArray().apply {
        put(ToolDeclHelper.functionDecl("open_app", "Open an installed Android app by name.", mapOf("app_name" to "App name to open"), listOf("app_name")))
        put(ToolDeclHelper.functionDecl("call_contact", "Call a contact name or phone number.", mapOf("contact" to "Contact name or number"), listOf("contact")))
        put(ToolDeclHelper.functionDecl("message_contact", "Send a WhatsApp or SMS message to a contact.", mapOf("contact" to "Contact name or number", "message" to "Message text", "platform" to "whatsapp or sms"), listOf("contact", "message")))
        put(ToolDeclHelper.functionDecl("read_screen", "Read full visible text, messages, buttons, [ad] tags, and [skip_ad] controls on the current phone screen.", emptyMap()))
        put(ToolDeclHelper.functionDecl("look_at_screen", "Take a live screenshot of the phone screen to visually see games, photos, icons, apps, and layouts.", emptyMap()))
        put(ToolDeclHelper.functionDecl("recall_memory", "Search saved long-term conversation memory from past sessions.", mapOf("query" to "Keyword or topic to recall"), emptyList()))
        put(ToolDeclHelper.functionDecl("open_play_store", "Search for an app on Google Play Store so the user can install it.", mapOf("app_name" to "Name of app to search"), listOf("app_name")))
        put(ToolDeclHelper.functionDecl("tap_text", "Tap a visible button, song, video, or text on screen while automatically skipping sponsored ads.", mapOf("text" to "Visible label to tap"), listOf("text")))
        put(ToolDeclHelper.functionDecl("skip_ad", "Dismiss or skip any visible advertisement (Skip Ad, Close, Dismiss, No thanks) on the screen.", emptyMap()))
        put(ToolDeclHelper.functionDecl("type_text", "Type text into the focused input field on screen.", mapOf("text" to "Text to type"), listOf("text")))
        put(ToolDeclHelper.functionDecl("scroll_screen", "Scroll the current screen up or down.", mapOf("direction" to "down or up"), listOf("direction")))
        put(ToolDeclHelper.functionDecl("go_back", "Press the Android Back button.", emptyMap()))
        put(ToolDeclHelper.functionDecl("go_home", "Return to the Android Home screen.", emptyMap()))
        put(ToolDeclHelper.functionDecl("build_website", "Open the 3D Website Forge and build an animated website.", mapOf("prompt" to "Website description"), listOf("prompt")))
    }
}
