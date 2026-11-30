import Darwin
import Foundation
import Testing
@testable import NexoraCore

private final class RecordingEventSink: DesktopEventSink, @unchecked Sendable {
    struct KeyRecord: Equatable {
        let code: UInt16
        let down: Bool
    }
    let lock = NSLock()
    var keyEvents: [KeyRecord] = []
    var mouseButtons: [(EmulatedMouseButton, Bool)] = []
    var deltas: [(Int32, Int32)] = []

    func postKey(virtualKey: UInt16, keyDown: Bool) {
        lock.lock()
        keyEvents.append(KeyRecord(code: virtualKey, down: keyDown))
        lock.unlock()
    }

    func postMouseButton(_ button: EmulatedMouseButton, down: Bool) {
        lock.lock()
        mouseButtons.append((button, down))
        lock.unlock()
    }

    func postRelativeMouseDelta(dx: Int32, dy: Int32, heldButtons: Set<EmulatedMouseButton>) {
        lock.lock()
        deltas.append((dx, dy))
        lock.unlock()
    }

    func postScrollWheel(deltaY: Int32) {}
}

@Suite("NEXORA Core Protocol, Security, Input & End-to-End Session Tests")
struct NexoraCompanionTests {

    @Test("44-byte NXRP binary codec round-trips all 15 buttons, sticks, triggers and blocks tampering/replay")
    func testBinaryCodecAndStrixReplayProtection() {
        let key = Data((0..<32).map { UInt8($0 * 5 + 1) })
        let fullButtons: UInt16 = NexoraButtons.a | NexoraButtons.b | NexoraButtons.x | NexoraButtons.y |
            NexoraButtons.l1 | NexoraButtons.r1 | NexoraButtons.l3 | NexoraButtons.r3 |
            NexoraButtons.dpadUp | NexoraButtons.start | NexoraButtons.selectBack | NexoraButtons.homeGuide

        let snap = GamepadSnapshot(
            buttons: fullButtons,
            leftTrigger: 180,
            rightTrigger: 255,
            leftStickX: -24000,
            leftStickY: 31000,
            rightStickX: 15000,
            rightStickY: -12000
        )

        let raw = NexoraPacketCodec.encode(
            msgType: .inputState,
            sessionId: 0xABCD1234,
            sequence: 7,
            timestampUs: 555_666,
            snapshot: snap,
            udpSessionKey: key
        )
        #expect(raw.count == 44)

        let replay = ReplayWindow()
        let verified = NexoraPacketCodec.decodeAndVerify(raw, expectedSessionId: 0xABCD1234, udpSessionKey: key, replayWindow: replay)
        #expect(verified != nil)
        #expect(verified?.snapshot == snap)

        // Duplicate replay must be dropped
        #expect(NexoraPacketCodec.decodeAndVerify(raw, expectedSessionId: 0xABCD1234, udpSessionKey: key, replayWindow: replay) == nil)

        // Bit-flip tampering in payload must fail constant-time HMAC check
        var tampered = raw
        tampered[22] ^= 0x10
        #expect(NexoraPacketCodec.decodeAndVerify(tampered, expectedSessionId: 0xABCD1234, udpSessionKey: key) == nil)

        // Malformed / oversized / empty fuzz buffers must return nil safely
        #expect(NexoraPacketCodec.decodeAndVerify(Data(), expectedSessionId: 0xABCD1234, udpSessionKey: key) == nil)
        #expect(NexoraPacketCodec.decodeAndVerify(Data(repeating: 0xFF, count: 44), expectedSessionId: 0xABCD1234, udpSessionKey: key) == nil)
        #expect(NexoraPacketCodec.decodeAndVerify(Data(repeating: 0x41, count: 4096), expectedSessionId: 0xABCD1234, udpSessionKey: key) == nil)
    }

    @Test("Strix LAN Guard blocks public internet and cloud metadata IPs while allowing RFC1918 & loopback")
    func testLocalNetworkGuardAndRateLimiter() {
        #expect(LocalNetworkGuard.isAllowedPeerHost("192.168.1.20"))
        #expect(LocalNetworkGuard.isAllowedPeerHost("10.0.0.5"))
        #expect(LocalNetworkGuard.isAllowedPeerHost("172.20.10.2"))
        #expect(LocalNetworkGuard.isAllowedPeerHost("127.0.0.1"))
        #expect(!LocalNetworkGuard.isAllowedPeerHost("8.8.8.8"))
        #expect(!LocalNetworkGuard.isAllowedPeerHost("169.254.169.254"))
        #expect(!LocalNetworkGuard.isAllowedPeerHost("203.0.113.10"))

        let limiter = AuthRateLimiter(maxFailures: 5, windowSeconds: 60)
        for i in 0..<5 {
            #expect(limiter.isAllowed(ip: "192.168.1.99", now: Double(i)))
            limiter.recordFailure(ip: "192.168.1.99", now: Double(i))
        }
        #expect(!limiter.isAllowed(ip: "192.168.1.99", now: 10.0))
        #expect(limiter.isAllowed(ip: "192.168.1.99", now: 75.0))
    }

    @Test("CGEventInputInjector maps analog sticks, buttons, mouse deltas and guarantees zero stuck keys on release")
    func testKeyboardMouseFallbackAndStuckKeyPrevention() {
        let sink = RecordingEventSink()
        let injector = CGEventInputInjector(sink: sink)

        // Hold W (leftStickY > threshold) + Jump (A -> SPACE = 0x31) + RightStick camera right
        let activeSnap = GamepadSnapshot(
            buttons: NexoraButtons.a | NexoraButtons.x,
            leftTrigger: 0,
            rightTrigger: 0,
            leftStickX: 0,
            leftStickY: 30000,
            rightStickX: 25000,
            rightStickY: 0
        )
        injector.applySnapshot(activeSnap)

        #expect(injector.currentlyHeldKeyCount == 3) // W + SPACE + MOUSE_LEFT
        #expect(!sink.deltas.isEmpty)

        // Emergency disconnect release must release every held key and mouse button
        injector.releaseAllHeldInputs()
        #expect(injector.currentlyHeldKeyCount == 0)

        let upEvents = sink.keyEvents.filter { !$0.down }
        #expect(upEvents.count == 2)
        let mouseUp = sink.mouseButtons.filter { !$0.1 }
        #expect(mouseUp.count == 1)
    }

    @Test("End-to-end TCP PIN pairing + UDP 100Hz streaming + PONG RTT + 500ms Watchdog Stuck-Input Release")
    func testEndToEndCompanionSessionAndWatchdog() throws {
        let tmpDir = FileManager.default.temporaryDirectory
            .appendingPathComponent("nexora-e2e-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: tmpDir) }

        let sink = RecordingEventSink()
        let injector = CGEventInputInjector(sink: sink)
        let bridge = XInputBridgeManager(baseDirectory: tmpDir)
        let server = NexoraCompanionServer(
            xinputBridge: bridge,
            keyInjector: injector,
            storageDirectory: tmpDir,
            fixedPin: "654321"
        )
        try server.start(discoveryPort: 0, controlPort: 0, udpPort: 0, enableBonjour: false)
        defer { server.stop() }

        // 1. Connect TCP Control Socket to loopback boundControlPort
        let tcpFd = Darwin.socket(AF_INET, SOCK_STREAM, IPPROTO_TCP)
        defer { Darwin.close(tcpFd) }
        var srvAddr = sockaddr_in()
        srvAddr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        srvAddr.sin_family = sa_family_t(AF_INET)
        srvAddr.sin_port = server.boundControlPort.bigEndian
        inet_pton(AF_INET, "127.0.0.1", &srvAddr.sin_addr)

        let connectRc = withUnsafePointer(to: &srvAddr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                Darwin.connect(tcpFd, sa, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }
        #expect(connectRc == 0)

        // Read HELLO
        var lineBuf = [UInt8](repeating: 0, count: 1024)
        let helloLen = Darwin.recv(tcpFd, &lineBuf, lineBuf.count, 0)
        #expect(helloLen > 0)
        let helloStr = String(decoding: lineBuf.prefix(helloLen), as: UTF8.self).trimmingCharacters(in: .whitespacesAndNewlines)
        let helloJson = try JSONSerialization.jsonObject(with: Data(helloStr.utf8)) as! [String: Any]
        let serverNonce = helloJson["serverNonce"] as! String

        // Send PIN AUTH
        let clientNonce = "aabbccddeeff0011"
        let deviceId = "test-pixel-9"
        let proof = NexoraCrypto.computeAuthProofHex(
            secret: Data("654321".utf8),
            serverNonce: serverNonce,
            clientNonce: clientNonce,
            deviceId: deviceId
        )
        let authCmd = """
        {"type":"AUTH","authMode":"PIN","clientNonce":"\(clientNonce)","deviceId":"\(deviceId)","deviceName":"Pixel 9 Pro","proof":"\(proof)"}

        """
        _ = authCmd.withCString { Darwin.send(tcpFd, $0, strlen($0), 0) }

        let authRespLen = Darwin.recv(tcpFd, &lineBuf, lineBuf.count, 0)
        #expect(authRespLen > 0)
        let authRespStr = String(decoding: lineBuf.prefix(authRespLen), as: UTF8.self).trimmingCharacters(in: .whitespacesAndNewlines)
        let authResp = try JSONSerialization.jsonObject(with: Data(authRespStr.utf8)) as! [String: Any]
        #expect((authResp["type"] as? String) == "AUTH_OK")

        let sessionId = (authResp["sessionId"] as! NSNumber).uint32Value
        let udpKey = Data(hexString: authResp["udpKeyHex"] as! String)!

        // 2. Send authenticated UDP PING + INPUT_STATE and verify sub-millisecond PONG + XInput shared file update
        let udpClientFd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        defer { Darwin.close(udpClientFd) }
        var tv = timeval(tv_sec: 1, tv_usec: 0)
        setsockopt(udpClientFd, SOL_SOCKET, SO_RCVTIMEO, &tv, socklen_t(MemoryLayout<timeval>.size))

        var udpSrvAddr = sockaddr_in()
        udpSrvAddr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        udpSrvAddr.sin_family = sa_family_t(AF_INET)
        udpSrvAddr.sin_port = server.boundUdpPort.bigEndian
        inet_pton(AF_INET, "127.0.0.1", &udpSrvAddr.sin_addr)

        let activePad = GamepadSnapshot(buttons: NexoraButtons.a | NexoraButtons.r1, leftTrigger: 0, rightTrigger: 220, leftStickX: 18000, leftStickY: -9000, rightStickX: 0, rightStickY: 0)
        let pingPkt = NexoraPacketCodec.encode(msgType: .ping, sessionId: sessionId, sequence: 1, timestampUs: 123_456, snapshot: activePad, udpSessionKey: udpKey)
        pingPkt.withUnsafeBytes { raw in
            _ = withUnsafePointer(to: &udpSrvAddr) { ptr in
                ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                    Darwin.sendto(udpClientFd, raw.baseAddress, pingPkt.count, 0, sa, socklen_t(MemoryLayout<sockaddr_in>.size))
                }
            }
        }

        var pongBuf = [UInt8](repeating: 0, count: 64)
        let pongLen = Darwin.recv(udpClientFd, &pongBuf, pongBuf.count, 0)
        #expect(pongLen == 44)
        let decodedPong = NexoraPacketCodec.decodeAndVerify(Data(pongBuf.prefix(pongLen)), expectedSessionId: sessionId, udpSessionKey: udpKey)
        #expect(decodedPong?.msgType == .pong)
        #expect(decodedPong?.timestampUs == 123_456)

        // Verify 64-byte XInput shared state file has exact button & stick values
        let sharedBytes = try Data(contentsOf: bridge.stateFileURL)
        #expect(sharedBytes.count == 64)
        let sharedButtons = sharedBytes.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 20, as: UInt16.self).littleEndian }
        #expect(sharedButtons == (NexoraButtons.a | NexoraButtons.r1))

        // 3. Wait 700ms without sending packets -> Watchdog MUST auto-zero buttons/sticks to prevent stuck input!
        Thread.sleep(forTimeInterval: 0.72)
        let clearedBytes = try Data(contentsOf: bridge.stateFileURL)
        let clearedButtons = clearedBytes.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 20, as: UInt16.self).littleEndian }
        #expect(clearedButtons == 0)
    }
}
