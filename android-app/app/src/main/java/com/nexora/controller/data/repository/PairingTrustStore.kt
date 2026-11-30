package com.nexora.controller.data.repository

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom

@Serializable
data class TrustStoreData(
    val deviceId: String,
    val deviceName: String = "Android Controller",
    val lastManualHost: String = "",
    val lastManualPort: Int = 47991,
    val pairedTokensByServerId: Map<String, String> = emptyMap(),
    val pairedTokensByAddress: Map<String, String> = emptyMap(),
)

class PairingTrustStore(
    private val file: File,
    defaultDeviceName: String = "NEXORA Android",
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var current: TrustStoreData = loadOrInit(defaultDeviceName)

    @Synchronized
    fun deviceId(): String = current.deviceId

    @Synchronized
    fun deviceName(): String = current.deviceName

    @Synchronized
    fun lastManualEndpoint(): Pair<String, Int> = current.lastManualHost to current.lastManualPort

    @Synchronized
    fun saveManualEndpoint(host: String, port: Int) {
        current = current.copy(lastManualHost = host.trim(), lastManualPort = port)
        persist()
    }

    @Synchronized
    fun getPairTokenHex(serverId: String?, hostAddress: String): String? {
        if (!serverId.isNullOrBlank()) {
            current.pairedTokensByServerId[serverId]?.let { return it }
        }
        return current.pairedTokensByAddress[hostAddress.trim()]
    }

    @Synchronized
    fun savePairTokenHex(serverId: String?, hostAddress: String, tokenHex: String) {
        val byId = current.pairedTokensByServerId.toMutableMap()
        if (!serverId.isNullOrBlank()) byId[serverId] = tokenHex
        val byAddr = current.pairedTokensByAddress.toMutableMap()
        byAddr[hostAddress.trim()] = tokenHex
        current = current.copy(pairedTokensByServerId = byId, pairedTokensByAddress = byAddr)
        persist()
    }

    @Synchronized
    fun clearPairToken(serverId: String?, hostAddress: String) {
        val byId = current.pairedTokensByServerId.toMutableMap()
        if (!serverId.isNullOrBlank()) byId.remove(serverId)
        val byAddr = current.pairedTokensByAddress.toMutableMap()
        byAddr.remove(hostAddress.trim())
        current = current.copy(pairedTokensByServerId = byId, pairedTokensByAddress = byAddr)
        persist()
    }

    private fun loadOrInit(defaultDeviceName: String): TrustStoreData {
        if (file.exists()) {
            runCatching {
                return json.decodeFromString<TrustStoreData>(file.readText())
            }
        }
        val randomBytes = ByteArray(8)
        SecureRandom().nextBytes(randomBytes)
        val newId = "nxr-" + randomBytes.joinToString("") { "%02x".format(it) }
        val fresh = TrustStoreData(deviceId = newId, deviceName = defaultDeviceName)
        current = fresh
        persist()
        return fresh
    }

    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(current))
            tmp.renameTo(file)
        }
    }
}
