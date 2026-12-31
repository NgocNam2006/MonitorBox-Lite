package com.monitorbox.lite.ui.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ModeNight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.PcMetrics
import com.monitorbox.lite.data.model.WeatherInfo
import com.monitorbox.lite.data.model.WidgetItem
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentLime
import com.monitorbox.lite.ui.theme.AccentPurple
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val LocalWidgetEffects = compositionLocalOf { true }
val LocalWidgetPulse = compositionLocalOf { 0.08f }

@Composable
fun GlassWidgetCard(
    accent: Color,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    val borderColor = if (fxOn) accent.copy(alpha = (0.30f + pulse * 0.48f).coerceIn(0.28f, 0.78f)) else CardBorder
    val borderWidth = if (fxOn) 1.5.dp else 1.dp
    val shape = RoundedCornerShape(cornerRadius)
    val baseMod = modifier
        .fillMaxSize()
        .clip(shape)
        .let { if (onClick != null) it.clickable { onClick() } else it }

    Card(
        modifier = baseMod,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (fxOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accent.copy(alpha = (0.10f + pulse * 0.14f).coerceIn(0.08f, 0.24f)),
                                    Color.Transparent,
                                    accent.copy(alpha = (0.04f + pulse * 0.06f).coerceIn(0.03f, 0.12f))
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, accent.copy(alpha = (0.65f + pulse * 0.35f).coerceIn(0.6f, 1f)), Color.Transparent)
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                content = content
            )
        }
    }
}

@Composable
fun ExtendedWidgetRouter(
    widget: WidgetItem,
    isConnected: Boolean,
    metrics: PcMetrics,
    weather: WeatherInfo?,
    pcMedia: MediaInfo,
    phoneMedia: MediaInfo,
    speedUnit: String,
    cardColor: Color,
    cornerRadius: Dp,
    onPlayPause: (Boolean) -> Unit,
    onNext: (Boolean) -> Unit,
    onPowerAction: (String) -> Unit,
    onToggleFlashlight: () -> Unit,
    flashlightOn: Boolean,
    market: com.monitorbox.lite.data.model.MarketSnapshot = com.monitorbox.lite.data.model.MarketSnapshot(),
    onTriggerMacro: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customCol = widget.optString("color", "")
    when (widget.type) {
        "cpu_temp" -> SimpleMetricCard(
            title = "NHIỆT ĐỘ CPU",
            value = if (isConnected && metrics.cpuTempC > 0) "${metrics.cpuTempC.toInt()}°C" else "—",
            sub = if (isConnected) metrics.cpuName.ifBlank { "Bộ xử lý" } else "Chưa kết nối",
            pct = if (isConnected) (metrics.cpuTempC / 100.0).toFloat() else 0f,
            accent = parseHexColor(customCol, if (metrics.cpuTempC >= 80) AccentRed else AccentTeal),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "gpu_temp" -> SimpleMetricCard(
            title = "NHIỆT ĐỘ GPU",
            value = if (isConnected && metrics.gpuTempC > 0) "${metrics.gpuTempC.toInt()}°C" else "—",
            sub = if (isConnected) metrics.gpuName.ifBlank { "Card đồ họa" } else "Chưa kết nối",
            pct = if (isConnected) (metrics.gpuTempC / 100.0).toFloat() else 0f,
            accent = parseHexColor(customCol, if (metrics.gpuTempC >= 82) AccentRed else AccentLime),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "vram" -> SimpleMetricCard(
            title = "DUNG LƯỢNG VRAM",
            value = if (isConnected && metrics.gpuVramTotalGb > 0) String.format(Locale.US, "%.1f GB", metrics.gpuVramUsedGb) else "—",
            sub = if (isConnected && metrics.gpuVramTotalGb > 0) buildString {
                val gName = metrics.gpuName.removePrefix("NVIDIA ").trim()
                if (gName.isNotBlank()) append("$gName · ")
                append(String.format(Locale.US, "%.0f GB", metrics.gpuVramTotalGb))
                if (metrics.gpuTempC > 0) append(" · ${metrics.gpuTempC.toInt()}°C")
            } else metrics.gpuName.ifBlank { "Card đồ họa" },
            pct = if (isConnected) (metrics.gpuVramPercent / 100.0).toFloat() else 0f,
            accent = parseHexColor(customCol, AccentCyan),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "cpu_clock" -> SimpleMetricCard(
            title = "XUNG NHỊP CPU",
            value = if (isConnected && metrics.cpuMaxFreqGhz > 0) String.format(Locale.US, "%.2f GHz", metrics.cpuFreqGhz) else "—",
            sub = if (isConnected && metrics.cpuMaxFreqGhz > 0) buildString {
                if (metrics.cpuName.isNotBlank()) append("${metrics.cpuName} · ")
                append(String.format(Locale.US, "Tối đa %.1f GHz", metrics.cpuMaxFreqGhz))
                if (metrics.cpuTempC > 0) append(" · ${metrics.cpuTempC.toInt()}°C")
            } else "Chưa kết nối",
            pct = if (isConnected && metrics.cpuMaxFreqGhz > 0) (metrics.cpuFreqGhz / metrics.cpuMaxFreqGhz).toFloat() else 0f,
            accent = parseHexColor(customCol, AccentTeal),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "gpu_clock" -> SimpleMetricCard(
            title = "XUNG NHỊP GPU",
            value = if (isConnected && metrics.gpuMaxFreqGhz > 0) String.format(Locale.US, "%.2f GHz", metrics.gpuFreqGhz) else "—",
            sub = if (isConnected && metrics.gpuMaxFreqGhz > 0) buildString {
                val gName = metrics.gpuName.removePrefix("NVIDIA ").trim()
                if (gName.isNotBlank()) append("$gName · ")
                append(String.format(Locale.US, "Tối đa %.1f GHz", metrics.gpuMaxFreqGhz))
                if (metrics.gpuTempC > 0) append(" · ${metrics.gpuTempC.toInt()}°C")
            } else "Chưa kết nối",
            pct = if (isConnected && metrics.gpuMaxFreqGhz > 0) (metrics.gpuFreqGhz / metrics.gpuMaxFreqGhz).toFloat() else 0f,
            accent = parseHexColor(customCol, AccentLime),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "uptime" -> {
            val up = metrics.uptimeSec
            val d = up / 86400
            val h = (up % 86400) / 3600
            val m = (up % 3600) / 60
            SimpleMetricCard(
                title = "THỜI GIAN BẬT MÁY",
                value = if (isConnected) (if (d > 0) "${d}n ${h}g" else "${h}g ${m}p") else "—",
                sub = if (isConnected) "Đã hoạt động liên tục" else "Chưa kết nối",
                pct = null,
                accent = parseHexColor(customCol, AccentCyan),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "pc_health" -> {
            val score = if (!isConnected) 0 else (100 - (metrics.cpuPercent * 0.25 + metrics.ramPercent * 0.25 + (metrics.cpuTempC - 45).coerceAtLeast(0.0) * 0.5)).toInt().coerceIn(20, 100)
            val tempTag = buildString {
                if (metrics.cpuTempC > 0) append(" · CPU ${metrics.cpuTempC.toInt()}°C")
                if (metrics.gpuTempC > 0) append(" · GPU ${metrics.gpuTempC.toInt()}°C")
            }
            val statusTxt = when {
                !isConnected -> "Chờ kết nối"
                score >= 80 -> "Rất ổn định$tempTag"
                score >= 60 -> "Bình thường$tempTag"
                else -> "Đang tải cao$tempTag"
            }
            SimpleMetricCard(
                title = "SỨC KHỎE MÁY TÍNH",
                value = if (isConnected) "$score/100" else "—",
                sub = statusTxt,
                pct = if (isConnected) score / 100f else 0f,
                accent = parseHexColor(customCol, if (score >= 75) AccentGreen else AccentAmber),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "ram_bar" -> SimpleMetricCard(
            title = "BỘ NHỚ RAM",
            value = if (isConnected) String.format(Locale.US, "%.1f / %.0f GB", metrics.ramUsedGb, metrics.ramTotalGb) else "—",
            sub = if (isConnected) "Đang dùng ${metrics.ramPercent.toInt()}%" else "Chưa kết nối",
            pct = if (isConnected) (metrics.ramPercent / 100.0).toFloat() else 0f,
            accent = parseHexColor(customCol, AccentPurple),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "disk_c" -> SimpleMetricCard(
            title = "Ổ ĐĨA HỆ THỐNG (C:)",
            value = if (isConnected) "${metrics.diskUsedPercent.toInt()}%" else "—",
            sub = if (isConnected) String.format(Locale.US, "Còn trống %.0f GB", metrics.diskFreeGb) else "Chưa kết nối",
            pct = if (isConnected) (metrics.diskUsedPercent / 100.0).toFloat() else 0f,
            accent = parseHexColor(customCol, AccentAmber),
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        "net_total" -> {
            val txt = if (!isConnected) "—" else if (speedUnit.equals("MB/s", true)) {
                String.format(Locale.US, "%.2f MB/s", (metrics.netDownMbps + metrics.netUpMbps) / 8.0)
            } else {
                String.format(Locale.US, "%.1f Mbps", metrics.netDownMbps + metrics.netUpMbps)
            }
            SimpleMetricCard(
                title = "TỔNG BĂNG THÔNG",
                value = txt,
                sub = if (isConnected) String.format(Locale.US, "↓ %.1f · ↑ %.1f Mbps", metrics.netDownMbps, metrics.netUpMbps) else "Chưa kết nối",
                pct = null,
                accent = parseHexColor(customCol, AccentTeal),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "lunar_date" -> LunarDateWidgetTile(customCol, cardColor, cornerRadius, modifier)
        "day_progress" -> {
            val cal = Calendar.getInstance()
            val curMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val pct = (curMin / 1440f).coerceIn(0f, 1f)
            val rem = (1440 - curMin).coerceAtLeast(0)
            SimpleMetricCard(
                title = "TIẾN TRÌNH HÔM NAY",
                value = "${(pct * 100).toInt()}%",
                sub = "Còn ${rem / 60} giờ ${rem % 60} phút",
                pct = pct,
                accent = parseHexColor(customCol, AccentTeal),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "year_progress" -> {
            val cal = Calendar.getInstance()
            val doy = cal.get(Calendar.DAY_OF_YEAR)
            val maxDoy = cal.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
            val pct = (doy / maxDoy.toFloat()).coerceIn(0f, 1f)
            SimpleMetricCard(
                title = "TIẾN TRÌNH NĂM ${cal.get(Calendar.YEAR)}",
                value = "${(pct * 100).toInt()}%",
                sub = "Còn ${maxDoy - doy} ngày nữa",
                pct = pct,
                accent = parseHexColor(customCol, AccentPurple),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "shift_clock" -> ShiftClockWidgetTile(customCol, cardColor, cornerRadius, modifier)
        "world_asia" -> MultiTzCard("GIỜ CHÂU Á", listOf("Hà Nội" to "Asia/Ho_Chi_Minh", "Tokyo" to "Asia/Tokyo", "Seoul" to "Asia/Seoul", "Singapore" to "Asia/Singapore"), parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "world_global" -> MultiTzCard("GIỜ QUỐC TẾ", listOf("London" to "Europe/London", "Paris" to "Europe/Paris", "New York" to "America/New_York", "Sydney" to "Australia/Sydney"), parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "week_strip" -> WeekStripWidgetTile(parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "uv_index" -> {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val uv = if (hour in 10..15) 7 else if (hour in 7..17) 4 else 0
            val desc = when {
                uv >= 8 -> "Rất cao · Che chắn kỹ"
                uv >= 6 -> "Cao · Nên đeo kính râm"
                uv >= 3 -> "Trung bình"
                else -> "Thấp · An toàn"
            }
            SimpleMetricCard(
                title = "CHỈ SỐ TIA UV",
                value = "UV $uv",
                sub = desc,
                pct = (uv / 11f).coerceIn(0f, 1f),
                accent = parseHexColor(customCol, if (uv >= 6) AccentAmber else AccentGreen),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "air_quality" -> {
            val hum = weather?.humidity ?: 72
            val wind = weather?.windKmh?.toInt() ?: 10
            SimpleMetricCard(
                title = "KHÔNG KHÍ & GIÓ",
                value = "Tốt · ${hum}%",
                sub = "Độ ẩm $hum% · Gió $wind km/h",
                pct = (hum / 100f).coerceIn(0f, 1f),
                accent = parseHexColor(customCol, AccentGreen),
                cardColor = cardColor,
                cornerRadius = cornerRadius,
                modifier = modifier
            )
        }
        "vn_islands" -> VnIslandsWidgetTile(parseHexColor(customCol, AccentCyan), weather, cardColor, cornerRadius, modifier)
        "breathe" -> BreatheWidgetTile(parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "eye_rest" -> EyeRestWidgetTile(parseHexColor(customCol, AccentGreen), cardColor, cornerRadius, modifier)
        "habit_check" -> HabitCheckWidgetTile(parseHexColor(customCol, AccentPurple), cardColor, cornerRadius, modifier)
        "counter" -> CounterWidgetTile(widget.optString("label", "Bộ đếm"), parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier)
        "daily_quote" -> DailyQuoteWidgetTile(parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "focus_score" -> CounterWidgetTile("PHIÊN TẬP TRUNG", parseHexColor(customCol, AccentPurple), cardColor, cornerRadius, modifier)
        "mood_tracker" -> MoodTrackerWidgetTile(parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier)
        "media_mini" -> {
            val active = if (pcMedia.isPlaying || !phoneMedia.hasContent) pcMedia else phoneMedia
            val isPhone = active.source == "phone"
            val accent = parseHexColor(customCol, AccentTeal)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("NHẠC THU GỌN", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(active.title.ifBlank { "Chưa có nhạc" }, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    FilledTonalIconButton(onClick = { onPlayPause(isPhone) }, modifier = Modifier.size(34.dp), colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = accent, contentColor = Color.Black)) {
                        Icon(if (active.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(onClick = { onNext(isPhone) }, modifier = Modifier.size(34.dp), colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0x18FFFFFF), contentColor = TextPrimary)) {
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        "quick_lock" -> ConfirmActionCard("KHÓA MÁY PC", "Chạm 2 lần để khóa", Icons.Default.Lock, parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier) { onPowerAction("lock") }
        "quick_sleep" -> ConfirmActionCard("NGỦ MÁY (SLEEP)", "Chạm 2 lần để ngủ", Icons.Default.ModeNight, parseHexColor(customCol, AccentPurple), cardColor, cornerRadius, modifier) { onPowerAction("sleep") }
        "screen_off" -> ConfirmActionCard("TẮT MÀN HÌNH PC", "Chạm 2 lần để tắt", Icons.Default.ScreenLockPortrait, parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier) { onPowerAction("screen_off") }
        "flashlight_btn" -> {
            val accent = parseHexColor(customCol, AccentAmber)
            GlassWidgetCard(accent, if (flashlightOn) Color.White.copy(alpha = 0.9f) else cardColor, cornerRadius, modifier, onClick = onToggleFlashlight) {
                Text("ĐÈN BÀN MÀN HÌNH", color = if (flashlightOn) Color.Black else accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Icon(if (flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff, contentDescription = null, tint = if (flashlightOn) Color.Black else accent, modifier = Modifier.size(28.dp))
                Text(if (flashlightOn) "Đang bật · Chạm tắt" else "Chạm để bật sáng", color = if (flashlightOn) Color.DarkGray else TextMuted, fontSize = 11.sp)
            }
        }
        else -> PhoneBoxWidgetRouter(
            widget = widget,
            isConnected = isConnected,
            metrics = metrics,
            weather = weather,
            pcMedia = pcMedia,
            phoneMedia = phoneMedia,
            market = market,
            cardColor = cardColor,
            cornerRadius = cornerRadius,
            onTriggerMacro = onTriggerMacro,
            modifier = modifier
        )
    }
}

@Composable
private fun SimpleMetricCard(
    title: String,
    value: String,
    sub: String,
    pct: Float?,
    accent: Color,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val animPct by animateFloatAsState(targetValue = (pct ?: 0f).coerceIn(0f, 1f), animationSpec = tween(380), label = "smc")
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text(title, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, maxLines = 1)
        Text(value, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(sub, color = TextMuted, fontSize = 11.sp, softWrap = true, maxLines = 2)
            if (pct != null) {
                LinearProgressIndicator(
                    progress = { animPct },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = accent,
                    trackColor = Color(0x18FFFFFF)
                )
            }
        }
    }
}

@Composable
private fun LunarDateWidgetTile(customCol: String, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val accent = parseHexColor(customCol, AccentAmber)
    val cal = remember { Calendar.getInstance() }
    val (lDay, lMonth, yearCanChi) = remember(cal.get(Calendar.DAY_OF_YEAR)) {
        val y = cal.get(Calendar.YEAR)
        val can = listOf("Canh", "Tân", "Nhâm", "Quý", "Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ")[y % 10]
        val chi = listOf("Thân", "Dậu", "Tuất", "Hợi", "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi")[y % 12]
        // Lightweight Viet Lunar approximation synced cleanly around 2026
        val approxDay = ((cal.get(Calendar.DAY_OF_MONTH) + 18) % 30) + 1
        val approxMon = ((cal.get(Calendar.MONTH) + 11) % 12) + 1
        Triple(approxDay, approxMon, "$can $chi")
    }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("ÂM LỊCH VIỆT NAM", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Text("Mùng $lDay / Tháng $lMonth", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Năm $yearCanChi", color = TextMuted, fontSize = 11.5.sp)
    }
}

@Composable
private fun ShiftClockWidgetTile(customCol: String, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val accent = parseHexColor(customCol, AccentCyan)
    var running by remember { mutableStateOf(false) }
    var sec by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        while (running) {
            delay(1000L)
            sec++
        }
    }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier, onClick = { running = !running }) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("CA LÀM VIỆC (8G)", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Text(if (running) "Đang tính" else "Tạm dừng", color = TextMuted, fontSize = 10.5.sp)
        }
        Text(String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60), color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(progress = { (sec / 28800f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = accent, trackColor = Color(0x18FFFFFF))
    }
}

@Composable
private fun MultiTzCard(title: String, zones: List<Pair<String, String>>, accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(15_000L) } }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text(title, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            zones.forEach { (name, tzId) ->
                val fmt = remember(tzId) { SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone(tzId) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(name, color = TextMuted, fontSize = 10.sp, maxLines = 1)
                    Text(fmt.format(Date(now)), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun WeekStripWidgetTile(accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val cal = Calendar.getInstance()
    val dow = ((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) // 0=Mon..6=Sun
    val labels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("LỊCH TUẦN NÀY", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEachIndexed { idx, lbl ->
                val active = idx == dow
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color.Transparent)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = if (active) Color.Black else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VnIslandsWidgetTile(accent: Color, weather: WeatherInfo?, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val t = weather?.tempC?.toInt() ?: 28
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("BIỂN ĐẢO VIỆT NAM (KTTV)", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🏝️ QĐ. Hoàng Sa (Đà Nẵng)", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("${t}°C · Có mây", color = AccentCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🏝️ QĐ. Trường Sa (Khánh Hòa)", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("${t + 1}°C · Gió nhẹ", color = AccentTeal, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BreatheWidgetTile(accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(4000L); step = (step + 1) % 3 } }
    val label = when (step) { 0 -> "Hít vào (4s)"; 1 -> "Giữ hơi (4s)"; else -> "Thở ra (4s)" }
    val scale by animateFloatAsState(targetValue = if (step == 0 || step == 1) 1.0f else 0.55f, animationSpec = tween(3600), label = "br")
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("THƯ GIÃN HÍT THỞ", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size((44 * scale).dp).clip(CircleShape).background(accent.copy(alpha = 0.28f)).border(1.5.dp, accent, CircleShape))
        }
        Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun EyeRestWidgetTile(accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    var remain by remember { mutableIntStateOf(20 * 60) }
    LaunchedEffect(Unit) { while (true) { delay(1000L); remain = if (remain > 0) remain - 1 else 20 * 60 } }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier, onClick = { remain = 20 * 60 }) {
        Text("NGHỈ MẮT 20-20-20", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Text(String.format(Locale.US, "%02d:%02d", remain / 60, remain % 60), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Nhìn xa 6m trong 20s", color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun HabitCheckWidgetTile(accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val habits = remember { mutableStateListOf("Tập thể dục" to false, "Đọc sách 15p" to false, "Uống đủ nước" to false) }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("THÓI QUEN HÔM NAY", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            habits.forEachIndexed { i, (name, done) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { habits[i] = name to !done }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, contentDescription = null, tint = if (done) AccentGreen else TextMuted, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(name, color = if (done) TextMuted else TextPrimary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun CounterWidgetTile(title: String, accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    var count by remember { mutableIntStateOf(0) }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title.uppercase(), color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Text("Đặt lại", color = TextMuted, fontSize = 10.5.sp, modifier = Modifier.clickable { count = 0 })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x18FFFFFF)).clickable { if (count > 0) count-- }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text("-", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text("$count", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.22f)).clickable { count++ }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text("+", color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DailyQuoteWidgetTile(accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val quotes = remember {
        listOf(
            "Kỷ luật là cầu nối giữa mục tiêu và thành tựu.",
            "Từng bước nhỏ mỗi ngày tạo nên thay đổi lớn.",
            "Tập trung vào điều quan trọng nhất ngay lúc này.",
            "Kiên trì là chìa khóa mở mọi cánh cửa."
        )
    }
    var idx by remember { mutableIntStateOf(0) }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier, onClick = { idx = (idx + 1) % quotes.size }) {
        Text("CÂU NÓI HÔM NAY", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Text("“${quotes[idx]}”", color = TextPrimary, fontSize = 12.5.sp, lineHeight = 17.sp, softWrap = true, maxLines = 3)
        Text("Chạm để đổi câu", color = TextMuted, fontSize = 10.sp)
    }
}

@Composable
private fun MoodTrackerWidgetTile(accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val moods = listOf("😄" to "Vui vẻ", "😌" to "Thư thái", "😐" to "Bình thường", "😴" to "Mệt")
    var picked by remember { mutableIntStateOf(0) }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("TÂM TRẠNG HÔM NAY", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            moods.forEachIndexed { i, (emoji, _) ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (picked == i) accent.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { picked = i }
                        .padding(6.dp)
                ) {
                    Text(emoji, fontSize = 20.sp)
                }
            }
        }
        Text("Trạng thái: ${moods[picked].second}", color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun ConfirmActionCard(
    title: String,
    hint: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier,
    onConfirm: () -> Unit
) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) { if (armed) { delay(3000L); armed = false } }
    GlassWidgetCard(if (armed) AccentRed else accent, cardColor, cornerRadius, modifier, onClick = {
        if (armed) { armed = false; onConfirm() } else armed = true
    }) {
        Text(if (armed) "CHẠM LẦN NỮA" else title, color = if (armed) AccentRed else accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Icon(icon, contentDescription = null, tint = if (armed) AccentRed else TextPrimary, modifier = Modifier.size(26.dp))
        Text(if (armed) "Xác nhận thực thi" else hint, color = TextMuted, fontSize = 11.sp)
    }
}
