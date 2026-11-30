package com.nexora.controller.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.nexora.controller.data.protocol.LocalNetworkGuard
import com.nexora.controller.data.protocol.MessageTypes
import com.nexora.controller.data.protocol.NexoraCrypto
import com.nexora.controller.data.protocol.NexoraCrypto.toHexString
import com.nexora.controller.data.protocol.NexoraPacketCodec
import com.nexora.controller.data.repository.PairingTrustStore
import com.nexora.controller.domain.model.ConnectionPhase
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.ControllerState
import com.nexora.controller.domain.model.DiscoveredHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

@Serializable
private data class DiscoveryOfferPayload(
    val magic: String = "",
    val version: Int = 1,
    val serverId: String = "",
    val hostName: String = "Mac Companion",
    val controlPort: Int = 47991,
    val udpPort: Int = 47992,
    val requiresPin: Boolean = true,
)

@Serializable
private data class AuthRequestFrame(
    val type: String = "AUTH",
    val authMode: String,
    val clientNonce: String,
    val deviceId: String,
    val deviceName: String,
    val proof: String,
)

@Serializable
private data class ProfileSyncFrame(
    val type: String = "PROFILE_SYNC",
    val profileId: String,
    val profileName: String,
    val preferXInput: Boolean,
    val customKeyMappings: Map<String, String>,
)

class NexoraNetworkClient(
    private val appContext: Context,
    private val trustStore: PairingTrustStore,
    private val externalScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    companion object {
        const val DISCOVERY_UDP_PORT = 47990
        const val DEFAULT_CONTROL_PORT = 47991
        const val DEFAULT_INPUT_UDP_PORT = 47992
        private const val MAX_TCP_FRAME_BYTES = 16_384
        private val DISCOVER_PROBE = "NXRD\u0001DISCOVER".toByteArray(StandardCharsets.US_ASCII)
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val discoveredHosts: StateFlow<List<DiscoveredHost>> = _discoveredHosts.asStateFlow()

    private val _connectionPhase = MutableStateFlow<ConnectionPhase>(ConnectionPhase.Disconnected)
    val connectionPhase: StateFlow<ConnectionPhase> = _connectionPhase.asStateFlow()

    private val _rumbleEvents = MutableSharedFlow<Pair<Int, Int>>(extraBufferCapacity = 16)
    val rumbleEvents: SharedFlow<Pair<Int, Int>> = _rumbleEvents.asSharedFlow()

    private val latestState = AtomicReference(ControllerState.NEUTRAL)
    private val edgeTriggerSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    private var discoveryJob: Job? = null
    private var connectionSupervisorJob: Job? = null
    private var activeTcpWriter: OutputStreamWriter? = null
    private var userRequestedDisconnect = false
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun updateControllerState(newState: ControllerState) {
        val prev = latestState.getAndSet(newState)
        if (prev.buttonsMask != newState.buttonsMask ||
            (prev.leftTrigger == 0f) != (newState.leftTrigger == 0f) ||
            (prev.rightTrigger == 0f) != (newState.rightTrigger == 0f)
        ) {
            edgeTriggerSignal.tryEmit(Unit)
        }
    }

    fun startDiscovery() {
        if (discoveryJob?.isActive == true) return
        startNsdDiscovery()
        discoveryJob = externalScope.launch {
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 450
                    val recvBuf = ByteArray(2048)

                    while (isActive) {
                        for (bcast in resolveBroadcastTargets()) {
                            runCatching {
                                sock.send(DatagramPacket(DISCOVER_PROBE, DISCOVER_PROBE.size, bcast, DISCOVERY_UDP_PORT))
                            }
                        }

                        val deadline = System.currentTimeMillis() + 1400L
                        while (System.currentTimeMillis() < deadline && isActive) {
                            val pkt = DatagramPacket(recvBuf, recvBuf.size)
                            val received = runCatching { sock.receive(pkt); true }.getOrDefault(false)
                            if (!received) break
                            val senderIp = pkt.address?.hostAddress ?: continue
                            if (!LocalNetworkGuard.isAllowedLocalHost(senderIp)) continue
                            val text = String(pkt.data, 0, pkt.length, StandardCharsets.UTF_8)
                            if (!text.startsWith("NXRO")) continue
                            runCatching {
                                val offer = json.decodeFromString<DiscoveryOfferPayload>(text.removePrefix("NXRO"))
                                upsertDiscoveredHost(
                                    DiscoveredHost(
                                        serverId = offer.serverId.ifBlank { senderIp },
                                        hostName = offer.hostName,
                                        address = senderIp,
                                        controlPort = offer.controlPort,
                                        udpPort = offer.udpPort,
                                        requiresPin = offer.requiresPin,
                                    )
                                )
                            }
                        }
                        pruneStaleHosts()
                        delay(800L)
                    }
                }
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        stopNsdDiscovery()
    }

    fun connect(
        hostAddress: String,
        controlPort: Int = DEFAULT_CONTROL_PORT,
        serverId: String? = null,
        pinCode: String? = null,
        initialProfile: ControllerProfile,
    ) {
        val cleanHost = hostAddress.trim()
        if (!LocalNetworkGuard.isAllowedLocalHost(cleanHost)) {
            _connectionPhase.value = ConnectionPhase.AuthFailed("Please enter the Wi-Fi address shown on your Mac app (for example, 192.168.1.20).")
            return
        }
        if (controlPort !in 1024..65535) {
            _connectionPhase.value = ConnectionPhase.AuthFailed("Please use port 47991 (the default connection port).")
            return
        }

        trustStore.saveManualEndpoint(cleanHost, controlPort)
        userRequestedDisconnect = false
        connectionSupervisorJob?.cancel()

        connectionSupervisorJob = externalScope.launch {
            var attempt = 1
            var pendingPin = pinCode?.trim()?.takeIf { it.isNotEmpty() }

            while (isActive && !userRequestedDisconnect) {
                if (attempt == 1) {
                    _connectionPhase.value = ConnectionPhase.Connecting(cleanHost, 1)
                } else {
                    _connectionPhase.value = ConnectionPhase.Reconnecting(cleanHost, attempt, "Recovering wireless link...")
                }

                val outcome = runSessionOnce(
                    host = cleanHost,
                    controlPort = controlPort,
                    serverId = serverId,
                    pinCode = pendingPin,
                    initialProfile = initialProfile,
                )
                // Consume explicit PIN after first attempt; subsequent auto-reconnects use saved pairToken
                pendingPin = null

                when (outcome) {
                    SessionOutcome.UserDisconnected -> break
                    is SessionOutcome.FatalAuth -> {
                        _connectionPhase.value = ConnectionPhase.AuthFailed(outcome.reason)
                        break
                    }
                    is SessionOutcome.TransientDrop -> {
                        if (userRequestedDisconnect) break
                        val backoffMs = (500L * (1 shl (attempt - 1).coerceAtMost(3))).coerceAtMost(3000L)
                        attempt++
                        delay(backoffMs)
                    }
                }
            }

            if (userRequestedDisconnect) {
                _connectionPhase.value = ConnectionPhase.Disconnected
            }
        }
    }

    fun syncProfile(profile: ControllerProfile) {
        externalScope.launch {
            val writer = synchronized(this@NexoraNetworkClient) { activeTcpWriter } ?: return@launch
            runCatching {
                val frame = json.encodeToString(
                    ProfileSyncFrame(
                        profileId = profile.id,
                        profileName = profile.name,
                        preferXInput = profile.preferXInput,
                        customKeyMappings = profile.customKeyMappings,
                    )
                )
                synchronized(this@NexoraNetworkClient) {
                    writer.write(frame)
                    writer.write("\n")
                    writer.flush()
                }
            }
        }
    }

    fun disconnect() {
        userRequestedDisconnect = true
        latestState.set(ControllerState.NEUTRAL)
        externalScope.launch {
            synchronized(this@NexoraNetworkClient) {
                runCatching {
                    activeTcpWriter?.write("{\"type\":\"BYE\"}\n")
                    activeTcpWriter?.flush()
                }
                activeTcpWriter = null
            }
            connectionSupervisorJob?.cancel()
            _connectionPhase.value = ConnectionPhase.Disconnected
        }
    }

    private sealed interface SessionOutcome {
        data object UserDisconnected : SessionOutcome
        data class FatalAuth(val reason: String) : SessionOutcome
        data class TransientDrop(val reason: String) : SessionOutcome
    }

    private suspend fun runSessionOnce(
        host: String,
        controlPort: Int,
        serverId: String?,
        pinCode: String?,
        initialProfile: ControllerProfile,
    ): SessionOutcome = withContext(Dispatchers.IO) {
        var tcpSocket: Socket? = null
        var udpSocket: DatagramSocket? = null
        var sessionId = 0
        var udpKey: ByteArray? = null
        var targetUdpPort = DEFAULT_INPUT_UDP_PORT
        val seqGen = AtomicLong(1L)

        try {
            tcpSocket = Socket()
            tcpSocket.tcpNoDelay = true
            tcpSocket.connect(InetSocketAddress(host, controlPort), 2500)
            tcpSocket.soTimeout = 4000

            val input = tcpSocket.getInputStream()
            val writer = OutputStreamWriter(tcpSocket.getOutputStream(), StandardCharsets.UTF_8)

            // 1. Read HELLO
            val helloRaw = readBoundedLine(input)
                ?: return@withContext SessionOutcome.TransientDrop("Companion closed handshake")
            val helloObj = json.parseToJsonElement(helloRaw) as? JsonObject
                ?: return@withContext SessionOutcome.TransientDrop("Malformed HELLO")
            if (helloObj["type"]?.jsonPrimitive?.content != "HELLO") {
                return@withContext SessionOutcome.TransientDrop("Unexpected greeting")
            }

            val serverName = helloObj["serverName"]?.jsonPrimitive?.content ?: host
            val resolvedServerId = helloObj["serverId"]?.jsonPrimitive?.content ?: serverId ?: host
            val serverNonce = helloObj["serverNonce"]?.jsonPrimitive?.content
                ?: return@withContext SessionOutcome.TransientDrop("Missing serverNonce")
            targetUdpPort = helloObj["udpPort"]?.jsonPrimitive?.intOrNull ?: DEFAULT_INPUT_UDP_PORT

            // 2. Authenticate via saved pairToken or user-entered 6-digit PIN
            val savedTokenHex = if (pinCode.isNullOrBlank()) {
                trustStore.getPairTokenHex(resolvedServerId, host)
            } else {
                null
            }
            val savedTokenBytes = savedTokenHex?.let { NexoraCrypto.hexToBytes(it) }

            val authMode: String
            val secretBytes: ByteArray
            if (savedTokenBytes != null && savedTokenBytes.isNotEmpty()) {
                authMode = "TOKEN"
                secretBytes = savedTokenBytes
            } else if (!pinCode.isNullOrBlank()) {
                authMode = "PIN"
                secretBytes = pinCode.toByteArray(StandardCharsets.UTF_8)
            } else {
                return@withContext SessionOutcome.FatalAuth("Enter the 6-digit PIN shown on the NEXORA app on your Mac.")
            }

            val nonceBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val clientNonce = nonceBytes.toHexString()
            val proof = NexoraCrypto.computeAuthProofHex(
                secretUtf8OrBytes = secretBytes,
                serverNonce = serverNonce,
                clientNonce = clientNonce,
                deviceId = trustStore.deviceId(),
            )

            val authReq = json.encodeToString(
                AuthRequestFrame(
                    authMode = authMode,
                    clientNonce = clientNonce,
                    deviceId = trustStore.deviceId(),
                    deviceName = trustStore.deviceName(),
                    proof = proof,
                )
            )
            writer.write(authReq)
            writer.write("\n")
            writer.flush()

            val authRespRaw = readBoundedLine(input)
                ?: return@withContext SessionOutcome.TransientDrop("No AUTH response")
            val authResp = json.parseToJsonElement(authRespRaw) as? JsonObject
                ?: return@withContext SessionOutcome.TransientDrop("Malformed AUTH response")

            when (authResp["type"]?.jsonPrimitive?.content) {
                "AUTH_OK" -> Unit
                "AUTH_ERR" -> {
                    val msg = authResp["message"]?.jsonPrimitive?.content ?: "Pairing rejected."
                    if (authMode == "TOKEN") {
                        trustStore.clearPairToken(resolvedServerId, host)
                        return@withContext SessionOutcome.FatalAuth("Saved pairing expired. Please enter the 6-digit Mac PIN.")
                    }
                    return@withContext SessionOutcome.FatalAuth(msg)
                }
                else -> return@withContext SessionOutcome.TransientDrop("Unexpected AUTH response")
            }

            sessionId = authResp["sessionId"]?.jsonPrimitive?.intOrNull
                ?: return@withContext SessionOutcome.TransientDrop("Missing sessionId")
            val pairTokenHex = authResp["pairTokenHex"]?.jsonPrimitive?.content
            val udpKeyHex = authResp["udpKeyHex"]?.jsonPrimitive?.content
                ?: return@withContext SessionOutcome.TransientDrop("Missing udpKeyHex")
            val activeInputMode = authResp["inputMode"]?.jsonPrimitive?.content ?: "XInput"

            if (!pairTokenHex.isNullOrBlank()) {
                trustStore.savePairTokenHex(resolvedServerId, host, pairTokenHex)
            }
            udpKey = NexoraCrypto.hexToBytes(udpKeyHex)
                ?: return@withContext SessionOutcome.TransientDrop("Invalid udpKeyHex")

            synchronized(this@NexoraNetworkClient) {
                activeTcpWriter = writer
            }

            // Push initial profile & custom key mappings
            val syncFrame = json.encodeToString(
                ProfileSyncFrame(
                    profileId = initialProfile.id,
                    profileName = initialProfile.name,
                    preferXInput = initialProfile.preferXInput,
                    customKeyMappings = initialProfile.customKeyMappings,
                )
            )
            synchronized(this@NexoraNetworkClient) {
                writer.write(syncFrame)
                writer.write("\n")
                writer.flush()
            }

            tcpSocket.soTimeout = 0 // Blocking read on dedicated TCP monitor coroutine
            udpSocket = DatagramSocket()
            udpSocket.trafficClass = 0x10 // IPTOS_LOWDELAY for Wi-Fi WMM voice/gaming queue
            udpSocket.soTimeout = 300
            val remoteInet = InetAddress.getByName(host)

            _connectionPhase.value = ConnectionPhase.Connected(
                serverName = serverName,
                hostAddress = host,
                sessionId = sessionId,
                rttMs = 0f,
                activeInputMode = activeInputMode,
            )

            val lastPongMs = AtomicLong(System.currentTimeMillis())
            val sessionActive = MutableStateFlow(true)

            // Coroutine 1: High-frequency UDP sender (100Hz active / 20Hz idle + immediate edge burst + 250ms PING)
            val senderJob = launch {
                val sendBuf = ByteArray(NexoraPacketCodec.PACKET_SIZE)
                val datagram = DatagramPacket(sendBuf, sendBuf.size, remoteInet, targetUdpPort)
                var lastPingSentMs = 0L
                var lastIdleSentMs = 0L

                val edgeJob = launch {
                    edgeTriggerSignal.collect {
                        if (!sessionActive.value) return@collect
                        val snap = latestState.get()
                        synchronized(sendBuf) {
                            NexoraPacketCodec.encodeInto(
                                buffer = sendBuf,
                                msgType = MessageTypes.INPUT_STATE,
                                sessionId = sessionId,
                                sequence = seqGen.getAndIncrement(),
                                timestampUs = System.nanoTime() / 1000L,
                                state = snap,
                                udpSessionKey = udpKey,
                            )
                            runCatching { udpSocket.send(datagram) }
                        }
                        delay(4L)
                        synchronized(sendBuf) {
                            NexoraPacketCodec.encodeInto(
                                buffer = sendBuf,
                                msgType = MessageTypes.INPUT_STATE,
                                sessionId = sessionId,
                                sequence = seqGen.getAndIncrement(),
                                timestampUs = System.nanoTime() / 1000L,
                                state = latestState.get(),
                                udpSessionKey = udpKey,
                            )
                            runCatching { udpSocket.send(datagram) }
                        }
                    }
                }

                try {
                    while (isActive && sessionActive.value && !userRequestedDisconnect) {
                        val nowMs = System.currentTimeMillis()
                        val snap = latestState.get()

                        if (!snap.isNeutral || (nowMs - lastIdleSentMs) >= 50L) {
                            lastIdleSentMs = nowMs
                            synchronized(sendBuf) {
                                NexoraPacketCodec.encodeInto(
                                    buffer = sendBuf,
                                    msgType = MessageTypes.INPUT_STATE,
                                    sessionId = sessionId,
                                    sequence = seqGen.getAndIncrement(),
                                    timestampUs = System.nanoTime() / 1000L,
                                    state = snap,
                                    udpSessionKey = udpKey,
                                )
                                runCatching { udpSocket.send(datagram) }
                            }
                        }

                        if (nowMs - lastPingSentMs >= 250L) {
                            lastPingSentMs = nowMs
                            synchronized(sendBuf) {
                                NexoraPacketCodec.encodeInto(
                                    buffer = sendBuf,
                                    msgType = MessageTypes.PING,
                                    sessionId = sessionId,
                                    sequence = seqGen.getAndIncrement(),
                                    timestampUs = System.nanoTime() / 1000L,
                                    state = snap,
                                    udpSessionKey = udpKey,
                                )
                                runCatching { udpSocket.send(datagram) }
                            }
                        }

                        if (nowMs - lastPongMs.get() > 3000L) {
                            sessionActive.value = false
                            break
                        }

                        delay(10L) // 100 Hz input cadence
                    }
                } finally {
                    edgeJob.cancel()
                }
            }

            // Coroutine 2: UDP receiver (PONG RTT measurement + CrossOver XInput RUMBLE + server DISCONNECT)
            val receiverJob = launch {
                val recvBuf = ByteArray(128)
                var smoothedRtt = 0f
                while (isActive && sessionActive.value && !userRequestedDisconnect) {
                    val pkt = DatagramPacket(recvBuf, recvBuf.size)
                    val got = runCatching { udpSocket.receive(pkt); true }.getOrDefault(false)
                    if (!got) continue

                    val verified = NexoraPacketCodec.decodeAndVerify(
                        data = pkt.data,
                        length = pkt.length,
                        expectedSessionId = sessionId,
                        udpSessionKey = udpKey,
                        replayWindow = null,
                    ) ?: continue

                    lastPongMs.set(System.currentTimeMillis())
                    when (verified.msgType) {
                        MessageTypes.PONG -> {
                            val nowUs = System.nanoTime() / 1000L
                            val rttMs = ((nowUs - verified.timestampUs).coerceAtLeast(100L)) / 1000f
                            smoothedRtt = if (smoothedRtt == 0f) rttMs else (smoothedRtt * 0.75f + rttMs * 0.25f)
                            val cur = _connectionPhase.value
                            if (cur is ConnectionPhase.Connected) {
                                _connectionPhase.value = cur.copy(rttMs = smoothedRtt)
                            }
                        }
                        MessageTypes.RUMBLE -> {
                            val leftMotor8 = (verified.reserved ushr 8) and 0xFF
                            val rightMotor8 = verified.reserved and 0xFF
                            _rumbleEvents.tryEmit(leftMotor8 to rightMotor8)
                        }
                        MessageTypes.DISCONNECT -> {
                            userRequestedDisconnect = true
                            sessionActive.value = false
                            break
                        }
                    }
                }
            }

            // Coroutine 3: TCP control listener (mode changes or clean server shutdown)
            val tcpMonitorJob = launch {
                while (isActive && sessionActive.value && !userRequestedDisconnect) {
                    val line = runCatching { readBoundedLine(input) }.getOrNull() ?: break
                    val obj = runCatching { json.parseToJsonElement(line) as? JsonObject }.getOrNull() ?: continue
                    when (obj["type"]?.jsonPrimitive?.content) {
                        "MODE_UPDATE" -> {
                            val mode = obj["inputMode"]?.jsonPrimitive?.content ?: continue
                            val cur = _connectionPhase.value
                            if (cur is ConnectionPhase.Connected) {
                                _connectionPhase.value = cur.copy(activeInputMode = mode)
                            }
                        }
                        "BYE" -> {
                            userRequestedDisconnect = true
                            sessionActive.value = false
                            break
                        }
                    }
                }
                sessionActive.value = false
            }

            while (currentCoroutineContext().isActive && sessionActive.value && !userRequestedDisconnect) {
                delay(100L)
            }

            // Guaranteed neutral release burst on disconnect so Mac never holds stuck keys
            if (udpKey != null && sessionId != 0) {
                val releaseBuf = ByteArray(NexoraPacketCodec.PACKET_SIZE)
                NexoraPacketCodec.encodeInto(
                    buffer = releaseBuf,
                    msgType = if (userRequestedDisconnect) MessageTypes.DISCONNECT else MessageTypes.INPUT_STATE,
                    sessionId = sessionId,
                    sequence = seqGen.getAndIncrement(),
                    timestampUs = System.nanoTime() / 1000L,
                    state = ControllerState.NEUTRAL,
                    udpSessionKey = udpKey,
                )
                val releasePkt = DatagramPacket(releaseBuf, releaseBuf.size, InetAddress.getByName(host), targetUdpPort)
                repeat(2) { runCatching { udpSocket.send(releasePkt) } }
            }

            senderJob.cancel()
            receiverJob.cancel()
            tcpMonitorJob.cancel()

            if (userRequestedDisconnect) SessionOutcome.UserDisconnected else SessionOutcome.TransientDrop("Connection interrupted")
        } catch (e: Exception) {
            if (userRequestedDisconnect) SessionOutcome.UserDisconnected else SessionOutcome.TransientDrop(e.message ?: "Network error")
        } finally {
            synchronized(this@NexoraNetworkClient) {
                activeTcpWriter = null
            }
            runCatching { udpSocket?.close() }
            runCatching { tcpSocket?.close() }
        }
    }

    private fun readBoundedLine(input: InputStream): String? {
        val out = java.io.ByteArrayOutputStream(256)
        while (true) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toString("UTF-8")
            if (b == '\n'.code) break
            if (b != '\r'.code) {
                out.write(b)
                if (out.size() > MAX_TCP_FRAME_BYTES) {
                    throw IllegalArgumentException("TCP frame exceeded $MAX_TCP_FRAME_BYTES bytes")
                }
            }
        }
        return out.toString("UTF-8")
    }

    private fun resolveBroadcastTargets(): List<InetAddress> {
        val targets = LinkedHashSet<InetAddress>()
        runCatching { targets.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (ia in nif.interfaceAddresses) {
                    val bcast = ia.broadcast
                    if (bcast is Inet4Address) targets.add(bcast)
                }
            }
        }
        return targets.toList()
    }

    private fun startNsdDiscovery() {
        val nsd = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        if (nsdDiscoveryListener != null) return

        runCatching {
            val wifi = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("nexora_mdns")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val hostAddr = resolved.host?.hostAddress ?: return
                        if (!LocalNetworkGuard.isAllowedLocalHost(hostAddr)) return
                        upsertDiscoveredHost(
                            DiscoveredHost(
                                serverId = resolved.serviceName.ifBlank { hostAddr },
                                hostName = resolved.serviceName.ifBlank { "Mac Companion" },
                                address = hostAddr,
                                controlPort = DEFAULT_CONTROL_PORT,
                                udpPort = resolved.port.takeIf { it > 0 } ?: DEFAULT_INPUT_UDP_PORT,
                            )
                        )
                    }
                })
            }
        }
        nsdDiscoveryListener = listener
        runCatching {
            nsd.discoverServices("_nexora._udp.", NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun stopNsdDiscovery() {
        val nsd = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        nsdDiscoveryListener?.let { listener ->
            runCatching { nsd?.stopServiceDiscovery(listener) }
        }
        nsdDiscoveryListener = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }

    private fun upsertDiscoveredHost(host: DiscoveredHost) {
        val list = _discoveredHosts.value.toMutableList()
        val idx = list.indexOfFirst { it.address == host.address }
        val fresh = host.copy(lastSeenEpochMs = System.currentTimeMillis())
        if (idx >= 0) list[idx] = fresh else list.add(fresh)
        _discoveredHosts.value = list
    }

    private fun pruneStaleHosts() {
        val cutoff = System.currentTimeMillis() - 10_000L
        val filtered = _discoveredHosts.value.filter { it.lastSeenEpochMs >= cutoff }
        if (filtered.size != _discoveredHosts.value.size) {
            _discoveredHosts.value = filtered
        }
    }
}
