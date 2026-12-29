package com.monitorbox.lite.ui.extdisplay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private val streamHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
}

@Composable
fun ExtendedDisplayScreen(
    baseUrl: String,
    token: String,
    hostname: String,
    touchEnabled: Boolean,
    onSendInput: (action: String, nx: Float, ny: Float, deltaY: Int) -> Unit,
    onSwitchToDashboard: () -> Unit,
    onOpenConnection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var frameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var streamStatus by remember { mutableStateOf("Đang kết nối luồng HDMI không dây...") }
    var liveFps by remember { mutableIntStateOf(0) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var lastHudInteract by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var hudDimmed by remember { mutableStateOf(false) }

    LaunchedEffect(lastHudInteract) {
        hudDimmed = false
        delay(4500L)
        hudDimmed = true
    }
    val hudAlpha by animateFloatAsState(
        targetValue = if (hudDimmed) 0.22f else 0.96f,
        animationSpec = tween(350),
        label = "hdmiHudAlpha"
    )

    // Continuous MJPEG reader over Wi-Fi / Tailscale
    LaunchedEffect(baseUrl, token) {
        if (baseUrl.isBlank() || token.isBlank()) {
            streamStatus = "Chưa kết nối PC"
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            var frameCount = 0
            var fpsWindowStart = System.currentTimeMillis()
            while (isActive) {
                try {
                    withContext(Dispatchers.Main) {
                        if (frameBitmap == null) streamStatus = "Đang nhận hình ảnh từ $hostname..."
                    }
                    val req = Request.Builder()
                        .url("${baseUrl.trimEnd('/')}/api/extdisplay/stream")
                        .header("Authorization", "Bearer $token")
                        .build()
                    streamHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            withContext(Dispatchers.Main) { streamStatus = "Lỗi stream HTTP ${resp.code}" }
                            delay(1500L)
                            return@use
                        }
                        val body = resp.body ?: return@use
                        val bis = BufferedInputStream(body.byteStream(), 32 * 1024)
                        while (isActive) {
                            val jpegBytes = readNextMjpegFrame(bis) ?: break
                            val bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                            if (bmp != null) {
                                frameCount++
                                val now = System.currentTimeMillis()
                                val elapsed = now - fpsWindowStart
                                val fpsNow = if (elapsed >= 1000L) {
                                    val calc = ((frameCount * 1000L) / elapsed).toInt()
                                    frameCount = 0
                                    fpsWindowStart = now
                                    calc
                                } else -1
                                withContext(Dispatchers.Main) {
                                    frameBitmap = bmp
                                    if (fpsNow >= 0) liveFps = fpsNow
                                    streamStatus = ""
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        streamStatus = "Đang kết nối lại luồng hình ảnh..."
                    }
                }
                delay(1200L)
            }
        }
    }

    // Map touch offset in Box to normalized (0..1) inside the fitted bitmap rectangle
    fun mapToNormalized(x: Float, y: Float): Pair<Float, Float> {
        val cw = containerSize.width.toFloat().coerceAtLeast(1f)
        val ch = containerSize.height.toFloat().coerceAtLeast(1f)
        val bmp = frameBitmap ?: return (x / cw).coerceIn(0f, 1f) to (y / ch).coerceIn(0f, 1f)
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = minOf(cw / bw, ch / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (cw - drawW) / 2f
        val top = (ch - drawH) / 2f
        val nx = ((x - left) / drawW).coerceIn(0f, 1f)
        val ny = ((y - top) / drawH).coerceIn(0f, 1f)
        return nx to ny
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(touchEnabled, containerSize, frameBitmap) {
                if (!touchEnabled) return@pointerInput
                detectTapGestures(
                    onTap = { off ->
                        val (nx, ny) = mapToNormalized(off.x, off.y)
                        onSendInput("tap", nx, ny, 0)
                    },
                    onDoubleTap = { off ->
                        val (nx, ny) = mapToNormalized(off.x, off.y)
                        onSendInput("double_tap", nx, ny, 0)
                    },
                    onLongPress = { off ->
                        val (nx, ny) = mapToNormalized(off.x, off.y)
                        onSendInput("right_click", nx, ny, 0)
                    }
                )
            }
            .pointerInput(touchEnabled, containerSize, frameBitmap) {
                if (!touchEnabled) return@pointerInput
                var lastMoveMs = 0L
                detectDragGestures(
                    onDragStart = { off ->
                        val (nx, ny) = mapToNormalized(off.x, off.y)
                        onSendInput("down", nx, ny, 0)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val now = System.currentTimeMillis()
                        if (now - lastMoveMs >= 12L) {
                            lastMoveMs = now
                            val (nx, ny) = mapToNormalized(change.position.x, change.position.y)
                            onSendInput("move", nx, ny, 0)
                        }
                    },
                    onDragEnd = {
                        onSendInput("up", 0.5f, 0.5f, 0)
                    },
                    onDragCancel = {
                        onSendInput("up", 0.5f, 0.5f, 0)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val bmp = frameBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Wireless HDMI Extended Display",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AccentTeal)
                Text(streamStatus.ifBlank { "Đang chờ khung hình từ PC..." }, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Floating compact HDMI HUD pill (auto-dims after 4.5s)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                .padding(top = 8.dp, end = 12.dp)
                .alpha(hudAlpha)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xD80A111A))
                .border(1.dp, AccentTeal.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                .clickable { lastHudInteract = System.currentTimeMillis() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(14.dp))
            Text(
                text = if (liveFps > 0) "HDMI · ${liveFps} FPS" else "HDMI KHÔNG DÂY",
                color = AccentTeal,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0x20FFFFFF))
                    .clickable {
                        lastHudInteract = System.currentTimeMillis()
                        onSwitchToDashboard()
                    }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Dashboard, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Widget", color = TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(AccentGreen.copy(alpha = 0.18f))
                    .clickable {
                        lastHudInteract = System.currentTimeMillis()
                        onOpenConnection()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Wifi, contentDescription = "Kết nối", tint = AccentGreen, modifier = Modifier.size(12.dp))
            }
        }
    }
}

private fun readNextMjpegFrame(bis: BufferedInputStream): ByteArray? {
    // Read headers until blank line, extracting Content-Length if present
    var contentLength = -1
    val lineBuf = ByteArrayOutputStream(128)
    while (true) {
        lineBuf.reset()
        var prev = -1
        while (true) {
            val b = bis.read()
            if (b == -1) return null
            if (b == '\n'.code) break
            if (b != '\r'.code) lineBuf.write(b)
            prev = b
        }
        val line = lineBuf.toString("UTF-8").trim()
        if (line.isEmpty()) {
            if (contentLength > 0) break
            continue
        }
        if (line.startsWith("Content-Length:", ignoreCase = true)) {
            contentLength = line.substringAfter(":").trim().toIntOrNull() ?: -1
        }
    }
    if (contentLength <= 0 || contentLength > 8 * 1024 * 1024) return null
    val data = ByteArray(contentLength)
    var offset = 0
    while (offset < contentLength) {
        val n = bis.read(data, offset, contentLength - offset)
        if (n <= 0) return null
        offset += n
    }
    return data
}
