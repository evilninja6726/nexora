package com.nexora.controller.e2e

import com.nexora.controller.data.protocol.MessageTypes
import com.nexora.controller.data.protocol.NexoraCrypto
import com.nexora.controller.data.protocol.NexoraPacketCodec
import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.ControllerState
import com.nexora.controller.ui.controller.ControllerLayoutMetrics
import com.nexora.controller.ui.controller.MultiTouchControllerEngine
import com.nexora.controller.ui.controller.TouchPhase
import com.nexora.controller.ui.controller.TouchPoint
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Live End-to-End Test Driven Only When `NEXORA_LIVE_E2E_PORT` is set:
 * Uses the ACTUAL Android MultiTouchControllerEngine + StickProcessor + NexoraPacketCodec + NexoraCrypto
 * to pair over Wi-Fi IP with the running macOS NexoraCompanionServer while Outlast 2 runs in CrossOver!
 */
class LiveCrossOverEndToEndTest {

    @Test
    fun `streams real Android touchscreen controller inputs over Wi-Fi to live Mac Companion and CrossOver Outlast 2`() {
        val portStr = System.getenv("NEXORA_LIVE_E2E_PORT") ?: return
        val host = System.getenv("NEXORA_LIVE_E2E_HOST") ?: "127.0.0.1"
        val pin = System.getenv("NEXORA_LIVE_E2E_PIN") ?: "246810"
        val ctrlPort = portStr.toInt()

        val json = Json { ignoreUnknownKeys = true }
        val tcp = Socket()
        tcp.connect(InetSocketAddress(host, ctrlPort), 3000)
        val reader = BufferedReader(InputStreamReader(tcp.getInputStream(), Charsets.UTF_8))
        val writer = OutputStreamWriter(tcp.getOutputStream(), Charsets.UTF_8)

        val hello = json.parseToJsonElement(reader.readLine()).jsonObject
        assertEquals("HELLO", hello["type"]!!.jsonPrimitive.content)
        val serverNonce = hello["serverNonce"]!!.jsonPrimitive.content
        val udpPort = hello["udpPort"]!!.jsonPrimitive.int

        val clientNonce = "9988776655443322"
        val deviceId = "nxr-android-live-e2e"
        val proof = NexoraCrypto.computeAuthProofHex(
            secretUtf8OrBytes = pin.encodeToByteArray(),
            serverNonce = serverNonce,
            clientNonce = clientNonce,
            deviceId = deviceId,
        )
        writer.write("""{"type":"AUTH","authMode":"PIN","clientNonce":"$clientNonce","deviceId":"$deviceId","deviceName":"NEXORA Android Touch E2E","proof":"$proof"}""" + "\n")
        writer.flush()

        val authResp = json.parseToJsonElement(reader.readLine()).jsonObject
        assertEquals("AUTH_OK", authResp["type"]!!.jsonPrimitive.content)
        val sessionId = authResp["sessionId"]!!.jsonPrimitive.int
        val udpKey = NexoraCrypto.hexToBytes(authResp["udpKeyHex"]!!.jsonPrimitive.content)!!

        // Drive actual Android MultiTouchControllerEngine on 2400x1080 touchscreen coordinates
        val profile = ControllerProfile.builtInPresets()[1] // Outlast 2 Survival preset
        val engine = MultiTouchControllerEngine()
        engine.updateViewport(2400f, 1080f, profile)
        val z = ControllerLayoutMetrics.compute(2400f, 1080f, profile)

        val udp = DatagramSocket()
        udp.soTimeout = 1000
        val targetAddr = InetAddress.getByName(host)
        val sendBuf = ByteArray(NexoraPacketCodec.PACKET_SIZE)
        var seq = 1L

        fun streamStateFor(durationMs: Long, touchPoints: List<TouchPoint>) {
            val snap = engine.onTouchEvents(touchPoints)
            val end = System.currentTimeMillis() + durationMs
            while (System.currentTimeMillis() < end) {
                val isPing = (seq % 15L == 0L)
                NexoraPacketCodec.encodeInto(
                    buffer = sendBuf,
                    msgType = if (isPing) MessageTypes.PING else MessageTypes.INPUT_STATE,
                    sessionId = sessionId,
                    sequence = seq++,
                    timestampUs = System.nanoTime() / 1000L,
                    state = snap.state,
                    udpSessionKey = udpKey,
                )
                udp.send(DatagramPacket(sendBuf, sendBuf.size, targetAddr, udpPort))
                if (isPing) {
                    val pongBuf = ByteArray(64)
                    val pongPkt = DatagramPacket(pongBuf, pongBuf.size)
                    udp.receive(pongPkt)
                    val verified = NexoraPacketCodec.decodeAndVerify(pongPkt.data, pongPkt.length, sessionId, udpKey)
                    assertTrue("Valid PONG received over Wi-Fi", verified != null)
                }
                Thread.sleep(10L) // 100 Hz real-time controller stream
            }
        }

        // Sequence of real Outlast 2 touchscreen actions (skipping intro, navigating menu, analog walk + camera + lean + jump + nightvision):
        // Phase 1: Press A (Skip intro / Confirm)
        streamStateFor(500L, listOf(TouchPoint(1L, z.buttonA.center.x, z.buttonA.center.y, TouchPhase.DOWN)))
        streamStateFor(250L, listOf(TouchPoint(1L, z.buttonA.center.x, z.buttonA.center.y, TouchPhase.UP)))

        // Phase 2: Press START + D-Pad Down + D-Pad Up
        streamStateFor(400L, listOf(TouchPoint(2L, z.buttonStart.centerX, z.buttonStart.centerY, TouchPhase.DOWN)))
        streamStateFor(200L, listOf(TouchPoint(2L, z.buttonStart.centerX, z.buttonStart.centerY, TouchPhase.UP)))
        streamStateFor(400L, listOf(TouchPoint(3L, z.dpadCenter.x, z.dpadCenter.y + z.dpadRadius * 0.8f, TouchPhase.DOWN)))
        streamStateFor(200L, listOf(TouchPoint(3L, z.dpadCenter.x, z.dpadCenter.y + z.dpadRadius * 0.8f, TouchPhase.UP)))

        // Phase 3: Simultaneous Multi-Touch Gameplay (Left Stick forward + Right Stick pan right + R2 Analog Lean + R1 Camcorder + R3 NightVision)
        streamStateFor(
            1200L,
            listOf(
                TouchPoint(10L, z.leftStickCenter.x, z.leftStickCenter.y, TouchPhase.DOWN),
                TouchPoint(10L, z.leftStickCenter.x + z.stickRadius * 0.65f, z.leftStickCenter.y - z.stickRadius * 0.85f, TouchPhase.MOVE),
                TouchPoint(11L, z.rightStickCenter.x, z.rightStickCenter.y, TouchPhase.DOWN),
                TouchPoint(11L, z.rightStickCenter.x + z.stickRadius * 0.70f, z.rightStickCenter.y - z.stickRadius * 0.30f, TouchPhase.MOVE),
                TouchPoint(12L, z.r2Rect.centerX, z.r2Rect.top + z.r2Rect.height * 0.85f, TouchPhase.DOWN),
                TouchPoint(13L, z.r1Rect.centerX, z.r1Rect.centerY, TouchPhase.DOWN),
                TouchPoint(14L, z.buttonX.center.x, z.buttonX.center.y, TouchPhase.DOWN),
            )
        )

        // Clean release
        val released = engine.releaseAll()
        assertTrue(released.state.isNeutral)
        NexoraPacketCodec.encodeInto(sendBuf, MessageTypes.INPUT_STATE, sessionId, seq++, System.nanoTime() / 1000L, ControllerState.NEUTRAL, udpKey)
        udp.send(DatagramPacket(sendBuf, sendBuf.size, targetAddr, udpPort))

        udp.close()
        tcp.close()
        println("ANDROID_LIVE_E2E_PACKETS_SENT=$seq")
    }
}
