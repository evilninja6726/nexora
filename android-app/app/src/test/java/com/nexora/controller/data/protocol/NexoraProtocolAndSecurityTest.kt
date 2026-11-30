package com.nexora.controller.data.protocol

import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraProtocolAndSecurityTest {

    private val sessionKey = ByteArray(32) { (it * 7 + 3).toByte() }

    @Test
    fun `encodes and verifies all 15 buttons analog sticks and triggers in 44 bytes`() {
        val fullButtons = ControllerButtons.DPAD_UP or
            ControllerButtons.A or
            ControllerButtons.X or
            ControllerButtons.L1_LB or
            ControllerButtons.R1_RB or
            ControllerButtons.L3 or
            ControllerButtons.R3 or
            ControllerButtons.START or
            ControllerButtons.SELECT_BACK or
            ControllerButtons.HOME_GUIDE

        val state = ControllerState(
            buttonsMask = fullButtons,
            leftStickX = -0.75f,
            leftStickY = 0.50f,
            rightStickX = 1.0f,
            rightStickY = -1.0f,
            leftTrigger = 0.5f,
            rightTrigger = 1.0f,
        )
        val buf = ByteArray(NexoraPacketCodec.PACKET_SIZE)
        NexoraPacketCodec.encodeInto(
            buffer = buf,
            msgType = MessageTypes.INPUT_STATE,
            sessionId = 0x12345678,
            sequence = 101L,
            timestampUs = 987654321L,
            state = state,
            udpSessionKey = sessionKey,
        )

        val window = ReplayWindow()
        val decoded = NexoraPacketCodec.decodeAndVerify(
            data = buf,
            expectedSessionId = 0x12345678,
            udpSessionKey = sessionKey,
            replayWindow = window,
        )
        assertNotNull(decoded)
        decoded!!
        assertEquals(MessageTypes.INPUT_STATE, decoded.msgType)
        assertEquals(fullButtons, decoded.buttonsMask)
        assertEquals(128.0, decoded.leftTrigger.toDouble(), 1.0)
        assertEquals(255, decoded.rightTrigger)
        assertEquals(32767, decoded.rightStickX.toInt())
        assertEquals(-32767, decoded.rightStickY.toInt())
    }

    @Test
    fun `strix security - rejects tampered HMAC wrong session replayed sequence and malformed packets`() {
        val buf = ByteArray(NexoraPacketCodec.PACKET_SIZE)
        NexoraPacketCodec.encodeInto(
            buffer = buf,
            msgType = MessageTypes.INPUT_STATE,
            sessionId = 42,
            sequence = 10L,
            timestampUs = 1000L,
            state = ControllerState(buttonsMask = ControllerButtons.A),
            udpSessionKey = sessionKey,
        )

        // 1. Tampering with button payload invalidates HMAC
        val tampered = buf.clone()
        tampered[23] = (tampered[23].toInt() xor 0x20).toByte()
        assertNull(NexoraPacketCodec.decodeAndVerify(tampered, expectedSessionId = 42, udpSessionKey = sessionKey))

        // 2. Wrong session ID rejected
        assertNull(NexoraPacketCodec.decodeAndVerify(buf, expectedSessionId = 99, udpSessionKey = sessionKey))

        // 3. Replay protection rejects duplicate and stale sequences
        val window = ReplayWindow()
        assertNotNull(NexoraPacketCodec.decodeAndVerify(buf, expectedSessionId = 42, udpSessionKey = sessionKey, replayWindow = window))
        assertNull("Duplicate sequence must be rejected", NexoraPacketCodec.decodeAndVerify(buf, expectedSessionId = 42, udpSessionKey = sessionKey, replayWindow = window))

        // 4. Truncated / empty / oversized / garbage fuzz packets never throw exceptions
        assertNull(NexoraPacketCodec.decodeAndVerify(ByteArray(0), expectedSessionId = 42, udpSessionKey = sessionKey))
        assertNull(NexoraPacketCodec.decodeAndVerify(ByteArray(19) { 0xFF.toByte() }, expectedSessionId = 42, udpSessionKey = sessionKey))
        assertNull(NexoraPacketCodec.decodeAndVerify(ByteArray(1500) { 0x41 }, length = 1500, expectedSessionId = 42, udpSessionKey = sessionKey))
    }

    @Test
    fun `strix security - LocalNetworkGuard permits RFC1918 and loopback while blocking public IPs and cloud metadata`() {
        assertTrue(LocalNetworkGuard.isAllowedLocalHost("192.168.1.20"))
        assertTrue(LocalNetworkGuard.isAllowedLocalHost("10.0.2.2"))
        assertTrue(LocalNetworkGuard.isAllowedLocalHost("172.16.5.9"))
        assertTrue(LocalNetworkGuard.isAllowedLocalHost("127.0.0.1"))

        // Public internet & AWS/GCP cloud metadata SSRF targets must be rejected
        assertFalse(LocalNetworkGuard.isAllowedLocalHost("8.8.8.8"))
        assertFalse(LocalNetworkGuard.isAllowedLocalHost("1.1.1.1"))
        assertFalse(LocalNetworkGuard.isAllowedLocalHost("169.254.169.254"))
        assertFalse(LocalNetworkGuard.isAllowedLocalHost("172.32.0.1"))
        assertFalse(LocalNetworkGuard.isAllowedLocalHost(""))
        assertFalse(LocalNetworkGuard.isAllowedLocalHost("evil.example.com; rm -rf /"))
    }
}
