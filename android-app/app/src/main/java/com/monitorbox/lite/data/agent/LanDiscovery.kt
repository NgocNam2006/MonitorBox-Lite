package com.monitorbox.lite.data.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DiscoveredPc(
    val hostname: String,
    val primaryUrl: String,
    val allUrls: List<String>,
    val pairReady: Boolean,
    val version: String,
    val machineId: String = ""
)

data class ClaimedPair(
    val hostname: String,
    val token: String,
    val urls: List<String>,
    val machineId: String = ""
)

object LanDiscovery {
    private val probeHttp = OkHttpClient.Builder()
        .connectTimeout(480, TimeUnit.MILLISECONDS)
        .readTimeout(700, TimeUnit.MILLISECONDS)
        .build()

    private val claimHttp = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    /**
     * Scans the current Wi-Fi network for running MonitorBox Lite Windows Agents using BOTH:
     * 1. Fast UDP broadcast on port 53535 (<50ms when router allows broadcast)
     * 2. Parallel /24 HTTP subnet sweep on port 5353 (~1.2s, works even when router blocks UDP broadcast!)
     */
    suspend fun discoverPcs(port: Int = 5353): List<DiscoveredPc> = withContext(Dispatchers.IO) {
        val found = ConcurrentHashMap<String, DiscoveredPc>()
        val localIps = findLocalPrivateIPv4s()

        coroutineScope {
            val udpJob = async {
                udpBroadcastDiscover(localIps, found)
            }
            val sweepJob = async {
                httpSubnetSweep(localIps, port, found)
            }
            awaitAll(udpJob, sweepJob)
        }

        found.values.sortedBy { it.hostname }
    }

    suspend fun claimPair(pc: DiscoveredPc): Result<ClaimedPair> = withContext(Dispatchers.IO) {
        val candidateEndpoints = (listOf(pc.primaryUrl) + pc.allUrls).distinct()
        var lastError = "Không kết nối được tới ${pc.hostname}"

        for (base in candidateEndpoints) {
            val clean = base.trim().trimEnd('/')
            val res = runCatching {
                val req = Request.Builder()
                    .url("$clean/api/pair/claim")
                    .post("{}".toRequestBody(jsonType))
                    .build()
                claimHttp.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(body) }.getOrNull()
                    if (!resp.isSuccessful || obj == null) {
                        lastError = obj?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "Lỗi ghép nối (${resp.code})"
                        return@use null
                    }
                    val token = obj.optString("token")
                    if (token.isBlank()) return@use null
                    val arr = obj.optJSONArray("urls")
                    val urls = mutableListOf(clean)
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val u = arr.optString(i).trim().trimEnd('/')
                            if (u.isNotBlank() && u !in urls) urls.add(u)
                        }
                    }
                    ClaimedPair(
                        hostname = obj.optString("hostname", pc.hostname),
                        token = token,
                        urls = urls,
                        machineId = obj.optString("machineId", pc.machineId).trim()
                    )
                }
            }.getOrNull()

            if (res != null) {
                return@withContext Result.success(res)
            }
        }
        Result.failure(Exception(lastError))
    }

    private fun udpBroadcastDiscover(localIps: List<String>, out: ConcurrentHashMap<String, DiscoveredPc>) {
        runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 350
                val payload = "MONITORBOX_DISCOVER".toByteArray(Charsets.UTF_8)

                val targets = mutableSetOf("255.255.255.255")
                for (ip in localIps) {
                    val prefix = ip.substringBeforeLast('.', "")
                    if (prefix.isNotBlank()) targets.add("$prefix.255")
                }

                for (t in targets) {
                    runCatching {
                        val addr = InetAddress.getByName(t)
                        sock.send(DatagramPacket(payload, payload.size, addr, 53535))
                    }
                }

                val deadline = System.currentTimeMillis() + 700L
                val buf = ByteArray(1024)
                while (System.currentTimeMillis() < deadline) {
                    val pkt = DatagramPacket(buf, buf.size)
                    val ok = runCatching { sock.receive(pkt); true }.getOrDefault(false)
                    if (!ok) break
                    val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val senderIp = pkt.address?.hostAddress.orEmpty()
                    parseDiscoveryJson(text, senderIp, 5353)?.let { pc ->
                        val key = pc.machineId.ifBlank { pc.primaryUrl }
                        out[key] = pc
                    }
                }
            }
        }
    }

    private suspend fun httpSubnetSweep(
        localIps: List<String>,
        port: Int,
        out: ConcurrentHashMap<String, DiscoveredPc>
    ) = coroutineScope {
        if (localIps.isEmpty()) return@coroutineScope
        val sem = Semaphore(48)
        // Scan up to 2 active local /24 subnets (e.g. Wi-Fi 192.168.0.x)
        for (myIp in localIps.take(2)) {
            val prefix = myIp.substringBeforeLast('.', "")
            if (prefix.isBlank()) continue
            val jobs = (1..254).map { host ->
                val targetIp = "$prefix.$host"
                async {
                    if (targetIp == myIp) return@async
                    sem.withPermit {
                        probeHttpEndpoint(targetIp, port)?.let { pc ->
                            val key = pc.machineId.ifBlank { pc.primaryUrl }
                            out[key] = pc
                        }
                    }
                }
            }
            jobs.awaitAll()
        }
    }

    private fun probeHttpEndpoint(ip: String, port: Int): DiscoveredPc? {
        val url = "http://$ip:$port/api/discover"
        val req = Request.Builder().url(url).get().build()
        return runCatching {
            probeHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                parseDiscoveryJson(body, ip, port)
            }
        }.getOrNull()
    }

    internal fun parseDiscoveryJson(raw: String, fallbackIp: String, fallbackPort: Int): DiscoveredPc? {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (!obj.optString("app").contains("MonitorBox", ignoreCase = true)) return null
        val host = obj.optString("hostname", fallbackIp).ifBlank { fallbackIp }
        val portStr = obj.optString("port", fallbackPort.toString()).ifBlank { fallbackPort.toString() }
        val directUrl = if (fallbackIp.isNotBlank()) "http://$fallbackIp:$portStr" else ""

        val urls = mutableListOf<String>()
        if (directUrl.isNotBlank()) urls.add(directUrl)
        val arr = obj.optJSONArray("urls")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val u = arr.optString(i).trim().trimEnd('/')
                if (u.isNotBlank() && u !in urls) urls.add(u)
            }
        }
        val primary = urls.firstOrNull() ?: return null
        return DiscoveredPc(
            hostname = host,
            primaryUrl = primary,
            allUrls = urls,
            pairReady = obj.optBoolean("pairReady", true),
            version = obj.optString("version", ""),
            machineId = obj.optString("machineId", "").trim()
        )
    }

    private fun findLocalPrivateIPv4s(): List<String> {
        val result = mutableListOf<String>()
        val ifaces = runCatching { Collections.list(NetworkInterface.getNetworkInterfaces()) }
            .getOrDefault(emptyList())
        for (nif in ifaces) {
            val okUp = runCatching { nif.isUp && !nif.isLoopback }.getOrDefault(false)
            if (!okUp) continue
            val name = nif.name.lowercase()
            // Skip cellular interfaces (rmnet/ccmni) and VPN tun when sweeping /24 Wi-Fi LAN
            if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun")) continue
            val addrs = runCatching { Collections.list(nif.inetAddresses) }.getOrDefault(emptyList())
            for (addr in addrs) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    val ip = addr.hostAddress ?: continue
                    if (ip !in result) result.add(ip)
                }
            }
        }
        return result
    }
}
