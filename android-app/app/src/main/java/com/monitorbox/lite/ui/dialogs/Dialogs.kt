package com.monitorbox.lite.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.agent.DiscoveredPc
import com.monitorbox.lite.data.model.WeatherCity
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.launch
import org.json.JSONObject

data class ParsedQrPayload(
    val urls: List<String>,
    val token: String
)

@Composable
fun ConnectionDialog(
    initialUrl: String,
    initialToken: String,
    statusNote: String = "",
    discoveredPcs: List<DiscoveredPc> = emptyList(),
    isScanningWifi: Boolean = false,
    onRescanWifi: () -> Unit,
    onConnectDiscoveredPc: (DiscoveredPc) -> Unit,
    onScanQrClick: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (url: String, token: String) -> Unit
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var token by remember(initialToken) { mutableStateOf(initialToken) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardDark,
        title = {
            Text("Kết nối máy tính (Wi-Fi / Tailscale)", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 270.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (statusNote.isNotBlank()) {
                    Text(
                        text = "Trạng thái: $statusNote",
                        color = AccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 1. Auto Wi-Fi Discovery Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1720))
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isScanningWifi) "Đang tự quét mạng Wi-Fi..." else "Thiết bị cùng mạng Wi-Fi",
                            color = AccentTeal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(enabled = !isScanningWifi) { onRescanWifi() }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isScanningWifi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentTeal
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Quét lại", color = AccentTeal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (discoveredPcs.isEmpty() && !isScanningWifi) {
                        Text(
                            text = "Chưa tìm thấy PC. Hãy mở MonitorBox Lite trên Windows và bấm thanh vàng 'Mở Firewall 5353' trên PC.",
                            color = TextMuted,
                            fontSize = 11.5.sp
                        )
                    } else {
                        discoveredPcs.forEach { pc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(AccentGreen.copy(alpha = 0.14f))
                                    .border(1.dp, AccentGreen.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                                    .clickable { onConnectDiscoveredPc(pc) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Computer, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(pc.hostname, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text(pc.primaryUrl.removePrefix("http://"), color = TextMuted, fontSize = 11.sp)
                                    }
                                }
                                Text("Kết nối →", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 2. QR Pairing Button (works over both Wi-Fi & remote Tailscale)
                OutlinedButton(
                    onClick = onScanQrClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = AccentCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Quét mã QR ghép nối (Tailscale / Wi-Fi)", color = AccentCyan, fontWeight = FontWeight.SemiBold)
                }

                // 3. Manual Fallback
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Tailscale / Wi-Fi URL") },
                    placeholder = { Text("http://192.168.x.x:5353 hoặc http://100.x.y.z:5353") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("API Token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(url.trim(), token.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Lưu & Kết nối", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = TextMuted)
            }
        }
    )
}

@Composable
fun WeatherSearchDialog(
    currentCity: WeatherCity,
    weatherRepository: WeatherRepository,
    onDismiss: () -> Unit,
    onSelectCity: (WeatherCity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherCity>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardDark,
        title = {
            Text("Đổi khu vực thời tiết", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Hiện tại: ${currentCity.displayName}",
                    color = AccentCyan,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("VD: Hà Nội, Đà Nẵng, TP.HCM...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (query.trim().length >= 2) {
                                scope.launch {
                                    loading = true
                                    results = weatherRepository.searchCities(query)
                                    searched = true
                                    loading = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Tìm", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = AccentCyan)
                    }
                } else if (results.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)) {
                        items(results) { city ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectCity(city) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                            ) {
                                Text(text = city.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(text = city.displayName, color = TextMuted, fontSize = 12.sp)
                            }
                            HorizontalDivider(color = CardBorder)
                        }
                    }
                } else if (searched) {
                    Text(
                        text = "Không tìm thấy địa điểm phù hợp. Hãy thử gõ tên tỉnh/thành phố không dấu hoặc tiếng Anh.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = TextMuted)
            }
        }
    )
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
    return ParsedQrPayload(urls = urls, token = token)
}
