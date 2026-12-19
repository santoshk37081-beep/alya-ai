package com.Lia.assistant.action

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

object CommIntents {
    fun call(ctx: Context, number: String): String {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val action = if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(number)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(intent)
            if (granted) "calling" else "dialer_opened_no_permission"
        } catch (_: Exception) {
            "call_failed"
        }
    }

    fun openWhatsAppComposer(ctx: Context, number: String, text: String): Boolean {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(text)}")
        val pm = ctx.packageManager
        val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull {
            pm.getLaunchIntentForPackage(it) != null
        } ?: return false
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(waPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openSmsComposer(ctx: Context, number: String, text: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
            putExtra("sms_body", text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
