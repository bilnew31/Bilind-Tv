package com.bilind.admin

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import javax.net.ssl.SSLException
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume

/** تاقیکرنا گەلەک کەنالان پێکڤە: لیستا پەخشێ ۆ پارچەکا ڤیدیۆیێ دهێنە خواندن (بێ نیشادان) */
object Checker {
    private class Bad(msg: String) : Exception(msg)
    private class Res(val url: URL, val body: ByteArray)

    /** [each] پشتی هەر کەنالەکی: (ناسنامە، خەلەتی یان ڤالا) */
    suspend fun run(ctx: Context, items: JSONArray, each: (String, String) -> Unit) = withContext(Dispatchers.IO) {
        val list = (0 until items.length()).map { items.getJSONObject(it) }
        val failed = java.util.Collections.synchronizedList(mutableListOf<Pair<JSONObject, String>>())
        coroutineScope {
            val gate = Semaphore(10)
            list.map { o -> async { gate.withPermit {
                coroutineContext.ensureActive()
                val e = one(o, 10_000)
                if (e.isEmpty()) each(o.getString("id"), "") else failed += o to e
            } } }.awaitAll()
        }
        // یێن کار نەکرین جارەکا دی ب پلەیەرێ ڕاستەقینە: بڕیارا دوماهیێ یا وی یە
        coroutineScope {
            val gate = Semaphore(3)
            failed.toList().map { (o, e) -> async { gate.withPermit { coroutineContext.ensureActive(); each(o.getString("id"), if (plays(ctx, o)) "" else e) } } }.awaitAll()
        }
    }

    /** هەمان پلەیەرێ Bilind TV، بێ وێنە ۆ بێ دەنگ */
    @OptIn(UnstableApi::class)
    private suspend fun plays(ctx: Context, o: JSONObject): Boolean = withContext(Dispatchers.Main) {
        val ref = o.optString("referer")
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(12_000).setReadTimeoutMs(12_000)
            .setUserAgent(o.optString("agent").ifBlank { TestActivity.UA })
            .setDefaultRequestProperties(if (ref.isBlank()) emptyMap() else mapOf("Referer" to ref, "Origin" to ref.trimEnd('/')))
        val p = ExoPlayer.Builder(ctx).build()
        try {
            withTimeoutOrNull(20_000) {
                suspendCancellableCoroutine<Boolean> { c ->
                    p.addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(s: Int) { if (s == Player.STATE_READY && c.isActive) c.resume(true) }
                        override fun onPlayerError(e: PlaybackException) { if (c.isActive) c.resume(false) }
                    })
                    p.volume = 0f
                    p.setMediaSource(HlsMediaSource.Factory(http).setAllowChunklessPreparation(true).createMediaSource(MediaItem.fromUri(o.getString("url"))))
                    p.prepare()
                }
            } ?: false
        } finally { p.release() }
    }

    private fun one(o: JSONObject, timeout: Int): String = try {
        val h = mapOf("User-Agent" to o.optString("agent").ifBlank { TestActivity.UA }) +
            o.optString("referer").let { if (it.isBlank()) emptyMap() else mapOf("Referer" to it, "Origin" to it.trimEnd('/')) }
        var r = get(URL(o.getString("url")), h, timeout, 2_000_000)
        for (step in 0..2) {
            val t = r.body.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r')
            if (!t.startsWith("#EXTM3U")) throw Bad("نە لیستا پەخشێ یە")
            val lines = t.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val next = lines.lastOrNull { !it.startsWith("#") } ?: throw Bad("پەخش ڤالایە")
            if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) r = get(URL(r.url, lines.first { !it.startsWith("#") }), h, timeout, 2_000_000)
            else {
                if (get(URL(r.url, next), h, timeout, 1500).body.isEmpty()) throw Bad("ڤیدیۆ ڤالایە")
                break
            }
        }
        ""
    } catch (e: Bad) { e.message ?: "خەلەتی" }
    catch (e: SocketTimeoutException) { "سێرڤەر بەرسڤێ نادەت" }
    catch (e: SSLException) { "گرێدانا پاراستی یا سێرڤەری خرابە" }
    catch (e: java.net.UnknownHostException) { "سێرڤەر نەهاتە دیتن" }
    catch (e: java.io.IOException) { "گرێدان ب سێرڤەری ڤە چێنەبوو" }
    catch (e: kotlinx.coroutines.CancellationException) { throw e }
    catch (e: Exception) { "لینک خەلەتە" }

    private fun get(from: URL, headers: Map<String, String>, timeout: Int, max: Int): Res {
        var u = from
        repeat(6) {
            val c = u.openConnection() as HttpURLConnection
            try {
                c.instanceFollowRedirects = false      // http → https ژی ب خۆ
                c.connectTimeout = timeout; c.readTimeout = timeout
                headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
                val code = c.responseCode
                if (code in 300..399) { u = URL(u, c.getHeaderField("Location") ?: throw Bad("لینک خەلەتە")); return@repeat }
                if (code >= 400) throw Bad(when (code) { 404, 410 -> "ل ڤی لینکی چ نینە"; 401, 403 -> "سێرڤەری ڕێ نەدا (گرتی یە)"; else -> "خەلەتیا سێرڤەری ($code)" })
                val out = ByteArrayOutputStream(); val b = ByteArray(8192)
                c.inputStream.use { s -> while (out.size() < max) { val n = s.read(b, 0, minOf(b.size, max - out.size())); if (n < 0) break; out.write(b, 0, n) } }
                return Res(u, out.toByteArray())
            } finally { c.disconnect() }
        }
        throw Bad("گەلەک ڤەگوهاستن د لینکی دا هەنە")
    }

    /** خواندنا دەقەکی ژ https (گەڕیانا باژێران، پشکنینا سێرڤەرێ یەدەگ). توکن چ جاران ناهێتە هنارتن */
    fun text(url: String): JSONObject = try {
        if (!url.startsWith("https://")) throw Bad("https")
        JSONObject().put("code", 200).put("body", get(URL(url), mapOf("User-Agent" to "BilindAdmin"), 12_000, 3_000_000).body.toString(Charsets.UTF_8))
    } catch (e: Bad) { JSONObject().put("code", 404).put("body", e.message) }
    catch (e: Exception) { JSONObject().put("code", 0).put("body", "") }
}
