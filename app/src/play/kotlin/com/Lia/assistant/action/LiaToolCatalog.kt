package com.Lia.assistant.action

import org.json.JSONArray

object LiaToolCatalog {
    fun declarations(): JSONArray = JSONArray().apply {
        put(ToolDeclHelper.functionDecl("open_app", "Open an installed Android app by name.", mapOf("app_name" to "App name"), listOf("app_name")))
        put(ToolDeclHelper.functionDecl("call_contact", "Call a contact name or phone number.", mapOf("contact" to "Contact name or number"), listOf("contact")))
        put(ToolDeclHelper.functionDecl("message_contact", "Open a WhatsApp or SMS composer for a contact.", mapOf("contact" to "Contact name or number", "message" to "Message text", "platform" to "whatsapp or sms"), listOf("contact", "message")))
        put(ToolDeclHelper.functionDecl("build_website", "Open the Website Forge and build an animated website.", mapOf("prompt" to "Website description"), listOf("prompt")))
    }
}
