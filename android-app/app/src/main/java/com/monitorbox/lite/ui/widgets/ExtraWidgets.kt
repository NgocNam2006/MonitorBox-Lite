package com.monitorbox.lite.ui.widgets

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ModeNight
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.AudioSpectrum
import com.monitorbox.lite.data.model.BatterySnapshot
import com.monitorbox.lite.data.model.DeviceBattery
import com.monitorbox.lite.data.model.NoteItem
import com.monitorbox.lite.data.model.PcMetrics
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen background Bass Audio Visualizer drawn BEHIND all translucent widgets.
 * Uses 60 thin, dense bars driven by real Windows WASAPI loopback bass + spectrum bands,
 * falling back smoothly to overall audio volume when bass is absent/low.
 */
@Composable
fun BassVisualizerBackground(
    enabled: Boolean,
    isPlaying: Boolean,
    spectrum: AudioSpectrum,
    colorMode: String,
    customColorHex: String,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val barCount = 60
    val customColor = remember(customColorHex) { parseHexColor(customColorHex, AccentTeal) }
    val activeAudio = spectrum.active || isPlaying

    var phase by remember { mutableLongStateOf(0L) }
    LaunchedEffect(activeAudio) {
        if (!activeAudio) return@LaunchedEffect
        while (true) {
            phase += 1L
            delay(50L)
        }
    }

    // Smoothly interpolate each bar height driven purely by live audio volume (Peak)
    val smoothed = remember { FloatArray(barCount) }
    LaunchedEffect(spectrum, isPlaying, phase) {
        val volLevel = spectrum.peak.coerceIn(0f, 1f)
        val t = phase * 0.22f

        for (i in 0 until barCount) {
            val target = when {
                spectrum.active -> {
                    // Drive 100% by live audio loudness (Peak) with smooth organic wave across the 60 bars
                    val wave1 = (sin(t * 1.4f + i * 0.27f) * 0.5f + 0.5f)
                    val wave2 = (sin(t * 2.3f - i * 0.41f) * 0.5f + 0.5f)
                    val envelope = 0.42f + 0.38f * wave1 + 0.20f * wave2
                    val boostedPeak = (volLevel * 1.45f).coerceIn(0f, 1f)
                    (boostedPeak * envelope).coerceIn(0.02f, 0.96f)
                }
                isPlaying -> {
                    // Phone music fallback
                    val wave1 = (sin(t * 1.3f + i * 0.30f) * 0.5f + 0.5f)
                    val wave2 = (sin(t * 2.1f - i * 0.45f) * 0.5f + 0.5f)
                    (0.14f + 0.36f * wave1 + 0.16f * wave2).coerceIn(0.04f, 0.72f)
                }
                else -> 0f
            }
            val prev = smoothed[i]
            smoothed[i] = if (target > prev) prev * 0.28f + target * 0.72f else prev * 0.74f + target * 0.26f
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val totalW = size.width
        val totalH = size.height
        val slotW = totalW / barCount
        val barW = (slotW * 0.52f).coerceAtLeast(2.2f)
        val gap = (slotW - barW) / 2f
        val maxBarH = totalH * 0.68f

        for (i in 0 until barCount) {
            val amp = smoothed[i]
            if (amp <= 0.015f) continue

            val barH = maxBarH * amp
            val x = i * slotW + gap
            val topY = totalH - barH

            val barColor = if (colorMode.equals("rgb", true)) {
                val hue = ((i * 6f) + (phase * 3.0f)) % 360f
                Color.hsv(hue, 0.85f, 0.95f)
            } else {
                customColor
            }

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        barColor.copy(alpha = 0.55f),
                        barColor.copy(alpha = 0.16f)
                    ),
                    startY = topY,
                    endY = totalH
                ),
                topLeft = Offset(x, topY),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

/* ========================= 1. PIN THIẾT BỊ (LAPTOP, CHUỘT, TAI NGHE...) ========================= */
@Composable
fun BatteriesWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    batteries: BatterySnapshot,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val scope = widget.optString("scope", "all")
    val showLaptop = widget.optBool("showLaptop", true) && scope != "peripherals"
    val showHeadphones = widget.optBool("showHeadphones", true)
    val showMouse = widget.optBool("showMouse", true)
    val showKeyboard = widget.optBool("showKeyboard", true)
    val showController = widget.optBool("showController", true)

    val list = batteries.devices.filter { dev ->
        when (dev.kind) {
            "laptop" -> showLaptop
            "headphones" -> showHeadphones
            "mouse" -> showMouse
            "keyboard" -> showKeyboard
            "controller" -> showController
            else -> showController
        }
    }

    val customAccent = parseHexColor(widget.optString("color", ""), AccentGreen)
    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    val alertOn = LocalAlertGlow.current
    val hasLowBattery = alertOn && isConnected && list.any { it.level in 1..15 && !it.charging }
    val batBorder = when {
        hasLowBattery -> AccentRed.copy(alpha = (0.45f + pulse * 0.55f).coerceIn(0.45f, 1.0f))
        fxOn -> customAccent.copy(alpha = (0.30f + pulse * 0.45f).coerceIn(0.28f, 0.76f))
        else -> customAccent.copy(alpha = 0.28f)
    }
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (fxOn || hasLowBattery) 1.6.dp else 1.dp, batBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PIN THIẾT BỊ", color = customAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                Text(if (isConnected && list.isNotEmpty()) "${list.size} thiết bị" else "", color = TextMuted, fontSize = 11.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (!isConnected) {
                Text("Chưa kết nối máy tính", color = TextMuted, fontSize = 12.5.sp)
            } else if (list.isEmpty()) {
                Text(
                    "Chưa phát hiện thiết bị không dây báo pin cho Windows (Bluetooth / Laptop).",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.take(5).forEach { dev ->
                        BatteryDeviceRow(dev)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryDeviceRow(dev: DeviceBattery) {
    val col = when {
        dev.level <= 15 -> AccentRed
        dev.level <= 35 -> AccentAmber
        else -> AccentGreen
    }
    val icon = when (dev.kind) {
        "laptop" -> Icons.Default.Computer
        "mouse" -> Icons.Default.Mouse
        "headphones" -> Icons.Default.Headphones
        "keyboard" -> Icons.Default.Keyboard
        "controller" -> Icons.Default.SportsEsports
        else -> Icons.Default.BatteryStd
    }
    val animPct by animateFloatAsState(targetValue = (dev.level / 100f).coerceIn(0f, 1f), animationSpec = tween(450), label = "bat")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = col, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = dev.name,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    softWrap = true,
                    maxLines = 2
                )
            }
            Text(
                text = "${dev.level}%" + if (dev.charging) " ⚡" else "",
                color = col,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { animPct },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = col,
            trackColor = Color(0xFF18222D)
        )
    }
}

@Composable
fun LaptopBatteryWidgetTile(
    widget: WidgetItem? = null,
    isConnected: Boolean,
    batteries: BatterySnapshot,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val pct = if (batteries.hasLaptop) batteries.laptopLevel else -1
    val defaultCol = when {
        pct < 0 -> TextMuted
        pct <= 15 -> AccentRed
        pct <= 35 -> AccentAmber
        else -> AccentGreen
    }
    val col = parseHexColor(widget?.optString("color", "").orEmpty(), defaultCol)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, col.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PIN LAPTOP", color = col, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                if (batteries.laptopCharging || batteries.laptopPlugged) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = if (!isConnected) "—" else if (pct >= 0) "$pct%" else "Desktop PC",
                color = TextPrimary,
                fontSize = if (pct >= 0) 26.sp else 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    !isConnected -> "Chưa kết nối"
                    pct < 0 -> "Không có pin"
                    batteries.laptopCharging -> "Đang sạc"
                    batteries.laptopPlugged -> "Đã cắm sạc (Đầy)"
                    else -> "Đang dùng pin"
                },
                color = TextMuted,
                fontSize = 11.sp
            )
        }
    }
}

/* ========================= 2. GAUGE RING, CHART, METERS, DISKS, NETWORK ========================= */
@Composable
fun GaugeWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    metrics: PcMetrics,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val kind = widget.optString("metric", "cpu").lowercase()
    val defaultCol = when (kind) { "gpu" -> AccentLime; "ram" -> AccentPurple; "battery" -> AccentGreen; else -> AccentTeal }
    val accent = parseHexColor(widget.optString("color", ""), defaultCol)
    val label = widget.optString("label", kind.uppercase())
    val valuePct = when (kind) {
        "gpu" -> metrics.gpuPercent.toFloat()
        "ram" -> metrics.ramPercent.toFloat()
        "disk" -> metrics.diskUsedPercent.toFloat()
        "battery" -> metrics.batteries.laptopLevel.coerceAtLeast(0).toFloat()
        else -> metrics.cpuPercent.toFloat()
    }
    val animPct by animateFloatAsState(targetValue = if (isConnected) (valuePct / 100f).coerceIn(0f, 1f) else 0f, animationSpec = tween(450), label = "gauge")
    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (fxOn) 1.5.dp else 1.dp, if (fxOn) accent.copy(alpha = (0.30f + pulse * 0.45f).coerceIn(0.28f, 0.76f)) else CardBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(82.dp)) {
                val stroke = 9.dp.toPx()
                drawArc(Color(0xFF1A2633), startAngle = 135f, sweepAngle = 270f, useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(accent, startAngle = 135f, sweepAngle = 270f * animPct, useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isConnected) "${valuePct.toInt()}%" else "—", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(label, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                val gaugeTemp = when (kind) {
                    "cpu" -> metrics.cpuTempC
                    "gpu" -> metrics.gpuTempC
                    else -> 0.0
                }
                val hwName = when (kind) {
                    "cpu" -> metrics.cpuName
                    "gpu" -> metrics.gpuName.removePrefix("NVIDIA ").trim()
                    else -> ""
                }
                if (isConnected && gaugeTemp > 0.0) {
                    Text("${gaugeTemp.toInt()}°C", color = TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
                if (isConnected && hwName.isNotBlank()) {
                    Text(
                        text = hwName,
                        color = TextMuted.copy(alpha = 0.85f),
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ChartWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    history: List<PcMetrics>,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val kind = widget.optString("metric", "cpu").lowercase()
    val accent = parseHexColor(widget.optString("color", ""), AccentTeal)
    val label = widget.optString("label", kind.uppercase())

    val values = remember(history, kind) {
        history.map { m ->
            when (kind) {
                "gpu" -> m.gpuPercent.toFloat()
                "ram" -> m.ramPercent.toFloat()
                "net" -> (m.netDownMbps.toFloat() * 2f).coerceAtMost(100f)
                "ping" -> m.pingMs.coerceAtLeast(0.0).toFloat().coerceAtMost(100f)
                else -> m.cpuPercent.toFloat()
            }
        }
    }
    val curVal = values.lastOrNull() ?: 0f
    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (fxOn) 1.5.dp else 1.dp, if (fxOn) accent.copy(alpha = (0.30f + pulse * 0.45f).coerceIn(0.28f, 0.76f)) else CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val lastM = history.lastOrNull()
                val chartHwName = when {
                    !isConnected || lastM == null -> ""
                    kind == "cpu" && lastM.cpuName.isNotBlank() -> " · ${lastM.cpuName}"
                    kind == "gpu" && lastM.gpuName.isNotBlank() -> " · ${lastM.gpuName.removePrefix("NVIDIA ").trim()}"
                    else -> ""
                }
                Text(
                    text = "BIỂU ĐỒ $label$chartHwName",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                val tempSuffix = when {
                    !isConnected || lastM == null -> ""
                    kind == "cpu" && lastM.cpuTempC > 0 -> " · ${lastM.cpuTempC.toInt()}°C"
                    kind == "gpu" && lastM.gpuTempC > 0 -> " · ${lastM.gpuTempC.toInt()}°C"
                    else -> ""
                }
                Text(
                    text = if (!isConnected) "—" else if (kind == "ping") "${curVal.toInt()} ms" else "${curVal.toInt()}%$tempSuffix",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (values.size < 2) return@Canvas
                val maxV = 100f
                val stepX = size.width / (values.size - 1).coerceAtLeast(1)
                val linePath = Path()
                val fillPath = Path()
                values.forEachIndexed { i, v ->
                    val x = i * stepX
                    val y = size.height - ((v.coerceIn(0f, maxV) / maxV) * size.height)
                    if (i == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(size.width, size.height)
                fillPath.close()
                drawPath(fillPath, Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent)))
                drawPath(linePath, accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun MetersWidgetTile(
    widget: WidgetItem? = null,
    isConnected: Boolean,
    metrics: PcMetrics,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentTeal)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("CHỈ SỐ HỆ THỐNG", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            val cpuTxt = if (!isConnected) "—" else buildString {
                append("${metrics.cpuPercent.toInt()}%")
                if (metrics.cpuTempC > 0) append(" · ${metrics.cpuTempC.toInt()}°C")
                if (metrics.cpuMaxFreqGhz > 0) append(String.format(Locale.US, " · %.1f/%.1fG", metrics.cpuFreqGhz, metrics.cpuMaxFreqGhz))
            }
            val gpuTxt = if (!isConnected) "—" else buildString {
                append("${metrics.gpuPercent.toInt()}%")
                if (metrics.gpuTempC > 0) append(" · ${metrics.gpuTempC.toInt()}°C")
                if (metrics.gpuMaxFreqGhz > 0) append(String.format(Locale.US, " · %.1f/%.1fG", metrics.gpuFreqGhz, metrics.gpuMaxFreqGhz))
            }
            val vramTxt = if (!isConnected) "—" else if (metrics.gpuVramTotalGb > 0) {
                String.format(Locale.US, "%.1f/%.1f GB", metrics.gpuVramUsedGb, metrics.gpuVramTotalGb)
            } else "—"
            val cpuLbl = if (isConnected && metrics.cpuName.isNotBlank()) "CPU · ${metrics.cpuName}" else "CPU"
            val gpuLbl = if (isConnected && metrics.gpuName.isNotBlank()) "GPU · ${metrics.gpuName.removePrefix("NVIDIA ").trim()}" else "GPU"
            val rows = listOf(
                Triple(cpuLbl, cpuTxt, (metrics.cpuPercent / 100.0).toFloat() to AccentTeal),
                Triple(gpuLbl, gpuTxt, (metrics.gpuPercent / 100.0).toFloat() to AccentLime),
                Triple("VRAM", vramTxt, (metrics.gpuVramPercent / 100.0).toFloat() to AccentCyan),
                Triple("RAM", if (isConnected) String.format(Locale.US, "%.1f/%.0fG", metrics.ramUsedGb, metrics.ramTotalGb) else "—", (metrics.ramPercent / 100.0).toFloat() to AccentPurple),
                Triple("Ổ CỨNG", if (isConnected) "${metrics.diskUsedPercent.toInt()}%" else "—", (metrics.diskUsedPercent / 100.0).toFloat() to AccentAmber)
            )
            rows.forEach { (lbl, txt, bar) ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(lbl, color = TextMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(txt, color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { if (isConnected) bar.first.coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = bar.second,
                        trackColor = Color(0xFF17212B)
                    )
                }
            }
        }
    }
}

@Composable
fun DisksWidgetTile(
    widget: WidgetItem? = null,
    isConnected: Boolean,
    metrics: PcMetrics,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentCyan)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Ổ ĐĨA MÁY TÍNH", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            if (!isConnected || metrics.disks.isEmpty()) {
                Text(if (isConnected) "Đang đọc ổ đĩa..." else "—", color = TextMuted, fontSize = 12.sp)
            } else {
                metrics.disks.take(4).forEach { d ->
                    val col = if (d.usedPercent >= 88) AccentRed else if (d.usedPercent >= 70) AccentAmber else AccentCyan
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(d.mount, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(String.format(Locale.US, "trống %.0f/%.0f GB", d.freeGb, d.totalGb), color = TextMuted, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        LinearProgressIndicator(
                            progress = { (d.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = col,
                            trackColor = Color(0xFF17212B)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NetworkWidgetTile(
    widget: WidgetItem? = null,
    isConnected: Boolean,
    metrics: PcMetrics,
    speedUnit: String,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentAmber)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MẠNG & PING", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isConnected && metrics.pingMs >= 0) "${metrics.pingMs.toInt()} ms" else "—",
                    color = AccentGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!isConnected) {
                Text("—", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            } else {
                val div = if (speedUnit.equals("MB/s", true)) 8.0 else 1.0
                val unit = if (speedUnit.equals("MB/s", true)) "MB/s" else "Mbps"
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("TẢI XUỐNG", color = TextMuted, fontSize = 10.sp)
                        Text(String.format(Locale.US, "↓ %.1f %s", metrics.netDownMbps / div, unit), color = AccentTeal, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TẢI LÊN", color = TextMuted, fontSize = 10.sp)
                        Text(String.format(Locale.US, "↑ %.1f %s", metrics.netUpMbps / div, unit), color = AccentAmber, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            val hrs = metrics.uptimeSec / 3600
            val mins = (metrics.uptimeSec % 3600) / 60
            Text(if (isConnected) "Uptime: ${hrs}g ${mins}p" else "Chưa kết nối", color = TextMuted, fontSize = 11.sp)
        }
    }
}

/* ========================= 3. ANALOG CLOCK, WORLD CLOCK, CALENDAR ========================= */
@Composable
fun AnalogClockWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    val showSec = widget.optBool("showSeconds", true)
    val cal = remember(nowMs) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val hr = cal.get(Calendar.HOUR)
    val mn = cal.get(Calendar.MINUTE)
    val sc = cal.get(Calendar.SECOND)

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f - 4.dp.toPx()
                val c = center
                drawCircle(Color(0xFF1F2D3B), radius = r, center = c, style = Stroke(2.dp.toPx()))
                for (i in 0 until 12) {
                    val ang = (i * 30.0 - 90.0) * PI / 180.0
                    val p1 = Offset((c.x + cos(ang) * (r * 0.84f)).toFloat(), (c.y + sin(ang) * (r * 0.84f)).toFloat())
                    val p2 = Offset((c.x + cos(ang) * (r * 0.94f)).toFloat(), (c.y + sin(ang) * (r * 0.94f)).toFloat())
                    drawLine(TextMuted, p1, p2, strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
                }
                val hrAng = (((hr + mn / 60f) * 30f) - 90f) * PI / 180.0
                val mnAng = (((mn + sc / 60f) * 6f) - 90f) * PI / 180.0
                val scAng = ((sc * 6f) - 90f) * PI / 180.0
                drawLine(TextPrimary, c, Offset((c.x + cos(hrAng) * (r * 0.52f)).toFloat(), (c.y + sin(hrAng) * (r * 0.52f)).toFloat()), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(AccentTeal, c, Offset((c.x + cos(mnAng) * (r * 0.75f)).toFloat(), (c.y + sin(mnAng) * (r * 0.75f)).toFloat()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                if (showSec) {
                    drawLine(AccentAmber, c, Offset((c.x + cos(scAng) * (r * 0.82f)).toFloat(), (c.y + sin(scAng) * (r * 0.82f)).toFloat()), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                }
                drawCircle(AccentTeal, radius = 3.5.dp.toPx(), center = c)
            }
        }
    }
}

@Composable
fun WorldClockWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val raw = widget.optString("zones", "Tokyo=9,London=0,New York=-5")
    val entries = remember(raw) {
        raw.split(',').mapNotNull { seg ->
            val p = seg.split('=')
            val city = p.getOrNull(0)?.trim() ?: return@mapNotNull null
            val offset = p.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
            city to offset
        }.take(4)
    }

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("GIỜ THẾ GIỚI", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                entries.forEach { (city, offset) ->
                    val sign = if (offset >= 0) "+$offset" else "$offset"
                    val fmt = SimpleDateFormat("HH:mm", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("GMT$sign")
                    }
                    Column {
                        Text(city, color = TextMuted, fontSize = 11.sp, maxLines = 1)
                        Text(fmt.format(Date(nowMs)), color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarWidgetTile(
    widget: WidgetItem? = null,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentTeal)
    val cal = remember { Calendar.getInstance() }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val firstDay = remember(year, month) {
        Calendar.getInstance().apply { set(year, month, 1) }
    }
    val maxDay = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Monday-first offset: Mon=0 .. Sun=6
    val startOffset = ((firstDay.get(Calendar.DAY_OF_WEEK) + 5) % 7)

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("THÁNG ${month + 1} / $year", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { d ->
                    Text(d, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            val cells = List(startOffset) { 0 } + (1..maxDay).toList()
            cells.chunked(7).take(6).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (i in 0 until 7) {
                        val day = week.getOrElse(i) { 0 }
                        val isToday = day == today
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (isToday) AccentTeal else Color.Transparent)
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (day > 0) "$day" else "",
                                color = if (isToday) Color(0xFF042F2E) else TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ========================= 4. POMODORO, STOPWATCH, NOTES, VOLUME, POWER ========================= */
@Composable
fun PomodoroWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val focusSec = widget.optInt("focusMin", 25).coerceIn(1, 120) * 60
    val breakSec = widget.optInt("breakMin", 5).coerceIn(1, 60) * 60
    var isFocus by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var remaining by remember(focusSec) { mutableIntStateOf(focusSec) }

    LaunchedEffect(running, isFocus) {
        if (!running) return@LaunchedEffect
        while (running) {
            delay(1000L)
            if (remaining > 0) {
                remaining--
            } else {
                isFocus = !isFocus
                remaining = if (isFocus) focusSec else breakSec
            }
        }
    }

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isFocus) "🍅 TẬP TRUNG" else "☕ NGHỈ NGƠI",
                color = if (isFocus) AccentAmber else AccentGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(Locale.US, "%02d:%02d", remaining / 60, remaining % 60),
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = { running = !running },
                    modifier = Modifier.size(34.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = AccentTeal, contentColor = Color(0xFF042F2E))
                ) {
                    Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = { running = false; remaining = if (isFocus) focusSec else breakSec },
                    modifier = Modifier.size(34.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xFF18222D), contentColor = TextPrimary)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
fun StopwatchWidgetTile(
    widget: WidgetItem? = null,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentCyan)
    var running by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(running) {
        while (running) {
            delay(1000L)
            elapsedSec++
        }
    }

    Card(
        modifier = modifier
            .fillMaxSize()
            .clickable { running = !running },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BẤM GIỜ", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Reset", color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { running = false; elapsedSec = 0 })
            }
            Text(
                text = String.format(Locale.US, "%02d:%02d:%02d", elapsedSec / 3600, (elapsedSec % 3600) / 60, elapsedSec % 60),
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(if (running) "Đang chạy · chạm để dừng" else "Chạm để bắt đầu", color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
fun NotesWidgetTile(
    widget: WidgetItem? = null,
    notes: List<NoteItem>,
    cardColor: Color,
    cornerRadius: Dp,
    onToggleNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentTeal)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("GHI CHÚ & VIỆC CẦN LÀM", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (notes.isEmpty()) {
                Text("Thêm ghi chú tại mục Ghi chú trên Windows App.", color = TextMuted, fontSize = 12.sp)
            } else {
                notes.take(5).forEach { n ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { onToggleNote(n.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (n.done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = if (n.done) AccentTeal else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = n.text,
                            color = if (n.done) TextMuted else TextPrimary,
                            fontSize = 12.sp,
                            textDecoration = if (n.done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VolumeWidgetTile(
    widget: WidgetItem? = null,
    spectrum: AudioSpectrum = AudioSpectrum(),
    cardColor: Color,
    cornerRadius: Dp,
    onVolumeDown: () -> Unit,
    onMute: () -> Unit,
    onVolumeUp: () -> Unit,
    onSetVolume: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentTeal)
    val devName = spectrum.deviceName.ifBlank { "Speakers (Audio)" }
    val remoteVol = if (spectrum.volume >= 0) spectrum.volume.coerceIn(0, 100) else 50

    var isDragging by remember { mutableStateOf(false) }
    var sliderVal by remember { mutableFloatStateOf(remoteVol.toFloat()) }
    var lastSentMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(remoteVol, isDragging) {
        if (!isDragging && spectrum.volume >= 0) {
            sliderVal = remoteVol.toFloat()
        }
    }

    val displayPct = sliderVal.toInt().coerceIn(0, 100)
    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    val borderCol = if (fxOn) accent.copy(alpha = (0.30f + pulse * 0.45f).coerceIn(0.28f, 0.76f)) else CardBorder

    Card(
        modifier = modifier.fillMaxSize().clip(RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (fxOn) 1.5.dp else 1.dp, borderCol)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header: MỨC ÂM THANH + Big tappable [-], [Mute/%], [+] controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MỨC ÂM THANH",
                    color = TextPrimary.copy(alpha = 0.90f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0x1CFFFFFF))
                            .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                            .clickable {
                                val next = (displayPct - 5).coerceIn(0, 100)
                                sliderVal = next.toFloat()
                                onVolumeDown()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.VolumeDown, contentDescription = "Giảm âm lượng", tint = TextPrimary, modifier = Modifier.size(15.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (spectrum.muted) AccentRed.copy(alpha = 0.22f) else accent.copy(alpha = 0.16f))
                            .border(1.dp, if (spectrum.muted) AccentRed.copy(alpha = 0.55f) else accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable { onMute() }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (spectrum.muted || displayPct == 0) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = "Tắt tiếng",
                            tint = if (spectrum.muted) AccentRed else accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (spectrum.muted) "Tắt" else "$displayPct%",
                            color = if (spectrum.muted) AccentRed else accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0x1CFFFFFF))
                            .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                            .clickable {
                                val next = (displayPct + 5).coerceIn(0, 100)
                                sliderVal = next.toFloat()
                                onVolumeUp()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Tăng âm lượng", tint = TextPrimary, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Inner frosted capsule with interactive draggable Slider
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = devName,
                    color = TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Slider(
                    value = if (spectrum.muted) 0f else sliderVal,
                    onValueChange = { v ->
                        isDragging = true
                        sliderVal = v
                        val now = System.currentTimeMillis()
                        if (now - lastSentMs >= 180L) {
                            lastSentMs = now
                            onSetVolume(v.toInt().coerceIn(0, 100))
                        }
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        onSetVolume(sliderVal.toInt().coerceIn(0, 100))
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = if (spectrum.muted) AccentRed else Color.White,
                        activeTrackColor = if (spectrum.muted) AccentRed else accent,
                        inactiveTrackColor = Color(0x30FFFFFF)
                    ),
                    modifier = Modifier.fillMaxWidth().height(26.dp)
                )
            }
        }
    }
}

/* ========================= BỘ NHỚ (RAM + VRAM) ========================= */

@Composable
fun MemoryWidgetTile(
    widget: WidgetItem? = null,
    isConnected: Boolean,
    metrics: PcMetrics,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentPurple)
    val upH = metrics.uptimeSec / 3600
    val upM = (metrics.uptimeSec % 3600) / 60
    val uptimeLabel = if (isConnected && metrics.uptimeSec > 0) "Lên ${upH}g ${upM}p" else ""

    Card(
        modifier = modifier.fillMaxSize().clip(RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("BỘ NHỚ", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    if (uptimeLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(uptimeLabel, color = TextMuted, fontSize = 10.5.sp, maxLines = 1)
                    }
                }
                if (isConnected && metrics.gpuName.isNotBlank()) {
                    Text(
                        text = metrics.gpuName.removePrefix("NVIDIA ").trim(),
                        color = TextPrimary.copy(alpha = 0.85f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            if (!isConnected) {
                Text("—", color = TextMuted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            } else {
                val animRam by animateFloatAsState(
                    targetValue = (metrics.ramPercent / 100.0).toFloat().coerceIn(0f, 1f),
                    animationSpec = tween(420),
                    label = "ramBar"
                )
                val animVram by animateFloatAsState(
                    targetValue = (metrics.gpuVramPercent / 100.0).toFloat().coerceIn(0f, 1f),
                    animationSpec = tween(420),
                    label = "vramBar"
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("RAM", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                String.format(Locale.US, "%.1f / %.0f GB", metrics.ramUsedGb, metrics.ramTotalGb),
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animRam },
                            modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)),
                            color = AccentPurple,
                            trackColor = Color(0x28FFFFFF)
                        )
                    }

                    if (metrics.gpuVramTotalGb > 0.0) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                val gpuLabel = buildString {
                                    if (metrics.gpuName.isNotBlank()) {
                                        append("VRAM · ${metrics.gpuName.removePrefix("NVIDIA ")}")
                                    } else {
                                        append("VRAM")
                                    }
                                    if (metrics.gpuTempC > 0) append(" · ${metrics.gpuTempC.toInt()}°C")
                                }
                                Text(
                                    text = gpuLabel,
                                    color = TextPrimary.copy(alpha = 0.9f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    String.format(Locale.US, "%.1f / %.0f GB", metrics.gpuVramUsedGb, metrics.gpuVramTotalGb),
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animVram },
                                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)),
                                color = AccentLime,
                                trackColor = Color(0x28FFFFFF)
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ========================= PHOTO / GIF WIDGET ========================= */

private val photoHttpClient by lazy { OkHttpClient() }

@Composable
fun PhotoWidgetTile(
    widget: WidgetItem,
    baseUrl: String,
    token: String,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val rawUrl = widget.optString("url", "").trim()
    val fitMode = widget.optString("fit", "cover")
    val resolvedUrl = remember(rawUrl, baseUrl) {
        when {
            rawUrl.isBlank() -> ""
            rawUrl.startsWith("/") && baseUrl.isNotBlank() -> baseUrl.trimEnd('/') + rawUrl
            else -> rawUrl
        }
    }
    var decodedDrawable by remember(resolvedUrl) { mutableStateOf<Drawable?>(null) }
    var bitmap by remember(resolvedUrl) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(resolvedUrl) { mutableStateOf(false) }

    LaunchedEffect(resolvedUrl, token) {
        if (resolvedUrl.isBlank()) {
            decodedDrawable = null
            bitmap = null
            loadError = false
            return@LaunchedEffect
        }
        loadError = false
        val result: Pair<Drawable?, Bitmap?> = withContext(Dispatchers.IO) {
            runCatching {
                val reqBuilder = Request.Builder().url(resolvedUrl)
                if (rawUrl.startsWith("/") && token.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                photoHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use (null to null)
                    val bytes = resp.body?.bytes() ?: return@use (null to null)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val drawable = runCatching {
                            val src = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                            ImageDecoder.decodeDrawable(src)
                        }.getOrNull()
                        if (drawable != null) return@use (drawable to null)
                    }
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    null to bmp
                }
            }.getOrDefault(null to null)
        }
        decodedDrawable = result.first
        bitmap = result.second
        loadError = result.first == null && result.second == null
    }

    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    val photoAccent = parseHexColor(widget.optString("color", ""), AccentTeal)

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(
            if (fxOn) 1.4.dp else 1.dp,
            if (fxOn) photoAccent.copy(alpha = (0.28f + pulse * 0.42f).coerceIn(0.24f, 0.72f)) else CardBorder
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val drw = decodedDrawable
            val bmp = bitmap
            when {
                drw != null -> AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = if (fitMode == "contain") ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                            setImageDrawable(drw)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drw is AnimatedImageDrawable) {
                                drw.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                drw.start()
                            }
                        }
                    },
                    update = { iv ->
                        iv.scaleType = if (fitMode == "contain") ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                        if (iv.drawable !== drw) {
                            iv.setImageDrawable(drw)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drw is AnimatedImageDrawable && !drw.isRunning) {
                            drw.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            drw.start()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                bmp != null -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Photo Widget",
                    contentScale = if (fitMode == "contain") ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                rawUrl.isBlank() -> Text(
                    text = "🖼️ Chưa chọn ảnh / GIF\n(Thêm URL hoặc Import trên PC)",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(12.dp)
                )
                loadError -> Text(
                    text = "Không tải được ảnh",
                    color = AccentAmber,
                    fontSize = 11.5.sp
                )
                else -> Text(
                    text = "Đang tải ảnh...",
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
fun PowerWidgetTile(
    widget: WidgetItem? = null,
    cardColor: Color,
    cornerRadius: Dp,
    onPowerAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentRed)
    var pendingConfirm by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingConfirm) {
        if (pendingConfirm != null) {
            delay(3000L)
            pendingConfirm = null
        }
    }

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (pendingConfirm != null) "CHẠM LẦN NỮA ĐỂ XÁC NHẬN" else "NGUỒN MÁY TÍNH",
                color = if (pendingConfirm != null) AccentAmber else AccentRed,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PowerBtn("Khóa PC", Icons.Default.Lock, AccentAmber, pendingConfirm == "lock", Modifier.weight(1f)) {
                    if (pendingConfirm == "lock") { pendingConfirm = null; onPowerAction("lock") } else pendingConfirm = "lock"
                }
                PowerBtn("Tắt màn", Icons.Default.ScreenLockPortrait, AccentCyan, pendingConfirm == "screen_off", Modifier.weight(1f)) {
                    if (pendingConfirm == "screen_off") { pendingConfirm = null; onPowerAction("screen_off") } else pendingConfirm = "screen_off"
                }
                PowerBtn("Ngủ", Icons.Default.ModeNight, AccentPurple, pendingConfirm == "sleep", Modifier.weight(1f)) {
                    if (pendingConfirm == "sleep") { pendingConfirm = null; onPowerAction("sleep") } else pendingConfirm = "sleep"
                }
            }
        }
    }
}

@Composable
private fun PowerBtn(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    armed: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (armed) color.copy(alpha = 0.30f) else color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = if (armed) 0.9f else 0.35f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}
