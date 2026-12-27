package com.monitorbox.lite.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.PcMetrics
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import java.util.Locale

@Composable
fun PcStatsCard(
    hostname: String,
    metrics: PcMetrics,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GIÁM SÁT PC · $hostname",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = String.format(Locale.US, "↓ %.1f  ↑ %.1f Mbps", metrics.netDownMbps, metrics.netUpMbps),
                    color = AccentCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            MetricRow(
                label = "CPU",
                valueText = String.format(Locale.US, "%.0f%%", metrics.cpuPercent),
                progress = (metrics.cpuPercent / 100.0).toFloat(),
                color = levelColor(metrics.cpuPercent)
            )
            Spacer(modifier = Modifier.height(10.dp))

            MetricRow(
                label = "RAM",
                valueText = String.format(Locale.US, "%.1f / %.1f GB (%.0f%%)", metrics.ramUsedGb, metrics.ramTotalGb, metrics.ramPercent),
                progress = (metrics.ramPercent / 100.0).toFloat(),
                color = levelColor(metrics.ramPercent)
            )
            Spacer(modifier = Modifier.height(10.dp))

            val gpuLabel = if (metrics.gpuName.isNotBlank()) "GPU (${metrics.gpuName.take(18)})" else "GPU"
            val gpuText = if (metrics.gpuTempC > 0) {
                String.format(Locale.US, "%.0f%% · %.0f°C", metrics.gpuPercent, metrics.gpuTempC)
            } else {
                String.format(Locale.US, "%.0f%%", metrics.gpuPercent)
            }
            MetricRow(
                label = gpuLabel,
                valueText = gpuText,
                progress = (metrics.gpuPercent / 100.0).toFloat(),
                color = AccentCyan
            )
            Spacer(modifier = Modifier.height(10.dp))

            MetricRow(
                label = "Ổ CỨNG (C:)",
                valueText = String.format(Locale.US, "%.0f%% · trống %.0f GB", metrics.diskUsedPercent, metrics.diskFreeGb),
                progress = (metrics.diskUsedPercent / 100.0).toFloat(),
                color = levelColor(metrics.diskUsedPercent)
            )
        }
    }
}

@Composable
private fun MetricRow(
    label: String,
    valueText: String,
    progress: Float,
    color: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(text = valueText, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = Color(0xFF1E293B)
        )
    }
}

private fun levelColor(percent: Double): Color = when {
    percent >= 85.0 -> AccentRed
    percent >= 65.0 -> AccentAmber
    else -> AccentGreen
}
