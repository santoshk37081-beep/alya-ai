package com.Lia.assistant.action

import android.content.Context
import android.content.Intent
import kotlin.math.abs

object AppLauncher {
    fun findApp(apps: Map<String, String>, rawQuery: String): Pair<String, String>? {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return null
        apps[q]?.let { return q to it }
        val qWords = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val candidates = apps.entries.filter { (key, _) ->
            if (key.length < 3) return@filter false
            if (key.startsWith(q) || q.startsWith(key)) return@filter true
            val kWords = key.split(Regex("\\s+")).filter { it.isNotEmpty() }
            qWords.all { qw -> kWords.any { kw -> kw.startsWith(qw) } }
        }
        val best = candidates.minByOrNull { abs(it.key.length - q.length) } ?: return null
        return best.key to best.value
    }

    suspend fun launch(ctx: Context, query: String): String {
        val apps = InstalledAppLabelCache.get(ctx)
        val found = findApp(apps, query) ?: return "app_not_found"
        return try {
            val intent = ctx.packageManager.getLaunchIntentForPackage(found.second)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?: return "app_not_launchable"
            ctx.startActivity(intent)
            "opened:${found.first}"
        } catch (_: SecurityException) {
            "permission_denied"
        } catch (_: Exception) {
            "launch_failed"
        }
    }
}
