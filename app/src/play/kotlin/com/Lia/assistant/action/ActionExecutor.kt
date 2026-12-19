package com.Lia.assistant.action

import android.content.Context
import org.json.JSONObject

object ActionExecutor {
    suspend fun execute(ctx: Context, name: String, args: JSONObject): JSONObject {
        return when (name) {
            "open_app" -> JSONObject().put("result", AppLauncher.launch(ctx, args.optString("app_name")))
            "call_contact" -> when (val r = ContactResolver.lookup(ctx, args.optString("contact"))) {
                is ContactLookupResult.Found -> JSONObject().put("result", CommIntents.call(ctx, r.number))
                ContactLookupResult.NoPermission -> JSONObject().put("error", "contacts_permission_missing")
                ContactLookupResult.NotFound -> JSONObject().put("error", "contact_not_found")
            }
            "message_contact" -> when (val r = ContactResolver.lookup(ctx, args.optString("contact"))) {
                is ContactLookupResult.Found -> {
                    val msg = args.optString("message")
                    val platform = args.optString("platform", "whatsapp").lowercase()
                    val ok = if (platform == "sms") CommIntents.openSmsComposer(ctx, r.number, msg)
                    else CommIntents.openWhatsAppComposer(ctx, r.number, msg) || CommIntents.openSmsComposer(ctx, r.number, msg)
                    JSONObject().put("result", if (ok) "composer_opened" else "composer_failed")
                }
                ContactLookupResult.NoPermission -> JSONObject().put("error", "contacts_permission_missing")
                ContactLookupResult.NotFound -> JSONObject().put("error", "contact_not_found")
            }
            else -> JSONObject().put("error", "Unknown tool: $name")
        }
    }
}
