package com.monitorbox.lite.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.PushValue
import com.monitorbox.lite.data.model.WebhookNotification
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.delay

@Composable
fun WebhookCard(
    pushes: List<PushValue>,
    notifications: List<WebhookNotification>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "WEBHOOK & THÔNG BÁO",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (pushes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pushes.take(4).forEach { p ->
                        val c = parseHexColor(p.color, AccentCyan)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = p.label, color = TextMuted, fontSize = 12.sp)
                            Text(text = p.value, color = c, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (notifications.isEmpty() && pushes.isEmpty()) {
                Text(
                    text = "Chưa có dữ liệu. Gửi POST /api/notify hoặc POST /api/push/{key} từ PC để hiển thị tại đây.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            } else {
                notifications.take(3).forEach { n ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = n.title.ifBlank { "Thông báo" },
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (n.message.isNotBlank()) {
                            Text(
                                text = n.message,
                                color = TextMuted,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationOverlay(
    notification: WebhookNotification,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(notification.id) {
        delay(notification.durationSec.coerceIn(3, 30) * 1000L)
        onDismiss()
    }

    val accent = when (notification.level.lowercase()) {
        "error" -> AccentRed
        "warn", "warning" -> AccentAmber
        else -> AccentCyan
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0F172A))
            .clickable { onDismiss() }
            .padding(18.dp)
    ) {
        Column {
            Text(
                text = notification.title.ifBlank { "THÔNG BÁO MỚI" },
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            if (notification.message.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = notification.message, color = TextPrimary, fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = "Chạm để đóng", color = TextMuted, fontSize = 11.sp)
        }
    }
}
