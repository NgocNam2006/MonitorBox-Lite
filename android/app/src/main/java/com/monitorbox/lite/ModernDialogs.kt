package com.monitorbox.lite

import android.app.Activity
import android.app.Dialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL
import java.util.Collections

object ModernDialogs {

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    private fun roundedBox(fill: Int, stroke: Int, radiusDp: Int, ctx: Context, strokeDp: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            if (stroke != 0) setStroke(dp(ctx, strokeDp), stroke)
        }

    private fun pillButton(
        ctx: Context,
        label: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int = 0,
        onClick: () -> Unit
    ): TextView = TextView(ctx).apply {
        text = label
        setTextColor(textColor)
        textSize = 12.5f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        background = roundedBox(bgColor, strokeColor, 12, ctx)
        setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9))
        setOnClickListener { onClick() }
    }

    fun showConnectionDialog(
        activity: Activity,
        info: AgentLink.ConnectionInfo?,
        routeLabel: String,
        autoSearch: Boolean,
        directWifiStandby: Boolean,
        localWeatherEnabled: Boolean,
        onPasteLink: () -> Unit,
        onPairDiscovered: (String) -> Unit,
        onAutoSearchChanged: (Boolean) -> Unit,
        onDirectWifiStandbyChanged: (Boolean) -> Unit,
        onLocalWeatherChanged: (Boolean) -> Unit,
        onSaveManual: (String) -> Unit,
        onDiscoverNetwork: () -> Unit,
        onDismiss: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox(Color.parseColor("#F20E141E"), Color.parseColor("#4438BDF8"), 22, activity, 1)
            setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 16))
        }

        // Header row
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(activity).apply {
                text = "📡 Kết nối máy tính (Wi-Fi / Tailscale)"
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
            })
            addView(TextView(activity).apply {
                text = if (info == null) "Chưa ghép nối máy tính nào · Phiên bản v${BuildConfig.VERSION_NAME}"
                else "PC: ${info.name.ifBlank { "Windows PC" }} · Đường truyền: $routeLabel · v${BuildConfig.VERSION_NAME}"
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 11.5f
            })
        }
        val closeBtn = pillButton(activity, "✕ Đóng", Color.parseColor("#22FFFFFF"), Color.parseColor("#CBD5E1")) {
            dialog.dismiss()
        }
        header.addView(titleCol)
        header.addView(closeBtn)
        root.addView(header)

        val spacerTop = View(activity).apply { layoutParams = LinearLayout.LayoutParams(1, dp(activity, 12)) }
        root.addView(spacerTop)

        // Two-column landscape body
        val bodyRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Left column: Pairing + Wi-Fi info + GitHub OTA Card
        val leftCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(activity, 10)
            }
        }

        val pairCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox(Color.parseColor("#14FFFFFF"), Color.parseColor("#24FFFFFF"), 14, activity)
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            addView(TextView(activity).apply {
                text = if (info == null) "Ghép nối với máy tính" else "Thông tin kết nối hiện tại"
                setTextColor(Color.parseColor("#2DD4BF"))
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
            })
            addView(TextView(activity).apply {
                text = if (info == null)
                    "Mở MonitorBox Lite trên PC (http://127.0.0.1:8585) → Wi-Fi & Tailscale → bấm Mở Firewall (nếu lần đầu) rồi quét mã QR hoặc sao chép liên kết ghép nối."
                else
                    "Địa chỉ đã ghép nối: ${info.paired.joinToString().ifBlank { "Chưa có" }}\nĐịa chỉ tìm thấy: ${info.found ?: "Chưa có"}"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 11.5f
                setPadding(0, dp(activity, 5), 0, dp(activity, 9))
            })
            addView(pillButton(
                activity,
                "📋 Dán liên kết ghép nối (Wi-Fi / Tailscale)",
                Color.parseColor("#2238BDF8"),
                Color.parseColor("#7DD3FC"),
                Color.parseColor("#6638BDF8")
            ) {
                dialog.dismiss()
                onPasteLink()
            })
        }
        leftCol.addView(pairCard)

        leftCol.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(1, dp(activity, 9)) })

        // Same-Wi-Fi Auto Discovery Card (works even BEFORE first pairing!)
        val wifiListBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        val wifiScanStatus = TextView(activity).apply {
            text = "Đang tự quét máy tính cùng mạng Wi-Fi..."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(activity, 4), 0, dp(activity, 4))
        }
        fun runWifiScan() {
            wifiScanStatus.text = "Đang quét mạng Wi-Fi (cổng 53535)..."
            wifiListBox.removeAllViews()
            scanWifiPcs(activity) { found ->
                if (activity.isFinishing || activity.isDestroyed) return@scanWifiPcs
                wifiListBox.removeAllViews()
                if (found.isEmpty()) {
                    wifiScanStatus.text = "Chưa thấy PC cùng Wi-Fi. Hãy mở MonitorBox Lite trên PC và bấm Mở Firewall."
                } else {
                    wifiScanStatus.text = "Tìm thấy ${found.size} máy tính trên cùng mạng Wi-Fi:"
                    found.forEach { pc ->
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = roundedBox(Color.parseColor("#2222C55E"), Color.parseColor("#6622C55E"), 10, activity)
                            setPadding(dp(activity, 10), dp(activity, 7), dp(activity, 10), dp(activity, 7))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(activity, 5)
                            }
                            setOnClickListener {
                                dialog.dismiss()
                                onPairDiscovered(pc.pairLink)
                            }
                            addView(LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                                addView(TextView(activity).apply {
                                    text = "💻 ${pc.name}"
                                    setTextColor(Color.WHITE)
                                    textSize = 12f
                                    typeface = Typeface.DEFAULT_BOLD
                                })
                                addView(TextView(activity).apply {
                                    text = "${pc.ip}:${pc.port}"
                                    setTextColor(Color.parseColor("#94A3B8"))
                                    textSize = 10.5f
                                })
                            })
                            addView(TextView(activity).apply {
                                text = "Kết nối →"
                                setTextColor(Color.parseColor("#4ADE80"))
                                textSize = 11.5f
                                typeface = Typeface.DEFAULT_BOLD
                            })
                        }
                        wifiListBox.addView(row)
                    }
                }
            }
        }
        val wifiCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox(Color.parseColor("#14FFFFFF"), Color.parseColor("#2E2DD4BF"), 14, activity)
            setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9))
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(activity).apply {
                    text = "📶 Quét kết nối cùng Wi-Fi"
                    setTextColor(Color.parseColor("#2DD4BF"))
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(pillButton(activity, "↻ Quét lại", Color.parseColor("#222DD4BF"), Color.parseColor("#5EEAD4")) {
                    runWifiScan()
                })
            })
            addView(wifiScanStatus)
            addView(wifiListBox)
        }
        leftCol.addView(wifiCard)
        runWifiScan()

        leftCol.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(1, dp(activity, 9)) })

        // GitHub OTA Card directly inside Connection dialog
        val otaCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBox(Color.parseColor("#222DD4BF"), Color.parseColor("#662DD4BF"), 14, activity)
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            setOnClickListener {
                dialog.dismiss()
                showOtaDialog(activity, onDismiss)
            }
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(activity).apply {
                    text = "🚀 Cập nhật OTA GitHub"
                    setTextColor(Color.WHITE)
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                })
                addView(TextView(activity).apply {
                    text = "Đọc ghi chú Markdown & tải trực tiếp trên app (v${BuildConfig.VERSION_NAME})"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 10.5f
                })
            })
            addView(TextView(activity).apply {
                text = "Kiểm tra →"
                setTextColor(Color.parseColor("#5EEAD4"))
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
            })
        }
        leftCol.addView(otaCard)
        bodyRow.addView(leftCol)

        // Right column: Manual IP & Switches (when paired)
        if (info != null) {
            val rightCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f)
                background = roundedBox(Color.parseColor("#14FFFFFF"), Color.parseColor("#24FFFFFF"), 14, activity)
                setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            }
            rightCol.addView(TextView(activity).apply {
                text = "Địa chỉ PC thủ công (IP LAN / Tailscale)"
                setTextColor(Color.WHITE)
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
            })
            val input = EditText(activity).apply {
                setText(info.manual.joinToString(", "))
                hint = "VD: 192.168.1.10 hoặc 100.x.y.z"
                setHintTextColor(Color.parseColor("#64748B"))
                setTextColor(Color.WHITE)
                textSize = 12.5f
                isSingleLine = true
                background = roundedBox(Color.parseColor("#1A000000"), Color.parseColor("#44FFFFFF"), 10, activity)
                setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(activity, 6)
                    bottomMargin = dp(activity, 6)
                }
            }
            rightCol.addView(input)

            fun styledCheck(label: String, checked: Boolean, onToggle: (Boolean) -> Unit): CheckBox =
                CheckBox(activity).apply {
                    text = label
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 11.5f
                    isChecked = checked
                    setOnCheckedChangeListener { _, on -> onToggle(on) }
                }

            rightCol.addView(styledCheck("Tự tìm PC trên mạng khi mất kết nối", autoSearch, onAutoSearchChanged))
            rightCol.addView(styledCheck("Giữ kết nối Wi-Fi ở chế độ chờ", directWifiStandby, onDirectWifiStandbyChanged))
            rightCol.addView(styledCheck("Dùng vị trí điện thoại cho thời tiết", localWeatherEnabled, onLocalWeatherChanged))

            rightCol.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(1, dp(activity, 6)) })
            rightCol.addView(pillButton(
                activity,
                "💾 Lưu & Kết nối lại",
                Color.parseColor("#2DD4BF"),
                Color.parseColor("#042F2E")
            ) {
                dialog.dismiss()
                onSaveManual(input.text.toString())
            })
            bodyRow.addView(rightCol)
        }

        val scroll = ScrollView(activity).apply { addView(bodyRow) }
        root.addView(scroll)

        dialog.setContentView(root)
        dialog.setOnDismissListener { onDismiss() }
        val maxW = (activity.resources.displayMetrics.widthPixels * 0.88).toInt().coerceAtMost(dp(activity, 760))
        dialog.window?.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    fun showOtaDialog(activity: Activity, onDismiss: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox(Color.parseColor("#F5111724"), Color.parseColor("#6638BDF8"), 22, activity, 1)
            setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 16))
        }

        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val verSubtitle = TextView(activity).apply {
            text = "Hiện tại: v${BuildConfig.VERSION_NAME} → Đang kiểm tra GitHub Releases..."
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 11.5f
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(activity).apply {
                text = "🚀 Cập nhật OTA GitHub (Tải trực tiếp)"
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
            })
            addView(verSubtitle)
        }
        val closeBtn = pillButton(activity, "✕ Đóng", Color.parseColor("#22FFFFFF"), Color.parseColor("#CBD5E1")) {
            dialog.dismiss()
        }
        header.addView(titleCol)
        header.addView(closeBtn)
        root.addView(header)

        val statusTxt = TextView(activity).apply {
            text = "Đang kết nối tới NgocNam2006/MonitorBox-Lite..."
            setTextColor(Color.parseColor("#5EEAD4"))
            textSize = 12f
            setPadding(0, dp(activity, 8), 0, dp(activity, 6))
        }
        root.addView(statusTxt)

        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 8)).apply {
                bottomMargin = dp(activity, 8)
            }
        }
        root.addView(progressBar)

        val mdView = TextView(activity).apply {
            text = "Đang tải ghi chú phát hành (Markdown)..."
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 12f
            setLineSpacing(dp(activity, 3).toFloat(), 1f)
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
        }
        val mdScroll = ScrollView(activity).apply {
            background = roundedBox(Color.parseColor("#88060A12"), Color.parseColor("#22FFFFFF"), 14, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 165))
            addView(mdView)
        }
        root.addView(mdScroll)

        var latestApkUrl = ""
        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(activity, 12), 0, 0)
        }
        val installBtn = pillButton(activity, "⬇ Tải & Cài đặt ngay", Color.parseColor("#2DD4BF"), Color.parseColor("#042F2E")) {
            if (latestApkUrl.isNotBlank()) {
                downloadAndInstallDirect(activity, latestApkUrl, statusTxt, progressBar)
            }
        }.apply { visibility = View.GONE }

        val refreshBtn = pillButton(activity, "↻ Kiểm tra lại", Color.parseColor("#1CFFFFFF"), Color.WHITE, Color.parseColor("#33FFFFFF")) {
            statusTxt.text = "Đang kiểm tra lại..."
            installBtn.visibility = View.GONE
            fetchLatestRelease(activity, verSubtitle, statusTxt, mdView, installBtn) { url -> latestApkUrl = url }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(activity, 8)
            }
        }
        footer.addView(refreshBtn)
        footer.addView(installBtn)
        root.addView(footer)

        dialog.setContentView(root)
        dialog.setOnDismissListener { onDismiss() }
        val maxW = (activity.resources.displayMetrics.widthPixels * 0.86).toInt().coerceAtMost(dp(activity, 700))
        dialog.window?.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()

        fetchLatestRelease(activity, verSubtitle, statusTxt, mdView, installBtn) { url -> latestApkUrl = url }
    }

    private fun fetchLatestRelease(
        activity: Activity,
        verSubtitle: TextView,
        statusTxt: TextView,
        mdView: TextView,
        installBtn: TextView,
        onApkUrl: (String) -> Unit
    ) {
        Thread {
            try {
                val conn = (URL("https://api.github.com/repos/NgocNam2006/MonitorBox-Lite/releases/latest").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "MonitorBox-Lite-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code !in 200..299) throw Exception("GitHub HTTP $code")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val notes = json.optString("body", "")
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "").lowercase()
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "")
                            break
                        }
                    }
                }
                val cur = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")
                val latest = tag.removePrefix("v").removePrefix("V")
                val hasNew = latest.isNotBlank() && compareSemver(latest, cur) > 0
                val renderedMd = renderMarkdownToSpannable(notes)

                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    onApkUrl(apkUrl)
                    verSubtitle.text = "Hiện tại: v$cur  →  Mới nhất: ${if (tag.isNotBlank()) tag else "—"}"
                    mdView.text = renderedMd
                    if (hasNew && apkUrl.isNotBlank()) {
                        statusTxt.text = "✨ Đã có bản mới $tag! Bấm nút bên dưới để tải trực tiếp trong app."
                        statusTxt.setTextColor(Color.parseColor("#5EEAD4"))
                        installBtn.text = "⬇ Tải & Cài đặt $tag"
                        installBtn.visibility = View.VISIBLE
                    } else {
                        statusTxt.text = "✅ Bạn đang dùng phiên bản mới nhất (v$cur)."
                        statusTxt.setTextColor(Color.parseColor("#4ADE80"))
                        installBtn.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    statusTxt.text = "⚠ Không kiểm tra được bản cập nhật: ${e.message}"
                    statusTxt.setTextColor(Color.parseColor("#F87171"))
                }
            }
        }.start()
    }

    private fun downloadAndInstallDirect(
        activity: Activity,
        apkUrl: String,
        statusTxt: TextView,
        progressBar: ProgressBar
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(activity, "Vui lòng bật quyền 'Cài đặt ứng dụng không rõ nguồn gốc' rồi bấm tải lại!", Toast.LENGTH_LONG).show()
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            activity.startActivity(intent)
            return
        }
        progressBar.visibility = View.VISIBLE
        progressBar.progress = 0
        statusTxt.text = "Đang tải APK trực tiếp từ GitHub..."

        Thread {
            try {
                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "MonitorBox-Lite-Android/${BuildConfig.VERSION_NAME}")
                }
                if (conn.responseCode !in 200..299) throw Exception("Tải thất bại HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong.coerceAtLeast(0L)
                val outFile = File(activity.cacheDir, "monitorbox-ota-update.apk")
                if (outFile.exists()) outFile.delete()

                var copied = 0L
                var lastUi = 0L
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            copied += n
                            val now = System.currentTimeMillis()
                            if (now - lastUi > 120L || (total > 0 && copied >= total)) {
                                lastUi = now
                                val pct = if (total > 0) ((copied * 100L) / total).toInt().coerceIn(0, 100) else 0
                                activity.runOnUiThread {
                                    progressBar.progress = pct
                                    statusTxt.text = if (total > 0) "Đang tải trực tiếp... $pct%" else "Đang tải ${copied / 1024} KB..."
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                activity.runOnUiThread {
                    progressBar.progress = 100
                    statusTxt.text = "✅ Tải xong! Đang mở trình cài đặt..."
                }
                installWithPackageInstaller(activity, outFile)
            } catch (e: Exception) {
                activity.runOnUiThread {
                    statusTxt.text = "⚠ Lỗi tải cập nhật: ${e.message}"
                    statusTxt.setTextColor(Color.parseColor("#F87171"))
                }
            }
        }.start()
    }

    private fun installWithPackageInstaller(context: Context, apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("monitorbox_ota.apk", 0, apkFile.length()).use { out ->
                    apkFile.inputStream().use { input -> input.copyTo(out) }
                    session.fsync(out)
                }
                val intent = Intent(context, OtaInstallReceiver::class.java).apply {
                    action = OtaInstallReceiver.ACTION_OTA_INSTALL
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(context, sessionId, intent, flags)
                session.commit(pi.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        } finally {
            runCatching { apkFile.delete() }
        }
    }

    private fun renderMarkdownToSpannable(md: String): CharSequence {
        if (md.isBlank()) return "Chưa có ghi chú phát hành."
        val sb = SpannableStringBuilder()
        val lines = md.replace("\r\n", "\n").lines()
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) {
                sb.append("\n")
                continue
            }
            when {
                line.startsWith("### ") -> appendStyledLine(sb, line.removePrefix("### "), Color.parseColor("#7DD3FC"), 1.08f, true)
                line.startsWith("## ") -> appendStyledLine(sb, line.removePrefix("## "), Color.parseColor("#5EEAD4"), 1.16f, true)
                line.startsWith("# ") -> appendStyledLine(sb, line.removePrefix("# "), Color.WHITE, 1.25f, true)
                line.startsWith("- ") || line.startsWith("* ") -> {
                    val bStart = sb.length
                    sb.append("• ")
                    sb.setSpan(ForegroundColorSpan(Color.parseColor("#2DD4BF")), bStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    appendInlineMarkdown(sb, line.drop(2))
                    sb.append("\n")
                }
                else -> {
                    appendInlineMarkdown(sb, line)
                    sb.append("\n")
                }
            }
        }
        return sb
    }

    private fun appendStyledLine(sb: SpannableStringBuilder, text: String, color: Int, scale: Float, bold: Boolean) {
        val start = sb.length
        appendInlineMarkdown(sb, text)
        val end = sb.length
        sb.setSpan(ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(scale), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (bold) sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n")
    }

    private fun appendInlineMarkdown(sb: SpannableStringBuilder, text: String) {
        var i = 0
        while (i < text.length) {
            if (i + 1 < text.length && text[i] == '*' && text[i + 1] == '*') {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    val s = sb.length
                    sb.append(text.substring(i + 2, end))
                    sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(Color.WHITE), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    val s = sb.length
                    sb.append(" ${text.substring(i + 1, end)} ")
                    sb.setSpan(TypefaceSpan("monospace"), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(BackgroundColorSpan(Color.parseColor("#3338BDF8")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = end + 1
                    continue
                }
            }
            sb.append(text[i])
            i++
        }
    }

    private data class DiscoveredWifiPc(
        val name: String,
        val ip: String,
        val port: Int,
        val pairLink: String
    )

    private fun scanWifiPcs(activity: Activity, onResult: (List<DiscoveredWifiPc>) -> Unit) {
        Thread {
            val found = LinkedHashMap<String, DiscoveredWifiPc>()
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 350
                    val payload = "MONITORBOX_DISCOVER".toByteArray(Charsets.UTF_8)
                    val targets = mutableSetOf("255.255.255.255")
                    val ifaces = runCatching { Collections.list(NetworkInterface.getNetworkInterfaces()) }.getOrDefault(emptyList())
                    for (nif in ifaces) {
                        if (!runCatching { nif.isUp && !nif.isLoopback }.getOrDefault(false)) continue
                        for (addr in runCatching { Collections.list(nif.inetAddresses) }.getOrDefault(emptyList())) {
                            if (addr is Inet4Address && addr.isSiteLocalAddress) {
                                val ip = addr.hostAddress ?: continue
                                val prefix = ip.substringBeforeLast('.', "")
                                if (prefix.isNotBlank()) targets.add("$prefix.255")
                            }
                        }
                    }
                    for (t in targets) {
                        runCatching { sock.send(DatagramPacket(payload, payload.size, InetAddress.getByName(t), 53535)) }
                    }
                    val deadline = System.currentTimeMillis() + 900L
                    val buf = ByteArray(2048)
                    while (System.currentTimeMillis() < deadline) {
                        val pkt = DatagramPacket(buf, buf.size)
                        val ok = runCatching { sock.receive(pkt); true }.getOrDefault(false)
                        if (!ok) break
                        val txt = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val obj = runCatching { JSONObject(txt) }.getOrNull() ?: continue
                        val linkStr = obj.optString("link", "").trim()
                        if (linkStr.isBlank()) continue
                        val name = obj.optString("pc", pkt.address?.hostAddress ?: "Windows PC")
                        val ip = pkt.address?.hostAddress ?: ""
                        val port = obj.optInt("port", 8586)
                        found[ip.ifBlank { name }] = DiscoveredWifiPc(name, ip, port, linkStr)
                    }
                }
            }
            val list = found.values.toList()
            activity.runOnUiThread { onResult(list) }
        }.start()
    }

    private fun compareSemver(a: String, b: String): Int {
        val pa = a.split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
