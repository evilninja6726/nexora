package com.nexora.controller.data.protocol

import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.roundToInt

object MessageTypes {
    const val INPUT_STATE: Byte = 0x01
    const val PING: Byte = 0x02
    const val PONG: Byte = 0x03
    const val RUMBLE: Byte = 0x04
    const val DISCONNECT: Byte = 0x05
}

data class DecodedUdpPacket(
    val msgType: Byte,
    val sessionId: Int,
    val sequence: Long,
    val timestampUs: Long,
    val buttonsMask: Int,
    val leftTrigger: Int,
    val rightTrigger: Int,
    val leftStickX: Short,
    val leftStickY: Short,
    val rightStickX: Short,
    val rightStickY: Short,
    val reserved: Int,
)

object LocalNetworkGuard {
    private val IPV4_REGEX = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

    /**
     * Strictly restricts NEXORA connections to RFC1918 private LAN subnets and loopback.
     * Blocks public routable IPs, cloud metadata (169.254.169.254), and arbitrary hostnames.
     */
    fun isAllowedLocalHost(host: String): Boolean {
        val trimmed = host.trim()
        if (trimmed.isEmpty() || trimmed.length > 64) return false
        if (trimmed == "::1" || trimmed.equals("localhost", ignoreCase = true)) return true

        val match = IPV4_REGEX.matchEntire(trimmed) ?: return false
        val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false

        val (a, b, c, d) = octets
        // Block cloud metadata 169.254.169.254 explicitly
        if (a == 169 && b == 254 && c == 169 && d == 254) return false
        // Allow loopback 127.0.0.0/8 (for local / ADB reverse testing)
        if (a == 127) return true
        // Allow RFC1918 private LAN ranges: 10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16
        if (a == 10) return true
        if (a == 172 && b in 16..31) return true
        if (a == 192 && b == 168) return true
        // Allow non-metadata IPv4 link-local 169.254.0.0/16 for ad-hoc Wi-Fi
        if (a == 169 && b == 254) return true

        return false
    }
}

object NexoraCrypto {
    private val threadMac = ThreadLocal.withInitial { Mac.getInstance("HmacSHA256") }

    fun hmacSha256(key: ByteArray, data: ByteArray, offset: Int = 0, length: Int = data.size): ByteArray {
        require(key.isNotEmpty()) { "HMAC key must not be empty" }
        val mac = threadMac.get()!!
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        mac.update(data, offset, length)
        return mac.doFinal()
    }

    fun computeAuthProofHex(
        secretUtf8OrBytes: ByteArray,
        serverNonce: String,
        clientNonce: String,
        deviceId: String,
    ): String {
        val msg = "$serverNonce:$clientNonce:$deviceId".encodeToByteArray()
        return hmacSha256(secretUtf8OrBytes, msg).toHexString()
    }

    fun constantTimeEquals(a: ByteArray, aOffset: Int, b: ByteArray, bOffset: Int, length: Int): Boolean {
        if (aOffset < 0 || bOffset < 0 || aOffset + length > a.size || bOffset + length > b.size) return false
        var diff = 0
        for (i in 0 until length) {
            diff = diff or (a[aOffset + i].toInt() xor b[bOffset + i].toInt())
        }
        return diff == 0
    }

    fun ByteArray.toHexString(): String {
        val chars = CharArray(size * 2)
        val hex = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    fun hexToBytes(hex: String): ByteArray? {
        val clean = hex.trim()
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(clean[i * 2], 16)
            val lo = Character.digit(clean[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}

object NexoraPacketCodec {
    const val PACKET_SIZE = 44
    const val HEADER_PAYLOAD_SIZE = 36
    const val TAG_SIZE = 8
    const val MAGIC = 0x4E585250 // "NXRP"
    const val PROTOCOL_VERSION: Byte = 0x01

    fun encodeInto(
        buffer: ByteArray,
        msgType: Byte,
        sessionId: Int,
        sequence: Long,
        timestampUs: Long,
        state: ControllerState,
        udpSessionKey: ByteArray,
        reserved: Int = 0,
    ): ByteArray {
        require(buffer.size >= PACKET_SIZE) { "Buffer must be at least $PACKET_SIZE bytes" }

        val bb = ByteBuffer.wrap(buffer, 0, PACKET_SIZE).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(MAGIC)
        bb.put(PROTOCOL_VERSION)
        bb.put(msgType)
        bb.putInt(sessionId)
        bb.putInt((sequence and 0xFFFFFFFFL).toInt())
        bb.putLong(timestampUs)
        bb.putShort((state.buttonsMask and ControllerButtons.ALL_VALID_MASK).toShort())
        bb.put((state.leftTrigger.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255).toByte())
        bb.put((state.rightTrigger.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255).toByte())
        bb.putShort((state.leftStickX.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
        bb.putShort((state.leftStickY.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
        bb.putShort((state.rightStickX.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
        bb.putShort((state.rightStickY.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
        bb.putShort((reserved and 0xFFFF).toShort())

        val mac = NexoraCrypto.hmacSha256(udpSessionKey, buffer, 0, HEADER_PAYLOAD_SIZE)
        System.arraycopy(mac, 0, buffer, HEADER_PAYLOAD_SIZE, TAG_SIZE)
        return buffer
    }

    fun decodeAndVerify(
        data: ByteArray,
        length: Int = data.size,
        expectedSessionId: Int,
        udpSessionKey: ByteArray,
        replayWindow: ReplayWindow? = null,
    ): DecodedUdpPacket? {
        if (length != PACKET_SIZE || data.size < PACKET_SIZE || udpSessionKey.isEmpty()) {
            return null
        }

        val bb = ByteBuffer.wrap(data, 0, PACKET_SIZE).order(ByteOrder.BIG_ENDIAN)
        val magic = bb.int
        if (magic != MAGIC) return null

        val version = bb.get()
        if (version != PROTOCOL_VERSION) return null

        val msgType = bb.get()
        if (msgType !in MessageTypes.INPUT_STATE..MessageTypes.DISCONNECT) return null

        val sessionId = bb.int
        if (sessionId != expectedSessionId) return null

        val expectedTag = NexoraCrypto.hmacSha256(udpSessionKey, data, 0, HEADER_PAYLOAD_SIZE)
        if (!NexoraCrypto.constantTimeEquals(data, HEADER_PAYLOAD_SIZE, expectedTag, 0, TAG_SIZE)) {
            return null
        }

        val seqUnsigned = bb.int.toLong() and 0xFFFFFFFFL
        if (replayWindow != null && !replayWindow.accept(seqUnsigned)) {
            return null
        }

        val timestampUs = bb.long
        val buttonsMask = (bb.short.toInt() and 0xFFFF) and ControllerButtons.ALL_VALID_MASK
        val leftTrigger = bb.get().toInt() and 0xFF
        val rightTrigger = bb.get().toInt() and 0xFF
        val lx = bb.short
        val ly = bb.short
        val rx = bb.short
        val ry = bb.short
        val reserved = bb.short.toInt() and 0xFFFF

        return DecodedUdpPacket(
            msgType = msgType,
            sessionId = sessionId,
            sequence = seqUnsigned,
            timestampUs = timestampUs,
            buttonsMask = buttonsMask,
            leftTrigger = leftTrigger,
            rightTrigger = rightTrigger,
            leftStickX = lx,
            leftStickY = ly,
            rightStickX = rx,
            rightStickY = ry,
            reserved = reserved,
        )
    }
}

/**
 * 64-packet sliding anti-replay window (RFC 6479 style) protecting UDP input stream.
 */
class ReplayWindow {
    @Synchronized
    fun accept(sequence: Long): Boolean {
        if (sequence <= 0L) return false
        if (highestSeq == 0L) {
            highestSeq = sequence
            bitmap = 1L
            return true
        }
        val diff = sequence - highestSeq
        if (diff > 0) {
            bitmap = if (diff >= 64) 1L else ((bitmap shl diff.toInt()) or 1L)
            highestSeq = sequence
            return true
        }
        val back = -diff
        if (back >= 64) return false
        val mask = 1L shl back.toInt()
        if ((bitmap and mask) != 0L) return false
        bitmap = bitmap or mask
        return true
    }

    @Synchronized
    fun reset() {
        highestSeq = 0L
        bitmap = 0L
    }

    private var highestSeq: Long = 0L
    private var bitmap: Long = 0L
}
