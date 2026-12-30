package com.monitorbox.lite.data.agent

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.monitorbox.lite.BuildConfig
import com.monitorbox.lite.data.model.AppAudioSession
import com.monitorbox.lite.data.model.AppearanceConfig
import com.monitorbox.lite.data.model.AudioSpectrum
import com.monitorbox.lite.data.model.BatterySnapshot
import com.monitorbox.lite.data.model.ConnectionStatus
import com.monitorbox.lite.data.model.DeckAction
import com.monitorbox.lite.data.model.DeviceBattery
import com.monitorbox.lite.data.model.DeviceConfig
import com.monitorbox.lite.data.model.DiskInfo
import com.monitorbox.lite.data.model.ExtDisplayConfig
import com.monitorbox.lite.data.model.MarketSnapshot
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.NoteItem
import com.monitorbox.lite.data.model.PageLayout
import com.monitorbox.lite.data.model.PcMetrics
import com.monitorbox.lite.data.model.ProcInfo
import com.monitorbox.lite.data.model.PushValue
import com.monitorbox.lite.data.model.WeatherCity
import com.monitorbox.lite.data.model.WebhookNotification
import com.monitorbox.lite.data.model.WidgetItem
import com.monitorbox.lite.data.model.minimalDefaultPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class AgentClient(private val scope: CoroutineScope) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val fastProbeHttp = OkHttpClient.Builder()
        .connectTimeout(1800, TimeUnit.MILLISECONDS)
        .readTimeout(1800, TimeUnit.MILLISECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private var candidateUrls: List<String> = emptyList()
    private var activeBaseUrl: String = ""
    private var token: String = ""
    private var expectedMachineId: String = ""
    private var socket: WebSocket? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var shouldRun = false

    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _statusMessage = MutableStateFlow("PC chưa kết nối")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _hostname = MutableStateFlow("Windows PC")
    val hostname: StateFlow<String> = _hostname.asStateFlow()

    // Pair(pcVersion, appVersion) when PC and Android versions do not match; null when matched
    private val _versionMismatch = MutableStateFlow<Pair<String, String>?>(null)
    val versionMismatch: StateFlow<Pair<String, String>?> = _versionMismatch.asStateFlow()

    private val _customized = MutableStateFlow(false)
    val customized: StateFlow<Boolean> = _customized.asStateFlow()

    private val _pages = MutableStateFlow(listOf(minimalDefaultPage()))
    val pages: StateFlow<List<PageLayout>> = _pages.asStateFlow()

    private val _appearance = MutableStateFlow(AppearanceConfig())
    val appearance: StateFlow<AppearanceConfig> = _appearance.asStateFlow()

    private val _deviceConfig = MutableStateFlow(DeviceConfig())
    val deviceConfig: StateFlow<DeviceConfig> = _deviceConfig.asStateFlow()

    private val _remoteCity = MutableStateFlow<WeatherCity?>(null)
    val remoteCity: StateFlow<WeatherCity?> = _remoteCity.asStateFlow()

    private val _speedUnit = MutableStateFlow("Mbps")
    val speedUnit: StateFlow<String> = _speedUnit.asStateFlow()

    private val _gotoPageEvent = MutableStateFlow<Pair<String, Long>?>(null)
    val gotoPageEvent: StateFlow<Pair<String, Long>?> = _gotoPageEvent.asStateFlow()

    private val _metrics = MutableStateFlow(PcMetrics())
    val metrics: StateFlow<PcMetrics> = _metrics.asStateFlow()

    private val _metricsHistory = MutableStateFlow<List<PcMetrics>>(emptyList())
    val metricsHistory: StateFlow<List<PcMetrics>> = _metricsHistory.asStateFlow()

    private var cachedPcArtB64: String = ""
    private var cachedPcArtBitmap: Bitmap? = null

    private val _pcMedia = MutableStateFlow(MediaInfo(source = "pc"))
    val pcMedia: StateFlow<MediaInfo> = _pcMedia.asStateFlow()

    private val _audioSpectrum = MutableStateFlow(AudioSpectrum())
    val audioSpectrum: StateFlow<AudioSpectrum> = _audioSpectrum.asStateFlow()

    fun currentBaseUrl(): String = activeBaseUrl
    fun currentToken(): String = token

    private val _deckActions = MutableStateFlow<List<DeckAction>>(emptyList())
    val deckActions: StateFlow<List<DeckAction>> = _deckActions.asStateFlow()

    private val _notes = MutableStateFlow<List<NoteItem>>(emptyList())
    val notes: StateFlow<List<NoteItem>> = _notes.asStateFlow()

    private val _pushes = MutableStateFlow<List<PushValue>>(emptyList())
    val pushes: StateFlow<List<PushValue>> = _pushes.asStateFlow()

    private val _notifications = MutableStateFlow<List<WebhookNotification>>(emptyList())
    val notifications: StateFlow<List<WebhookNotification>> = _notifications.asStateFlow()

    private val _activeBanner = MutableStateFlow<WebhookNotification?>(null)
    val activeBanner: StateFlow<WebhookNotification?> = _activeBanner.asStateFlow()

    private val _clipboardText = MutableStateFlow("")
    val clipboardText: StateFlow<String> = _clipboardText.asStateFlow()

    private val _appAudioSessions = MutableStateFlow<List<AppAudioSession>>(emptyList())
    val appAudioSessions: StateFlow<List<AppAudioSession>> = _appAudioSessions.asStateFlow()

    private val _market = MutableStateFlow(MarketSnapshot())
    val market: StateFlow<MarketSnapshot> = _market.asStateFlow()

    private val _extDisplay = MutableStateFlow(ExtDisplayConfig())
    val extDisplay: StateFlow<ExtDisplayConfig> = _extDisplay.asStateFlow()

    fun connect(url: String, apiToken: String, machineId: String = "") {
        connect(listOf(url), apiToken, machineId)
    }

    fun connect(urls: List<String>, apiToken: String, machineId: String = "") {
        val cleaned = urls.map { normalizeHttpUrl(it) }.filter { it.isNotBlank() }.distinct()
        candidateUrls = cleaned
        activeBaseUrl = cleaned.firstOrNull().orEmpty()
        token = apiToken.trim()
        expectedMachineId = machineId.trim()
        shouldRun = true

        connectJob?.cancel()
        reconnectJob?.cancel()
        socket?.close(1000, "reconnect")
        socket = null

        if (cleaned.isEmpty() || token.isBlank()) {
            _status.value = ConnectionStatus.DISCONNECTED
            _statusMessage.value = "PC chưa kết nối"
            return
        }

        connectJob = scope.launch {
            pickAndOpenWebSocket()
        }
    }

    fun disconnect() {
        shouldRun = false
        connectJob?.cancel()
        reconnectJob?.cancel()
        socket?.close(1000, "disconnect")
        socket = null
        _versionMismatch.value = null
        _status.value = ConnectionStatus.DISCONNECTED
        _statusMessage.value = "PC chưa kết nối"
    }

    fun dismissBanner() {
        _activeBanner.value = null
    }

    fun sendMediaCommand(action: String, value: Int? = null) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val obj = JSONObject().put("action", action)
                if (value != null) obj.put("value", value)
                val body = obj.toString().toRequestBody(jsonType)
                val req = Request.Builder()
                    .url("$base/api/media/command")
                    .header("Authorization", "Bearer $token")
                    .post(body)
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun runPowerAction(action: String) {
        postSimple("/api/power/$action")
    }

    fun toggleNote(id: String) {
        // Optimistic local toggle; server broadcasts fresh snapshot afterwards
        _notes.value = _notes.value.map { if (it.id == id) it.copy(done = !it.done) else it }
        postSimple("/api/notes/toggle/$id")
    }

    private fun postSimple(path: String) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$base$path")
                    .header("Authorization", "Bearer $token")
                    .post("{}".toRequestBody(jsonType))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun triggerDeckAction(id: String) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$base/api/deck/trigger/$id")
                    .header("Authorization", "Bearer $token")
                    .post("{}".toRequestBody(jsonType))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun triggerMacro(combo: String) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank() || combo.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("combo", combo).toString().toRequestBody(jsonType)
                val req = Request.Builder()
                    .url("$base/api/macro")
                    .header("Authorization", "Bearer $token")
                    .post(body)
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun pushClipboardToPc(text: String) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank()) return
        _clipboardText.value = text
        scope.launch(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("text", text).toString().toRequestBody(jsonType)
                val req = Request.Builder()
                    .url("$base/api/clipboard")
                    .header("Authorization", "Bearer $token")
                    .post(body)
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun sendExtDisplayInput(action: String, nx: Float, ny: Float, deltaY: Int = 0) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val obj = JSONObject()
                    .put("action", action)
                    .put("nx", nx.toDouble())
                    .put("ny", ny.toDouble())
                if (deltaY != 0) obj.put("deltaY", deltaY)
                val req = Request.Builder()
                    .url("$base/api/extdisplay/input")
                    .header("Authorization", "Bearer $token")
                    .post(obj.toString().toRequestBody(jsonType))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun setAppAudioVolume(pid: Int, volume: Int, muted: Boolean? = null) {
        val base = activeBaseUrl
        if (base.isBlank() || token.isBlank() || pid <= 0) return
        _appAudioSessions.value = _appAudioSessions.value.map {
            if (it.pid == pid) it.copy(volume = volume.coerceIn(0, 100), muted = muted ?: it.muted) else it
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                val obj = JSONObject().put("pid", pid).put("volume", volume.coerceIn(0, 100))
                if (muted != null) obj.put("muted", muted)
                val req = Request.Builder()
                    .url("$base/api/audio/app-volume")
                    .header("Authorization", "Bearer $token")
                    .post(obj.toString().toRequestBody(jsonType))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    private suspend fun pickAndOpenWebSocket() {
        if (!shouldRun || candidateUrls.isEmpty()) return

        val firstLabel = candidateUrls.first().removePrefix("http://").removePrefix("https://")
        _status.value = ConnectionStatus.CONNECTING
        _statusMessage.value = "Đang kết nối $firstLabel..."

        // Race all candidate URLs (Wi-Fi LAN + Tailscale) so whichever network reaches the PC responds first!
        val chosen = if (candidateUrls.size > 1) {
            findFastestReachableUrl(candidateUrls) ?: candidateUrls.first()
        } else {
            candidateUrls.first()
        }
        activeBaseUrl = chosen
        val shortHost = chosen.removePrefix("http://").removePrefix("https://")
        _statusMessage.value = "Đang kết nối $shortHost..."

        val wsUrl = toWsUrl(chosen, token, expectedMachineId)
        val req = runCatching {
            Request.Builder()
                .url(wsUrl)
                .header("Authorization", "Bearer $token")
                .build()
        }.getOrElse {
            _status.value = ConnectionStatus.ERROR
            _statusMessage.value = "URL không hợp lệ: $shortHost"
            return
        }

        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _status.value = ConnectionStatus.CONNECTED
                _statusMessage.value = _hostname.value
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleEnvelope(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code
                _status.value = ConnectionStatus.ERROR
                _statusMessage.value = when {
                    code == 401 -> "Sai Token (401) — Hãy ghép nối lại"
                    code == 409 -> "IP này thuộc máy tính khác — Hãy ghép nối lại"
                    t is SocketTimeoutException -> "Bị chặn tới $shortHost (Bấm 'Mở Firewall' trên PC)"
                    t is ConnectException -> "Từ chối kết nối $shortHost"
                    t is UnknownHostException -> "Không thấy $shortHost"
                    else -> "Mất kết nối $shortHost"
                }
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (shouldRun) {
                    _status.value = ConnectionStatus.DISCONNECTED
                    _statusMessage.value = "Đang kết nối lại..."
                    scheduleReconnect()
                }
            }
        })
    }

    private suspend fun findFastestReachableUrl(urls: List<String>): String? = withContext(Dispatchers.IO) {
        val wantMach = expectedMachineId
        coroutineScope {
            val checks = urls.map { u ->
                async {
                    val start = System.currentTimeMillis()
                    val ok = runCatching {
                        val req = Request.Builder().url("$u/api/health").get().build()
                        fastProbeHttp.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use false
                            if (wantMach.isBlank()) return@use true
                            val body = resp.body?.string().orEmpty()
                            val remoteMach = runCatching { JSONObject(body).optString("machineId", "").trim() }.getOrDefault("")
                            remoteMach.isBlank() || remoteMach == wantMach
                        }
                    }.getOrDefault(false)
                    if (ok) u to (System.currentTimeMillis() - start) else null
                }
            }
            checks.awaitAll().filterNotNull().minByOrNull { it.second }?.first
        }
    }

    private fun scheduleReconnect() {
        if (!shouldRun) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(3500)
            if (shouldRun) pickAndOpenWebSocket()
        }
    }

    internal fun handleEnvelope(raw: String) {
        val env = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val type = env.optString("type")
        val data = env.optJSONObject("data") ?: return

        when (type) {
            "snapshot" -> {
                val host = data.optString("hostname", "Windows PC")
                _hostname.value = host

                // Strict same-version enforcement between Windows Agent and Android App
                val pcVerRaw = data.optString("version", "").trim()
                val appVerNorm = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V").trim()
                val pcVerNorm = pcVerRaw.removePrefix("v").removePrefix("V").trim()
                if (pcVerNorm.isEmpty() || pcVerNorm != appVerNorm) {
                    val pcDisplay = if (pcVerNorm.isEmpty()) "cũ (< v2.3.2)" else "v$pcVerNorm"
                    _versionMismatch.value = pcDisplay to "v$appVerNorm"
                    _statusMessage.value = "Khác phiên bản: PC $pcDisplay ≠ App v$appVerNorm"
                } else {
                    _versionMismatch.value = null
                    if (_status.value == ConnectionStatus.CONNECTED) {
                        _statusMessage.value = host
                    }
                }
                val isCust = data.optBoolean("customized", false)
                _customized.value = isCust

                val parsedPages = parsePages(data.optJSONArray("pages"))
                _pages.value = if (isCust && parsedPages.isNotEmpty()) parsedPages else listOf(minimalDefaultPage())

                _deckActions.value = parseDeckActions(data.optJSONArray("deckActions"))
                _notes.value = parseNotes(data.optJSONArray("notes"))
                _pushes.value = parsePushes(data.optJSONArray("pushes"))
                _notifications.value = parseNotifications(data.optJSONArray("notifications"))

                data.optJSONObject("appearance")?.let { ap ->
                    _appearance.value = AppearanceConfig(
                        theme = ap.optString("theme", "oled"),
                        accentColor = ap.optString("accentColor", "#2dd4bf"),
                        cornerRadius = ap.optInt("cornerRadius", 20),
                        widgetSpacing = ap.optInt("widgetSpacing", 10),
                        bgOpacity = ap.optInt("bgOpacity", 85),
                        visualizerEnabled = ap.optBoolean("visualizerEnabled", true),
                        visualizerColorMode = ap.optString("visualizerColorMode", "rgb"),
                        visualizerColor = ap.optString("visualizerColor", "#2dd4bf"),
                        widgetEffects = ap.optBoolean("widgetEffects", true),
                        wallpaperUrl = ap.optString("wallpaperUrl", ""),
                        wallpaperDim = ap.optInt("wallpaperDim", 45),
                        pageTransition = ap.optString("pageTransition", "slide"),
                        alertGlow = ap.optBoolean("alertGlow", true)
                    )
                }
                data.optJSONObject("device")?.let { dv ->
                    _deviceConfig.value = DeviceConfig(
                        nightMode = dv.optBoolean("nightMode", false),
                        autoNightSchedule = dv.optBoolean("autoNightSchedule", false),
                        nightStart = dv.optString("nightStart", "23:00"),
                        nightEnd = dv.optString("nightEnd", "06:30"),
                        nightDimPercent = dv.optInt("nightDimPercent", 55),
                        oledProtection = dv.optBoolean("oledProtection", false),
                        autoRotatePages = dv.optBoolean("autoRotatePages", false),
                        rotateEverySec = dv.optInt("rotateEverySec", 15),
                        backHomeSec = dv.optInt("backHomeSec", 0)
                    )
                }
                data.optJSONObject("extDisplay")?.let { ed ->
                    _extDisplay.value = ExtDisplayConfig(
                        enabled = ed.optBoolean("enabled", false),
                        monitorIndex = ed.optInt("monitorIndex", -1),
                        fps = ed.optInt("fps", 60),
                        quality = ed.optInt("quality", 72),
                        maxWidth = ed.optInt("maxWidth", 1280),
                        touchEnabled = ed.optBoolean("touchEnabled", true)
                    )
                }
                data.optJSONObject("ping")?.let { pg ->
                    _speedUnit.value = pg.optString("speedUnit", "Mbps")
                }
                data.optJSONObject("weather")?.let { w ->
                    val name = w.optString("cityName")
                    if (isCust && name.isNotBlank()) {
                        _remoteCity.value = WeatherCity(
                            name = name,
                            admin1 = w.optString("admin1"),
                            country = w.optString("country"),
                            latitude = w.optDouble("latitude", 21.0285),
                            longitude = w.optDouble("longitude", 105.8542)
                        )
                    }
                }
            }
            "metrics" -> {
                val procsArr = data.optJSONArray("topProcs")
                val procs = if (procsArr == null) emptyList() else (0 until procsArr.length()).mapNotNull { i ->
                    val p = procsArr.optJSONObject(i) ?: return@mapNotNull null
                    ProcInfo(
                        name = p.optString("name"),
                        cpu = p.optDouble("cpu", 0.0),
                        memMb = p.optDouble("memMb", 0.0)
                    )
                }
                val m = PcMetrics(
                    cpuName = data.optString("cpuName", ""),
                    cpuPercent = data.optDouble("cpuPercent", 0.0),
                    cpuTempC = data.optDouble("cpuTempC", 0.0),
                    cpuFreqGhz = data.optDouble("cpuFreqGhz", 0.0),
                    cpuMaxFreqGhz = data.optDouble("cpuMaxFreqGhz", 0.0),
                    ramUsedGb = data.optDouble("ramUsedGb", 0.0),
                    ramTotalGb = data.optDouble("ramTotalGb", 0.0),
                    ramPercent = data.optDouble("ramPercent", 0.0),
                    gpuPercent = data.optDouble("gpuPercent", 0.0),
                    gpuTempC = data.optDouble("gpuTempC", 0.0),
                    gpuFreqGhz = data.optDouble("gpuFreqGhz", 0.0),
                    gpuMaxFreqGhz = data.optDouble("gpuMaxFreqGhz", 0.0),
                    gpuVramUsedGb = data.optDouble("gpuVramUsedGb", 0.0),
                    gpuVramTotalGb = data.optDouble("gpuVramTotalGb", 0.0),
                    gpuVramPercent = data.optDouble("gpuVramPercent", 0.0),
                    gpuName = data.optString("gpuName", ""),
                    diskUsedPercent = data.optDouble("diskUsedPercent", 0.0),
                    diskFreeGb = data.optDouble("diskFreeGb", 0.0),
                    netDownMbps = data.optDouble("netDownMbps", 0.0),
                    netUpMbps = data.optDouble("netUpMbps", 0.0),
                    pingMs = data.optDouble("pingMs", -1.0),
                    pingGoogleMs = data.optDouble("pingGoogleMs", -1.0),
                    lanIp = data.optString("lanIp", ""),
                    tailscaleIp = data.optString("tailscaleIp", ""),
                    uptimeSec = data.optLong("uptimeSec", 0L),
                    disks = parseDisks(data.optJSONArray("disks")),
                    batteries = parseBatteries(data.optJSONObject("batteries")),
                    topProcs = procs
                )
                _metrics.value = m
                _metricsHistory.value = (_metricsHistory.value + m).takeLast(60)
            }
            "pc_media" -> {
                val artB64 = data.optString("artworkBase64", "").trim()
                val artBmp = when {
                    artB64.isEmpty() -> {
                        cachedPcArtB64 = ""
                        cachedPcArtBitmap = null
                        null
                    }
                    artB64 == cachedPcArtB64 && cachedPcArtBitmap != null -> cachedPcArtBitmap
                    else -> {
                        val decoded = runCatching {
                            val bytes = Base64.decode(artB64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }.getOrNull()
                        cachedPcArtB64 = artB64
                        cachedPcArtBitmap = decoded
                        decoded
                    }
                }
                _pcMedia.value = MediaInfo(
                    title = data.optString("title", ""),
                    artist = data.optString("artist", ""),
                    appName = data.optString("appName", ""),
                    isPlaying = data.optBoolean("isPlaying", false),
                    source = "pc",
                    artwork = artBmp,
                    volume = data.optInt("volume", -1),
                    muted = data.optBoolean("muted", false),
                    positionSec = data.optLong("positionSec", 0L),
                    durationSec = data.optLong("durationSec", 0L)
                )
            }
            "audio_spectrum" -> {
                val bandsArr = data.optJSONArray("bands")
                val bands = if (bandsArr == null) emptyList() else (0 until bandsArr.length()).map { i ->
                    bandsArr.optDouble(i, 0.0).toFloat().coerceIn(0f, 1f)
                }
                _audioSpectrum.value = AudioSpectrum(
                    bands = bands,
                    bass = data.optDouble("bass", 0.0).toFloat().coerceIn(0f, 1f),
                    peak = data.optDouble("peak", 0.0).toFloat().coerceIn(0f, 1f),
                    volume = data.optInt("volume", -1),
                    muted = data.optBoolean("muted", false),
                    deviceName = data.optString("deviceName", ""),
                    active = data.optBoolean("active", false)
                )
            }
            "notify" -> {
                val n = parseNotification(data)
                _notifications.value = (listOf(n) + _notifications.value).take(20)
                _activeBanner.value = n
            }
            "push" -> {
                val p = parsePush(data)
                val updated = _pushes.value.filterNot { it.key == p.key } + p
                _pushes.value = updated.sortedByDescending { it.updatedAt }
            }
            "clipboard" -> {
                _clipboardText.value = data.optString("text", "")
            }
            "app_volumes" -> {
                val arr = data.optJSONArray("apps")
                val list = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pid = o.optInt("pid", 0)
                    if (pid <= 0) return@mapNotNull null
                    AppAudioSession(
                        pid = pid,
                        name = o.optString("name", "App"),
                        volume = o.optInt("volume", 100),
                        muted = o.optBoolean("muted", false)
                    )
                }
                _appAudioSessions.value = list
            }
            "market" -> {
                _market.value = MarketSnapshot(
                    btcUsd = data.optDouble("btcUsd", 0.0),
                    btcChange = data.optDouble("btcChange", 0.0),
                    ethUsd = data.optDouble("ethUsd", 0.0),
                    ethChange = data.optDouble("ethChange", 0.0),
                    usdVnd = data.optDouble("usdVnd", 0.0),
                    goldUsdOz = data.optDouble("goldUsdOz", 0.0),
                    goldVndLuong = data.optDouble("goldVndLuong", 0.0),
                    updatedAt = data.optString("updatedAt", "")
                )
            }
            "goto" -> {
                val page = data.optString("page")
                if (page.isNotBlank()) {
                    _gotoPageEvent.value = page to System.currentTimeMillis()
                }
            }
        }
    }

    companion object {
        fun normalizeHttpUrl(raw: String): String {
            val s = raw.trim().trimEnd('/')
            if (s.isBlank() || s.contains("<")) return ""
            return when {
                s.startsWith("http://") || s.startsWith("https://") -> s
                s.startsWith("ws://") -> "http://" + s.removePrefix("ws://")
                s.startsWith("wss://") -> "https://" + s.removePrefix("wss://")
                else -> "http://$s"
            }
        }

        fun toWsUrl(httpUrl: String, token: String, machineId: String = ""): String {
            val clean = httpUrl.trim().trimEnd('/')
            val wsBase = when {
                clean.startsWith("https://") -> "wss://" + clean.removePrefix("https://")
                clean.startsWith("http://") -> "ws://" + clean.removePrefix("http://")
                clean.startsWith("ws://") || clean.startsWith("wss://") -> clean
                else -> "ws://$clean"
            }
            val enc = URLEncoder.encode(token, "UTF-8")
            val machPart = if (machineId.isNotBlank()) "&machineId=${URLEncoder.encode(machineId, "UTF-8")}" else ""
            return "$wsBase/api/ws?token=$enc$machPart"
        }

        internal fun parsePages(arr: JSONArray?): List<PageLayout> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val p = arr.optJSONObject(i) ?: return@mapNotNull null
                val wArr = p.optJSONArray("widgets")
                val widgets = if (wArr == null) emptyList() else (0 until wArr.length()).mapNotNull { j ->
                    val w = wArr.optJSONObject(j) ?: return@mapNotNull null
                    val optsObj = w.optJSONObject("options")
                    val opts = mutableMapOf<String, String>()
                    if (optsObj != null) {
                        val keys = optsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            opts[k] = optsObj.opt(k)?.toString() ?: ""
                        }
                    }
                    WidgetItem(
                        id = w.optString("id", "w-$j"),
                        type = w.optString("type", "stat"),
                        x = w.optInt("x", 0).coerceIn(0, 11),
                        y = w.optInt("y", 0).coerceIn(0, 5),
                        w = w.optInt("w", 3).coerceIn(1, 12),
                        h = w.optInt("h", 2).coerceIn(1, 6),
                        options = opts
                    )
                }
                PageLayout(
                    id = p.optString("id", "page-$i"),
                    name = p.optString("name", "Home"),
                    enabled = p.optBoolean("enabled", true),
                    isHome = p.optBoolean("isHome", i == 0),
                    widgets = widgets
                )
            }
        }

        internal fun parseBatteries(o: JSONObject?): BatterySnapshot {
            if (o == null) return BatterySnapshot()
            val arr = o.optJSONArray("devices")
            val devs = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                val d = arr.optJSONObject(i) ?: return@mapNotNull null
                DeviceBattery(
                    id = d.optString("id", "d$i"),
                    name = d.optString("name", "Thiết bị"),
                    level = d.optInt("level", 0).coerceIn(0, 100),
                    kind = d.optString("kind", "other"),
                    charging = d.optBoolean("charging", false)
                )
            }
            return BatterySnapshot(
                hasLaptop = o.optBoolean("hasLaptop", false),
                laptopLevel = o.optInt("laptopLevel", -1),
                laptopCharging = o.optBoolean("laptopCharging", false),
                laptopPlugged = o.optBoolean("laptopPlugged", false),
                devices = devs
            )
        }

        private fun parseDisks(arr: JSONArray?): List<DiskInfo> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val d = arr.optJSONObject(i) ?: return@mapNotNull null
                DiskInfo(
                    mount = d.optString("mount", "?"),
                    usedGb = d.optDouble("usedGb", 0.0),
                    totalGb = d.optDouble("totalGb", 0.0),
                    freeGb = d.optDouble("freeGb", 0.0),
                    usedPercent = d.optDouble("usedPercent", 0.0)
                )
            }
        }

        private fun parseNotes(arr: JSONArray?): List<NoteItem> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val n = arr.optJSONObject(i) ?: return@mapNotNull null
                NoteItem(
                    id = n.optString("id", "n$i"),
                    text = n.optString("text"),
                    done = n.optBoolean("done", false)
                )
            }
        }

        private fun parseDeckActions(arr: JSONArray?): List<DeckAction> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                DeckAction(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    icon = o.optString("icon", "⚡"),
                    color = o.optString("color", "#2dd4bf")
                )
            }
        }

        private fun parsePushes(arr: JSONArray?): List<PushValue> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let(::parsePush)
            }
        }

        private fun parsePush(o: JSONObject) = PushValue(
            key = o.optString("key"),
            label = o.optString("label", o.optString("key")),
            value = o.optString("value"),
            color = o.optString("color", "#38bdf8"),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )

        private fun parseNotifications(arr: JSONArray?): List<WebhookNotification> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let(::parseNotification)
            }
        }

        private fun parseNotification(o: JSONObject) = WebhookNotification(
            id = o.optString("id", "n-${System.currentTimeMillis()}"),
            title = o.optString("title"),
            message = o.optString("message"),
            level = o.optString("level", "info"),
            durationSec = o.optInt("durationSec", 8),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
    }
}
