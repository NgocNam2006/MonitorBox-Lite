package com.monitorbox.lite.data.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.monitorbox.lite.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class OtaReleaseInfo(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val latestVersion: String = "",
    val hasUpdate: Boolean = false,
    val title: String = "",
    val notesMarkdown: String = "",
    val apkUrl: String = "",
    val publishedAt: String = ""
)

data class OtaState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val release: OtaReleaseInfo? = null,
    val error: String? = null,
    val statusText: String = ""
)

class OtaUpdater(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow(OtaState())
    val state: StateFlow<OtaState> = _state.asStateFlow()

    suspend fun checkForUpdate(): Result<OtaReleaseInfo> = withContext(Dispatchers.IO) {
        _state.value = _state.value.copy(checking = true, error = null, statusText = "Đang kiểm tra GitHub Releases...")
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/NgocNam2006/MonitorBox-Lite/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MonitorBox-Lite-Android/${BuildConfig.VERSION_NAME}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub API lỗi HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val title = json.optString("name", tag)
                val notes = json.optString("body", "")
                val publishedAt = json.optString("published_at", "")
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "").lowercase()
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "")
                            if (name.contains("release") || !name.contains("debug")) break
                        }
                    }
                }
                val cur = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V").trim()
                val latest = tag.removePrefix("v").removePrefix("V").trim()
                val info = OtaReleaseInfo(
                    currentVersion = "v$cur",
                    latestVersion = if (latest.isNotBlank()) "v$latest" else tag,
                    hasUpdate = latest.isNotBlank() && compareSemver(latest, cur) > 0,
                    title = title,
                    notesMarkdown = notes,
                    apkUrl = apkUrl,
                    publishedAt = publishedAt
                )
                _state.value = _state.value.copy(
                    checking = false,
                    release = info,
                    error = null,
                    statusText = if (info.hasUpdate) "Có bản mới ${info.latestVersion}" else "Đang ở bản mới nhất (${info.currentVersion})"
                )
                info
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                checking = false,
                error = err.message ?: "Không thể kết nối GitHub",
                statusText = "Lỗi kiểm tra cập nhật"
            )
        }
    }

    suspend fun downloadAndInstall(apkUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (apkUrl.isBlank()) return@withContext Result.failure(IllegalArgumentException("Không có link tải APK"))
        _state.value = _state.value.copy(
            downloading = true,
            downloadProgress = 0f,
            downloadedBytes = 0L,
            totalBytes = 0L,
            error = null,
            statusText = "Đang tải APK trực tiếp từ GitHub..."
        )
        runCatching {
            val otaDir = File(context.cacheDir, "ota").apply { mkdirs() }
            val outFile = File(otaDir, "MonitorBoxLite-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "MonitorBox-Lite-Android/${BuildConfig.VERSION_NAME}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Tải APK thất bại (HTTP ${resp.code})")
                val body = resp.body ?: error("Phản hồi rỗng từ GitHub")
                val total = body.contentLength().coerceAtLeast(0L)
                var copied = 0L
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            copied += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 120L || (total > 0 && copied >= total)) {
                                lastEmit = now
                                val pct = if (total > 0) (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                _state.value = _state.value.copy(
                                    downloading = true,
                                    downloadProgress = pct,
                                    downloadedBytes = copied,
                                    totalBytes = total,
                                    statusText = if (total > 0) "Đang tải ${(pct * 100).toInt()}%..." else "Đang tải ${copied / 1024} KB..."
                                )
                            }
                        }
                    }
                }
            }
            _state.value = _state.value.copy(
                downloading = false,
                downloadProgress = 1f,
                statusText = "Tải xong! Đang mở trình cài đặt..."
            )
            withContext(Dispatchers.Main) {
                launchApkInstaller(outFile)
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                downloading = false,
                error = err.message ?: "Tải bản cập nhật thất bại",
                statusText = "Tải thất bại"
            )
        }
    }

    private fun launchApkInstaller(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    companion object {
        fun compareSemver(a: String, b: String): Int {
            val pa = a.removePrefix("v").removePrefix("V").split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            val pb = b.removePrefix("v").removePrefix("V").split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            val n = maxOf(pa.size, pb.size)
            for (i in 0 until n) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
