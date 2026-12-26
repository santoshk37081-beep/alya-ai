package com.Lia.assistant.action

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object InstalledAppLabelCache {
    private const val TTL_MS = 15 * 60 * 1000L
    private val mutex = Mutex()
    private val scope = CoroutineScope(Dispatchers.IO)
    @Volatile
    private var cache: Map<String, String> = emptyMap()
    @Volatile
    private var loadedAt = 0L

    fun prewarm(ctx: Context) {
        scope.launch { get(ctx) }
    }

    suspend fun get(ctx: Context): Map<String, String> {
        val now = System.currentTimeMillis()
        if (cache.isNotEmpty() && now - loadedAt < TTL_MS) return cache
        return mutex.withLock {
            if (cache.isNotEmpty() && System.currentTimeMillis() - loadedAt < TTL_MS) {
                return@withLock cache
            }
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, 0)
            val map = LinkedHashMap<String, String>()
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                val label = ri.loadLabel(pm)?.toString()?.trim()?.lowercase() ?: continue
                if (label.isNotEmpty()) {
                    map[label] = pkg
                }
            }
            cache = map
            loadedAt = System.currentTimeMillis()
            map
        }
    }
}
