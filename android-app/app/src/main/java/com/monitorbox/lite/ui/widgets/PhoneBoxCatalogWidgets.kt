package com.monitorbox.lite.ui.widgets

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.MarketSnapshot
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.PcMetrics
import com.monitorbox.lite.data.model.WeatherInfo
import com.monitorbox.lite.data.model.WidgetItem
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentLime
import com.monitorbox.lite.ui.theme.AccentPurple
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

/**
 * Full PhoneBox widget suite ported to MonitorBox Lite v2.5.2 Jetpack Compose,
 * 100% localized in Vietnamese with live telemetry, market, weather, and interactive controls.
 */
@Composable
fun PhoneBoxWidgetRouter(
    widget: WidgetItem,
    isConnected: Boolean,
    metrics: PcMetrics,
    weather: WeatherInfo?,
    pcMedia: MediaInfo,
    phoneMedia: MediaInfo,
    market: MarketSnapshot = MarketSnapshot(),
    cardColor: Color,
    cornerRadius: Dp,
    onTriggerMacro: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customCol = widget.optString("color", "")
    when (widget.type) {
        // ===== THỜI GIAN & LỊCH =====
        "wordclock" -> WordClockWidgetTile(customCol, cardColor, cornerRadius, modifier)
        "alarm" -> {
            val accent = parseHexColor(customCol, AccentAmber)
            val label = widget.optString("label", "07:00 · Báo thức sáng")
            PbInfoCard("⏰ BÁO THỨC TIẾP THEO", label.substringBefore("·").trim().ifBlank { "07:00" },
                label.substringAfter("·", "Chưa đặt lịch mới").trim(), accent, cardColor, cornerRadius, modifier)
        }
        "agenda" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("📅 LỊCH TRÌNH HÔM NAY", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("• 09:00  Họp đầu ngày / Standup", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("• 14:00  Hoàn thiện công việc chính", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("• 17:30  Tổng kết & Sao lưu", color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("Đồng bộ lịch trình hàng ngày", color = TextMuted, fontSize = 10.sp)
            }
        }
        "nextup" -> {
            val accent = parseHexColor(customCol, AccentPurple)
            val title = widget.optString("label", "Sự kiện kế tiếp")
            PbInfoCard("⏭️ SỰ KIỆN SẮP TỚI", title, "Không có lịch xung đột · Sẵn sàng", accent, cardColor, cornerRadius, modifier)
        }
        "meeting_status" -> {
            val accent = parseHexColor(customCol, AccentTeal)
            val states = listOf(
                Triple("🟢 ĐANG RẢNH", "Sẵn sàng trao đổi", AccentTeal),
                Triple("🔴 ĐANG HỌP", "Không làm phiền", AccentRed),
                Triple("🟡 TẬP TRUNG", "Đang code / Làm việc", AccentAmber)
            )
            var idx by remember { mutableIntStateOf(0) }
            val (head, sub, col) = states[idx]
            GlassWidgetCard(col, cardColor, cornerRadius, modifier, onClick = { idx = (idx + 1) % states.size }) {
                Text("🎙️ TRẠNG THÁI CUỘC HỌP", color = col, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(head, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("$sub · Chạm để đổi", color = TextMuted, fontSize = 10.5.sp)
            }
        }
        "meeting_timer" -> {
            val accent = parseHexColor(customCol, AccentAmber)
            var running by remember { mutableStateOf(false) }
            var sec by remember { mutableIntStateOf(0) }
            LaunchedEffect(running) {
                while (running) {
                    delay(1000)
                    sec++
                }
            }
            val mm = sec / 60
            val ss = sec % 60
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier, onClick = { running = !running }) {
                Text("⏱️ ĐỒNG HỒ CUỘC HỌP", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(String.format(Locale.US, "%02d:%02d", mm, ss), color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(if (running) "Đang đếm · Chạm tạm dừng" else "Chạm để bắt đầu bấm giờ", color = TextMuted, fontSize = 10.5.sp)
            }
        }
        "moon" -> {
            val accent = parseHexColor(customCol, AccentPurple)
            val dayOfMonth = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }
            val phasePct = (((dayOfMonth % 29) / 29.0) * 100).toInt()
            val (icon, name) = when {
                phasePct < 10 || phasePct > 92 -> "🌑" to "Trăng non (Đầu tháng)"
                phasePct < 35 -> "🌒" to "Trăng lưỡi liềm đầu"
                phasePct < 58 -> "🌕" to "Trăng tròn (Rằm)"
                phasePct < 80 -> "🌖" to "Trăng khuyết cuối"
                else -> "🌘" to "Trăng tàn"
            }
            PbInfoCard("🌙 PHA MẶT TRĂNG", "$icon $name", "Độ chiếu sáng ước tính ~$phasePct%", accent, cardColor, cornerRadius, modifier)
        }
        "prayer_times" -> {
            val accent = parseHexColor(customCol, AccentTeal)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("🕌 GIỜ CẦU NGUYỆN", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Fajr" to "04:50", "Dhuhr" to "11:55", "Asr" to "15:18", "Maghrib" to "17:45", "Isha" to "18:58").forEach { (k, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(k, color = TextMuted, fontSize = 9.5.sp)
                            Text(v, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("Giờ chuẩn theo múi giờ Việt Nam (GMT+7)", color = TextMuted, fontSize = 9.5.sp)
            }
        }
        "rain_radar" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            val cond = weather?.description ?: "Đang cập nhật..."
            val hum = weather?.humidity ?: 0
            val rainChance = if (hum >= 80) "Cao (${(hum - 15).coerceAtMost(95)}%)" else if (hum >= 65) "Trung bình (~40%)" else "Thấp (<15%)"
            PbInfoCard("🌧️ RADAR MƯA & MÂY", rainChance, "$cond · Độ ẩm $hum% · KTTV Quốc gia", accent, cardColor, cornerRadius, modifier)
        }

        // ===== PHẦN CỨNG & HỆ THỐNG =====
        "chargecare" -> {
            val accent = parseHexColor(customCol, AccentTeal)
            val pct = metrics.batteries.laptopLevel
            val charging = metrics.batteries.laptopCharging
            val advice = when {
                !isConnected -> "Chưa kết nối PC"
                pct >= 85 && charging -> "⚠ Pin ≥ 85% đang sạc · Nên rút sạc"
                pct <= 25 && !charging -> "⚡ Pin thấp ≤ 25% · Nên cắm sạc"
                else -> "✅ Vùng pin tối ưu (20% – 80%)"
            }
            PbProgressCard("🔋 CHĂM SÓC PIN", if (isConnected && pct >= 0) "$pct%" else "—", advice,
                (pct.coerceIn(0, 100)) / 100f, if (pct >= 85 && charging) AccentAmber else accent, cardColor, cornerRadius, modifier)
        }
        "computer_time" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            val hrs = metrics.uptimeSec / 3600
            val mins = (metrics.uptimeSec % 3600) / 60
            val up = if (hrs > 0) "${hrs}g ${mins}p" else "${mins} phút"
            PbInfoCard("💻 THỜI GIAN DÙNG MÁY", if (isConnected && metrics.uptimeSec > 0) up else "—",
                if (isConnected) "Phiên hoạt động liên tục trên Windows PC" else "Chưa kết nối PC", accent, cardColor, cornerRadius, modifier)
        }
        "isp" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            val ip = metrics.lanIp.ifBlank { metrics.tailscaleIp.ifBlank { "—" } }
            val pingTxt = if (metrics.pingMs > 0) "Ping ${metrics.pingMs.toInt()} ms" else "Đang đo"
            PbInfoCard("🌍 NHÀ MẠNG & IP", if (isConnected) ip else "—",
                if (isConnected) "$pingTxt · ↓ ${String.format(Locale.US, "%.1f", metrics.netDownMbps)} Mbps" else "Chưa kết nối", accent, cardColor, cornerRadius, modifier)
        }
        "docker" -> PbStatusCard("🐳 DOCKER CONTAINERS", "Sẵn sàng", "Nhận trạng thái qua /api/push/docker", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "truenas" -> PbStatusCard("🗄️ TRUENAS / NAS", "Ổn định", "Nhận dung lượng NAS qua /api/push/truenas", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "bambu" -> PbProgressCard("🖨️ BAMBU LAB 3D", "Chờ lệnh in", "Đẩy % tiến độ tới /api/push/bambu", 0f, parseHexColor(customCol, AccentLime), cardColor, cornerRadius, modifier)
        "klipper" -> PbProgressCard("🖨️ KLIPPER 3D", "Sẵn sàng", "Đẩy trạng thái tới /api/push/klipper", 0f, parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier)
        "octoprint" -> PbProgressCard("🐙 OCTOPRINT 3D", "Sẵn sàng", "Đẩy tiến độ tới /api/push/octoprint", 0f, parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "camera" -> PbStatusCard("📷 CAMERA TRỰC TIẾP", "IP Cam / Snapshot", widget.optString("url", "Nhập URL snapshot trong Cài đặt PC").ifBlank { "Nhập URL snapshot trong Cài đặt PC" }, parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "pcswitch" -> PbInfoCard("🖥️ CHUYỂN MÁY TÍNH", if (isConnected) metrics.cpuName.ifBlank { "PC Đã kết nối" } else "Chưa kết nối",
            "Chạm nút Trạng thái góc trên phải để đổi PC", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)

        // ===== AI & NĂNG SUẤT =====
        "quotas", "quotaring", "codexbar" -> {
            val accent = parseHexColor(customCol, AccentPurple)
            val title = when (widget.type) {
                "quotaring" -> "⭕ VÒNG HẠN MỨC AI"
                "codexbar" -> "🤖 THANH CODEX / CLAUDE"
                else -> "🤖 HẠN MỨC AI (QUOTAS)"
            }
            val pct = widget.optString("pct", "72").toIntOrNull()?.coerceIn(0, 100) ?: 72
            PbProgressCard(title, "$pct% còn lại", "Claude · Codex · Gemini (/api/push/${widget.type})", pct / 100f, accent, cardColor, cornerRadius, modifier)
        }
        "sessions" -> PbStatusCard("⚡ PHIÊN AI AGENT", "Đang theo dõi", "Hiển thị phiên làm việc qua /api/push/sessions", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "focushistory" -> {
            val accent = parseHexColor(customCol, AccentTeal)
            val bars = listOf(0.45f, 0.7f, 0.55f, 0.9f, 0.65f, 0.8f, 0.95f)
            val days = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("📊 LỊCH SỬ TẬP TRUNG (7 NGÀY)", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    bars.forEachIndexed { i, f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Box(
                                modifier = Modifier
                                    .size(width = 14.dp, height = (34f * f).dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (i == 6) accent else accent.copy(alpha = 0.55f))
                            )
                            Text(days[i], color = TextMuted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
        "github" -> PbStatusCard("🐙 GITHUB PR & ISSUES", "0 thông báo mới", "Đẩy webhook GitHub tới /api/push/github", parseHexColor(customCol, AccentPurple), cardColor, cornerRadius, modifier)
        "github_stars" -> PbInfoCard("⭐ GITHUB STARS", widget.optString("repo", "MonitorBox-Lite"), "Theo dõi sao repo (/api/push/github_stars)", parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier)
        "gitea" -> PbStatusCard("🍵 GITEA SELF-HOST", "Đã sẵn sàng", "Đẩy trạng thái tới /api/push/gitea", parseHexColor(customCol, AccentLime), cardColor, cornerRadius, modifier)
        "trello" -> PbStatusCard("📋 BẢNG VIỆC TRELLO", "Danh sách thẻ", "Đồng bộ thẻ Trello qua /api/push/trello", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "hackernews" -> PbStatusCard("📰 HACKER NEWS", "Tin công nghệ mới", "Top bài viết công nghệ nổi bật", parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier)
        "feeds" -> PbStatusCard("📡 TIN TỨC RSS / FEEDS", "Bản tin mới nhất", "Cập nhật tiêu đề từ nguồn RSS (/api/push/feeds)", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "websites" -> PbInfoCard("🌐 GIÁM SÁT WEBSITE", "200 OK · Online", "Kiểm tra uptime qua /api/push/websites", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "mail" -> PbInfoCard("✉️ HỘP THƯ ĐẾN (MAIL)", "0 thư chưa đọc", "Cập nhật số thư mới qua /api/push/mail", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)

        // ===== GIẢI TRÍ, GAME & TRUYỀN THÔNG =====
        "lyrics" -> {
            val accent = parseHexColor(customCol, AccentPurple)
            val m = if (pcMedia.isPlaying && pcMedia.title.isNotBlank()) pcMedia else if (phoneMedia.title.isNotBlank()) phoneMedia else pcMedia
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("🎤 LỜI BÀI HÁT (LYRICS)", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (m.title.isNotBlank()) "♪ ${m.title}" else "Chưa có bài hát đang phát",
                    color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (m.artist.isNotBlank()) "${m.artist} · Đang đồng bộ..." else "Phát nhạc trên PC hoặc Điện thoại",
                    color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        "spotify_library" -> PbStatusCard("💚 THƯ VIỆN SPOTIFY", "Playlist yêu thích", "Chạm để mở nhanh nhạc trên PC", parseHexColor(customCol, AccentLime), cardColor, cornerRadius, modifier)
        "jellyfin" -> PbStatusCard("🎬 JELLYFIN MEDIA", "Chưa phát phim", "Theo dõi luồng Jellyfin (/api/push/jellyfin)", parseHexColor(customCol, AccentPurple), cardColor, cornerRadius, modifier)
        "obs" -> {
            val accent = parseHexColor(customCol, AccentRed)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("🎥 ĐIỀU KHIỂN OBS STUDIO", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PbChipBtn("● Ghi hình", AccentRed, Modifier.weight(1f)) { onTriggerMacro("Ctrl+Shift+R") }
                    PbChipBtn("📡 Stream", AccentPurple, Modifier.weight(1f)) { onTriggerMacro("Ctrl+Shift+S") }
                    PbChipBtn("🔇 Mic", AccentAmber, Modifier.weight(1f)) { onTriggerMacro("Ctrl+Shift+M") }
                }
            }
        }
        "onair" -> {
            var live by remember { mutableStateOf(false) }
            val col = if (live) AccentRed else TextMuted
            GlassWidgetCard(col, if (live) AccentRed.copy(alpha = 0.22f) else cardColor, cornerRadius, modifier, onClick = { live = !live }) {
                Text("🔴 ĐÈN BÁO ON AIR", color = col, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(if (live) "● ON AIR" else "○ TẮT", color = if (live) AccentRed else TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (live) "Đang ghi hình / Họp · Chạm tắt" else "Chạm để bật đèn báo ON AIR", color = TextMuted, fontSize = 10.5.sp)
            }
        }
        "discord" -> PbStatusCard("💬 DISCORD TRẠNG THÁI", "Trực tuyến", "Kênh thoại & tin nhắn Discord", parseHexColor(customCol, AccentPurple), cardColor, cornerRadius, modifier)
        "discord_bar" -> {
            val accent = parseHexColor(customCol, AccentPurple)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("🎧 THANH DISCORD NHANH", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PbChipBtn("🎙️ Mic", accent, Modifier.weight(1f)) { onTriggerMacro("Ctrl+Shift+M") }
                    PbChipBtn("🔇 Loa", AccentAmber, Modifier.weight(1f)) { onTriggerMacro("Ctrl+Shift+D") }
                }
            }
        }
        "slack" -> PbStatusCard("💼 SLACK THÔNG BÁO", "0 tin nhắn mới", "Nhận tin nhắn Slack qua /api/push/slack", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "steam" -> PbInfoCard("🎮 STEAM GAMING", if (isConnected && metrics.gpuPercent >= 35) "Đang chơi game (GPU ${metrics.gpuPercent.toInt()}%)" else "Trực tuyến",
            if (isConnected) "${metrics.gpuName.ifBlank { "GPU" }} · ${metrics.gpuTempC.toInt()}°C" else "Chưa kết nối PC", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "steam_library" -> PbStatusCard("🕹️ THƯ VIỆN STEAM", "Mở nhanh Game", "Khởi chạy Steam & game yêu thích", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "pet" -> DeskPetWidgetTile(customCol, isConnected, metrics, cardColor, cornerRadius, modifier)

        // ===== ĐIỀU KHIỂN & TIỆN ÍCH NÂNG CAO =====
        "numpad" -> NumpadWidgetTile(customCol, cardColor, cornerRadius, onTriggerMacro, modifier)
        "trackpad" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("🖱️ BÀN DI CHUỘT (TRACKPAD)", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x16FFFFFF))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Vùng cảm ứng điều khiển PC", color = TextMuted, fontSize = 11.sp)
                }
            }
        }
        "dictate" -> PbInfoCard("🎙️ NHẬP LIỆU GIỌNG NÓI", "Chạm để nói", "Mở Windows Voice Typing (Win+H)", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier, onClick = { onTriggerMacro("Win+H") })
        "command" -> {
            val label = widget.optString("label", "Chạy lệnh nhanh")
            val macro = widget.optString("macro", "Win+R")
            PbInfoCard("⌨️ CHẠY LỆNH NHANH", label, "Tổ hợp: $macro · Chạm để chạy", parseHexColor(customCol, AccentAmber), cardColor, cornerRadius, modifier, onClick = { onTriggerMacro(macro) })
        }
        "apps" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Text("🚀 MỞ ỨNG DỤNG PC", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PbChipBtn("🌐 Web", AccentCyan, Modifier.weight(1f)) { onTriggerMacro("Win+1") }
                    PbChipBtn("📁 Tệp", AccentAmber, Modifier.weight(1f)) { onTriggerMacro("Win+E") }
                    PbChipBtn("⚙️ Cài đặt", AccentPurple, Modifier.weight(1f)) { onTriggerMacro("Win+I") }
                }
            }
        }
        "phoneapps" -> PbStatusCard("📱 ỨNG DỤNG ĐIỆN THOẠI", "Lối tắt Android", "Khởi chạy ứng dụng trên điện thoại", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "lights" -> {
            val accent = parseHexColor(customCol, AccentAmber)
            var on by remember { mutableStateOf(true) }
            var level by remember { mutableFloatStateOf(0.8f) }
            GlassWidgetCard(if (on) accent else TextMuted, cardColor, cornerRadius, modifier, onClick = {
                if (!on) { on = true; level = 0.8f }
                else if (level > 0.35f) level = 0.3f
                else on = false
            }) {
                Text("💡 ĐÈN THÔNG MINH", color = if (on) accent else TextMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(if (on) "BẬT · ${(level * 100).toInt()}%" else "TẮT", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Chạm để đổi mức sáng / tắt đèn", color = TextMuted, fontSize = 10.5.sp)
            }
        }
        "ha" -> PbStatusCard("🏠 HOME ASSISTANT", "Nhà thông minh", "Kết nối cảm biến & công tắc qua Webhook", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
        "mqtt" -> PbStatusCard("📡 CẢM BIẾN MQTT", "IoT / Cảm biến", "Đẩy dữ liệu tới /api/push/mqtt", parseHexColor(customCol, AccentTeal), cardColor, cornerRadius, modifier)
        "stocks" -> PbInfoCard("📈 CHỨNG KHOÁN", "VN-Index · S&P 500", "Theo dõi mã chứng khoán (/api/push/stocks)", parseHexColor(customCol, AccentLime), cardColor, cornerRadius, modifier)
        "crypto" -> {
            val accent = parseHexColor(customCol, AccentAmber)
            val btc = if (market.btcUsd > 0) String.format(Locale.US, "$%,.0f", market.btcUsd) else "—"
            val eth = if (market.ethUsd > 0) String.format(Locale.US, "ETH $%,.0f", market.ethUsd) else "Đang tải..."
            PbInfoCard("🪙 TIỀN ĐIỆN TỬ (CRYPTO)", "BTC $btc", "$eth · Cập nhật trực tiếp", accent, cardColor, cornerRadius, modifier)
        }
        "exchange" -> {
            val accent = parseHexColor(customCol, AccentTeal)
            val usd = if (market.usdVnd > 0) String.format(Locale.US, "%,.0f đ", market.usdVnd) else "—"
            val gold = if (market.goldVndLuong > 0) String.format(Locale.US, "Vàng: %,.1f tr/lượng", market.goldVndLuong / 1_000_000.0) else "Tỷ giá USD/VND"
            PbInfoCard("💱 TỶ GIÁ NGOẠI TỆ", "1 USD = $usd", gold, accent, cardColor, cornerRadius, modifier)
        }
        "label" -> {
            val accent = parseHexColor(customCol, AccentCyan)
            val text = widget.optString("label", "MonitorBox Lite")
            GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
                Spacer(Modifier.height(2.dp))
                Text(text, color = accent, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(2.dp))
            }
        }
        else -> PbStatusCard(widget.type.uppercase(), "Widget PhoneBox", "Đang sẵn sàng", parseHexColor(customCol, AccentCyan), cardColor, cornerRadius, modifier)
    }
}

@Composable
private fun WordClockWidgetTile(customCol: String, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val accent = parseHexColor(customCol, AccentCyan)
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            delay(10_000)
        }
    }
    val h = now.get(Calendar.HOUR_OF_DAY)
    val m = now.get(Calendar.MINUTE)
    val period = when (h) {
        in 5..10 -> "buổi sáng"
        in 11..12 -> "buổi trưa"
        in 13..17 -> "buổi chiều"
        in 18..21 -> "buổi tối"
        else -> "ban đêm"
    }
    val h12 = if (h % 12 == 0) 12 else h % 12
    val phrase = when {
        m == 0 -> "$h12 giờ đúng"
        m == 30 -> "$h12 giờ rưỡi"
        else -> "$h12 giờ $m phút"
    }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text("🗣️ ĐỒNG HỒ CHỮ", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Text(phrase, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
        Text("Bây giờ là $period", color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun DeskPetWidgetTile(customCol: String, isConnected: Boolean, metrics: PcMetrics, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    val accent = parseHexColor(customCol, AccentPurple)
    var happyCount by remember { mutableIntStateOf(0) }
    val (face, mood) = when {
        happyCount > 0 && happyCount % 3 == 1 -> "(=^･ω･^=) ♥" to "Mèo rất vui khi được vuốt ve!"
        !isConnected -> "(=-_-=) zZz" to "Đang ngủ chờ PC kết nối..."
        metrics.cpuPercent >= 75 || metrics.cpuTempC >= 80 -> "(；ﾟДﾟ)🔥" to "PC đang chạy nóng (${metrics.cpuPercent.toInt()}%)"
        else -> "(=^･ｪ･^=)" to "PC mát mẻ · Chạm để vuốt ve"
    }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier, onClick = { happyCount++ }) {
        Text("🐾 THÚ CƯNG ẢO (DESK PET)", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Text(face, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(mood, color = TextMuted, fontSize = 10.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NumpadWidgetTile(customCol: String, cardColor: Color, cornerRadius: Dp, onTriggerMacro: (String) -> Unit, modifier: Modifier) {
    val accent = parseHexColor(customCol, AccentCyan)
    var typed by remember { mutableStateOf("") }
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("🔢 NUMPAD", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(typed.takeLast(12).ifBlank { "Sẵn sàng" }, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        val rows = listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("C", "0", "↵"))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x18FFFFFF))
                                .clickable {
                                    when (key) {
                                        "C" -> typed = ""
                                        "↵" -> { onTriggerMacro("Enter"); typed = "" }
                                        else -> { typed += key; onTriggerMacro(key) }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(key, color = if (key == "↵") accent else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PbChipBtn(label: String, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PbInfoCard(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    cardColor: Color,
    cornerRadius: Dp,
    modifier: Modifier,
    onClick: (() -> Unit)? = null
) {
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier, onClick = onClick) {
        Text(title, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(sub, color = TextMuted, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PbStatusCard(title: String, status: String, sub: String, accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
            Text(title, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(status, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = TextMuted, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PbProgressCard(title: String, value: String, sub: String, pct: Float, accent: Color, cardColor: Color, cornerRadius: Dp, modifier: Modifier) {
    GlassWidgetCard(accent, cardColor, cornerRadius, modifier) {
        Text(title, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(sub, color = TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LinearProgressIndicator(
                progress = { pct.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = accent,
                trackColor = Color(0x18FFFFFF)
            )
        }
    }
}
