package com.monitorbox.lite

import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.monitorbox.lite.data.agent.AgentClient
import com.monitorbox.lite.data.media.PhoneMediaMonitor
import com.monitorbox.lite.data.model.ConnectionStatus
import com.monitorbox.lite.data.model.WeatherInfo
import com.monitorbox.lite.data.prefs.AppPrefs
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.dialogs.ConnectionDialog
import com.monitorbox.lite.ui.dialogs.WeatherSearchDialog
import com.monitorbox.lite.ui.theme.AccentAmber
import com.monitorbox.lite.ui.theme.AccentCyan
import com.monitorbox.lite.ui.theme.AccentGreen
import com.monitorbox.lite.ui.theme.AccentRed
import com.monitorbox.lite.ui.theme.BgDark
import com.monitorbox.lite.ui.theme.CardDark
import com.monitorbox.lite.ui.theme.MonitorBoxTheme
import com.monitorbox.lite.ui.theme.TextMuted
import com.monitorbox.lite.ui.theme.TextPrimary
import com.monitorbox.lite.ui.widgets.ControlDeckCard
import com.monitorbox.lite.ui.widgets.MediaCard
import com.monitorbox.lite.ui.widgets.NotificationOverlay
import com.monitorbox.lite.ui.widgets.PcStatsCard
import com.monitorbox.lite.ui.widgets.WeatherClockCard
import com.monitorbox.lite.ui.widgets.WebhookCard
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private lateinit var prefs: AppPrefs
    private lateinit var agentClient: AgentClient
    private val weatherRepo = WeatherRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        prefs = AppPrefs(this)
        agentClient = AgentClient(lifecycleScope)
        agentClient.connect(prefs.agentUrl, prefs.apiToken)
        PhoneMediaMonitor.attach(this)

        setContent {
            MonitorBoxTheme {
                DashboardRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-sync permission & active phone music sessions whenever user returns from Settings
        PhoneMediaMonitor.attach(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        agentClient.disconnect()
    }

    @Composable
    private fun DashboardRoot() {
        val status by agentClient.status.collectAsState()
        val statusMsg by agentClient.statusMessage.collectAsState()
        val hostname by agentClient.hostname.collectAsState()
        val metrics by agentClient.metrics.collectAsState()
        val pcMedia by agentClient.pcMedia.collectAsState()
        val deckActions by agentClient.deckActions.collectAsState()
        val pushes by agentClient.pushes.collectAsState()
        val notifications by agentClient.notifications.collectAsState()
        val activeBanner by agentClient.activeBanner.collectAsState()

        val phoneMedia by PhoneMediaMonitor.phoneMedia.collectAsState()
        val hasPhonePerm by PhoneMediaMonitor.hasPermission.collectAsState()

        var sourceMode by remember { mutableStateOf(prefs.mediaSourceMode) }
        var city by remember { mutableStateOf(prefs.weatherCity) }
        var weather by remember { mutableStateOf<WeatherInfo?>(null) }

        var showConnDialog by remember { mutableStateOf(false) }
        var showWeatherDialog by remember { mutableStateOf(false) }

        // Fetch weather immediately on city change and refresh every 15 minutes
        LaunchedEffect(city) {
            while (true) {
                weather = weatherRepo.fetchWeather(city)
                delay(15 * 60 * 1000L)
            }
        }

        val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                TopStatusBar(
                    status = status,
                    statusMessage = statusMsg,
                    onOpenSettings = { showConnDialog = true }
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WeatherClockCard(
                                city = city,
                                weather = weather,
                                onChangeCityClick = { showWeatherDialog = true }
                            )
                            PcStatsCard(hostname = hostname, metrics = metrics)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MediaCard(
                                pcMedia = pcMedia,
                                phoneMedia = phoneMedia,
                                sourceMode = sourceMode,
                                hasPhonePermission = hasPhonePerm,
                                onSelectSource = {
                                    sourceMode = it
                                    prefs.mediaSourceMode = it
                                },
                                onGrantPhonePermission = {
                                    PhoneMediaMonitor.openNotificationAccessSettings(this@MainActivity)
                                },
                                onPlayPause = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.playPause()
                                    else agentClient.sendMediaCommand("play_pause")
                                },
                                onNext = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.next()
                                    else agentClient.sendMediaCommand("next")
                                },
                                onPrev = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.previous()
                                    else agentClient.sendMediaCommand("prev")
                                },
                                onVolumeDown = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.adjustVolume(false)
                                    else agentClient.sendMediaCommand("vol_down")
                                },
                                onVolumeUp = { isPhone ->
                                    if (isPhone) PhoneMediaMonitor.adjustVolume(true)
                                    else agentClient.sendMediaCommand("vol_up")
                                }
                            )
                            ControlDeckCard(
                                actions = deckActions,
                                onTrigger = { agentClient.triggerDeckAction(it) }
                            )
                            WebhookCard(pushes = pushes, notifications = notifications)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WeatherClockCard(
                            city = city,
                            weather = weather,
                            onChangeCityClick = { showWeatherDialog = true }
                        )
                        MediaCard(
                            pcMedia = pcMedia,
                            phoneMedia = phoneMedia,
                            sourceMode = sourceMode,
                            hasPhonePermission = hasPhonePerm,
                            onSelectSource = {
                                sourceMode = it
                                prefs.mediaSourceMode = it
                            },
                            onGrantPhonePermission = {
                                PhoneMediaMonitor.openNotificationAccessSettings(this@MainActivity)
                            },
                            onPlayPause = { isPhone ->
                                if (isPhone) PhoneMediaMonitor.playPause()
                                else agentClient.sendMediaCommand("play_pause")
                            },
                            onNext = { isPhone ->
                                if (isPhone) PhoneMediaMonitor.next()
                                else agentClient.sendMediaCommand("next")
                            },
                            onPrev = { isPhone ->
                                if (isPhone) PhoneMediaMonitor.previous()
                                else agentClient.sendMediaCommand("prev")
                            },
                            onVolumeDown = { isPhone ->
                                if (isPhone) PhoneMediaMonitor.adjustVolume(false)
                                else agentClient.sendMediaCommand("vol_down")
                            },
                            onVolumeUp = { isPhone ->
                                if (isPhone) PhoneMediaMonitor.adjustVolume(true)
                                else agentClient.sendMediaCommand("vol_up")
                            }
                        )
                        PcStatsCard(hostname = hostname, metrics = metrics)
                        ControlDeckCard(
                            actions = deckActions,
                            onTrigger = { agentClient.triggerDeckAction(it) }
                        )
                        WebhookCard(pushes = pushes, notifications = notifications)
                    }
                }
            }

            activeBanner?.let { banner ->
                NotificationOverlay(
                    notification = banner,
                    onDismiss = { agentClient.dismissBanner() },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }

        if (showConnDialog) {
            ConnectionDialog(
                initialUrl = prefs.agentUrl,
                initialToken = prefs.apiToken,
                onDismiss = { showConnDialog = false },
                onSave = { url, token ->
                    prefs.agentUrl = url
                    prefs.apiToken = token
                    agentClient.connect(url, token)
                    showConnDialog = false
                }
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

@Composable
private fun TopStatusBar(
    status: ConnectionStatus,
    statusMessage: String,
    onOpenSettings: () -> Unit
) {
    val dotColor = when (status) {
        ConnectionStatus.CONNECTED -> AccentGreen
        ConnectionStatus.CONNECTING -> AccentAmber
        ConnectionStatus.ERROR -> AccentRed
        ConnectionStatus.DISCONNECTED -> TextMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardDark)
            .clickable { onOpenSettings() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "MonitorBox Lite",
                    color = AccentCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = statusMessage,
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Cấu hình Tailscale",
                tint = TextPrimary
            )
        }
    }
}
