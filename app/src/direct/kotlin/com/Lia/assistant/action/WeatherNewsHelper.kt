package com.Lia.assistant.action

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object WeatherNewsHelper {
    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun getWeather(city: String): JSONObject {
        return try {
            val encoded = if (city.isBlank()) "" else URLEncoder.encode(city.trim(), "UTF-8")
            val url = if (encoded.isEmpty()) "https://wttr.in/?format=j1" else "https://wttr.in/$encoded?format=j1"
            val req = Request.Builder().url(url).header("User-Agent", "curl/7.81.0").get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return JSONObject().put("error", "weather_http_${resp.code}")
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                val current = root.optJSONArray("current_condition")?.optJSONObject(0)
                    ?: return JSONObject().put("error", "weather_parse_failed")
                val area = root.optJSONArray("nearest_area")?.optJSONObject(0)
                val areaName = area?.optJSONArray("areaName")?.optJSONObject(0)?.optString("value").orEmpty()
                val desc = current.optJSONArray("weatherDesc")?.optJSONObject(0)?.optString("value").orEmpty()
                JSONObject()
                    .put("location", areaName.ifBlank { city.ifBlank { "Current location" } })
                    .put("temp_c", current.optString("temp_C"))
                    .put("feels_like_c", current.optString("FeelsLikeC"))
                    .put("condition", desc)
                    .put("humidity", current.optString("humidity") + "%")
            }
        } catch (_: Exception) {
            JSONObject().put("error", "weather_network_error")
        }
    }

    fun getTopNews(limit: Int = 5): JSONArray {
        val out = JSONArray()
        return try {
            val req = Request.Builder()
                .url("https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en")
                .header("User-Agent", "Mozilla/5.0")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return out
                val xml = resp.body?.string().orEmpty()
                val regex = Regex("<item>.*?<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL))
                for (m in regex.findAll(xml)) {
                    val raw = m.groupValues[1]
                        .replace("<![CDATA[", "")
                        .replace("]]>", "")
                        .replace("&amp;", "&")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .trim()
                    if (raw.isNotEmpty()) out.put(raw)
                    if (out.length() >= limit) break
                }
            }
            out
        } catch (_: Exception) {
            out
        }
    }
}
