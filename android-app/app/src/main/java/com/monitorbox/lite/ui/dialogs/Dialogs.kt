package com.monitorbox.lite.ui.dialogs

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.monitorbox.lite.data.model.WeatherCity
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun ConnectionDialog(
    initialUrl: String,
    initialToken: String,
    onDismiss: () -> Unit,
    onSave: (url: String, token: String) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var token by remember { mutableStateOf(initialToken) }
    var qrError by remember { mutableStateOf<String?>(null) }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@rememberLauncherForActivityResult
        val parsed = parsePairingQr(contents)
        if (parsed != null) {
            url = parsed.first
            token = parsed.second
            qrError = null
            onSave(parsed.first, parsed.second)
        } else {
            qrError = "Mã QR không đúng định dạng MonitorBox Lite"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardDark,
        title = {
            Text("Kết nối Windows Agent (Tailscale)", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Mở http://127.0.0.1:5353/pair trên máy tính Windows để quét mã QR hoặc sao chép thông tin.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                OutlinedButton(
                    onClick = {
                        val opts = ScanOptions().apply {
                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            setPrompt("Quét mã QR trên http://127.0.0.1:5353/pair")
                            setBeepEnabled(false)
                            setOrientationLocked(false)
                        }
                        qrLauncher.launch(opts)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = AccentCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Quét mã QR ghép nối nhanh", color = AccentCyan, fontWeight = FontWeight.SemiBold)
                }
                if (qrError != null) {
                    Text(text = qrError!!, color = AccentRed, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Tailscale URL") },
                    placeholder = { Text("http://100.x.y.z:5353") },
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
                Text("Hủy", color = TextMuted)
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
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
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
    val obj = runCatching { JSONObject(raw.trim()) }.getOrNull() ?: return null
    val url = obj.optString("url").trim()
    val token = obj.optString("token").trim()
    if (url.isBlank() || token.isBlank()) return null
    return url to token
}
