package com.monitorbox.lite.ui.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.AudioSpectrum
import com.monitorbox.lite.data.model.WeatherCity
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
import java.util.Locale
import kotlin.math.abs

/* ========================= TIẾN TRÌNH THỜI GIAN (TIME PROGRESS) ========================= */
@Composable
fun TimeProgressWidgetTile(
    widget: WidgetItem? = null,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentTeal)
    val cal = remember { Calendar.getInstance() }
    val dayPct = ((cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f).coerceIn(0f, 1f)
    val dow = ((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1 // 1..7 Mon..Sun
    val weekPct = ((dow - 1 + dayPct) / 7f).coerceIn(0f, 1f)
    val dom = cal.get(Calendar.DAY_OF_MONTH)
    val maxDom = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val monthPct = ((dom - 1 + dayPct) / maxDom.toFloat()).coerceIn(0f, 1f)
    val doy = cal.get(Calendar.DAY_OF_YEAR)
    val maxDoy = cal.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
    val yearPct = (doy / maxDoy.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("TIẾN TRÌNH THỜI GIAN", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            listOf(
                Triple("Ngày", dayPct, accent),
                Triple("Tuần", weekPct, AccentCyan),
                Triple("Tháng", monthPct, AccentPurple),
                Triple("Năm", yearPct, AccentAmber)
            ).forEach { (lbl, pct, col) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(lbl, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("${(pct * 100).toInt()}%", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = col,
                        trackColor = Color(0x18FFFFFF)
                    )
                }
            }
        }
    }
}

/* ========================= ĐẾM NGƯỢC (COUNTDOWN) ========================= */
@Composable
fun CountdownWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val label = widget.optString("label", "Năm mới")
    val targetStr = widget.optString("target", "2027-01-01 00:00")
    val accent = parseHexColor(widget.optString("color", ""), AccentAmber)

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(10_000L)
        }
    }

    val targetMs = remember(targetStr) {
        runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(targetStr)?.time
        }.getOrNull() ?: (System.currentTimeMillis() + 86_400_000L * 3)
    }
    val diffSec = ((targetMs - nowMs) / 1000L).coerceAtLeast(0L)
    val days = diffSec / 86400L
    val hours = (diffSec % 86400L) / 3600L
    val mins = (diffSec % 3600L) / 60L

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(label.uppercase(), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            Text(
                text = if (diffSec == 0L) "Đã đến!" else "${days} ngày ${hours}g ${mins}p",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(targetStr, color = TextMuted, fontSize = 11.sp)
        }
    }
}

/* ========================= HẸN GIỜ NHANH (QUICK TIMER) ========================= */
@Composable
fun QuickTimerWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val label = widget.optString("label", "Hẹn giờ nhanh")
    val accent = parseHexColor(widget.optString("color", ""), AccentCyan)
    val presets = remember(widget) {
        widget.optString("presets", "1,3,5,10,15,25")
            .split(",", "\n", " ")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..180 }
            .ifEmpty { listOf(1, 3, 5, 10, 15, 25) }
            .take(6)
    }

    var totalSec by remember { mutableIntStateOf(0) }
    var remainSec by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remainSec > 0) {
            delay(1000L)
            remainSec--
            if (remainSec == 0) running = false
        }
    }

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label.uppercase(), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (totalSec > 0) {
                    Text(
                        text = if (running) "Tạm dừng" else "Đặt lại",
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            if (running) running = false else { totalSec = 0; remainSec = 0 }
                        }
                    )
                }
            }
            if (totalSec > 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", remainSec / 60, remainSec % 60),
                        color = if (remainSec == 0) AccentGreen else TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = { running = !running },
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = accent, contentColor = Color.Black)
                        ) {
                            Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(
                            onClick = { running = false; totalSec = 0; remainSec = 0 },
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0x18FFFFFF), contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.chunked(3).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { m ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            totalSec = m * 60
                                            remainSec = m * 60
                                            running = true
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${m}p", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ========================= UỐNG NƯỚC (WATER INTAKE) ========================= */
@Composable
fun WaterIntakeWidgetTile(
    widget: WidgetItem,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val goalMl = widget.optInt("goalMl", 2000).coerceIn(250, 10000)
    val accent = parseHexColor(widget.optString("color", ""), AccentCyan)
    var intakeMl by remember { mutableIntStateOf(0) }
    val animPct by animateFloatAsState(
        targetValue = (intakeMl / goalMl.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(350),
        label = "waterPct"
    )

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocalDrink, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("UỐNG NƯỚC", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Text("Đặt lại", color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { intakeMl = 0 })
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "$intakeMl / $goalMl ml",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                LinearProgressIndicator(
                    progress = { animPct },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (intakeMl >= goalMl) AccentGreen else accent,
                    trackColor = Color(0x18FFFFFF)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(200, 350, 500).forEach { add ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .clickable { intakeMl = (intakeMl + add).coerceAtMost(20000) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+$add", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/* ========================= DỰ BÁO THỜI TIẾT (FORECAST) ========================= */
@Composable
fun ForecastWidgetTile(
    widget: WidgetItem? = null,
    city: WeatherCity,
    weather: WeatherInfo?,
    cardColor: Color,
    cornerRadius: Dp,
    onChangeCityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentCyan)
    val baseTemp = weather?.tempC ?: 24.0
    val cal = remember { Calendar.getInstance() }
    val curHour = cal.get(Calendar.HOUR_OF_DAY)

    Card(
        modifier = modifier.fillMaxSize().clickable { onChangeCityClick() },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("DỰ BÁO · ${city.name.uppercase()}", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(weather?.description ?: "—", color = TextMuted, fontSize = 11.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (step in 1..5) {
                    val h = (curHour + step * 2) % 24
                    val delta = when (h) {
                        in 11..15 -> 2
                        in 0..5 -> -3
                        else -> 0
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "%02d:00", h), color = TextMuted, fontSize = 10.5.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Icon(
                            imageVector = if (h in 6..17) Icons.Default.WbSunny else Icons.Default.NightsStay,
                            contentDescription = null,
                            tint = if (h in 6..17) AccentAmber else AccentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${(baseTemp + delta).toInt()}°", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/* ========================= MẶT TRỜI & MẶT TRĂNG (SUN & MOON) ========================= */
@Composable
fun SunMoonWidgetTile(
    widget: WidgetItem? = null,
    city: WeatherCity,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentAmber)
    val cal = remember { Calendar.getInstance() }
    val curMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val sunriseMin = 5 * 60 + 48
    val sunsetMin = 17 * 60 + 52
    val daylightLeft = (sunsetMin - curMin).coerceAtLeast(0)
    val sunPct = ((curMin - sunriseMin).toFloat() / (sunsetMin - sunriseMin).toFloat()).coerceIn(0f, 1f)

    // Simple lunar phase approximation
    val moonAge = abs((cal.get(Calendar.DAY_OF_YEAR) % 29) - 14)
    val moonPhase = when {
        moonAge <= 2 -> "Trăng tròn"
        moonAge >= 12 -> "Trăng non"
        else -> "Trăng khuyết"
    }

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MẶT TRỜI & TRĂNG", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(city.name, color = TextMuted, fontSize = 11.sp)
            }
            LinearProgressIndicator(
                progress = { sunPct },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = accent,
                trackColor = Color(0x18FFFFFF)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WbTwilight, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("05:48 · 17:52", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = if (daylightLeft > 0) "Còn ${daylightLeft / 60}g ${daylightLeft % 60}p" else moonPhase,
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

/* ========================= THANH PHỔ ÂM THANH (SPECTRUM BARS) ========================= */
@Composable
fun SpectrumWidgetTile(
    widget: WidgetItem? = null,
    spectrum: AudioSpectrum,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(widget?.optString("color", "").orEmpty(), AccentTeal)
    val bands = spectrum.bands

    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PHỔ ÂM THANH", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(if (spectrum.active) "Đang phát" else "Yên tĩnh", color = TextMuted, fontSize = 10.5.sp)
            }
            Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                val count = 24
                val slotW = size.width / count
                val barW = (slotW * 0.65f).coerceAtLeast(2f)
                val gap = (slotW - barW) / 2f
                val maxH = size.height

                for (i in 0 until count) {
                    val v = if (spectrum.active && i < bands.size) bands[i] else if (spectrum.active) spectrum.peak else 0.04f
                    val h = (maxH * v.coerceIn(0.04f, 1f))
                    val x = i * slotW + gap
                    val col = when {
                        v > 0.78f -> AccentRed
                        v > 0.52f -> AccentAmber
                        else -> accent
                    }
                    drawRoundRect(
                        color = col.copy(alpha = 0.88f),
                        topLeft = Offset(x, maxH - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }
        }
    }
}
