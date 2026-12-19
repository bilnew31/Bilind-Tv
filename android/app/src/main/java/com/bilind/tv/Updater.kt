package com.bilind.tv

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.TextView
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * نووکرنا ژ ناڤ ئەپی: APK یێ نوی ژ GitHub دابەزینیت و پەنجەرەیا دانانێ یا ئەندرۆیدێ ڤەدکەت.
 * ئەندرۆید هەردەم ئێک کرتێ ل سەر «Install» دخوازیت، ئەڤە پاراستنا ئەندرۆیدێ یە.
 * (بۆ وەشانا Google Play دڤێت ئەڤ تایبەتمەندیە بهێتە ڕاگرتن.)
 */
object Updater {
    private const val APK_URL = "https://github.com/bilnew31/Bilind-Tv/releases/latest/download/Bilind-TV.apk"

    suspend fun downloadAndInstall(a: Activity, status: TextView) {
        // ڕێدان بۆ دانانا ئەپان ژ Bilind TV (Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !a.packageManager.canRequestPackageInstalls()) {
            status.text = a.getString(R.string.update_allow)
            runCatching {
                a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}")))
            }
            return
        }
        val file = File(a.cacheDir, "update/Bilind-TV.apk")
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                file.parentFile?.mkdirs(); file.delete()
                val c = URL(APK_URL).openConnection() as HttpURLConnection
                c.instanceFollowRedirects = true   // GitHub ← https ← https
                c.connectTimeout = 15000; c.readTimeout = 30000
                if (c.responseCode != 200) error("HTTP ${c.responseCode}")
                val total = c.contentLengthLong
                c.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024); var done = 0L; var last = -1
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); done += n
                            if (total > 0) {
                                val p = (done * 100 / total).toInt()
                                if (p != last) { last = p; withContext(Dispatchers.Main) { status.text = a.getString(R.string.update_downloading, p) } }
                            }
                        }
                    }
                }
                c.disconnect()
                file.length() > 100_000
            }.getOrDefault(false)
        }
        if (!ok) { status.text = a.getString(R.string.update_failed); return }
        status.text = a.getString(R.string.update_install)
        val uri = FileProvider.getUriForFile(a, "${a.packageName}.files", file)
        a.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
