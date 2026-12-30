package com.monitorbox.lite.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.monitorbox.lite.BuildConfig
import com.monitorbox.lite.data.agent.DiscoveredPc
import com.monitorbox.lite.data.model.WeatherCity
import com.monitorbox.lite.data.ota.OtaState
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentPurple
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.launch
import org.json.JSONObject

data class ParsedQrPayload(
    val urls: List<String>,
    val token: String,
    val machineId: String = ""
)

@Composable
private fun GlassInputBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x0DFFFFFF))
                .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) {
                Text(placeholder, color = TextMuted.copy(alpha = 0.55f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(AccentTeal),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ConnectionDialog(
    initialUrl: String,
    initialToken: String,
    statusNote: String = "",
    discoveredPcs: List<DiscoveredPc> = emptyList(),
    isScanningWifi: Boolean = false,
    otaState: OtaState = OtaState(),
    onOpenOtaDialog: () -> Unit = {},
    onRescanWifi: () -> Unit,
    onConnectDiscoveredPc: (DiscoveredPc) -> Unit,
    onScanQrClick: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (url: String, token: String) -> Unit
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var token by remember(initialToken) { mutableStateOf(initialToken) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 760.dp)
                .heightIn(max = 370.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0E141C), Color(0xFF080B10))
                    )
                )
                .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AccentTeal.copy(alpha = 0.14f))
                            .border(1.dp, AccentTeal.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Kết nối máy tính", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (statusNote.isNotBlank()) {
                            Text(statusNote, color = AccentCyan, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = TextMuted, modifier = Modifier.size(16.dp))
                }
            }

            // 2-Column Landscape Body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left column: Wi-Fi LAN discovery + QR
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x0AFFFFFF))
                            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isScanningWifi) "Đang quét mạng Wi-Fi..." else "Máy tính cùng mạng Wi-Fi",
                                color = AccentTeal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AccentTeal.copy(alpha = 0.12f))
                                    .clickable(enabled = !isScanningWifi) { onRescanWifi() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isScanningWifi) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = AccentTeal)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Quét lại", color = AccentTeal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (discoveredPcs.isEmpty() && !isScanningWifi) {
                            Text(
                                text = "Chưa thấy PC. Hãy mở MonitorBox Lite trên Windows và bấm mở Firewall 5353.",
                                color = TextMuted,
                                fontSize = 11.5.sp
                            )
                        } else {
                            discoveredPcs.forEach { pc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AccentGreen.copy(alpha = 0.13f))
                                        .border(1.dp, AccentGreen.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                                        .clickable { onConnectDiscoveredPc(pc) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Computer, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(pc.hostname, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(pc.primaryUrl.removePrefix("http://"), color = TextMuted, fontSize = 11.sp)
                                        }
                                    }
                                    Text("Kết nối →", color = AccentGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AccentCyan.copy(alpha = 0.12f))
                            .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .clickable { onScanQrClick() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Quét mã QR ghép nối (Tailscale / Wi-Fi)", color = AccentCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    // GitHub OTA Update Card inside Connection tab
                    val hasOtaUpdate = otaState.release?.hasUpdate == true
                    val otaAccent = if (hasOtaUpdate) AccentTeal else AccentPurple
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(otaAccent.copy(alpha = if (hasOtaUpdate) 0.16f else 0.10f))
                            .border(1.dp, otaAccent.copy(alpha = if (hasOtaUpdate) 0.55f else 0.32f), RoundedCornerShape(12.dp))
                            .clickable { onOpenOtaDialog() }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = otaAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (hasOtaUpdate) "Có bản cập nhật ${otaState.release?.latestVersion}!" else "Cập nhật OTA GitHub",
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Phiên bản hiện tại: v${BuildConfig.VERSION_NAME}",
                                    color = TextMuted,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                        Text(
                            text = if (hasOtaUpdate) "Cập nhật →" else "Kiểm tra →",
                            color = otaAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Right column: Manual URL + Token + Save
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x0AFFFFFF))
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Kết nối thủ công", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    GlassInputBox(
                        label = "Địa chỉ PC (Wi-Fi hoặc Tailscale)",
                        value = url,
                        onValueChange = { url = it },
                        placeholder = "http://192.168.x.x:5353"
                    )
                    GlassInputBox(
                        label = "Mã xác thực (API Token)",
                        value = token,
                        onValueChange = { token = it },
                        placeholder = "Dán API Token từ Windows..."
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onDismiss() }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text("Đóng", color = TextMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(AccentTeal)
                                .clickable { onSave(url.trim(), token.trim()) }
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            Text("Lưu & Kết nối", color = Color(0xFF042F2E), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherSearchDialog(
    currentCity: WeatherCity,
    weatherRepository: WeatherRepository,
    onDismiss: () -> Unit,
    onSelectCity: (WeatherCity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherCity>>(WeatherRepository.vnIslandsAndCities.take(8)) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 720.dp)
                .heightIn(max = 360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0E141C), Color(0xFF080B10))
                    )
                )
                .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AccentCyan.copy(alpha = 0.14f))
                            .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Đổi khu vực thời tiết (KTTV Quốc gia)", color = TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                        Text("Hiện tại: ${currentCity.displayName}", color = AccentCyan, fontSize = 11.5.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = TextMuted, modifier = Modifier.size(16.dp))
                }
            }

            // Search bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x0DFFFFFF))
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Nhập tên tỉnh, thành phố hoặc Quần đảo Hoàng Sa, Trường Sa...", color = TextMuted.copy(alpha = 0.55f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(AccentCyan),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentCyan)
                        .clickable {
                            if (query.trim().length >= 2) {
                                scope.launch {
                                    loading = true
                                    results = weatherRepository.searchCities(query)
                                    searched = true
                                    loading = false
                                }
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text("Tìm kiếm", color = Color(0xFF042F2E), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Quick-select VN Islands & Major Cities
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                WeatherRepository.vnIslandsAndCities.take(10).forEach { preset ->
                    val isIsland = preset.name.contains("Hoàng Sa") || preset.name.contains("Trường Sa") || preset.name.contains("Đảo")
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isIsland) AccentTeal.copy(alpha = 0.14f) else Color(0x0DFFFFFF))
                            .border(1.dp, if (isIsland) AccentTeal.copy(alpha = 0.40f) else CardBorder, RoundedCornerShape(999.dp))
                            .clickable { onSelectCity(preset) }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isIsland) "🏝️ ${preset.name}" else preset.name,
                            color = if (isIsland) AccentTeal else TextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Results list
            if (loading) {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentCyan, modifier = Modifier.size(26.dp))
                }
            } else if (results.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(results) { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x0AFFFFFF))
                                .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectCity(city) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(city.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(city.displayName, color = TextMuted, fontSize = 11.sp)
                            }
                            Text("Chọn →", color = AccentCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (searched) {
                Text(
                    text = "Không tìm thấy địa điểm phù hợp. Hãy thử gõ tên tỉnh/thành phố hoặc biển đảo Việt Nam.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

fun parsePairingQr(raw: String): Pair<String, String>? {
    val multi = parsePairingQrMulti(raw) ?: return null
    return multi.urls.first() to multi.token
}

fun parsePairingQrMulti(raw: String): ParsedQrPayload? {
    val trimmed = raw.trim()
    val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
    val token = obj.optString("token").trim()
    if (token.isBlank()) return null

    val urls = mutableListOf<String>()
    fun addClean(u: String) {
        var clean = u.trim().trimEnd('/')
        if (clean.isBlank() || clean.contains("<")) return
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "http://$clean"
        }
        if (clean !in urls) urls.add(clean)
    }

    addClean(obj.optString("url"))
    val arr = obj.optJSONArray("urls")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            addClean(arr.optString(i))
        }
    }
    if (urls.isEmpty()) return null
    return ParsedQrPayload(
        urls = urls,
        token = token,
        machineId = obj.optString("machineId", "").trim()
    )
}

@Composable
fun MarkdownReleaseView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val lines = remember(markdown) {
        markdown.replace("\r\n", "\n").lines()
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x88070B12))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (markdown.isBlank()) {
            Text("Chưa có ghi chú phát hành.", color = TextMuted, fontSize = 12.sp)
        } else {
            lines.forEach { raw ->
                val line = raw.trim()
                when {
                    line.isEmpty() -> Spacer(modifier = Modifier.height(2.dp))
                    line.startsWith("### ") -> Text(
                        text = parseInlineMarkdown(line.removePrefix("### ")),
                        color = AccentCyan,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    line.startsWith("## ") -> Text(
                        text = parseInlineMarkdown(line.removePrefix("## ")),
                        color = AccentTeal,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    line.startsWith("# ") -> Text(
                        text = parseInlineMarkdown(line.removePrefix("# ")),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    line.startsWith("- ") || line.startsWith("* ") -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("•", color = AccentTeal, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = parseInlineMarkdown(line.drop(2)),
                            color = TextPrimary.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> Text(
                        text = parseInlineMarkdown(line),
                        color = TextPrimary.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(text: String) = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        if (i + 1 < text.length && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(text.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFBAE6FD),
                        background = Color(0x2838BDF8)
                    )
                ) {
                    append(" ${text.substring(i + 1, end)} ")
                }
                i = end + 1
                continue
            }
        }
        append(text[i])
        i++
    }
}

@Composable
fun OtaUpdateDialog(
    otaState: OtaState,
    onCheckAgain: () -> Unit,
    onDownloadAndInstall: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val rel = otaState.release
    val hasUpdate = rel?.hasUpdate == true

    Dialog(
        onDismissRequest = { if (!otaState.downloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 700.dp)
                .heightIn(max = 370.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF131926), Color(0xFF090C13))
                    )
                )
                .border(1.2.dp, AccentCyan.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(AccentTeal.copy(alpha = 0.16f))
                            .border(1.dp, AccentTeal.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (hasUpdate) "Cập nhật phiên bản mới ${rel?.latestVersion}" else "Cập nhật OTA GitHub",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Hiện tại: v${BuildConfig.VERSION_NAME}",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                            if (rel != null && rel.latestVersion.isNotBlank()) {
                                Text("→", color = TextMuted, fontSize = 11.sp)
                                Text(
                                    text = "Mới nhất: ${rel.latestVersion}",
                                    color = if (hasUpdate) AccentTeal else AccentGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                if (!otaState.downloading) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x18FFFFFF))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Status / error line
            if (otaState.error != null) {
                Text(
                    text = "⚠ ${otaState.error}",
                    color = AccentRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (otaState.statusText.isNotBlank()) {
                Text(
                    text = otaState.statusText,
                    color = if (hasUpdate) AccentTeal else AccentCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Download progress bar
            if (otaState.downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (otaState.totalBytes > 0) {
                        LinearProgressIndicator(
                            progress = { otaState.downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = AccentTeal,
                            trackColor = Color(0x22FFFFFF)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = AccentTeal,
                            trackColor = Color(0x22FFFFFF)
                        )
                    }
                }
            }

            // Scrollable Markdown Release Notes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                if (otaState.checking) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AccentTeal)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Đang tải thông tin bản phát hành...", color = TextMuted, fontSize = 12.5.sp)
                    }
                } else {
                    MarkdownReleaseView(markdown = rel?.notesMarkdown.orEmpty())
                }
            }

            // Footer buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                        .clickable(enabled = !otaState.checking && !otaState.downloading) { onCheckAgain() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("↻ Kiểm tra lại", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!otaState.downloading) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onDismiss() }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Đóng", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    val apkUrl = rel?.apkUrl.orEmpty()
                    if (apkUrl.isNotBlank() && hasUpdate) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(AccentTeal, AccentCyan))
                                )
                                .clickable(enabled = !otaState.downloading) { onDownloadAndInstall(apkUrl) }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = if (otaState.downloading) "Đang tải ${(otaState.downloadProgress * 100).toInt()}%..." else "⬇ Tải & Cài đặt ngay",
                                color = Color(0xFF042F2E),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VersionMismatchOverlay(
    pcVersion: String,
    appVersion: String,
    onOpenOtaUpdate: () -> Unit,
    onOpenConnection: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(Color(0xE806080E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF1A1424), Color(0xFF0B0E16)))
                )
                .border(1.4.dp, AccentAmber.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(AccentAmber.copy(alpha = 0.16f))
                    .border(1.dp, AccentAmber.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(24.dp))
            }
            Text(
                text = "Yêu cầu cùng phiên bản để kết nối",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Máy tính đang chạy $pcVersion, còn điện thoại đang ở $appVersion. Vui lòng cập nhật cả 2 thiết bị lên cùng phiên bản mới nhất để tránh lỗi hiển thị.",
                color = TextPrimary.copy(alpha = 0.84f),
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x18FFFFFF))
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenConnection() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Đổi máy kết nối", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(AccentTeal, AccentCyan)))
                        .clickable { onOpenOtaUpdate() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text("🚀 Cập nhật OTA ngay", color = Color(0xFF042F2E), fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
