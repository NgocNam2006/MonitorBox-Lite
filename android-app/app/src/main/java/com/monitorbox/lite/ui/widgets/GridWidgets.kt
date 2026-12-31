package com.monitorbox.lite.ui.widgets

import android.graphics.Bitmap
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.rounded.Battery2Bar
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.agent.DiscoveredPc
import com.monitorbox.lite.data.model.BatterySnapshot
import com.monitorbox.lite.data.model.DeckAction
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.MediaSourceMode
import com.monitorbox.lite.data.model.PcMetrics
import com.monitorbox.lite.data.model.PushValue
import com.monitorbox.lite.data.model.WeatherCity
import com.monitorbox.lite.data.model.WeatherInfo
import com.monitorbox.lite.data.model.WebhookNotification
import com.monitorbox.lite.data.model.WidgetItem
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentLime
import com.monitorbox.lite.ui.theme.AccentPurple
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ClockWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    statusText: String,
    hostname: String,
    laptopBattery: BatterySnapshot,
    phoneBatteryLevel: Int = -1,
    phoneCharging: Boolean = false,
    city: WeatherCity,
    weather: WeatherInfo?,
    onChangeCityClick: () -> Unit,
    onStatusClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }

    val showSeconds = widget.optBool("showSeconds", true)
    val showDate = widget.optBool("showDate", true)
    val defaultShowWeather = widget.optBool("showWeather", true)
    var localWeatherVisible by remember(widget.id, defaultShowWeather) { mutableStateOf(defaultShowWeather) }
    val showWeather = localWeatherVisible
    val clockAccent = parseHexColor(widget.optString("color", ""), AccentTeal)
    val hourColor = parseHexColor(widget.optString("hourColor", ""), TextPrimary)
    val minuteColor = parseHexColor(widget.optString("minuteColor", ""), TextPrimary)

    val hourStr = remember(nowMs) { SimpleDateFormat("HH", Locale.getDefault()).format(Date(nowMs)) }
    val minStr = remember(nowMs) { SimpleDateFormat("mm", Locale.getDefault()).format(Date(nowMs)) }
    val secStr = remember(nowMs) { SimpleDateFormat("ss", Locale.getDefault()).format(Date(nowMs)) }
    val dateStr = remember(nowMs) { formatVietnameseDate(nowMs) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        val wDp = maxWidth.value
        val hDp = maxHeight.value
        val compact = hDp < 140f || wDp < 240f
        val weatherVisibleNow = showWeather && hDp >= 100f
        // Automatically scale clock down when weather row is shown so weather NEVER gets clipped!
        val hScale = if (weatherVisibleNow) 0.30f else 0.42f
        val timeSp = (minOf(wDp * 0.20f, hDp * hScale)).coerceIn(24f, 52f).sp
        val secSp = (timeSp.value * 0.30f).coerceIn(10f, 16f).sp
        val metaSp = if (compact) 9.5.sp else 11.sp
        val dateSp = if (compact) 10.5.sp else 12.5.sp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top status line: green dot + PC name · WI-FI · battery % (centered)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.clickable { onStatusClick() }
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) AccentGreen else AccentRed)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isConnected) "$hostname · WI-FI" else statusText.ifBlank { "PC chưa kết nối" },
                    color = TextPrimary.copy(alpha = 0.90f),
                    fontSize = metaSp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val batSource = widget.optString("batterySource", "laptop").lowercase()
                val showBat = when (batSource) {
                    "none" -> false
                    "phone" -> phoneBatteryLevel in 0..100
                    else -> isConnected && laptopBattery.hasLaptop && laptopBattery.laptopLevel in 0..100
                }
                if (showBat) {
                    val batLevel = if (batSource == "phone") phoneBatteryLevel else laptopBattery.laptopLevel
                    val batCharging = if (batSource == "phone") phoneCharging else (laptopBattery.laptopCharging || laptopBattery.laptopPlugged)
                    val batIcon = when {
                        batCharging -> Icons.Rounded.BatteryChargingFull
                        batLevel > 65 -> Icons.Rounded.BatteryFull
                        batLevel > 25 -> Icons.Rounded.Battery5Bar
                        else -> Icons.Rounded.Battery2Bar
                    }
                    Text(text = " · ", color = TextMuted, fontSize = metaSp)
                    Icon(
                        imageVector = batIcon,
                        contentDescription = null,
                        tint = if (batLevel <= 20) AccentRed else TextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${batLevel}%",
                        color = TextPrimary.copy(alpha = 0.90f),
                        fontSize = metaSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Crisp digital time + top-right seconds (centered in widget)
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = hourColor)) { append(hourStr) }
                        withStyle(SpanStyle(color = TextPrimary.copy(alpha = 0.85f))) { append(":") }
                        withStyle(SpanStyle(color = minuteColor)) { append(minStr) }
                    },
                    fontSize = timeSp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-1).sp,
                    lineHeight = (timeSp.value * 1.02f).sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
                if (showSeconds) {
                    Text(
                        text = secStr,
                        color = clockAccent.copy(alpha = 0.90f),
                        fontSize = secSp,
                        fontWeight = FontWeight.Medium,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(start = 5.dp, top = (timeSp.value * 0.14f).dp)
                    )
                }
            }

            if (showDate && hDp >= 84f) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = dateStr,
                        color = TextPrimary.copy(alpha = 0.92f),
                        fontSize = dateSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    // Quick 1-tap toggle to show/hide weather on Clock widget
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (showWeather) clockAccent.copy(alpha = 0.18f) else Color(0x18FFFFFF))
                            .clickable { localWeatherVisible = !localWeatherVisible }
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = "Bật/tắt thời tiết",
                            tint = if (showWeather) clockAccent else TextMuted.copy(alpha = 0.6f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            if (weatherVisibleNow) {
                Spacer(modifier = Modifier.height(2.dp))
                val weatherCompact = hDp < 148f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onChangeCityClick() }
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = TextPrimary.copy(alpha = 0.92f),
                        modifier = Modifier.size(if (weatherCompact) 14.dp else 17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    if (weather != null) {
                        Text(
                            text = String.format(Locale.US, "%.0f°", weather.tempC),
                            color = TextPrimary,
                            fontSize = if (weatherCompact) 14.sp else 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "${weather.description} · ${city.name}",
                                color = TextPrimary.copy(alpha = 0.92f),
                                fontSize = if (weatherCompact) 9.5.sp else 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!weatherCompact) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "↑%.0f° ↓%.0f° · Cảm giác như %.0f°",
                                        weather.tempMaxC,
                                        weather.tempMinC,
                                        weather.feelsLikeC
                                    ),
                                    color = TextMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "--° · ${city.name}",
                            color = TextMuted,
                            fontSize = if (weatherCompact) 10.5.sp else 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    statusMessage: String,
    discoveredPc: DiscoveredPc?,
    isScanningWifi: Boolean,
    pcMedia: MediaInfo,
    phoneMedia: MediaInfo,
    sourceMode: MediaSourceMode,
    hasPhonePermission: Boolean,
    cardColor: Color,
    cornerRadius: Dp,
    onSelectSource: (MediaSourceMode) -> Unit,
    onGrantPhonePermission: () -> Unit,
    onConnectDiscoveredPc: (DiscoveredPc) -> Unit,
    onRescanWifi: () -> Unit,
    onScanQrDirect: () -> Unit,
    onOpenPairDialog: () -> Unit,
    onPlayPause: (isPhone: Boolean) -> Unit,
    onNext: (isPhone: Boolean) -> Unit,
    onPrev: (isPhone: Boolean) -> Unit,
    onSeekBack: (isPhone: Boolean) -> Unit = {},
    onSeekForward: (isPhone: Boolean) -> Unit = {},
    onSeekBack30: (isPhone: Boolean) -> Unit = {},
    onSeekForward30: (isPhone: Boolean) -> Unit = {},
    onVolumeDown: (isPhone: Boolean) -> Unit,
    onVolumeUp: (isPhone: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val widgetSourceOpt = widget.optString("source", "").lowercase()
    LaunchedEffect(widget.id, widgetSourceOpt) {
        val synced = when (widgetSourceOpt) {
            "pc" -> MediaSourceMode.PC
            "phone", "mobile" -> MediaSourceMode.PHONE
            "auto" -> MediaSourceMode.AUTO
            else -> null
        }
        if (synced != null && synced != sourceMode) {
            onSelectSource(synced)
        }
    }

    val active = resolveActiveMedia(pcMedia, phoneMedia, sourceMode)
    val isPhone = active.source == "phone"
    val baseMediaAccent = parseHexColor(widget.optString("color", ""), Color(0xFFF472B6))
    val dominantArtColor = remember(active.artwork) { extractDominantColor(active.artwork) }
    val mediaAccent = dominantArtColor ?: baseMediaAccent
    val showDisconnectedOverlay = !isConnected && !phoneMedia.hasContent && sourceMode != MediaSourceMode.PHONE

    // Live ticking playback position so progress bar & timestamps feel alive
    var displayPosSec by remember(active.title, active.positionSec) { mutableLongStateOf(active.positionSec) }
    LaunchedEffect(active.isPlaying, active.positionSec, active.durationSec, active.title) {
        displayPosSec = active.positionSec
        if (!active.isPlaying || active.durationSec <= 0L) return@LaunchedEffect
        while (displayPosSec < active.durationSec) {
            delay(1000L)
            displayPosSec++
        }
    }

    val mediaBg = if (dominantArtColor != null) {
        Brush.verticalGradient(
            listOf(
                dominantArtColor.copy(alpha = 0.38f),
                Color(0xFF1A141E).copy(alpha = 0.80f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFF422A3D).copy(alpha = 0.65f),
                Color(0xFF281B27).copy(alpha = 0.72f)
            )
        )
    }

    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    val mediaBorderCol = if (fxOn) mediaAccent.copy(alpha = (0.30f + pulse * 0.45f).coerceIn(0.28f, 0.76f)) else CardBorder

    Card(
        modifier = modifier.fillMaxSize().clip(RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(if (fxOn) 1.5.dp else 1.dp, mediaBorderCol)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(mediaBg)) {
            val hDp = maxHeight.value
            val wDp = maxWidth.value
            val tightH = hDp < 135f
            val compactH = hDp < 175f
            val compactW = wDp < 230f

            val padH = if (compactW) 9.dp else if (compactH) 11.dp else 14.dp
            val padV = if (tightH) 6.dp else if (compactH) 8.dp else 11.dp
            val artSize = (hDp * 0.27f).coerceIn(34f, 60f).dp
            val playBtnSize = (hDp * 0.21f).coerceIn(30f, 46f).dp
            val playIconSize = (playBtnSize.value * 0.58f).dp
            val skipBtnSize = (playBtnSize.value * 0.72f).coerceIn(24f, 34f).dp
            val seekFontSp = if (compactW || tightH) 8.5.sp else if (compactH) 9.5.sp else 10.sp
            val seekPadV = if (tightH) 2.dp else if (compactH) 3.dp else 4.5.dp
            val showTimestamps = hDp >= 122f

            if (fxOn) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, mediaAccent.copy(alpha = (0.65f + pulse * 0.35f).coerceIn(0.6f, 1f)), Color.Transparent)
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (showDisconnectedOverlay) 0.16f else 1f)
                    .padding(horizontal = padH, vertical = padV),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Square Artwork + App Name + Single-Line Title + Artist
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .clip(RoundedCornerShape(if (tightH) 8.dp else 10.dp))
                            .background(Color(0xFF1E1420))
                            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(if (tightH) 8.dp else 10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = active.artwork
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = mediaAccent.copy(alpha = 0.9f),
                                modifier = Modifier.size((artSize.value * 0.44f).dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(if (compactW) 8.dp else 10.dp))

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (tightH) 1.dp else 2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = active.appName.ifBlank { if (isPhone) "ĐIỆN THOẠI" else "MÁY TÍNH" }.uppercase(),
                                color = mediaAccent,
                                fontSize = if (tightH) 8.5.sp else 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable(enabled = !showDisconnectedOverlay) {
                                        val nextMode = when (sourceMode) {
                                            MediaSourceMode.AUTO -> MediaSourceMode.PC
                                            MediaSourceMode.PC -> MediaSourceMode.PHONE
                                            MediaSourceMode.PHONE -> MediaSourceMode.AUTO
                                        }
                                        onSelectSource(nextMode)
                                    }
                            )
                            Text(
                                text = sourceMode.label,
                                color = if (sourceMode == MediaSourceMode.AUTO) TextPrimary.copy(alpha = 0.9f) else mediaAccent,
                                fontSize = if (tightH) 8.5.sp else 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sourceMode == MediaSourceMode.AUTO) Color(0x24FFFFFF) else mediaAccent.copy(alpha = 0.22f))
                                    .border(1.dp, if (sourceMode == MediaSourceMode.AUTO) Color(0x38FFFFFF) else mediaAccent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .clickable(enabled = !showDisconnectedOverlay) {
                                        val nextMode = when (sourceMode) {
                                            MediaSourceMode.AUTO -> MediaSourceMode.PC
                                            MediaSourceMode.PC -> MediaSourceMode.PHONE
                                            MediaSourceMode.PHONE -> MediaSourceMode.AUTO
                                        }
                                        onSelectSource(nextMode)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (active.hasContent) active.title.ifBlank { "Đang phát" } else "Không có gì đang phát",
                            color = TextPrimary,
                            fontSize = if (tightH) 11.5.sp else if (compactH) 12.5.sp else 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = active.artist.ifBlank {
                                if (!hasPhonePermission && sourceMode != MediaSourceMode.PC) "Chạm để cấp quyền đọc nhạc ĐT"
                                else "Spotify · YouTube · Trình duyệt"
                            },
                            color = TextPrimary.copy(alpha = 0.78f),
                            fontSize = if (tightH) 9.5.sp else 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Sleek white progress bar with circular thumb & adaptive timestamps
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val prog = if (active.durationSec > 0L) {
                        (displayPosSec.toFloat() / active.durationSec.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Canvas(modifier = Modifier.fillMaxWidth().height(if (tightH) 8.dp else 10.dp)) {
                        val cy = size.height / 2f
                        val trackH = (if (tightH) 2.5.dp else 3.dp).toPx()
                        val thumbR = (if (tightH) 3.5.dp else 4.5.dp).toPx()
                        drawLine(
                            color = Color(0x45FFFFFF),
                            start = androidx.compose.ui.geometry.Offset(0f, cy),
                            end = androidx.compose.ui.geometry.Offset(size.width, cy),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                        val fillW = size.width * prog
                        if (fillW > 0f) {
                            drawLine(
                                color = Color.White,
                                start = androidx.compose.ui.geometry.Offset(0f, cy),
                                end = androidx.compose.ui.geometry.Offset(fillW, cy),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = Color.White,
                            radius = thumbR,
                            center = androidx.compose.ui.geometry.Offset(fillW.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR)), cy)
                        )
                    }
                    if (showTimestamps) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (active.durationSec > 0L) formatMediaTime(displayPosSec) else "0:00",
                                color = TextPrimary.copy(alpha = 0.82f),
                                fontSize = if (compactH) 9.sp else 10.sp,
                                fontWeight = FontWeight.Medium,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(
                                text = if (active.durationSec > 0L) formatMediaTime(active.durationSec) else "--:--",
                                color = TextPrimary.copy(alpha = 0.82f),
                                fontSize = if (compactH) 9.sp else 10.sp,
                                fontWeight = FontWeight.Medium,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }

                if (!hasPhonePermission && !showDisconnectedOverlay && sourceMode != MediaSourceMode.PC && hDp >= 165f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AccentAmber.copy(alpha = 0.14f))
                            .clickable { onGrantPhonePermission() }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "⚡ Cấp quyền đọc thông báo để nhận nhạc ĐT →",
                            color = AccentAmber,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4 translucent outlined seek pills: (-30s) (-10s) (+10s) (+30s) — never clipped!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compactW) 4.dp else 6.dp)
                ) {
                    SeekPillBtn("-30s", TextPrimary, Modifier.weight(1f), fontSize = seekFontSp, verticalPad = seekPadV) { onSeekBack30(isPhone) }
                    SeekPillBtn("-10s", TextPrimary, Modifier.weight(1f), fontSize = seekFontSp, verticalPad = seekPadV) { onSeekBack(isPhone) }
                    SeekPillBtn("+10s", TextPrimary, Modifier.weight(1f), fontSize = seekFontSp, verticalPad = seekPadV) { onSeekForward(isPhone) }
                    SeekPillBtn("+30s", TextPrimary, Modifier.weight(1f), fontSize = seekFontSp, verticalPad = seekPadV) { onSeekForward30(isPhone) }
                }

                // Bottom transport row: Prev  [Big White Play/Pause Circle]  Next — scales with widget height!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Trước",
                        tint = TextPrimary,
                        modifier = Modifier
                            .size(skipBtnSize)
                            .clip(CircleShape)
                            .clickable { onPrev(isPhone) }
                            .padding(if (tightH) 3.dp else 5.dp)
                    )
                    Spacer(modifier = Modifier.width(if (compactW) 14.dp else 20.dp))
                    FilledTonalIconButton(
                        onClick = { onPlayPause(isPhone) },
                        modifier = Modifier.size(playBtnSize),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF1A151E)
                        )
                    ) {
                        Icon(
                            imageVector = if (active.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            modifier = Modifier.size(playIconSize)
                        )
                    }
                    Spacer(modifier = Modifier.width(if (compactW) 14.dp else 20.dp))
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Tiếp",
                        tint = TextPrimary,
                        modifier = Modifier
                            .size(skipBtnSize)
                            .clip(CircleShape)
                            .clickable { onNext(isPhone) }
                            .padding(if (tightH) 3.dp else 5.dp)
                    )
                }
            }

            // Disconnected Tech HUD overlay
            if (showDisconnectedOverlay) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (discoveredPc != null) "TÍN HIỆU MẠNG LAN" else "KẾT NỐI HỆ THỐNG // CHỜ",
                        color = if (discoveredPc != null) AccentGreen else AccentTeal,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            discoveredPc != null -> "Tìm thấy PC: ${discoveredPc.hostname}"
                            isScanningWifi -> "Đang quét thiết bị trong cùng Wi-Fi..."
                            statusMessage.isNotBlank() && statusMessage != "PC chưa kết nối" -> statusMessage
                            else -> "Máy tính chưa kết nối"
                        },
                        color = when {
                            discoveredPc != null -> AccentGreen
                            statusMessage.startsWith("Bị chặn") || statusMessage.startsWith("Sai") || statusMessage.startsWith("Từ chối") -> AccentAmber
                            else -> TextPrimary
                        },
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (discoveredPc != null)
                            "Đã tìm thấy ${discoveredPc.hostname} (${discoveredPc.primaryUrl.removePrefix("http://")}) trên cùng mạng Wi-Fi. Chạm Kết nối ngay bên dưới!"
                        else
                            "Mở MonitorBox Lite trên Windows (bấm thanh vàng Mở Firewall nếu có), sau đó tự tìm qua Wi-Fi hoặc Quét QR.",
                        color = TextMuted,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp
                    )
                    Spacer(modifier = Modifier.height(11.dp))
                    if (discoveredPc != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(AccentGreen)
                                .clickable { onConnectDiscoveredPc(discoveredPc) }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "⚡ Kết nối ${discoveredPc.hostname} (Wi-Fi)",
                                color = Color(0xFF032212),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(7.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (discoveredPc == null) AccentTeal else Color(0xFF1A232D))
                                .clickable(enabled = !isScanningWifi) { onRescanWifi() }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isScanningWifi) "Đang quét..." else "Tìm Wi-Fi",
                                color = if (discoveredPc == null) Color(0xFF042F2E) else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0xFF1A232D))
                                .border(1.dp, Color(0xFF2B3948), RoundedCornerShape(11.dp))
                                .clickable { onScanQrDirect() }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Quét QR",
                                color = AccentCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0xFF1A232D))
                                .border(1.dp, Color(0xFF2B3948), RoundedCornerShape(11.dp))
                                .clickable { onOpenPairDialog() }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Cài đặt",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMediaTime(sec: Long): String {
    val s = sec.coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", s / 60L, s % 60L)
}

@Composable
private fun SeekPillBtn(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 10.sp,
    verticalPad: Dp = 4.5.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, Color(0x52FFFFFF), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(vertical = verticalPad, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = accent, fontSize = fontSize, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun SmallMediaBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(36.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = Color(0xFF141D26),
            contentColor = TextPrimary
        )
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(19.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MetricWidgetTile(
    widget: WidgetItem,
    isConnected: Boolean,
    metrics: PcMetrics,
    history: List<PcMetrics> = emptyList(),
    speedUnit: String,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val kind = widget.optString("metric", "cpu").lowercase()
    val defaultColor = when (kind) {
        "cpu" -> AccentTeal
        "gpu" -> AccentLime
        "ram" -> AccentPurple
        "net", "net_up" -> AccentAmber
        "net_down" -> AccentTeal
        else -> AccentCyan
    }
    val baseAccent = parseHexColor(widget.optString("color", ""), defaultColor)
    val alertOn = LocalAlertGlow.current
    val isOverheating = alertOn && isConnected && (
        (kind == "cpu" && metrics.cpuTempC >= 85.0) ||
        (kind == "gpu" && metrics.gpuTempC >= 85.0)
    )
    val accent = if (isOverheating) AccentRed else baseAccent

    // Double-tap cycles view mode: 0 = Sparkline (default), 1 = Circular Gauge, 2 = Big Minimal Number
    var viewMode by remember(widget.id) { mutableIntStateOf(0) }

    val label = widget.optString("label", when (kind) {
        "net" -> "Mạng"
        "net_down" -> "TẢI XUỐNG"
        "net_up" -> "TẢI LÊN"
        "disk" -> "Ổ cứng"
        "ping" -> "ĐỘ TRỄ PING"
        else -> kind.uppercase()
    })

    val fxOn = LocalWidgetEffects.current
    val pulse = LocalWidgetPulse.current
    val cardBorderCol = when {
        isOverheating -> AccentRed.copy(alpha = (0.45f + pulse * 0.55f).coerceIn(0.45f, 1.0f))
        fxOn -> accent.copy(alpha = (0.32f + pulse * 0.46f).coerceIn(0.28f, 0.78f))
        else -> CardBorder
    }

    Card(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cornerRadius))
            .combinedClickable(
                onClick = {},
                onDoubleClick = { viewMode = (viewMode + 1) % 3 }
            ),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(if (fxOn || isOverheating) 1.6.dp else 1.dp, cardBorderCol)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (fxOn || isOverheating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accent.copy(alpha = (0.10f + pulse * 0.14f).coerceIn(0.08f, 0.28f)),
                                    Color.Transparent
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
            // Mode 1: Circular Gauge overlay at bottom-right
            if (isConnected && viewMode == 1) {
                val pct = when (kind) {
                    "cpu" -> (metrics.cpuPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    "gpu" -> (metrics.gpuPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    "ram" -> (metrics.ramPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    "disk" -> (metrics.diskUsedPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    else -> 0.5f
                }
                Canvas(
                    modifier = Modifier
                        .size(54.dp)
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 8.dp)
                ) {
                    val sw = 5.5.dp.toPx()
                    drawArc(Color(0x28FFFFFF), 135f, 270f, false, style = Stroke(sw, cap = StrokeCap.Round))
                    drawArc(accent, 135f, 270f * pct, false, style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
            // Mode 0: Live filled sparkline area chart anchored flush at bottom (matches reference photo)
            if (isConnected && viewMode == 0) {
                val series = remember(history, kind, metrics) {
                    val src = if (history.size >= 2) history.takeLast(32) else listOf(metrics, metrics)
                    src.map { m ->
                        when (kind) {
                            "cpu" -> (m.cpuPercent / 100.0).toFloat().coerceIn(0f, 1f)
                            "gpu" -> (m.gpuPercent / 100.0).toFloat().coerceIn(0f, 1f)
                            "ram" -> (m.ramPercent / 100.0).toFloat().coerceIn(0f, 1f)
                            "disk" -> (m.diskUsedPercent / 100.0).toFloat().coerceIn(0f, 1f)
                            "ping" -> if (m.pingMs >= 0) (m.pingMs / 150.0).toFloat().coerceIn(0.05f, 1f) else 0.05f
                            "battery" -> (m.batteries.laptopLevel.coerceAtLeast(0) / 100f).coerceIn(0f, 1f)
                            "net_down" -> (m.netDownMbps / 100.0).toFloat().coerceIn(0.04f, 1f)
                            "net_up" -> (m.netUpMbps / 50.0).toFloat().coerceIn(0.04f, 1f)
                            else -> ((m.netDownMbps + m.netUpMbps) / 100.0).toFloat().coerceIn(0.04f, 1f)
                        }
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.46f)
                        .align(Alignment.BottomCenter)
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f || series.size < 2) return@Canvas
                    val step = w / (series.size - 1).toFloat()
                    val strokePath = Path()
                    val fillPath = Path()
                    series.forEachIndexed { idx, v ->
                        val px = idx * step
                        val py = h - (v.coerceIn(0.06f, 0.94f) * h * 0.82f) - 2f
                        if (idx == 0) {
                            strokePath.moveTo(px, py)
                            fillPath.moveTo(px, h)
                            fillPath.lineTo(px, py)
                        } else {
                            strokePath.lineTo(px, py)
                            fillPath.lineTo(px, py)
                        }
                    }
                    fillPath.lineTo(w, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(accent.copy(alpha = 0.44f), accent.copy(alpha = 0.06f)),
                            startY = 0f,
                            endY = h
                        )
                    )
                    drawPath(
                        path = strokePath,
                        color = accent,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.Top
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label.uppercase(),
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1
                    )
                    val tempVal = when (kind) {
                        "cpu" -> metrics.cpuTempC
                        "gpu" -> metrics.gpuTempC
                        else -> 0.0
                    }
                    if (isConnected && tempVal > 0.0) {
                        val tempCol = when {
                            tempVal >= 82.0 -> AccentRed
                            tempVal >= 72.0 -> AccentAmber
                            else -> TextPrimary.copy(alpha = 0.85f)
                        }
                        Text(
                            text = "${tempVal.toInt()}°C",
                            color = tempCol,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))

                if (!isConnected) {
                    Text("—", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                } else {
                    val (mainVal, subVal, _) = formatMetricReading(kind, metrics, history, speedUnit)
                    // Split numeric value and unit (% or ms) for crisp big-number + small-unit look
                    val unitPart = when {
                        mainVal.endsWith("%") -> "%"
                        mainVal.endsWith(" ms") -> " ms"
                        else -> ""
                    }
                    val numPart = if (unitPart.isNotEmpty()) mainVal.removeSuffix(unitPart) else mainVal
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)) { append(numPart) }
                            if (unitPart.isNotEmpty()) {
                                withStyle(SpanStyle(color = TextPrimary.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)) { append(unitPart) }
                            }
                        },
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                    val cleanSub = when (kind) {
                        "cpu" -> buildString {
                            if (metrics.cpuName.isNotBlank()) append(metrics.cpuName)
                            if (metrics.cpuMaxFreqGhz > 0) {
                                if (isNotEmpty()) append(" · ")
                                append(String.format(Locale.US, "%.1f/%.1f GHz", metrics.cpuFreqGhz, metrics.cpuMaxFreqGhz))
                            }
                        }.ifBlank { subVal }
                        "gpu" -> buildString {
                            val gName = metrics.gpuName.removePrefix("NVIDIA ").trim()
                            if (gName.isNotBlank()) append(gName)
                            if (metrics.gpuMaxFreqGhz > 0) {
                                if (isNotEmpty()) append(" · ")
                                append(String.format(Locale.US, "%.1f/%.1f GHz", metrics.gpuFreqGhz, metrics.gpuMaxFreqGhz))
                            }
                        }.ifBlank { subVal }
                        else -> subVal
                    }
                    if (cleanSub.isNotBlank()) {
                        Text(
                            text = cleanSub,
                            color = TextPrimary.copy(alpha = 0.85f),
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun formatMetricReading(kind: String, m: PcMetrics, history: List<PcMetrics>, speedUnit: String): Triple<String, String, Float?> {
    return when (kind) {
        "cpu" -> {
            val clockText = if (m.cpuMaxFreqGhz > 0.0) {
                String.format(Locale.US, "%.1f/%.1f GHz", m.cpuFreqGhz, m.cpuMaxFreqGhz)
            } else {
                "Vi xử lý"
            }
            Triple(
                String.format(Locale.US, "%.0f%%", m.cpuPercent),
                clockText,
                (m.cpuPercent / 100.0).toFloat()
            )
        }
        "gpu" -> {
            val clockText = if (m.gpuMaxFreqGhz > 0.0) {
                String.format(Locale.US, "%.1f/%.1f GHz", m.gpuFreqGhz, m.gpuMaxFreqGhz)
            } else {
                m.gpuName.ifBlank { "Đồ họa" }
            }
            Triple(
                String.format(Locale.US, "%.0f%%", m.gpuPercent),
                clockText,
                (m.gpuPercent / 100.0).toFloat()
            )
        }
        "ram" -> Triple(
            String.format(Locale.US, "%.0f%%", m.ramPercent),
            String.format(Locale.US, "%.1f / %.0f GB", m.ramUsedGb, m.ramTotalGb),
            (m.ramPercent / 100.0).toFloat()
        )
        "disk" -> Triple(
            String.format(Locale.US, "%.0f%%", m.diskUsedPercent),
            String.format(Locale.US, "Trống %.0f GB", m.diskFreeGb),
            (m.diskUsedPercent / 100.0).toFloat()
        )
        "ping" -> {
            val validPings = history.map { it.pingMs }.filter { it >= 0.0 }
            val avgSub = if (validPings.isNotEmpty()) {
                String.format(Locale.US, "trung bình %.1f ms", validPings.average())
            } else {
                "Độ trễ mạng"
            }
            Triple(
                if (m.pingMs >= 0) String.format(Locale.US, "%.0f ms", m.pingMs) else "—",
                avgSub,
                null
            )
        }
        "net_down" -> {
            if (speedUnit.equals("MB/s", true)) {
                Triple(String.format(Locale.US, "↓ %.2f MB/s", m.netDownMbps / 8.0), "Tốc độ tải xuống", null)
            } else {
                Triple(String.format(Locale.US, "↓ %.1f Mbps", m.netDownMbps), "Tốc độ tải xuống", null)
            }
        }
        "net_up" -> {
            if (speedUnit.equals("MB/s", true)) {
                Triple(String.format(Locale.US, "↑ %.2f MB/s", m.netUpMbps / 8.0), "Tốc độ tải lên", null)
            } else {
                Triple(String.format(Locale.US, "↑ %.1f Mbps", m.netUpMbps), "Tốc độ tải lên", null)
            }
        }
        else -> {
            if (speedUnit.equals("MB/s", true)) {
                Triple(
                    String.format(Locale.US, "↓ %.2f MB/s", m.netDownMbps / 8.0),
                    String.format(Locale.US, "↑ %.2f MB/s", m.netUpMbps / 8.0),
                    null
                )
            } else {
                Triple(
                    String.format(Locale.US, "↓ %.1f Mbps", m.netDownMbps),
                    String.format(Locale.US, "↑ %.1f Mbps", m.netUpMbps),
                    null
                )
            }
        }
    }
}

@Composable
fun WeatherWidgetTile(
    widget: WidgetItem? = null,
    city: WeatherCity,
    weather: WeatherInfo?,
    cardColor: Color,
    cornerRadius: Dp,
    onChangeCityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentCyan)
    Card(
        modifier = modifier
            .fillMaxSize()
            .clickable { onChangeCityClick() },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = city.name.uppercase(), color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(text = "Đổi vị trí", color = TextMuted, fontSize = 11.sp)
            }
            if (weather != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WbSunny, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(String.format(Locale.US, "%.0f°C", weather.tempC), color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "${weather.description} · Ẩm ${weather.humidity}% · Gió ${weather.windKmh.toInt()} km/h",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    softWrap = true,
                    maxLines = 2
                )
            } else {
                Text(text = "Đang tải thời tiết...", color = TextMuted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun ShortcutsWidgetTile(
    widget: WidgetItem,
    actions: List<DeckAction>,
    cardColor: Color,
    cornerRadius: Dp,
    onTrigger: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cols = widget.optInt("columns", 3).coerceIn(2, 6)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        if (actions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
                Text("Chưa có Shortcut nào. Cấu hình tại mục Shortcuts trên Windows.", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        } else {
            val rows = actions.chunked(cols)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            val tint = parseHexColor(item.color, AccentTeal)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tint.copy(alpha = 0.16f))
                                    .border(1.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                    .clickable { onTrigger(item.id) }
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(text = item.icon.ifBlank { "⚡" }, fontSize = 18.sp)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BigButtonWidgetTile(
    widget: WidgetItem,
    actions: List<DeckAction>,
    cornerRadius: Dp,
    onTrigger: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val actionId = widget.optString("actionId", "")
    val item = actions.firstOrNull { it.id == actionId } ?: actions.firstOrNull()
    val tint = parseHexColor(item?.color ?: "#2dd4bf", AccentTeal)

    Card(
        modifier = modifier
            .fillMaxSize()
            .clickable(enabled = item != null) { item?.let { onTrigger(it.id) } },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.18f)),
        border = BorderStroke(1.5.dp, tint.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = item?.icon ?: "⚡", fontSize = 24.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item?.label ?: "Shortcut",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TopProcsWidgetTile(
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
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Text("TIẾN TRÌNH PC", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            if (!isConnected || metrics.topProcs.isEmpty()) {
                Text(
                    text = if (isConnected) "Đang thu thập danh sách tiến trình..." else "—",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            } else {
                metrics.topProcs.take(5).forEach { p ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(p.name, color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            String.format(Locale.US, "%.0f MB", p.memMb),
                            color = TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsWidgetTile(
    widget: WidgetItem? = null,
    pushes: List<PushValue>,
    notifications: List<WebhookNotification>,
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
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Text("THÔNG BÁO & WEBHOOK", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            if (pushes.isEmpty() && notifications.isEmpty()) {
                Text("Chưa có thông báo mới.", color = TextMuted, fontSize = 12.sp)
            } else {
                pushes.take(2).forEach { p ->
                    val col = parseHexColor(p.color, AccentCyan)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(p.label, color = TextMuted, fontSize = 12.sp)
                        Text(p.value, color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                notifications.take(3).forEach { n ->
                    Text(
                        text = "• ${n.title}: ${n.message}",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PushValueWidgetTile(
    widget: WidgetItem,
    pushes: List<PushValue>,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val key = widget.optString("key", "demo")
    val found = pushes.firstOrNull { it.key.equals(key, true) }
    val col = parseHexColor(found?.color ?: "#2dd4bf", AccentTeal)
    val title = widget.optString("title", found?.label ?: key.uppercase())

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = col, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Text(
                text = found?.value ?: "—",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatVietnameseDate(nowMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "Thứ Hai"
        Calendar.TUESDAY -> "Thứ Ba"
        Calendar.WEDNESDAY -> "Thứ Tư"
        Calendar.THURSDAY -> "Thứ Năm"
        Calendar.FRIDAY -> "Thứ Sáu"
        Calendar.SATURDAY -> "Thứ Bảy"
        else -> "Chủ Nhật"
    }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = cal.get(Calendar.MONTH) + 1
    return "$dow, $day tháng $month"
}

private fun extractDominantColor(bitmap: Bitmap?): Color? {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null
    return runCatching {
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val stepX = (bitmap.width / 10).coerceAtLeast(1)
        val stepY = (bitmap.height / 10).coerceAtLeast(1)
        val hsv = FloatArray(3)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                if (hsv[1] > 0.22f && hsv[2] > 0.18f && hsv[2] < 0.94f) {
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
                x += stepX
            }
            y += stepY
        }
        if (count == 0L) return null
        val avgR = (rSum / count).toInt().coerceIn(40, 240)
        val avgG = (gSum / count).toInt().coerceIn(40, 240)
        val avgB = (bSum / count).toInt().coerceIn(40, 240)
        Color(avgR, avgG, avgB)
    }.getOrNull()
}
