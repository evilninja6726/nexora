package com.nexora.controller.data.protocol

import com.nexora.controller.domain.model.ControllerState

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
    fun isAllowedLocalHost(host: String): Boolean = TODO("RED: implement LocalNetworkGuard")
}

object NexoraCrypto {
    fun hmacSha256(key: ByteArray, data: ByteArray, offset: Int = 0, length: Int = data.size): ByteArray =
        TODO("RED: implement hmacSha256")

    fun computeAuthProofHex(secretUtf8OrBytes: ByteArray, serverNonce: String, clientNonce: String, deviceId: String): String =
        TODO("RED: implement computeAuthProofHex")

    fun constantTimeEquals(a: ByteArray, aOffset: Int, b: ByteArray, bOffset: Int, length: Int): Boolean =
        TODO("RED: implement constantTimeEquals")
}

object NexoraPacketCodec {
    const val PACKET_SIZE = 44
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
    ): ByteArray = TODO("RED: implement NexoraPacketCodec.encodeInto")

    fun decodeAndVerify(
        data: ByteArray,
        length: Int = data.size,
        expectedSessionId: Int,
        udpSessionKey: ByteArray,
        replayWindow: ReplayWindow? = null,
    ): DecodedUdpPacket? = TODO("RED: implement NexoraPacketCodec.decodeAndVerify")
}

class ReplayWindow {
    fun accept(sequence: Long): Boolean = TODO("RED: implement ReplayWindow")
    fun reset() {
        TODO("RED: implement ReplayWindow.reset")
    }
}
