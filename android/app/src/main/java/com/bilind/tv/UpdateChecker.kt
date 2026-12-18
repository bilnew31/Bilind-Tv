package com.bilind.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** پشکنینا وەشانا نوی ل GitHub Releases (tag: build-N). 0 = نەزانراو. */
object UpdateChecker {
    suspend fun latestBuild(): Int = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(BuildConfig.UPDATE_API).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                if (c.responseCode != 200) return@runCatching 0
                val tag = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("tag_name")
                tag.substringAfter("build-").toIntOrNull() ?: 0
            } finally {
                c.disconnect()
            }
        }.getOrDefault(0)
    }
}
