package com.monitorbox.lite.data.agent

import com.monitorbox.lite.data.model.AppearanceConfig
import com.monitorbox.lite.data.model.ConnectionStatus
import com.monitorbox.lite.data.model.DeckAction
import com.monitorbox.lite.data.model.DeviceConfig
import com.monitorbox.lite.data.model.MediaInfo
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private var baseUrl: String = ""
    private var token: String = ""
    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var shouldRun = false

    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _statusMessage = MutableStateFlow("PC chưa kết nối")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _hostname = MutableStateFlow("Windows PC")
    val hostname: StateFlow<String> = _hostname.asStateFlow()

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

    private val _pcMedia = MutableStateFlow(MediaInfo(source = "pc"))
    val pcMedia: StateFlow<MediaInfo> = _pcMedia.asStateFlow()

    private val _deckActions = MutableStateFlow<List<DeckAction>>(emptyList())
    val deckActions: StateFlow<List<DeckAction>> = _deckActions.asStateFlow()

    private val _pushes = MutableStateFlow<List<PushValue>>(emptyList())
    val pushes: StateFlow<List<PushValue>> = _pushes.asStateFlow()

    private val _notifications = MutableStateFlow<List<WebhookNotification>>(emptyList())
    val notifications: StateFlow<List<WebhookNotification>> = _notifications.asStateFlow()

    private val _activeBanner = MutableStateFlow<WebhookNotification?>(null)
    val activeBanner: StateFlow<WebhookNotification?> = _activeBanner.asStateFlow()

    fun connect(url: String, apiToken: String) {
        baseUrl = url.trim().trimEnd('/')
        token = apiToken.trim()
        shouldRun = true
        reconnectJob?.cancel()
        socket?.close(1000, "reconnect")
        socket = null

        if (baseUrl.isBlank() || token.isBlank()) {
            _status.value = ConnectionStatus.DISCONNECTED
            _statusMessage.value = "PC chưa kết nối"
            return
        }
        openWebSocket()
    }

    fun disconnect() {
        shouldRun = false
        reconnectJob?.cancel()
        socket?.close(1000, "disconnect")
        socket = null
        _status.value = ConnectionStatus.DISCONNECTED
        _statusMessage.value = "PC chưa kết nối"
    }

    fun dismissBanner() {
        _activeBanner.value = null
    }

    fun sendMediaCommand(action: String) {
        if (baseUrl.isBlank() || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("action", action).toString().toRequestBody(jsonType)
                val req = Request.Builder()
                    .url("$baseUrl/api/media/command")
                    .header("Authorization", "Bearer $token")
                    .post(body)
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    fun triggerDeckAction(id: String) {
        if (baseUrl.isBlank() || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/api/deck/trigger/$id")
                    .header("Authorization", "Bearer $token")
                    .post("{}".toRequestBody(jsonType))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    private fun openWebSocket() {
        if (!shouldRun) return
        val shortHost = baseUrl.removePrefix("http://").removePrefix("https://")
        _status.value = ConnectionStatus.CONNECTING
        _statusMessage.value = "Đang kết nối $shortHost..."

        val wsUrl = toWsUrl(baseUrl, token)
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
                    code == 401 -> "Sai Token (401) — Quét lại QR"
                    t is SocketTimeoutException -> "Timeout $shortHost (Mở Firewall 5353 trên PC)"
                    t is ConnectException -> "Từ chối kết nối $shortHost"
                    t is UnknownHostException -> "Không tìm thấy $shortHost (Kiểm tra Tailscale)"
                    else -> "Lỗi kết nối $shortHost"
                }
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (shouldRun) {
                    _status.value = ConnectionStatus.DISCONNECTED
                    _statusMessage.value = "Mất kết nối $shortHost, đang thử lại..."
                    scheduleReconnect()
                }
            }
        })
    }

    private fun scheduleReconnect() {
        if (!shouldRun) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(3500)
            if (shouldRun) openWebSocket()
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
                if (_status.value == ConnectionStatus.CONNECTED) {
                    _statusMessage.value = host
                }
                val isCust = data.optBoolean("customized", false)
                _customized.value = isCust

                val parsedPages = parsePages(data.optJSONArray("pages"))
                _pages.value = if (isCust && parsedPages.isNotEmpty()) parsedPages else listOf(minimalDefaultPage())

                _deckActions.value = parseDeckActions(data.optJSONArray("deckActions"))
                _pushes.value = parsePushes(data.optJSONArray("pushes"))
                _notifications.value = parseNotifications(data.optJSONArray("notifications"))

                data.optJSONObject("appearance")?.let { ap ->
                    _appearance.value = AppearanceConfig(
                        theme = ap.optString("theme", "oled"),
                        accentColor = ap.optString("accentColor", "#2dd4bf"),
                        cornerRadius = ap.optInt("cornerRadius", 20),
                        widgetSpacing = ap.optInt("widgetSpacing", 10),
                        bgOpacity = ap.optInt("bgOpacity", 100)
                    )
                }
                data.optJSONObject("device")?.let { dv ->
                    _deviceConfig.value = DeviceConfig(
                        nightMode = dv.optBoolean("nightMode", false),
                        nightDimPercent = dv.optInt("nightDimPercent", 55),
                        oledProtection = dv.optBoolean("oledProtection", false),
                        autoRotatePages = dv.optBoolean("autoRotatePages", false),
                        rotateEverySec = dv.optInt("rotateEverySec", 15),
                        backHomeSec = dv.optInt("backHomeSec", 0)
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
                _metrics.value = PcMetrics(
                    cpuPercent = data.optDouble("cpuPercent", 0.0),
                    ramUsedGb = data.optDouble("ramUsedGb", 0.0),
                    ramTotalGb = data.optDouble("ramTotalGb", 0.0),
                    ramPercent = data.optDouble("ramPercent", 0.0),
                    gpuPercent = data.optDouble("gpuPercent", 0.0),
                    gpuTempC = data.optDouble("gpuTempC", 0.0),
                    gpuName = data.optString("gpuName", ""),
                    diskUsedPercent = data.optDouble("diskUsedPercent", 0.0),
                    diskFreeGb = data.optDouble("diskFreeGb", 0.0),
                    netDownMbps = data.optDouble("netDownMbps", 0.0),
                    netUpMbps = data.optDouble("netUpMbps", 0.0),
                    pingMs = data.optDouble("pingMs", -1.0),
                    topProcs = procs
                )
            }
            "pc_media" -> {
                _pcMedia.value = MediaInfo(
                    title = data.optString("title", ""),
                    artist = data.optString("artist", ""),
                    appName = data.optString("appName", ""),
                    isPlaying = data.optBoolean("isPlaying", false),
                    source = "pc"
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
            "goto" -> {
                val page = data.optString("page")
                if (page.isNotBlank()) {
                    _gotoPageEvent.value = page to System.currentTimeMillis()
                }
            }
        }
    }

    companion object {
        fun toWsUrl(httpUrl: String, token: String): String {
            val clean = httpUrl.trim().trimEnd('/')
            val wsBase = when {
                clean.startsWith("https://") -> "wss://" + clean.removePrefix("https://")
                clean.startsWith("http://") -> "ws://" + clean.removePrefix("http://")
                clean.startsWith("ws://") || clean.startsWith("wss://") -> clean
                else -> "ws://$clean"
            }
            val enc = URLEncoder.encode(token, "UTF-8")
            return "$wsBase/api/ws?token=$enc"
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
