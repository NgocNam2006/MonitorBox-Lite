package com.monitorbox.lite.data.agent

import com.monitorbox.lite.data.model.ConnectionStatus
import com.monitorbox.lite.data.model.DeckAction
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.PcMetrics
import com.monitorbox.lite.data.model.PushValue
import com.monitorbox.lite.data.model.WebhookNotification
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
import java.net.URLEncoder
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

    private val _statusMessage = MutableStateFlow("Chưa kết nối")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _hostname = MutableStateFlow("Windows PC")
    val hostname: StateFlow<String> = _hostname.asStateFlow()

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
            _statusMessage.value = "Nhập Tailscale URL và Token để kết nối"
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
        _statusMessage.value = "Đã ngắt kết nối"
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
        _status.value = ConnectionStatus.CONNECTING
        _statusMessage.value = "Đang kết nối tới $baseUrl..."

        val wsUrl = toWsUrl(baseUrl, token)
        val req = Request.Builder()
            .url(wsUrl)
            .header("Authorization", "Bearer $token")
            .build()

        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _status.value = ConnectionStatus.CONNECTED
                _statusMessage.value = "Đã kết nối Tailscale"
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleEnvelope(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code
                _status.value = ConnectionStatus.ERROR
                _statusMessage.value = when (code) {
                    401 -> "Sai API Token (401)"
                    else -> "Mất kết nối (${t.message ?: "network"}), đang thử lại..."
                }
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (shouldRun) {
                    _status.value = ConnectionStatus.DISCONNECTED
                    _statusMessage.value = "Kết nối đóng, đang thử lại..."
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
                _hostname.value = data.optString("hostname", "Windows PC")
                _deckActions.value = parseDeckActions(data.optJSONArray("deckActions"))
                _pushes.value = parsePushes(data.optJSONArray("pushes"))
                _notifications.value = parseNotifications(data.optJSONArray("notifications"))
            }
            "metrics" -> {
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
                    netUpMbps = data.optDouble("netUpMbps", 0.0)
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

        private fun parseDeckActions(arr: JSONArray?): List<DeckAction> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                DeckAction(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    icon = o.optString("icon"),
                    color = o.optString("color", "#3b82f6")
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
