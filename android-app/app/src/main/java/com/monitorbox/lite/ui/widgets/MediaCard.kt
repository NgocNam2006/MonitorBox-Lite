package com.monitorbox.lite.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.MediaSourceMode
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary

@Composable
fun MediaCard(
    pcMedia: MediaInfo,
    phoneMedia: MediaInfo,
    sourceMode: MediaSourceMode,
    hasPhonePermission: Boolean,
    onSelectSource: (MediaSourceMode) -> Unit,
    onGrantPhonePermission: () -> Unit,
    onPlayPause: (isPhone: Boolean) -> Unit,
    onNext: (isPhone: Boolean) -> Unit,
    onPrev: (isPhone: Boolean) -> Unit,
    onVolumeDown: (isPhone: Boolean) -> Unit,
    onVolumeUp: (isPhone: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = resolveActiveMedia(pcMedia, phoneMedia, sourceMode)
    val isPhone = active.source == "phone"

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
                    text = if (isPhone) "MEDIA · ĐIỆN THOẠI" else "MEDIA · PC",
                    color = if (isPhone) AccentGreen else AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MediaSourceMode.entries.forEach { mode ->
                        val selected = mode == sourceMode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) AccentCyan.copy(alpha = 0.22f) else Color(0xFF1E293B))
                                .clickable { onSelectSource(mode) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) AccentCyan else TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (!hasPhonePermission && sourceMode != MediaSourceMode.PC) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentAmber.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Cần quyền Đọc thông báo để nhận nhạc trên điện thoại",
                        color = AccentAmber,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onGrantPhonePermission,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentAmber, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Cấp quyền", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1E293B)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = active.artwork
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (active.hasContent) active.title.ifBlank { "Đang phát" } else "Không có nhạc đang phát",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val sub = listOf(active.artist, active.appName).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(
                        text = sub.ifBlank { if (isPhone) "Mở Spotify / YouTube Music trên điện thoại" else "Phát nhạc trên Windows" },
                        color = TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaControlBtn(Icons.Default.VolumeDown, "Vol-") { onVolumeDown(isPhone) }
                MediaControlBtn(Icons.Default.SkipPrevious, "Prev") { onPrev(isPhone) }
                FilledTonalIconButton(
                    onClick = { onPlayPause(isPhone) },
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = AccentCyan,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(
                        imageVector = if (active.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause"
                    )
                }
                MediaControlBtn(Icons.Default.SkipNext, "Next") { onNext(isPhone) }
                MediaControlBtn(Icons.Default.VolumeUp, "Vol+") { onVolumeUp(isPhone) }
            }
        }
    }
}

@Composable
private fun MediaControlBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = Color(0xFF1E293B),
            contentColor = TextPrimary
        )
    ) {
        Icon(imageVector = icon, contentDescription = desc)
    }
}

fun resolveActiveMedia(
    pcMedia: MediaInfo,
    phoneMedia: MediaInfo,
    mode: MediaSourceMode
): MediaInfo = when (mode) {
    MediaSourceMode.PC -> pcMedia.copy(source = "pc")
    MediaSourceMode.PHONE -> phoneMedia.copy(source = "phone")
    MediaSourceMode.AUTO -> when {
        phoneMedia.isPlaying -> phoneMedia
        pcMedia.isPlaying -> pcMedia
        phoneMedia.hasContent -> phoneMedia
        pcMedia.hasContent -> pcMedia
        else -> phoneMedia
    }
}
