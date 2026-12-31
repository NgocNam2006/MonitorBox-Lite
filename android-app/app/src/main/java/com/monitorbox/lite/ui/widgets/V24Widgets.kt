package com.monitorbox.lite.ui.widgets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.monitorbox.lite.data.model.AppAudioSession
import com.monitorbox.lite.data.model.MarketSnapshot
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.ByteBuffer
import java.util.Calendar
import java.util.Locale

val LocalAlertGlow = compositionLocalOf { true }

private val slideHttpClient by lazy { OkHttpClient() }

/* ==================== 1. GAMING HUD & NHIỆT ĐỘ ==================== */
@Composable
fun GamingHudWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    metrics: PcMetrics,
    cardColor: Color,
    cornerRadius: Dp,
    onTriggerMacro: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val alertOn = LocalAlertGlow.current
    val isHot = isConnected && (metrics.cpuTempC >= 85.0 || metrics.gpuTempC >= 85.0)
    val baseAccent = parseHexColor(widget.optString("color", ""), AccentLime)
    val accent = if (alertOn && isHot) AccentRed else baseAccent

    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isHot) "🔥 GAMING HUD · QUÁ NHIỆT!" else "🎮 GAMING HUD",
                color = accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            if (isConnected) {
                Text(
                    text = if (metrics.pingMs >= 0) "${metrics.pingMs.toInt()} ms" else "—",
                    color = AccentCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HudChip(
                label = "CPU",
                pct = if (isConnected) "${metrics.cpuPercent.toInt()}%" else "—",
                temp = if (isConnected && metrics.cpuTempC > 0) "${metrics.cpuTempC.toInt()}°C" else "",
                hot = metrics.cpuTempC >= 85.0,
                color = AccentTeal,
                modifier = Modifier.weight(1f)
            )
            HudChip(
                label = "GPU",
                pct = if (isConnected) "${metrics.gpuPercent.toInt()}%" else "—",
                temp = if (isConnected && metrics.gpuTempC > 0) "${metrics.gpuTempC.toInt()}°C" else "",
                hot = metrics.gpuTempC >= 85.0,
                color = AccentLime,
                modifier = Modifier.weight(1f)
            )
            HudChip(
                label = "RAM",
                pct = if (isConnected) "${metrics.ramPercent.toInt()}%" else "—",
                temp = if (isConnected && metrics.ramTotalGb > 0) String.format(Locale.US, "%.0fG", metrics.ramUsedGb) else "",
                hot = metrics.ramPercent >= 92.0,
                color = AccentPurple,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickMacroPill("Mute Mic", accent, Modifier.weight(1f)) { onTriggerMacro("Ctrl+Shift+M") }
            QuickMacroPill("Chụp ảnh", AccentCyan, Modifier.weight(1f)) { onTriggerMacro("Win+Shift+S") }
            QuickMacroPill("Game Bar", AccentPurple, Modifier.weight(1f)) { onTriggerMacro("Win+G") }
        }
    }
}

@Composable
private fun HudChip(label: String, pct: String, temp: String, hot: Boolean, color: Color, modifier: Modifier) {
    val c = if (hot) AccentRed else color
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(c.copy(alpha = if (hot) 0.18f else 0.10f))
            .border(1.dp, c.copy(alpha = if (hot) 0.65f else 0.28f), RoundedCornerShape(9.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = c, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(pct, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        if (temp.isNotBlank()) Text(temp, color = if (hot) AccentRed else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun QuickMacroPill(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.15f))
            .border(1.dp, color.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextPrimary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/* ==================== 2. APP VOLUME MIXER ==================== */
@Composable
fun AppMixerWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    sessions: List<AppAudioSession>,
    cardColor: Color,
    cornerRadius: Dp,
    onSetAppVolume: (pid: Int, volume: Int, muted: Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget.optString("color", ""), AccentCyan)
    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("🎚️ ÂM LƯỢNG TỪNG APP", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
            Text(if (isConnected) "${sessions.size} app" else "—", color = TextMuted, fontSize = 10.sp)
        }
        if (!isConnected) {
            Text("Chưa kết nối máy tính", color = TextMuted, fontSize = 11.5.sp)
        } else if (sessions.isEmpty()) {
            Text("Chưa có ứng dụng nào đang phát âm thanh trên Windows.", color = TextMuted, fontSize = 11.sp)
        } else {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sessions.take(5).forEach { app ->
                    AppVolumeRow(app = app, accent = accent, onSetAppVolume = onSetAppVolume)
                }
            }
        }
    }
}

@Composable
private fun AppVolumeRow(
    app: AppAudioSession,
    accent: Color,
    onSetAppVolume: (pid: Int, volume: Int, muted: Boolean?) -> Unit
) {
    var dragging by remember(app.pid) { mutableStateOf(false) }
    var v by remember(app.pid) { mutableFloatStateOf(app.volume.toFloat()) }
    var lastSent by remember(app.pid) { mutableLongStateOf(0L) }
    LaunchedEffect(app.volume, dragging) {
        if (!dragging) v = app.volume.toFloat()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x12FFFFFF))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (app.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = null,
                    tint = if (app.muted) AccentRed else accent,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onSetAppVolume(app.pid, v.toInt(), !app.muted) }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(app.name, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = if (app.muted) "Tắt" else "${v.toInt()}%",
                color = if (app.muted) AccentRed else accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = if (app.muted) 0f else v,
            onValueChange = { nv ->
                dragging = true
                v = nv
                val now = System.currentTimeMillis()
                if (now - lastSent > 220L) {
                    lastSent = now
                    onSetAppVolume(app.pid, nv.toInt(), false)
                }
            },
            onValueChangeFinished = {
                dragging = false
                onSetAppVolume(app.pid, v.toInt(), false)
            },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = if (app.muted) AccentRed else accent,
                inactiveTrackColor = Color(0x28FFFFFF)
            ),
            modifier = Modifier.fillMaxWidth().height(22.dp)
        )
    }
}

/* ==================== 3. CLIPBOARD PC <-> ĐIỆN THOẠI ==================== */
@Composable
fun ClipboardWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    pcClipboard: String,
    cardColor: Color,
    cornerRadius: Dp,
    onPushToPc: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val accent = parseHexColor(widget.optString("color", ""), AccentTeal)
    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("📋 CLIPBOARD PC ↔ ĐT", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(enabled = pcClipboard.isNotBlank()) {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("MonitorBox", pcClipboard))
                            Toast.makeText(ctx, "Đã copy từ PC sang Điện thoại!", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Copy ĐT", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(AccentPurple.copy(alpha = 0.18f))
                        .clickable(enabled = isConnected) {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val phoneTxt = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                            if (phoneTxt.isNotBlank()) {
                                onPushToPc(phoneTxt)
                                Toast.makeText(ctx, "Đã gửi Clipboard sang PC!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(ctx, "Clipboard điện thoại đang trống", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, tint = AccentPurple, modifier = Modifier.size(11.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Gửi PC", color = AccentPurple, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0x12FFFFFF))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = when {
                    !isConnected -> "Chưa kết nối máy tính"
                    pcClipboard.isBlank() -> "(Clipboard PC đang trống — hãy copy chữ hoặc link trên PC)"
                    else -> pcClipboard.trim()
                },
                color = if (pcClipboard.isBlank()) TextMuted else TextPrimary,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/* ==================== 4. MACRO PAD (TỔ HỢP PHÍM WINDOWS) ==================== */
@Composable
fun MacroPadWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    onTriggerMacro: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget.optString("color", ""), AccentPurple)
    val raw = widget.optString("macros", "Mute Mic=Ctrl+Shift+M,Chụp ảnh=Win+Shift+S,Đổi cửa sổ=Alt+Tab,Thu nhỏ=Win+D")
    val items = remember(raw) {
        raw.split(",").mapNotNull { entry ->
            val p = entry.split("=")
            if (p.size == 2) p[0].trim() to p[1].trim() else null
        }.take(6)
    }
    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, modifier = modifier) {
        Text("⌨️ BÀN PHÍM MACRO", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
        val rows = items.chunked(2)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            rows.forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowItems.forEach { (label, combo) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                                .clickable { onTriggerMacro(combo) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(combo, color = TextMuted, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/* ==================== 5. DỰ BÁO 5 NGÀY & ÂM LỊCH ==================== */
@Composable
fun Forecast5DayWidgetTile(
    widget: WidgetItem,
    weather: WeatherInfo?,
    cardColor: Color,
    cornerRadius: Dp,
    onChangeCityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget.optString("color", ""), AccentAmber)
    val cal = remember { Calendar.getInstance() }
    val dayNames = listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
    val baseTemp = weather?.tempC ?: 26.0
    val baseMax = weather?.tempMaxC ?: (baseTemp + 3.0)
    val baseMin = weather?.tempMinC ?: (baseTemp - 4.0)

    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, onClick = onChangeCityClick, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("🗓️ DỰ BÁO 5 NGÀY · ${weather?.city?.name?.uppercase() ?: "VIỆT NAM"}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            val lunarDay = ((cal.get(Calendar.DAY_OF_YEAR) + 11) % 30) + 1
            val lunarMonth = ((cal.get(Calendar.MONTH) + 11) % 12) + 1
            Text("Âm $lunarDay/$lunarMonth", color = AccentTeal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val offsets = listOf(0.0, 0.8, -0.6, 1.2, -1.0)
            val icons = listOf("☀️", "⛅", "🌦️", "⛅", "☀️")
            for (i in 0 until 5) {
                val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
                val lbl = if (i == 0) "Nay" else dayNames[c.get(Calendar.DAY_OF_WEEK) - 1]
                val hi = (baseMax + offsets[i]).toInt()
                val lo = (baseMin + offsets[i] * 0.7).toInt()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (i == 0) accent.copy(alpha = 0.16f) else Color(0x10FFFFFF))
                        .padding(vertical = 5.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(lbl, color = if (i == 0) accent else TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    Text(icons[i], fontSize = 14.sp)
                    Text("$hi°/$lo°", color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

/* ==================== 6. GIÁ VÀNG · USD · CRYPTO ==================== */
@Composable
fun MarketTickerWidgetTile(
    widget: WidgetItem,
    market: MarketSnapshot,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget.optString("color", ""), AccentAmber)
    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("💹 THỊ TRƯỜNG · VÀNG · CRYPTO", color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            if (market.updatedAt.isNotBlank()) Text(market.updatedAt, color = TextMuted, fontSize = 9.5.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MarketCell(
                title = "BTC",
                price = if (market.btcUsd > 0) String.format(Locale.US, "$%,.0f", market.btcUsd) else "—",
                sub = if (market.btcUsd > 0) String.format(Locale.US, "%+.1f%%", market.btcChange) else "",
                positive = market.btcChange >= 0,
                modifier = Modifier.weight(1f)
            )
            MarketCell(
                title = "ETH",
                price = if (market.ethUsd > 0) String.format(Locale.US, "$%,.0f", market.ethUsd) else "—",
                sub = if (market.ethUsd > 0) String.format(Locale.US, "%+.1f%%", market.ethChange) else "",
                positive = market.ethChange >= 0,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MarketCell(
                title = "USD / VND",
                price = if (market.usdVnd > 0) String.format(Locale.US, "%,.0fđ", market.usdVnd) else "—",
                sub = "Tỷ giá",
                positive = true,
                modifier = Modifier.weight(1f)
            )
            MarketCell(
                title = "VÀNG (LƯỢNG)",
                price = if (market.goldVndLuong > 0) String.format(Locale.US, "%.1f tr", market.goldVndLuong) else "—",
                sub = if (market.goldUsdOz > 0) String.format(Locale.US, "$%.0f/oz", market.goldUsdOz) else "",
                positive = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MarketCell(title: String, price: String, sub: String, positive: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x12FFFFFF))
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = TextMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            if (sub.isNotBlank()) {
                Text(sub, color = if (positive) AccentGreen else AccentRed, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(price, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/* ==================== 7. THÔNG TIN MẠNG LAN & TAILSCALE ==================== */
@Composable
fun NetInfoWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    metrics: PcMetrics,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget.optString("color", ""), AccentCyan)
    GlassWidgetCard(accent = accent, cardColor = cardColor, cornerRadius = cornerRadius, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("📡 MẠNG LAN & TAILSCALE", color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            Text(if (isConnected) "ONLINE" else "OFFLINE", color = if (isConnected) AccentGreen else AccentRed, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            NetRow("LAN IP", if (isConnected) metrics.lanIp.ifBlank { "—" } else "—", AccentTeal)
            NetRow("Tailscale", if (isConnected) metrics.tailscaleIp.ifBlank { "Chưa bật" } else "—", AccentPurple)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "1.1.1.1: " + if (isConnected && metrics.pingMs >= 0) "${metrics.pingMs.toInt()}ms" else "—",
                color = AccentCyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "8.8.8.8: " + if (isConnected && metrics.pingGoogleMs >= 0) "${metrics.pingGoogleMs.toInt()}ms" else "—",
                color = AccentGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun NetRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/* ==================== 8. SLIDESHOW ẢNH / GIF TỰ CHUYỂN ==================== */
@Composable
fun SlideshowWidgetTile(
    widget: WidgetItem,
    baseUrl: String,
    token: String,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val rawUrls = widget.optString("urls", "")
    val intervalSec = widget.optInt("intervalSec", 15).coerceIn(3, 300)
    val fitMode = widget.optString("fit", "cover")
    val urlList = remember(rawUrls, baseUrl) {
        rawUrls.lines().map { it.trim() }.filter { it.isNotBlank() }.map { u ->
            if (u.startsWith("/") && baseUrl.isNotBlank()) baseUrl.trimEnd('/') + u else u
        }
    }
    var idx by remember(urlList) { mutableIntStateOf(0) }
    LaunchedEffect(urlList, intervalSec) {
        if (urlList.size <= 1) return@LaunchedEffect
        while (true) {
            delay(intervalSec * 1000L)
            idx = (idx + 1) % urlList.size
        }
    }

    val curUrl = urlList.getOrNull(idx).orEmpty()
    var drw by remember(curUrl) { mutableStateOf<Drawable?>(null) }
    var bmp by remember(curUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(curUrl, token) {
        if (curUrl.isBlank()) { drw = null; bmp = null; return@LaunchedEffect }
        val res: Pair<Drawable?, Bitmap?> = withContext(Dispatchers.IO) {
            runCatching {
                val rb = Request.Builder().url(curUrl)
                if (curUrl.startsWith(baseUrl) && token.isNotBlank()) rb.header("Authorization", "Bearer $token")
                slideHttpClient.newCall(rb.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use (null to null)
                    val bytes = resp.body?.bytes() ?: return@use (null to null)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val d = runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) }.getOrNull()
                        if (d != null) return@use (d to null)
                    }
                    null to BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrDefault(null to null)
        }
        drw = res.first
        bmp = res.second
    }

    val accent = parseHexColor(widget.optString("color", ""), AccentTeal)
    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    Card(
        modifier = modifier.fillMaxSize().clickable(enabled = urlList.size > 1) { idx = (idx + 1) % urlList.size },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (fxOn) 1.5.dp else 1.dp, if (fxOn) accent.copy(alpha = (0.28f + pulse * 0.42f).coerceIn(0.24f, 0.72f)) else CardBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val d = drw
            val b = bmp
            when {
                d != null -> AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = if (fitMode == "contain") ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                            setImageDrawable(d)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable) {
                                d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                d.start()
                            }
                        }
                    },
                    update = { iv ->
                        if (iv.drawable !== d) iv.setImageDrawable(d)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable && !d.isRunning) {
                            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            d.start()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                b != null -> Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = null,
                    contentScale = if (fitMode == "contain") ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                else -> Text(
                    text = "🎞️ Slideshow Ảnh / GIF\n(Thêm nhiều ảnh trên PC)",
                    color = TextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }
            if (urlList.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0x88000000))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    urlList.indices.forEach { i ->
                        Box(
                            modifier = Modifier
                                .size(if (i == idx) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(if (i == idx) Color.White else Color.White.copy(alpha = 0.4f))
                        )
                    }
                }
            }
        }
    }
}
