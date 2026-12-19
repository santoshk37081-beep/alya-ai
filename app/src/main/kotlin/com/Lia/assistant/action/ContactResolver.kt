package com.Lia.assistant.action

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

sealed class ContactLookupResult {
    data class Found(val name: String, val number: String) : ContactLookupResult()
    data object NoPermission : ContactLookupResult()
    data object NotFound : ContactLookupResult()
}

object ContactResolver {
    fun looksLikePhoneNumber(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false
        if (!trimmed.all { it.isDigit() || it in " +-()." }) return false
        return trimmed.count { it.isDigit() } >= 5
    }

    fun rankMatches(query: String, matches: List<Pair<String, String>>): Pair<String, String>? {
        val q = query.trim().lowercase()
        if (q.isEmpty() || matches.isEmpty()) return null
        return matches.firstOrNull { it.first.lowercase() == q }
            ?: matches.firstOrNull { it.first.lowercase().startsWith(q) }
            ?: matches.firstOrNull { it.first.lowercase().contains(q) }
            ?: matches.first()
    }

    fun lookup(ctx: Context, query: String): ContactLookupResult {
        val clean = query.trim()
        if (looksLikePhoneNumber(clean)) {
            return ContactLookupResult.Found(clean, clean)
        }
        val perm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS)
        if (perm != PackageManager.PERMISSION_GRANTED) {
            return ContactLookupResult.NoPermission
        }
        val matches = mutableListOf<Pair<String, String>>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val proj = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val sel = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$clean%")
        ctx.contentResolver.query(uri, proj, sel, args, null)?.use { c ->
            val nIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext() && matches.size < 5) {
                val n = if (nIdx >= 0) c.getString(nIdx).orEmpty() else ""
                val p = if (pIdx >= 0) c.getString(pIdx).orEmpty() else ""
                if (p.isNotBlank()) matches += n to p
            }
        }
        val best = rankMatches(clean, matches) ?: return ContactLookupResult.NotFound
        return ContactLookupResult.Found(best.first, best.second)
    }
}
