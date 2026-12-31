package com.monitorbox.lite

import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.absoluteValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.monitorbox.lite.data.agent.AgentClient
import com.monitorbox.lite.data.agent.DiscoveredPc
import com.monitorbox.lite.data.agent.LanDiscovery
import com.monitorbox.lite.data.media.PhoneMediaMonitor
import com.monitorbox.lite.data.model.ConnectionStatus
import com.monitorbox.lite.data.model.PageLayout
import com.monitorbox.lite.data.model.WeatherInfo
import com.monitorbox.lite.data.ota.OtaUpdater
import com.monitorbox.lite.data.prefs.AppPrefs
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.dialogs.ConnectionDialog
import com.monitorbox.lite.ui.dialogs.OtaUpdateDialog
import com.monitorbox.lite.ui.dialogs.VersionMismatchOverlay
import com.monitorbox.lite.ui.dialogs.WeatherSearchDialog
import com.monitorbox.lite.ui.dialogs.parsePairingQrMulti
import com.monitorbox.lite.ui.extdisplay.ExtendedDisplayScreen
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentTeal
import com.monitorbox.lite.ui.theme.BgDark
import com.monitorbox.lite.ui.theme.BgSlate
import com.monitorbox.lite.ui.theme.CardBorder
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.MonitorBoxTheme
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.widgets.AppMixerWidgetTile
import com.monitorbox.lite.ui.widgets.AnalogClockWidgetTile
import com.monitorbox.lite.ui.widgets.BassVisualizerBackground
import com.monitorbox.lite.ui.widgets.BatteriesWidgetTile
import com.monitorbox.lite.ui.widgets.BigButtonWidgetTile
import com.monitorbox.lite.ui.widgets.CalendarWidgetTile
import com.monitorbox.lite.ui.widgets.ChartWidgetTile
import com.monitorbox.lite.ui.widgets.ClipboardWidgetTile
import com.monitorbox.lite.ui.widgets.ClockWidgetTile
import com.monitorbox.lite.ui.widgets.CountdownWidgetTile
import com.monitorbox.lite.ui.widgets.DisksWidgetTile
import com.monitorbox.lite.ui.widgets.ExtendedWidgetRouter
import com.monitorbox.lite.ui.widgets.Forecast5DayWidgetTile
import com.monitorbox.lite.ui.widgets.ForecastWidgetTile
import com.monitorbox.lite.ui.widgets.GamingHudWidgetTile
import com.monitorbox.lite.ui.widgets.GaugeWidgetTile
import com.monitorbox.lite.ui.widgets.LaptopBatteryWidgetTile
import com.monitorbox.lite.ui.widgets.LocalAlertGlow
import com.monitorbox.lite.ui.widgets.LocalWidgetEffects
import com.monitorbox.lite.ui.widgets.LocalWidgetPulse
import com.monitorbox.lite.ui.widgets.MacroPadWidgetTile
import com.monitorbox.lite.ui.widgets.MarketTickerWidgetTile
import com.monitorbox.lite.ui.widgets.MediaWidgetTile
import com.monitorbox.lite.ui.widgets.MemoryWidgetTile
import com.monitorbox.lite.ui.widgets.MetersWidgetTile
import com.monitorbox.lite.ui.widgets.NetInfoWidgetTile
import com.monitorbox.lite.ui.widgets.PhotoWidgetTile
import com.monitorbox.lite.ui.widgets.QuickTimerWidgetTile
import com.monitorbox.lite.ui.widgets.SlideshowWidgetTile
import com.monitorbox.lite.ui.widgets.SpectrumWidgetTile
import com.monitorbox.lite.ui.widgets.SunMoonWidgetTile
import com.monitorbox.lite.ui.widgets.TimeProgressWidgetTile
import com.monitorbox.lite.ui.widgets.WaterIntakeWidgetTile
import com.monitorbox.lite.ui.widgets.MetricWidgetTile
import com.monitorbox.lite.ui.widgets.NetworkWidgetTile
import com.monitorbox.lite.ui.widgets.NotesWidgetTile
import com.monitorbox.lite.ui.widgets.NotificationOverlay
import com.monitorbox.lite.ui.widgets.NotificationsWidgetTile
import com.monitorbox.lite.ui.widgets.PomodoroWidgetTile
import com.monitorbox.lite.ui.widgets.PowerWidgetTile
import com.monitorbox.lite.ui.widgets.PushValueWidgetTile
import com.monitorbox.lite.ui.widgets.ShortcutsWidgetTile
import com.monitorbox.lite.ui.widgets.StopwatchWidgetTile
import com.monitorbox.lite.ui.widgets.TopProcsWidgetTile
import com.monitorbox.lite.ui.widgets.VolumeWidgetTile
import com.monitorbox.lite.ui.widgets.WeatherWidgetTile
import com.monitorbox.lite.ui.widgets.WorldClockWidgetTile
import com.monitorbox.lite.ui.widgets.parseHexColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var prefs: AppPrefs
    private lateinit var agentClient: AgentClient
    private lateinit var otaUpdater: OtaUpdater
    private val weatherRepo = WeatherRepository()

    private val showConnDialogState = mutableStateOf(false)
    private val showOtaDialogState = mutableStateOf(false)
    private val savedUrlState = mutableStateOf("")
    private val savedTokenState = mutableStateOf("")
    private val discoveredPcsState = mutableStateOf<List<DiscoveredPc>>(emptyList())
    private val isScanningWifiState = mutableStateOf(false)

    // Registered at Activity level so QR scan results NEVER get dropped when returning from Camera!
    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (contents.isNullOrBlank()) {
            return@registerForActivityResult
        }
        val parsed = parsePairingQrMulti(contents)
        if (parsed != null) {
            prefs.agentUrls = parsed.urls
            prefs.apiToken = parsed.token
            prefs.machineId = parsed.machineId
            savedUrlState.value = parsed.urls.first()
            savedTokenState.value = parsed.token
            showConnDialogState.value = false
            Toast.makeText(
                this,
                "Đã nhận QR (${parsed.urls.first()}) — Đang kết nối...",
                Toast.LENGTH_LONG
            ).show()
            agentClient.connect(parsed.urls, parsed.token, parsed.machineId)
        } else {
            Toast.makeText(
                this,
                "Mã QR không hợp lệ",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun launchQrScanner() {
        val opts = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Hướng camera vào mã QR trên MonitorBox Lite (Windows)")
            setBeepEnabled(false)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(opts)
    }

    private fun triggerWifiScan() {
        if (isScanningWifiState.value) return
        lifecycleScope.launch {
            isScanningWifiState.value = true
            val found = LanDiscovery.discoverPcs(5353)
            discoveredPcsState.value = found
            isScanningWifiState.value = false
        }
    }

    private fun pairAndConnectDiscoveredPc(pc: DiscoveredPc) {
        lifecycleScope.launch {
            Toast.makeText(this@MainActivity, "Đang ghép nối với ${pc.hostname}...", Toast.LENGTH_SHORT).show()
            val res = LanDiscovery.claimPair(pc)
            res.onSuccess { claimed ->
                prefs.agentUrls = claimed.urls
                prefs.apiToken = claimed.token
                prefs.machineId = claimed.machineId
                savedUrlState.value = claimed.urls.firstOrNull().orEmpty()
                savedTokenState.value = claimed.token
                showConnDialogState.value = false
                Toast.makeText(
                    this@MainActivity,
                    "Đã ghép nối ${claimed.hostname} thành công!",
                    Toast.LENGTH_SHORT
                ).show()
                agentClient.connect(claimed.urls, claimed.token, claimed.machineId)
            }.onFailure { err ->
                Toast.makeText(
                    this@MainActivity,
                    err.message ?: "Không ghép nối được với ${pc.hostname}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableImmersiveFullscreen()

        prefs = AppPrefs(this)
        val initialUrls = prefs.agentUrls
        savedUrlState.value = initialUrls.firstOrNull().orEmpty()
        savedTokenState.value = prefs.apiToken

        agentClient = AgentClient(lifecycleScope)
        otaUpdater = OtaUpdater(this)
        lifecycleScope.launch { otaUpdater.checkForUpdate() }
        if (prefs.apiToken.isNotBlank() && initialUrls.isNotEmpty()) {
            agentClient.connect(initialUrls, prefs.apiToken, prefs.machineId)
        }
        // Automatically scan Wi-Fi LAN for running Windows Agents
        triggerWifiScan()
        PhoneMediaMonitor.attach(this)

        setContent {
            MonitorBoxTheme {
                DeskPanelRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        PhoneMediaMonitor.attach(this)
        if (agentClient.status.value != ConnectionStatus.CONNECTED) {
            triggerWifiScan()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        agentClient.disconnect()
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun readBatteryInfo(): Pair<Int, Boolean> {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1 to false
        val lvl = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return lvl to bm.isCharging
    }

    @Composable
    private fun DeskPanelRoot() {
        val status by agentClient.status.collectAsState()
        val statusMessage by agentClient.statusMessage.collectAsState()
        val hostname by agentClient.hostname.collectAsState()
        val versionMismatch by agentClient.versionMismatch.collectAsState()
        val otaState by otaUpdater.state.collectAsState()
        val pages by agentClient.pages.collectAsState()
        val appearance by agentClient.appearance.collectAsState()
        val deviceCfg by agentClient.deviceConfig.collectAsState()
        val remoteCity by agentClient.remoteCity.collectAsState()
        val speedUnit by agentClient.speedUnit.collectAsState()
        val gotoEvent by agentClient.gotoPageEvent.collectAsState()
        val metrics by agentClient.metrics.collectAsState()
        val metricsHistory by agentClient.metricsHistory.collectAsState()
        val pcMedia by agentClient.pcMedia.collectAsState()
        val audioSpectrum by agentClient.audioSpectrum.collectAsState()
        val deckActions by agentClient.deckActions.collectAsState()
        val notes by agentClient.notes.collectAsState()
        val pushes by agentClient.pushes.collectAsState()
        val notifications by agentClient.notifications.collectAsState()
        val activeBanner by agentClient.activeBanner.collectAsState()
        val clipboardText by agentClient.clipboardText.collectAsState()
        val appAudioSessions by agentClient.appAudioSessions.collectAsState()
        val market by agentClient.market.collectAsState()
        val extDisplayCfg by agentClient.extDisplay.collectAsState()
        var tempHideExtDisplay by remember(extDisplayCfg.enabled) { mutableStateOf(false) }

        val phoneMedia by PhoneMediaMonitor.phoneMedia.collectAsState()
        val hasPhonePerm by PhoneMediaMonitor.hasPermission.collectAsState()

        val isConnected = status == ConnectionStatus.CONNECTED
        val discoveredPcs by discoveredPcsState
        val isScanningWifi by isScanningWifiState

        var sourceMode by remember { mutableStateOf(prefs.mediaSourceMode) }
        var city by remember { mutableStateOf(prefs.weatherCity) }
        var weather by remember { mutableStateOf<WeatherInfo?>(null) }

        var showConnDialog by showConnDialogState
        var showOtaDialog by showOtaDialogState
        var showWeatherDialog by remember { mutableStateOf(false) }

        LaunchedEffect(remoteCity) {
            remoteCity?.let { rc ->
                if (rc.name != city.name || rc.latitude != city.latitude) {
                    city = rc
                    prefs.weatherCity = rc
                }
            }
        }

        LaunchedEffect(city) {
            while (true) {
                weather = weatherRepo.fetchWeather(city)
                delay(15 * 60 * 1000L)
            }
        }

        var shiftStep by remember { mutableIntStateOf(0) }
        LaunchedEffect(deviceCfg.oledProtection) {
            if (!deviceCfg.oledProtection) {
                shiftStep = 0
                return@LaunchedEffect
            }
            while (true) {
                delay(60_000L)
                shiftStep = (shiftStep + 1) % 4
            }
        }
        val shiftX = when (shiftStep) { 1 -> 2.dp; 3 -> (-2).dp; else -> 0.dp }
        val shiftY = when (shiftStep) { 2 -> 2.dp; 3 -> (-1).dp; else -> 0.dp }

        var phoneBattery by remember { mutableStateOf(readBatteryInfo()) }
        LaunchedEffect(Unit) {
            while (true) {
                phoneBattery = readBatteryInfo()
                delay(25_000L)
            }
        }

        val activePages: List<PageLayout> = pages.ifEmpty { listOf(com.monitorbox.lite.data.model.minimalDefaultPage()) }
        val pagerState = rememberPagerState(pageCount = { activePages.size })

        LaunchedEffect(gotoEvent) {
            val target = gotoEvent?.first ?: return@LaunchedEffect
            val idx = activePages.indexOfFirst { it.id.equals(target, true) || it.name.equals(target, true) }
            if (idx in activePages.indices) {
                pagerState.animateScrollToPage(idx)
            }
        }

        LaunchedEffect(deviceCfg.autoRotatePages, deviceCfg.rotateEverySec, activePages.size) {
            if (!deviceCfg.autoRotatePages || activePages.size <= 1) return@LaunchedEffect
            val waitMs = deviceCfg.rotateEverySec.coerceAtLeast(5) * 1000L
            while (true) {
                delay(waitMs)
                val next = (pagerState.currentPage + 1) % activePages.size
                pagerState.animateScrollToPage(next)
            }
        }

        val effectiveBgAlpha = when (appearance.theme) {
            "acrylic" -> ((appearance.bgOpacity.coerceIn(40, 100) / 100f) * 0.19f)
            "cyber" -> ((appearance.bgOpacity.coerceIn(40, 100) / 100f) * 0.13f)
            "retro" -> ((appearance.bgOpacity.coerceIn(40, 100) / 100f) * 0.10f)
            else -> if (appearance.visualizerEnabled && appearance.bgOpacity > 88) 0.085f
                else ((appearance.bgOpacity.coerceIn(40, 100) / 100f) * 0.11f)
        }
        val cardColor = when (appearance.theme) {
            "retro" -> Color(0xFF061B0D).copy(alpha = (effectiveBgAlpha * 3.5f).coerceIn(0.32f, 0.72f))
            "cyber" -> Color(0xFF100B22).copy(alpha = (effectiveBgAlpha * 3.8f).coerceIn(0.34f, 0.74f))
            else -> Color.White.copy(alpha = effectiveBgAlpha)
        }
        val rootBgColor = when (appearance.theme) {
            "slate" -> BgSlate
            "cyber" -> Color(0xFF070512)
            "acrylic" -> Color(0xFF171C28)
            "retro" -> Color(0xFF020B05)
            else -> BgDark
        }
        val cornerRadius = appearance.cornerRadius.coerceIn(10, 30).dp
        val gap = appearance.widgetSpacing.coerceIn(4, 18).dp
        val accent = parseHexColor(appearance.accentColor, AccentTeal)
        val anyMusicPlaying = pcMedia.isPlaying || phoneMedia.isPlaying

        var flashlightOn by remember { mutableStateOf(false) }
        val sharedPulse = if (appearance.widgetEffects || appearance.alertGlow) {
            val inf = rememberInfiniteTransition(label = "globalPulse")
            val p by inf.animateFloat(
                initialValue = 0.0f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
                label = "pulseVal"
            )
            p
        } else 0.0f

        CompositionLocalProvider(
            LocalWidgetEffects provides appearance.widgetEffects,
            LocalWidgetPulse provides sharedPulse,
            LocalAlertGlow provides appearance.alertGlow
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootBgColor)
        ) {
            // Optional custom fullscreen Wallpaper (Photo or Animated GIF) with dim overlay
            if (appearance.wallpaperUrl.isNotBlank()) {
                PhotoWidgetTile(
                    widget = com.monitorbox.lite.data.model.WidgetItem(
                        id = "bg-wallpaper",
                        type = "photo",
                        x = 0, y = 0, w = 12, h = 6,
                        options = mapOf("url" to appearance.wallpaperUrl, "fit" to "cover")
                    ),
                    baseUrl = agentClient.currentBaseUrl(),
                    token = agentClient.currentToken(),
                    cardColor = Color.Transparent,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (appearance.wallpaperDim.coerceIn(0, 90) / 100f)))
                )
            } else {
                // Rich theme-aware ambient radial glow
                val glow1 = when (appearance.theme) {
                    "cyber" -> Color(0xFFD946EF).copy(alpha = 0.34f)
                    "retro" -> Color(0xFF22C55E).copy(alpha = 0.24f)
                    "acrylic" -> Color(0xFF38BDF8).copy(alpha = 0.22f)
                    else -> Color(0xFF7B3B6B).copy(alpha = 0.28f)
                }
                val glow2 = when (appearance.theme) {
                    "cyber" -> Color(0xFF00F0FF).copy(alpha = 0.22f)
                    "retro" -> Color(0xFF10B981).copy(alpha = 0.16f)
                    else -> accent.copy(alpha = 0.10f)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glow1, Color.Transparent),
                            center = Offset(size.width * 0.82f, size.height * 0.28f),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glow2, Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.90f),
                            radius = size.maxDimension * 0.55f
                        )
                    )
                }
            }

            // Bass audio visualizer sits BEHIND all widgets (only animates when music is playing)
            BassVisualizerBackground(
                enabled = appearance.visualizerEnabled,
                isPlaying = anyMusicPlaying,
                spectrum = audioSpectrum,
                colorMode = appearance.visualizerColorMode,
                customColorHex = appearance.visualizerColor
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical))
                    .offset(x = shiftX, y = shiftY)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) { pageIndex ->
                val page = activePages[pageIndex]
                val pageOff = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                val transitionMod = when (appearance.pageTransition) {
                    "fade" -> Modifier.graphicsLayer { alpha = 1f - pageOff * 0.85f }
                    "zoom" -> Modifier.graphicsLayer {
                        val s = 1f - pageOff * 0.10f
                        scaleX = s
                        scaleY = s
                        alpha = 1f - pageOff * 0.45f
                    }
                    else -> Modifier
                }
                BoxWithConstraints(modifier = Modifier.fillMaxSize().then(transitionMod)) {
                    val cellW = maxWidth / 12f
                    val cellH = maxHeight / 6f

                    page.widgets.forEach { w ->
                        key(w.id) {
                        val tileMod = Modifier
                            .offset(x = cellW * w.x, y = cellH * w.y)
                            .size(width = cellW * w.w, height = cellH * w.h)
                            .padding(gap / 2f)

                        when (w.type) {
                            "clock" -> ClockWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                statusText = statusMessage,
                                hostname = hostname,
                                laptopBattery = metrics.batteries,
                                phoneBatteryLevel = phoneBattery.first,
                                phoneCharging = phoneBattery.second,
                                city = city,
                                weather = weather,
                                onChangeCityClick = { showWeatherDialog = true },
                                onStatusClick = {
                                    triggerWifiScan()
                                    showConnDialog = true
                                },
                                modifier = tileMod
                            )
                            "media" -> MediaWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                statusMessage = statusMessage,
                                discoveredPc = discoveredPcs.firstOrNull(),
                                isScanningWifi = isScanningWifi,
                                pcMedia = pcMedia,
                                phoneMedia = phoneMedia,
                                sourceMode = sourceMode,
                                hasPhonePermission = hasPhonePerm,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onSelectSource = {
                                    sourceMode = it
                                    prefs.mediaSourceMode = it
                                },
                                onGrantPhonePermission = {
                                    PhoneMediaMonitor.openNotificationAccessSettings(this@MainActivity)
                                },
                                onConnectDiscoveredPc = { pairAndConnectDiscoveredPc(it) },
                                onRescanWifi = { triggerWifiScan() },
                                onScanQrDirect = { launchQrScanner() },
                                onOpenPairDialog = {
                                    triggerWifiScan()
                                    showConnDialog = true
                                },
                                onPlayPause = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.playPause() else agentClient.sendMediaCommand("play_pause")
                                },
                                onNext = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.next() else agentClient.sendMediaCommand("next")
                                },
                                onPrev = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.previous() else agentClient.sendMediaCommand("prev")
                                },
                                onSeekBack = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.seekBy(-10_000L) else agentClient.sendMediaCommand("seek_back")
                                },
                                onSeekForward = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.seekBy(10_000L) else agentClient.sendMediaCommand("seek_fwd")
                                },
                                onSeekBack30 = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.seekBy(-30_000L) else agentClient.sendMediaCommand("seek_back_30")
                                },
                                onSeekForward30 = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.seekBy(30_000L) else agentClient.sendMediaCommand("seek_fwd_30")
                                },
                                onVolumeDown = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.adjustVolume(false) else agentClient.sendMediaCommand("vol_down")
                                },
                                onVolumeUp = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.adjustVolume(true) else agentClient.sendMediaCommand("vol_up")
                                },
                                modifier = tileMod
                            )
                            "stat" -> MetricWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                history = metricsHistory,
                                speedUnit = speedUnit,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "net_down", "net_up", "ping" -> MetricWidgetTile(
                                widget = w.copy(
                                    options = w.options + ("metric" to w.type)
                                ),
                                isConnected = isConnected,
                                metrics = metrics,
                                history = metricsHistory,
                                speedUnit = speedUnit,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "memory" -> MemoryWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "photo" -> PhotoWidgetTile(
                                widget = w,
                                baseUrl = agentClient.currentBaseUrl(),
                                token = agentClient.currentToken(),
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "weather" -> WeatherWidgetTile(
                                widget = w,
                                city = city,
                                weather = weather,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onChangeCityClick = { showWeatherDialog = true },
                                modifier = tileMod
                            )
                            "shortcuts" -> ShortcutsWidgetTile(
                                widget = w,
                                actions = deckActions,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onTrigger = { agentClient.triggerDeckAction(it) },
                                modifier = tileMod
                            )
                            "button" -> BigButtonWidgetTile(
                                widget = w,
                                actions = deckActions,
                                cornerRadius = cornerRadius,
                                onTrigger = { agentClient.triggerDeckAction(it) },
                                modifier = tileMod
                            )
                            "topprocs" -> TopProcsWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "notifications" -> NotificationsWidgetTile(
                                widget = w,
                                pushes = pushes,
                                notifications = notifications,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "push" -> PushValueWidgetTile(
                                widget = w,
                                pushes = pushes,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "batteries" -> BatteriesWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                batteries = metrics.batteries,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "laptopbat" -> LaptopBatteryWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                batteries = metrics.batteries,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "gauge" -> GaugeWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "chart" -> ChartWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                history = metricsHistory,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "meters" -> MetersWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "disks" -> DisksWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "network" -> NetworkWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                speedUnit = speedUnit,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "analog" -> AnalogClockWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "worldclock" -> WorldClockWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "calendar" -> CalendarWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "pomodoro" -> PomodoroWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "stopwatch" -> StopwatchWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "notes" -> NotesWidgetTile(
                                widget = w,
                                notes = notes,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onToggleNote = { agentClient.toggleNote(it) },
                                modifier = tileMod
                            )
                            "volume" -> VolumeWidgetTile(
                                widget = w,
                                spectrum = audioSpectrum,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onVolumeDown = { agentClient.sendMediaCommand("vol_down") },
                                onMute = { agentClient.sendMediaCommand("mute") },
                                onVolumeUp = { agentClient.sendMediaCommand("vol_up") },
                                onSetVolume = { pct -> agentClient.sendMediaCommand("set_volume", pct) },
                                modifier = tileMod
                            )
                            "power" -> PowerWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onPowerAction = { agentClient.runPowerAction(it) },
                                modifier = tileMod
                            )
                            "progress" -> TimeProgressWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "countdown" -> CountdownWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "timer" -> QuickTimerWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "water", "water-intake" -> WaterIntakeWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "forecast" -> ForecastWidgetTile(
                                widget = w,
                                city = city,
                                weather = weather,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onChangeCityClick = { showWeatherDialog = true },
                                modifier = tileMod
                            )
                            "sun" -> SunMoonWidgetTile(
                                widget = w,
                                city = city,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "spectrum" -> SpectrumWidgetTile(
                                widget = w,
                                spectrum = audioSpectrum,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "gaming_hud" -> GamingHudWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onTriggerMacro = { agentClient.triggerMacro(it) },
                                modifier = tileMod
                            )
                            "app_mixer" -> AppMixerWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                sessions = appAudioSessions,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onSetAppVolume = { pid, vol, muted -> agentClient.setAppAudioVolume(pid, vol, muted) },
                                modifier = tileMod
                            )
                            "clipboard" -> ClipboardWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                pcClipboard = clipboardText,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onPushToPc = { agentClient.pushClipboardToPc(it) },
                                modifier = tileMod
                            )
                            "macro_pad" -> MacroPadWidgetTile(
                                widget = w,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onTriggerMacro = { agentClient.triggerMacro(it) },
                                modifier = tileMod
                            )
                            "forecast_5d" -> Forecast5DayWidgetTile(
                                widget = w,
                                weather = weather,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onChangeCityClick = { showWeatherDialog = true },
                                modifier = tileMod
                            )
                            "market_ticker" -> MarketTickerWidgetTile(
                                widget = w,
                                market = market,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "net_info" -> NetInfoWidgetTile(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            "slideshow" -> SlideshowWidgetTile(
                                widget = w,
                                baseUrl = agentClient.currentBaseUrl(),
                                token = agentClient.currentToken(),
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                modifier = tileMod
                            )
                            else -> ExtendedWidgetRouter(
                                widget = w,
                                isConnected = isConnected,
                                metrics = metrics,
                                weather = weather,
                                pcMedia = pcMedia,
                                phoneMedia = phoneMedia,
                                speedUnit = speedUnit,
                                cardColor = cardColor,
                                cornerRadius = cornerRadius,
                                onPlayPause = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.playPause() else agentClient.sendMediaCommand("play_pause")
                                },
                                onNext = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.next() else agentClient.sendMediaCommand("next")
                                },
                                onPowerAction = { agentClient.runPowerAction(it) },
                                onToggleFlashlight = { flashlightOn = !flashlightOn },
                                flashlightOn = flashlightOn,
                                market = market,
                                onTriggerMacro = { agentClient.triggerMacro(it) },
                                modifier = tileMod
                            )
                        }
                        }
                    }
                }
            }

            if (flashlightOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .clickable { flashlightOn = false },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Chạm bất kỳ đâu để tắt đèn bàn", color = Color.DarkGray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            ConnectionCornerPill(
                status = status,
                statusMessage = statusMessage,
                hostname = hostname,
                onClick = {
                    triggerWifiScan()
                    showConnDialog = true
                },
                modifier = Modifier.align(Alignment.TopEnd)
            )

            if (activePages.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(activePages.size) { idx ->
                        val active = idx == pagerState.currentPage
                        if (active) {
                            Box(
                                modifier = Modifier
                                    .size(width = 22.dp, height = 8.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, AccentGreen.copy(alpha = 0.75f), CircleShape)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.65f))
                            )
                        }
                    }
                }
            }

            val isAutoNightNow = remember(deviceCfg.autoNightSchedule, deviceCfg.nightStart, deviceCfg.nightEnd, metrics.uptimeSec) {
                if (!deviceCfg.autoNightSchedule) false
                else isInNightSchedule(deviceCfg.nightStart, deviceCfg.nightEnd)
            }
            if (deviceCfg.nightMode || isAutoNightNow) {
                val dimAlpha = (deviceCfg.nightDimPercent.coerceIn(10, 85) / 100f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }

            activeBanner?.let { banner ->
                NotificationOverlay(
                    notification = banner,
                    onDismiss = { agentClient.dismissBanner() },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }

            if (extDisplayCfg.enabled && isConnected && !tempHideExtDisplay && versionMismatch == null) {
                ExtendedDisplayScreen(
                    baseUrl = agentClient.currentBaseUrl(),
                    token = agentClient.currentToken(),
                    hostname = hostname,
                    touchEnabled = extDisplayCfg.touchEnabled,
                    onSendInput = { act, nx, ny, dy -> agentClient.sendExtDisplayInput(act, nx, ny, dy) },
                    onSwitchToDashboard = { tempHideExtDisplay = true },
                    onOpenConnection = {
                        triggerWifiScan()
                        showConnDialog = true
                    }
                )
            }

            versionMismatch?.let { (pcVer, appVer) ->
                VersionMismatchOverlay(
                    pcVersion = pcVer,
                    appVersion = appVer,
                    onOpenOtaUpdate = {
                        showOtaDialog = true
                        lifecycleScope.launch { otaUpdater.checkForUpdate() }
                    },
                    onOpenConnection = {
                        showConnDialog = true
                        triggerWifiScan()
                    }
                )
            }
        }

        if (showConnDialog) {
            ConnectionDialog(
                initialUrl = savedUrlState.value,
                initialToken = savedTokenState.value,
                statusNote = statusMessage,
                discoveredPcs = discoveredPcs,
                isScanningWifi = isScanningWifi,
                otaState = otaState,
                onOpenOtaDialog = {
                    showConnDialog = false
                    showOtaDialog = true
                    lifecycleScope.launch { otaUpdater.checkForUpdate() }
                },
                onRescanWifi = { triggerWifiScan() },
                onConnectDiscoveredPc = { pairAndConnectDiscoveredPc(it) },
                onScanQrClick = { launchQrScanner() },
                onDismiss = { showConnDialog = false },
                onSave = { url, token ->
                    // Replace old URL list completely so URLs from another PC never get mixed!
                    val cleanList = listOf(url).filter { it.isNotBlank() }
                    prefs.agentUrls = cleanList
                    prefs.apiToken = token
                    prefs.machineId = ""
                    savedUrlState.value = url
                    savedTokenState.value = token
                    agentClient.connect(cleanList, token, "")
                    showConnDialog = false
                }
            )
        }

        if (showOtaDialog) {
            OtaUpdateDialog(
                otaState = otaState,
                onCheckAgain = {
                    lifecycleScope.launch { otaUpdater.checkForUpdate() }
                },
                onDownloadAndInstall = { apkUrl ->
                    lifecycleScope.launch { otaUpdater.downloadAndInstall(apkUrl) }
                },
                onDismiss = { showOtaDialog = false }
            )
        }

        if (showWeatherDialog) {
            WeatherSearchDialog(
                currentCity = city,
                weatherRepository = weatherRepo,
                onDismiss = { showWeatherDialog = false },
                onSelectCity = { selected ->
                    city = selected
                    prefs.weatherCity = selected
                    showWeatherDialog = false
                }
            )
        }
        }
    }
}

@Composable
private fun ConnectionCornerPill(
    status: ConnectionStatus,
    statusMessage: String,
    hostname: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = status == ConnectionStatus.CONNECTED
    val isConnecting = status == ConnectionStatus.CONNECTING
    val bg = when {
        isConnected -> Color(0xFF0A1B1A)
        isConnecting -> Color(0xFF241C0C)
        else -> Color(0xFF261115)
    }
    val borderCol = when {
        isConnected -> AccentTeal.copy(alpha = 0.65f)
        isConnecting -> AccentAmber.copy(alpha = 0.65f)
        else -> Color(0xFF7F2A33)
    }
    val fg = when {
        isConnected -> AccentTeal
        isConnecting -> AccentAmber
        else -> Color(0xFFF87171)
    }
    val text = when {
        isConnected -> hostname
        isConnecting -> statusMessage.ifBlank { "Đang kết nối..." }
        else -> statusMessage.ifBlank { "PC chưa kết nối" }
    }

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var lastInteractMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDimmed by remember { mutableStateOf(false) }

    LaunchedEffect(lastInteractMs, status) {
        isDimmed = false
        delay(10_000L)
        isDimmed = true
    }

    val pillAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.16f else 1.0f,
        animationSpec = tween(durationMillis = 450),
        label = "connPillAlpha"
    )
    val density = LocalDensity.current
    val padTopPx = with(density) { 10.dp.toPx() }
    val padEndPx = with(density) { 14.dp.toPx() }
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val maxDragLeftPx = with(density) { -(cfg.screenWidthDp.dp.toPx() - 180.dp.toPx()).coerceAtLeast(180f) }
    val maxDragDownPx = with(density) { (cfg.screenHeightDp.dp.toPx() - 72.dp.toPx()).coerceAtLeast(120f) }

    Row(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .padding(top = 10.dp, end = 14.dp)
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .alpha(pillAlpha)
            .clip(RoundedCornerShape(999.dp))
            .background(bg.copy(alpha = 0.92f))
            .border(1.dp, borderCol, RoundedCornerShape(999.dp))
            .pointerInput(maxDragLeftPx, maxDragDownPx) {
                detectDragGestures(
                    onDragStart = {
                        lastInteractMs = System.currentTimeMillis()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        lastInteractMs = System.currentTimeMillis()
                        offsetX = (offsetX + dragAmount.x).coerceIn(maxDragLeftPx, padEndPx * 0.5f)
                        offsetY = (offsetY + dragAmount.y).coerceIn(-padTopPx * 0.5f, maxDragDownPx)
                    }
                )
            }
            .clickable {
                lastInteractMs = System.currentTimeMillis()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = "Kéo di chuyển",
            tint = fg.copy(alpha = 0.6f),
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Icon(
            imageVector = if (isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun isInNightSchedule(startStr: String, endStr: String): Boolean {
    fun toMinutes(s: String, fallback: Int): Int {
        val p = s.trim().split(":")
        if (p.size != 2) return fallback
        val h = p[0].toIntOrNull() ?: return fallback
        val m = p[1].toIntOrNull() ?: return fallback
        return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
    }
    val startMin = toMinutes(startStr, 23 * 60)
    val endMin = toMinutes(endStr, 6 * 60 + 30)
    val cal = java.util.Calendar.getInstance()
    val nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    return if (startMin <= endMin) {
        nowMin in startMin until endMin
    } else {
        nowMin >= startMin || nowMin < endMin
    }
}
