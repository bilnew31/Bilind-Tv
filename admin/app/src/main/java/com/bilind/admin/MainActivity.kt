package com.bilind.admin

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** ڕوویێ ئەپی د assets/ui دا یە؛ ل ڤێرە: توکن، PIN، گرێدانا GitHub ۆ تاقیکرنا لینکان. */
class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var vault: Vault
    private var chooser: ValueCallback<Array<Uri>>? = null
    private val draft by lazy { File(filesDir, "draft.json") }

    private val pick = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        chooser?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        chooser = null
    }
    private val batch = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        child = false
        if (r.data?.getBooleanExtra("long", false) == true) { vault.lock(); call("onLock", JSONObject()) } else call("onBatch", JSONObject())
    }
    private val test = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val d = r.data
        call("onTest", JSONObject().apply {
            put("ok", d?.getBooleanExtra("ok", false) ?: false)
            put("err", d?.getStringExtra("err") ?: "")
            put("minutes", d?.getIntExtra("minutes", 0) ?: 0)
            put("url", d?.getStringExtra("url") ?: "")
        })
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vault = Vault(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = false
        }
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)   // تنێ بۆ تاقیکرنێ
        web = WebView(this)
        web.setBackgroundColor(0xFF0B1026.toInt())
        setContentView(web)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/ui/", WebViewAssetLoader.AssetsPathHandler(this).let { h ->
                WebViewAssetLoader.PathHandler { path -> h.handle("ui/$path") }
            }).build()
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            textZoom = 100
            setSupportZoom(false)
        }
        web.addJavascriptInterface(Bridge(), "Native")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = loader.shouldInterceptRequest(r.url)
            // چ لاپەڕێن دی د ناڤ ئەپی دا ڤەنابن
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                chooser?.onReceiveValue(null)
                chooser = cb
                val image = p.acceptTypes.any { it.startsWith("image") }
                runCatching { pick.launch(if (image) "image/*" else "*/*") }.onFailure { chooser = null; cb.onReceiveValue(null) }
                return true
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("window.App ? App.back() : false") { if (it != "true") moveTaskToBack(true) }
            }
        })
        web.loadUrl("https://appassets.androidplatform.net/ui/index.html")
    }

    /** دەمێ پەنجەرەکا مە ب خۆ ڤەکری بیت (تاقیکرن)، قفل دەمی ناهژمێریت */
    private var child = false
    override fun onStop() { super.onStop(); if (!child) vault.away() }
    override fun onStart() { super.onStart(); if (vault.back()) call("onLock", JSONObject()) }

    private fun call(fn: String, o: JSONObject) {
        // U+2028/2029 د JS دا ئاریشە بوون
        val s = o.toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
        web.post { web.evaluateJavascript("window.App && App.$fn($s)", null) }
    }

    /** هەمی فەرمانێن هەستیار (http، توکن، ڕەشنڤیس) تنێ پشتی PIN کار دکەن */
    inner class Bridge {
        @JavascriptInterface fun state(): String = JSONObject().apply {
            put("hasPin", vault.hasPin); put("hasToken", vault.hasToken); put("unlocked", vault.unlocked)
            put("wait", vault.waitSec()); put("repo", BuildConfig.REPO); put("branch", BuildConfig.BRANCH); put("version", BuildConfig.VERSION_NAME)
        }.toString()

        @JavascriptInterface fun setPin(pin: String) = vault.setPin(pin)
        @JavascriptInterface fun unlock(pin: String) = vault.unlock(pin)
        @JavascriptInterface fun lock() = vault.lock()
        @JavascriptInterface fun saveToken(t: String): Boolean = vault.unlocked && runCatching { vault.saveToken(t.trim()) }.isSuccess
        @JavascriptInterface fun wipe() { vault.wipe(); draft.delete(); File(filesDir, BatchActivity.FILE).delete() }

        @JavascriptInterface fun saveDraft(s: String) { if (vault.unlocked) runCatching {
            val t = File(filesDir, "draft.tmp"); t.writeText(s); t.renameTo(draft)
        } }
        @JavascriptInterface fun loadDraft(): String = if (vault.unlocked && draft.exists()) runCatching { draft.readText() }.getOrDefault("") else ""

        // ---- لیستا فیلمان ----
        private val batchFile = File(filesDir, BatchActivity.FILE)
        @JavascriptInterface fun startBatch(items: String) {
            if (!vault.unlocked) return
            batchFile.writeText(items)
            resumeBatch()
        }
        @JavascriptInterface fun resumeBatch() { runOnUiThread { child = true; batch.launch(Intent(this@MainActivity, BatchActivity::class.java)) } }
        @JavascriptInterface fun loadBatch(): String = if (vault.unlocked && batchFile.exists()) runCatching { batchFile.readText() }.getOrDefault("") else ""
        @JavascriptInterface fun clearBatch() { batchFile.delete() }
        // ---- تاقیکرنا هەمی کەنالان ----
        private var checking: kotlinx.coroutines.Job? = null
        @JavascriptInterface fun startCheck(items: String) {
            checking?.cancel()
            checking = lifecycleScope.launch {
                runCatching { Checker.run(this@MainActivity, org.json.JSONArray(items)) { id, err -> call("onCheck", JSONObject().put("id", id).put("err", err)) } }
                    .onSuccess { call("onCheck", JSONObject().put("done", true)) }
            }
        }
        @JavascriptInterface fun stopCheck() { checking?.cancel() }
        @JavascriptInterface fun fetch(id: Int, url: String) {
            lifecycleScope.launch { call("onHttp", withContext(Dispatchers.IO) { Checker.text(url) }.put("id", id)) }
        }

        @JavascriptInterface fun keepOn(on: Boolean) { runOnUiThread { web.keepScreenOn = on } }

        @JavascriptInterface fun paste(): String {
            val cm = getSystemService(ClipboardManager::class.java)
            return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()?.trim() ?: ""
        }
        /** پشتی وەرگرتنا توکنی: کلیپبۆردێ پاقژ بکە */
        @JavascriptInterface fun clearClip() {
            val cm = getSystemService(ClipboardManager::class.java)
            if (Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip() else cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }

        @JavascriptInterface fun openGithub(path: String) {
            val u = Uri.parse("https://github.com/" + path.trimStart('/'))
            if (u.host == "github.com") runCatching { startActivity(Intent(Intent.ACTION_VIEW, u)) }
        }

        @JavascriptInterface fun test(url: String, name: String, film: Boolean, referer: String, agent: String) {
            runOnUiThread {
                test.launch(Intent(this@MainActivity, TestActivity::class.java)
                    .putExtra("url", url).putExtra("name", name).putExtra("film", film)
                    .putExtra("referer", referer).putExtra("agent", agent))
            }
        }

        /** تنێ بۆ ڤێ repoیێ ل api.github.com؛ توکن ل ڤێرە دهێتە زێدەکرن ۆ چ جاران ناچیتە JS */
        @JavascriptInterface fun http(id: Int, method: String, path: String, accept: String, body: String) {
            lifecycleScope.launch {
                val r = withContext(Dispatchers.IO) { request(method, path, accept, body) }
                call("onHttp", r.put("id", id))
            }
        }
    }

    private fun request(method: String, path: String, accept: String, body: String): JSONObject {
        val out = JSONObject()
        val token = vault.token() ?: return out.put("code", -1).put("body", "")
        if (path.contains("..") || path.startsWith("//") || method !in setOf("GET", "POST", "PATCH")) return out.put("code", -2).put("body", "")
        return try {
            val c = URL("https://api.github.com/repos/${BuildConfig.REPO}$path").openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000
            c.readTimeout = 40000
            c.useCaches = false
            if (method == "PATCH") {
                // HttpURLConnection ل ئەندرۆیدێ PATCH قەبویل دکەت؛ ئەگەر نە، ڕێکا دی
                runCatching { c.requestMethod = "PATCH" }.onFailure { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") }
            } else c.requestMethod = method
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Accept", accept.ifBlank { "application/vnd.github+json" })
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            c.setRequestProperty("User-Agent", "BilindAdmin/${BuildConfig.VERSION_NAME}")
            if (method != "GET") {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val s = (if (code < 400) c.inputStream else c.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            out.put("code", code).put("body", s)
                .put("expires", c.getHeaderField("github-authentication-token-expiration") ?: "")
                .put("left", c.getHeaderField("x-ratelimit-remaining") ?: "")
            c.disconnect()
            out
        } catch (e: Exception) {
            out.put("code", 0).put("body", e.javaClass.simpleName)
        }
    }
}
