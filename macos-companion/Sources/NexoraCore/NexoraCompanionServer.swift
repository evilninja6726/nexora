import Darwin
import Foundation
import Network

public enum CompanionInputMode: String, CaseIterable, Sendable {
    case crossoverXInput = "XInput"
    case keyboardMouse   = "KeyboardMouse"
}

public struct ConnectedControllerClient: Equatable, Sendable {
    public let sessionId: UInt32
    public let deviceId: String
    public let deviceName: String
    public let ipAddress: String
    public var activeProfileName: String
    public let connectedAt: Date
}

public struct CompanionTelemetry: Equatable, Sendable {
    public var isListening: Bool = false
    public var localIpAddresses: [String] = []
    public var controlPort: UInt16 = 47991
    public var udpPort: UInt16 = 47992
    public var pairingPin: String = ""
    public var connectedClient: ConnectedControllerClient? = nil
    public var latestSnapshot: GamepadSnapshot = .neutral
    public var packetsReceivedTotal: UInt64 = 0
    public var packetsPerSecond: Int = 0
    public var inputMode: CompanionInputMode = .crossoverXInput

    public init() {}
}

private struct TrustedDevicesFile: Codable {
    var serverId: String
    var tokensByDeviceId: [String: String]
}

private struct HelloFrame: Encodable {
    let type = "HELLO"
    let version = 1
    let serverId: String
    let serverName: String
    let serverNonce: String
    let udpPort: Int
}

private struct AuthResponseFrame: Encodable {
    let type: String
    let message: String?
    let sessionId: UInt32?
    let pairTokenHex: String?
    let udpKeyHex: String?
    let inputMode: String?
}

public final class NexoraCompanionServer: @unchecked Sendable {
    public static let defaultDiscoveryPort: UInt16 = 47990
    public static let defaultControlPort: UInt16 = 47991
    public static let defaultUdpPort: UInt16 = 47992
    private static let maxTcpLineBytes = 16_384

    public let xinputBridge: XInputBridgeManager
    public let keyInjector: CGEventInputInjector
    private let trustFileURL: URL
    private let rateLimiter = AuthRateLimiter(maxFailures: 5, windowSeconds: 60.0)

    private let stateLock = NSLock()
    private var serverId: String = ""
    private var trustedTokens: [String: Data] = [:]
    private var pairingPin: String
    private var inputMode: CompanionInputMode = .crossoverXInput
    private var manualModeOverride: Bool = false

    private var activeSessionId: UInt32 = 0
    private var activeUdpKey: Data = Data()
    private var activeReplayWindow = ReplayWindow()
    private var activeClient: ConnectedControllerClient?
    private var activeTcpFd: Int32 = -1
    private var activeUdpPeerAddr: sockaddr_in?
    private var lastPacketReceivedAt: TimeInterval = 0
    private var latestSnapshot: GamepadSnapshot = .neutral
    private var packetsTotal: UInt64 = 0
    private var packetsInCurrentSecond: Int = 0
    private var packetsPerSec: Int = 0
    private var rumbleSendSequence: UInt32 = 1

    private let ioQueue = DispatchQueue(label: "com.nexora.companion.io", qos: .userInteractive)
    private let tcpAcceptQueue = DispatchQueue(label: "com.nexora.companion.tcp", qos: .userInitiated)

    private var discoveryFd: Int32 = -1
    private var discoverySource: DispatchSourceRead?
    private var udpFd: Int32 = -1
    private var udpSource: DispatchSourceRead?
    private var tcpListenFd: Int32 = -1
    private var tcpAcceptSource: DispatchSourceRead?
    private var watchdogTimer: DispatchSourceTimer?
    private var bonjourListener: NWListener?

    public private(set) var boundControlPort: UInt16 = 0
    public private(set) var boundUdpPort: UInt16 = 0
    public private(set) var boundDiscoveryPort: UInt16 = 0

    public var onTelemetryChanged: (@Sendable (CompanionTelemetry) -> Void)?

    public init(
        xinputBridge: XInputBridgeManager = XInputBridgeManager(),
        keyInjector: CGEventInputInjector = CGEventInputInjector(),
        storageDirectory: URL? = nil,
        fixedPin: String? = nil
    ) {
        self.xinputBridge = xinputBridge
        self.keyInjector = keyInjector
        let baseDir = storageDirectory ?? FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/Application Support/NEXORA", isDirectory: true)
        try? FileManager.default.createDirectory(
            at: baseDir,
            withIntermediateDirectories: true,
            attributes: [.posixPermissions: 0o700]
        )
        self.trustFileURL = baseDir.appendingPathComponent("trusted_devices.json")
        self.pairingPin = fixedPin ?? NexoraCrypto.generateSixDigitPin()
        loadTrustStore()
    }

    deinit {
        stop()
    }

    public func start(
        discoveryPort: UInt16 = defaultDiscoveryPort,
        controlPort: UInt16 = defaultControlPort,
        udpPort: UInt16 = defaultUdpPort,
        enableBonjour: Bool = true
    ) throws {
        stop()

        let (uFd, actualUdpPort) = try bindUdpSocket(port: udpPort, allowBroadcast: false)
        self.udpFd = uFd
        self.boundUdpPort = actualUdpPort

        if let (dFd, actualDiscPort) = try? bindUdpSocket(port: discoveryPort, allowBroadcast: true) {
            self.discoveryFd = dFd
            self.boundDiscoveryPort = actualDiscPort
            setupDiscoverySource(fd: dFd)
        }

        let (tFd, actualCtrlPort) = try bindTcpListenSocket(port: controlPort)
        self.tcpListenFd = tFd
        self.boundControlPort = actualCtrlPort

        setupUdpInputSource(fd: uFd)
        setupTcpAcceptSource(fd: tFd)
        setupWatchdogTimer()

        if enableBonjour {
            startBonjourAdvertisement(udpPort: actualUdpPort, controlPort: actualCtrlPort)
        }

        xinputBridge.setVirtualPadPlugged(true)
        publishTelemetry()
    }

    public func stop() {
        releaseAllInputsImmediately()

        bonjourListener?.cancel()
        bonjourListener = nil

        watchdogTimer?.cancel()
        watchdogTimer = nil

        discoverySource?.cancel()
        discoverySource = nil
        if discoveryFd >= 0 { Darwin.close(discoveryFd); discoveryFd = -1 }

        udpSource?.cancel()
        udpSource = nil
        if udpFd >= 0 { Darwin.close(udpFd); udpFd = -1 }

        tcpAcceptSource?.cancel()
        tcpAcceptSource = nil
        if tcpListenFd >= 0 { Darwin.close(tcpListenFd); tcpListenFd = -1 }

        disconnectActiveClient()
    }

    public func regeneratePin() -> String {
        stateLock.lock()
        pairingPin = NexoraCrypto.generateSixDigitPin()
        let pin = pairingPin
        stateLock.unlock()
        publishTelemetry()
        return pin
    }

    public func currentPin() -> String {
        stateLock.lock()
        defer { stateLock.unlock() }
        return pairingPin
    }

    public func setInputMode(_ mode: CompanionInputMode) {
        releaseAllInputsImmediately()
        stateLock.lock()
        inputMode = mode
        manualModeOverride = true
        let fd = activeTcpFd
        stateLock.unlock()

        if fd >= 0 {
            let msg = "{\"type\":\"MODE_UPDATE\",\"inputMode\":\"\(mode.rawValue)\"}\n"
            _ = msg.withCString { Darwin.send(fd, $0, strlen($0), 0) }
        }
        publishTelemetry()
    }

    public func disconnectActiveClient() {
        releaseAllInputsImmediately()

        stateLock.lock()
        let tcp = activeTcpFd
        let peer = activeUdpPeerAddr
        let sessId = activeSessionId
        let uKey = activeUdpKey
        activeTcpFd = -1
        activeSessionId = 0
        activeUdpKey = Data()
        activeClient = nil
        activeUdpPeerAddr = nil
        activeReplayWindow.reset()
        stateLock.unlock()

        if let peer, sessId != 0, !uKey.isEmpty, udpFd >= 0 {
            let byePkt = NexoraPacketCodec.encode(
                msgType: .disconnect,
                sessionId: sessId,
                sequence: 1,
                timestampUs: currentMicros(),
                snapshot: .neutral,
                udpSessionKey: uKey
            )
            sendUdp(byePkt, to: peer)
        }

        if tcp >= 0 {
            let bye = "{\"type\":\"BYE\"}\n"
            _ = bye.withCString { Darwin.send(tcp, $0, strlen($0), 0) }
            Darwin.shutdown(tcp, SHUT_RDWR)
            Darwin.close(tcp)
        }

        publishTelemetry()
    }

    public func snapshotTelemetry() -> CompanionTelemetry {
        stateLock.lock()
        defer { stateLock.unlock() }
        var t = CompanionTelemetry()
        t.isListening = (udpFd >= 0 && tcpListenFd >= 0)
        t.localIpAddresses = Self.localLanIPv4Addresses()
        t.controlPort = boundControlPort
        t.udpPort = boundUdpPort
        t.pairingPin = pairingPin
        t.connectedClient = activeClient
        t.latestSnapshot = latestSnapshot
        t.packetsReceivedTotal = packetsTotal
        t.packetsPerSecond = packetsPerSec
        t.inputMode = inputMode
        return t
    }

    // MARK: - Socket Setup

    private func bindUdpSocket(port: UInt16, allowBroadcast: Bool) throws -> (Int32, UInt16) {
        let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        guard fd >= 0 else { throw NSError(domain: NSPOSIXErrorDomain, code: Int(errno)) }

        var yes: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &yes, socklen_t(MemoryLayout<Int32>.size))
        setsockopt(fd, SOL_SOCKET, SO_REUSEPORT, &yes, socklen_t(MemoryLayout<Int32>.size))
        if allowBroadcast {
            setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &yes, socklen_t(MemoryLayout<Int32>.size))
        }
        let flags = fcntl(fd, F_GETFL, 0)
        _ = fcntl(fd, F_SETFL, flags | O_NONBLOCK)

        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        addr.sin_addr.s_addr = INADDR_ANY.bigEndian

        let rc = withUnsafePointer(to: &addr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                Darwin.bind(fd, sa, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }
        if rc != 0 {
            let err = errno
            Darwin.close(fd)
            throw NSError(domain: NSPOSIXErrorDomain, code: Int(err))
        }

        var boundAddr = sockaddr_in()
        var len = socklen_t(MemoryLayout<sockaddr_in>.size)
        _ = withUnsafeMutablePointer(to: &boundAddr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                getsockname(fd, sa, &len)
            }
        }
        return (fd, UInt16(bigEndian: boundAddr.sin_port))
    }

    private func bindTcpListenSocket(port: UInt16) throws -> (Int32, UInt16) {
        let fd = Darwin.socket(AF_INET, SOCK_STREAM, IPPROTO_TCP)
        guard fd >= 0 else { throw NSError(domain: NSPOSIXErrorDomain, code: Int(errno)) }

        var yes: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &yes, socklen_t(MemoryLayout<Int32>.size))
        let flags = fcntl(fd, F_GETFL, 0)
        _ = fcntl(fd, F_SETFL, flags | O_NONBLOCK)

        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        addr.sin_addr.s_addr = INADDR_ANY.bigEndian

        let rc = withUnsafePointer(to: &addr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                Darwin.bind(fd, sa, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }
        if rc != 0 || Darwin.listen(fd, 8) != 0 {
            let err = errno
            Darwin.close(fd)
            throw NSError(domain: NSPOSIXErrorDomain, code: Int(err))
        }

        var boundAddr = sockaddr_in()
        var len = socklen_t(MemoryLayout<sockaddr_in>.size)
        _ = withUnsafeMutablePointer(to: &boundAddr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                getsockname(fd, sa, &len)
            }
        }
        return (fd, UInt16(bigEndian: boundAddr.sin_port))
    }

    // MARK: - Discovery (UDP 47990 + Bonjour)

    private func setupDiscoverySource(fd: Int32) {
        let source = DispatchSource.makeReadSource(fileDescriptor: fd, queue: ioQueue)
        source.setEventHandler { [weak self] in
            guard let self else { return }
            var buf = [UInt8](repeating: 0, count: 512)
            while true {
                var peer = sockaddr_in()
                var peerLen = socklen_t(MemoryLayout<sockaddr_in>.size)
                let n = withUnsafeMutablePointer(to: &peer) { ptr in
                    ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                        Darwin.recvfrom(fd, &buf, buf.count, 0, sa, &peerLen)
                    }
                }
                if n <= 0 { break }
                let ip = Self.ipv4String(from: peer)
                guard LocalNetworkGuard.isAllowedPeerHost(ip) else { continue }
                let probe = Data(buf.prefix(n))
                guard probe.starts(with: Data("NXRD\u{01}DISCOVER".utf8)) else { continue }

                let hostName = Host.current().localizedName ?? ProcessInfo.processInfo.hostName
                let offerJson = """
                NXRO{"magic":"NXRO","version":1,"serverId":"\(self.serverId)","hostName":"\(Self.escapeJson(hostName))","controlPort":\(self.boundControlPort),"udpPort":\(self.boundUdpPort),"requiresPin":true}
                """
                let replyBytes = Array(offerJson.utf8)
                _ = withUnsafePointer(to: &peer) { ptr in
                    ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                        Darwin.sendto(fd, replyBytes, replyBytes.count, 0, sa, peerLen)
                    }
                }
            }
        }
        source.resume()
        discoverySource = source
    }

    private func startBonjourAdvertisement(udpPort: UInt16, controlPort: UInt16) {
        guard let nwPort = NWEndpoint.Port(rawValue: udpPort),
              let listener = try? NWListener(using: .udp, on: nwPort) else {
            return
        }
        let name = Host.current().localizedName ?? "NEXORA Mac"
        var txt = NWTXTRecord()
        txt["ctrl"] = String(controlPort)
        txt["v"] = "1"
        listener.service = NWListener.Service(name: name, type: "_nexora._udp", txtRecord: txt)
        listener.newConnectionHandler = { conn in conn.cancel() }
        listener.start(queue: tcpAcceptQueue)
        bonjourListener = listener
    }

    // MARK: - TCP Control & Pairing Handshake

    private func setupTcpAcceptSource(fd: Int32) {
        let source = DispatchSource.makeReadSource(fileDescriptor: fd, queue: tcpAcceptQueue)
        source.setEventHandler { [weak self] in
            guard let self else { return }
            while true {
                var peer = sockaddr_in()
                var peerLen = socklen_t(MemoryLayout<sockaddr_in>.size)
                let clientFd = withUnsafeMutablePointer(to: &peer) { ptr in
                    ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                        Darwin.accept(fd, sa, &peerLen)
                    }
                }
                if clientFd < 0 { break }
                let peerIp = Self.ipv4String(from: peer)
                if !LocalNetworkGuard.isAllowedPeerHost(peerIp) {
                    Darwin.close(clientFd)
                    continue
                }
                DispatchQueue.global(qos: .userInitiated).async {
                    self.handleControlClient(fd: clientFd, peerIp: peerIp)
                }
            }
        }
        source.resume()
        tcpAcceptSource = source
    }

    private func handleControlClient(fd: Int32, peerIp: String) {
        // Ensure blocking mode + 5s socket read timeout during handshake + SIGPIPE suppression
        let flags = fcntl(fd, F_GETFL, 0)
        _ = fcntl(fd, F_SETFL, flags & ~O_NONBLOCK)
        var one: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &one, socklen_t(MemoryLayout<Int32>.size))
        setsockopt(fd, IPPROTO_TCP, TCP_NODELAY, &one, socklen_t(MemoryLayout<Int32>.size))
        var tv = timeval(tv_sec: 5, tv_usec: 0)
        setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, socklen_t(MemoryLayout<timeval>.size))

        guard rateLimiter.isAllowed(ip: peerIp) else {
            sendJsonLine(AuthResponseFrame(type: "AUTH_ERR", message: "Too many failed pairing attempts. Wait 60s.", sessionId: nil, pairTokenHex: nil, udpKeyHex: nil, inputMode: nil), to: fd)
            Darwin.close(fd)
            return
        }

        let serverNonce = NexoraCrypto.randomBytes(16).hexEncodedString()
        let hostName = Host.current().localizedName ?? ProcessInfo.processInfo.hostName
        let hello = HelloFrame(serverId: serverId, serverName: hostName, serverNonce: serverNonce, udpPort: Int(boundUdpPort))
        sendJsonLine(hello, to: fd)

        guard let authLine = readBoundedTcpLine(fd: fd),
              let authObj = (try? JSONSerialization.jsonObject(with: Data(authLine.utf8))) as? [String: Any],
              (authObj["type"] as? String) == "AUTH",
              let authMode = authObj["authMode"] as? String,
              let clientNonce = authObj["clientNonce"] as? String,
              let deviceId = authObj["deviceId"] as? String,
              !deviceId.isEmpty, deviceId.count <= 80,
              let proofHex = authObj["proof"] as? String else {
            Darwin.close(fd)
            return
        }
        let deviceName = String((authObj["deviceName"] as? String ?? "Android Controller").prefix(64))

        stateLock.lock()
        let currentPin = pairingPin
        let savedToken = trustedTokens[deviceId]
        let curMode = inputMode
        stateLock.unlock()

        let expectedProofHex: String? = switch authMode {
        case "PIN":
            NexoraCrypto.computeAuthProofHex(
                secret: Data(currentPin.utf8),
                serverNonce: serverNonce,
                clientNonce: clientNonce,
                deviceId: deviceId
            )
        case "TOKEN":
            savedToken.map {
                NexoraCrypto.computeAuthProofHex(
                    secret: $0,
                    serverNonce: serverNonce,
                    clientNonce: clientNonce,
                    deviceId: deviceId
                )
            }
        default:
            nil
        }

        guard let expected = expectedProofHex,
              let providedBytes = Data(hexString: proofHex),
              let expectedBytes = Data(hexString: expected),
              NexoraCrypto.constantTimeEquals(providedBytes, expectedBytes) else {
            rateLimiter.recordFailure(ip: peerIp)
            sendJsonLine(
                AuthResponseFrame(type: "AUTH_ERR", message: "Invalid 6-digit Pairing PIN.", sessionId: nil, pairTokenHex: nil, udpKeyHex: nil, inputMode: nil),
                to: fd
            )
            Darwin.close(fd)
            return
        }

        rateLimiter.reset(ip: peerIp)

        // Issue fresh session credentials and persist device trust token
        let newSessionId = max(1, NexoraCrypto.randomBytes(4).withUnsafeBytes { $0.load(as: UInt32.self) })
        let pairToken = savedToken ?? NexoraCrypto.randomBytes(32)
        let udpKey = NexoraCrypto.randomBytes(32)

        // Cleanly close any previous stale TCP connection before replacing session
        releaseAllInputsImmediately()
        stateLock.lock()
        let oldTcp = activeTcpFd
        trustedTokens[deviceId] = pairToken
        activeSessionId = newSessionId
        activeUdpKey = udpKey
        activeReplayWindow.reset()
        activeTcpFd = fd
        lastPacketReceivedAt = Date().timeIntervalSince1970
        activeClient = ConnectedControllerClient(
            sessionId: newSessionId,
            deviceId: deviceId,
            deviceName: deviceName,
            ipAddress: peerIp,
            activeProfileName: "Default",
            connectedAt: Date()
        )
        stateLock.unlock()

        if oldTcp >= 0 && oldTcp != fd {
            Darwin.close(oldTcp)
        }
        saveTrustStore()

        sendJsonLine(
            AuthResponseFrame(
                type: "AUTH_OK",
                message: nil,
                sessionId: newSessionId,
                pairTokenHex: pairToken.hexEncodedString(),
                udpKeyHex: udpKey.hexEncodedString(),
                inputMode: curMode.rawValue
            ),
            to: fd
        )
        publishTelemetry()

        // Remove 5s handshake timeout for long-lived control stream
        var noTimeout = timeval(tv_sec: 0, tv_usec: 0)
        setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &noTimeout, socklen_t(MemoryLayout<timeval>.size))

        while let controlLine = readBoundedTcpLine(fd: fd) {
            guard let obj = (try? JSONSerialization.jsonObject(with: Data(controlLine.utf8))) as? [String: Any],
                  let type = obj["type"] as? String else {
                continue
            }
            if type == "PROFILE_SYNC" {
                let profileName = String((obj["profileName"] as? String ?? "Custom").prefix(64))
                let preferXInput = (obj["preferXInput"] as? Bool) ?? true
                if let rawMap = obj["customKeyMappings"] as? [String: String] {
                    var sanitized: [String: String] = [:]
                    for (k, v) in rawMap.prefix(40) {
                        sanitized[String(k.prefix(24))] = String(v.prefix(24))
                    }
                    keyInjector.updateMappings(sanitized)
                }
                stateLock.lock()
                if activeSessionId == newSessionId {
                    activeClient?.activeProfileName = profileName
                    if !manualModeOverride || !preferXInput {
                        inputMode = preferXInput ? .crossoverXInput : .keyboardMouse
                    }
                }
                stateLock.unlock()
                publishTelemetry()
            } else if type == "BYE" {
                break
            }
        }

        // Clean up if this control socket is still the active session
        stateLock.lock()
        let stillActive = (activeSessionId == newSessionId)
        stateLock.unlock()
        if stillActive {
            disconnectActiveClient()
        } else {
            Darwin.close(fd)
        }
    }

    // MARK: - High-Frequency UDP Input Loop & 500ms Stuck-Input Watchdog

    private func setupUdpInputSource(fd: Int32) {
        let source = DispatchSource.makeReadSource(fileDescriptor: fd, queue: ioQueue)
        source.setEventHandler { [weak self] in
            guard let self else { return }
            var buf = [UInt8](repeating: 0, count: 128)
            while true {
                var peer = sockaddr_in()
                var peerLen = socklen_t(MemoryLayout<sockaddr_in>.size)
                let n = withUnsafeMutablePointer(to: &peer) { ptr in
                    ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                        Darwin.recvfrom(fd, &buf, buf.count, 0, sa, &peerLen)
                    }
                }
                if n <= 0 { break }
                guard n == NexoraPacketCodec.packetSize else { continue }
                let peerIp = Self.ipv4String(from: peer)
                guard LocalNetworkGuard.isAllowedPeerHost(peerIp) else { continue }

                self.stateLock.lock()
                let sessId = self.activeSessionId
                let uKey = self.activeUdpKey
                let mode = self.inputMode
                let replayWin = self.activeReplayWindow
                self.stateLock.unlock()

                guard sessId != 0, !uKey.isEmpty else { continue }
                let rawPacket = Data(buf.prefix(n))

                guard let verified = NexoraPacketCodec.decodeAndVerify(
                    rawPacket,
                    expectedSessionId: sessId,
                    udpSessionKey: uKey,
                    replayWindow: replayWin
                ) else {
                    continue
                }

                let now = Date().timeIntervalSince1970
                self.stateLock.lock()
                self.activeUdpPeerAddr = peer
                self.lastPacketReceivedAt = now
                self.packetsTotal &+= 1
                self.packetsInCurrentSecond += 1
                self.stateLock.unlock()

                switch verified.msgType {
                case .inputState:
                    self.applyVerifiedSnapshot(verified.snapshot, mode: mode)
                case .ping:
                    self.applyVerifiedSnapshot(verified.snapshot, mode: mode)
                    let pong = NexoraPacketCodec.encode(
                        msgType: .pong,
                        sessionId: sessId,
                        sequence: verified.sequence,
                        timestampUs: verified.timestampUs,
                        snapshot: .neutral,
                        udpSessionKey: uKey
                    )
                    self.sendUdp(pong, to: peer)
                case .disconnect:
                    self.disconnectActiveClient()
                case .pong, .rumble:
                    break
                }
            }
        }
        source.resume()
        udpSource = source
    }

    private func applyVerifiedSnapshot(_ snap: GamepadSnapshot, mode: CompanionInputMode) {
        stateLock.lock()
        latestSnapshot = snap
        stateLock.unlock()

        switch mode {
        case .crossoverXInput:
            xinputBridge.writeSnapshot(snap, inputActive: true, keyboardMouseActive: false)
        case .keyboardMouse:
            xinputBridge.writeSnapshot(
                snap,
                inputActive: false,
                keyboardMouseActive: true,
                keyMappings: keyInjector.currentMappings()
            )
            // Only fall back to macOS CGEvent when no CrossOver game is handling Win32 SendInput directly
            if !xinputBridge.isCrossOverGameActivelyPolling() {
                keyInjector.applySnapshot(snap)
            } else if keyInjector.currentlyHeldKeyCount > 0 {
                keyInjector.releaseAllHeldInputs()
            }
        }
    }

    private func setupWatchdogTimer() {
        let timer = DispatchSource.makeTimerSource(queue: ioQueue)
        timer.schedule(deadline: .now() + .milliseconds(100), repeating: .milliseconds(100))
        var tickCounter = 0

        timer.setEventHandler { [weak self] in
            guard let self else { return }
            tickCounter += 1
            let now = Date().timeIntervalSince1970

            self.stateLock.lock()
            let hasSession = (self.activeSessionId != 0)
            let elapsedSincePacket = now - self.lastPacketReceivedAt
            let wasNonNeutral = !self.latestSnapshot.isNeutral
            let peer = self.activeUdpPeerAddr
            let sessId = self.activeSessionId
            let uKey = self.activeUdpKey
            let mode = self.inputMode
            if tickCounter % 10 == 0 {
                self.packetsPerSec = self.packetsInCurrentSecond
                self.packetsInCurrentSecond = 0
            }
            self.stateLock.unlock()

            // 500ms Stuck-Input Fail-Safe: release all held keys & zero XInput if stream stalls!
            if hasSession && elapsedSincePacket > 0.50 {
                if wasNonNeutral || self.keyInjector.currentlyHeldKeyCount > 0 {
                    self.releaseAllInputsImmediately()
                } else {
                    self.xinputBridge.writeSnapshot(.neutral, inputActive: false, keyboardMouseActive: false)
                }
            } else if hasSession && mode == .crossoverXInput {
                // Keep shared XInput timestamp fresh even between packets
                self.stateLock.lock()
                let snap = self.latestSnapshot
                self.stateLock.unlock()
                self.xinputBridge.writeSnapshot(snap, inputActive: true, keyboardMouseActive: false)
            } else if hasSession && mode == .keyboardMouse {
                self.stateLock.lock()
                let snap = self.latestSnapshot
                self.stateLock.unlock()
                self.xinputBridge.writeSnapshot(
                    snap,
                    inputActive: false,
                    keyboardMouseActive: true,
                    keyMappings: self.keyInjector.currentMappings()
                )
            } else {
                self.xinputBridge.writeSnapshot(.neutral, inputActive: false, keyboardMouseActive: false)
            }

            // Forward any XInputSetState game rumble back to Android phone
            if hasSession, let peer, let rumble = self.xinputBridge.pollPendingRumble() {
                let packedMotors = (UInt16(rumble.leftMotor8) << 8) | UInt16(rumble.rightMotor8)
                self.rumbleSendSequence &+= 1
                let pkt = NexoraPacketCodec.encode(
                    msgType: .rumble,
                    sessionId: sessId,
                    sequence: self.rumbleSendSequence,
                    timestampUs: self.currentMicros(),
                    snapshot: .neutral,
                    udpSessionKey: uKey,
                    reserved: packedMotors
                )
                self.sendUdp(pkt, to: peer)
            }

            if tickCounter % 2 == 0 {
                self.publishTelemetry()
            }
        }
        timer.resume()
        watchdogTimer = timer
    }

    private func releaseAllInputsImmediately() {
        stateLock.lock()
        latestSnapshot = .neutral
        stateLock.unlock()
        keyInjector.releaseAllHeldInputs()
        xinputBridge.writeSnapshot(.neutral, inputActive: false)
    }

    private func sendUdp(_ data: Data, to peer: sockaddr_in) {
        guard udpFd >= 0 else { return }
        var mutablePeer = peer
        let peerLen = socklen_t(MemoryLayout<sockaddr_in>.size)
        data.withUnsafeBytes { rawBuf in
            guard let base = rawBuf.baseAddress else { return }
            _ = withUnsafePointer(to: &mutablePeer) { ptr in
                ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sa in
                    Darwin.sendto(udpFd, base, data.count, 0, sa, peerLen)
                }
            }
        }
    }

    // MARK: - Helpers & Persistence

    private func sendJsonLine<T: Encodable>(_ payload: T, to fd: Int32) {
        guard let encoded = try? JSONEncoder().encode(payload) else { return }
        var line = encoded
        line.append(0x0A)
        _ = line.withUnsafeBytes { ptr in
            Darwin.send(fd, ptr.baseAddress, line.count, 0)
        }
    }

    private func readBoundedTcpLine(fd: Int32) -> String? {
        var bytes: [UInt8] = []
        bytes.reserveCapacity(256)
        var byte: UInt8 = 0
        while true {
            let n = Darwin.recv(fd, &byte, 1, 0)
            if n <= 0 {
                return bytes.isEmpty ? nil : String(decoding: bytes, as: UTF8.self)
            }
            if byte == 0x0A { break }
            if byte != 0x0D {
                bytes.append(byte)
                if bytes.count > Self.maxTcpLineBytes {
                    return nil // Drop oversized frame immediately (DoS protection)
                }
            }
        }
        return String(decoding: bytes, as: UTF8.self)
    }

    private func loadTrustStore() {
        if let data = try? Data(contentsOf: trustFileURL),
           let decoded = try? JSONDecoder().decode(TrustedDevicesFile.self, from: data) {
            self.serverId = decoded.serverId
            var map: [String: Data] = [:]
            for (k, hex) in decoded.tokensByDeviceId {
                if let tokenData = Data(hexString: hex) {
                    map[k] = tokenData
                }
            }
            self.trustedTokens = map
            return
        }
        self.serverId = "mac-" + NexoraCrypto.randomBytes(6).hexEncodedString()
        saveTrustStore()
    }

    private func saveTrustStore() {
        stateLock.lock()
        let sid = serverId
        let hexMap = trustedTokens.mapValues { $0.hexEncodedString() }
        stateLock.unlock()

        let fileObj = TrustedDevicesFile(serverId: sid, tokensByDeviceId: hexMap)
        if let data = try? JSONEncoder().encode(fileObj) {
            try? data.write(to: trustFileURL, options: .atomic)
            _ = chmod(trustFileURL.path, S_IRUSR | S_IWUSR)
        }
    }

    private func publishTelemetry() {
        guard let cb = onTelemetryChanged else { return }
        cb(snapshotTelemetry())
    }

    private func currentMicros() -> UInt64 {
        UInt64(DispatchTime.now().uptimeNanoseconds / 1000)
    }

    private static func ipv4String(from addr: sockaddr_in) -> String {
        var copy = addr.sin_addr
        var buf = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
        guard inet_ntop(AF_INET, &copy, &buf, socklen_t(INET_ADDRSTRLEN)) != nil else {
            return ""
        }
        let nulIdx = buf.firstIndex(of: 0) ?? buf.endIndex
        let utf8 = buf[..<nulIdx].map { UInt8(bitPattern: $0) }
        return String(decoding: utf8, as: UTF8.self)
    }

    private static func escapeJson(_ s: String) -> String {
        s.replacingOccurrences(of: "\\", with: "\\\\")
         .replacingOccurrences(of: "\"", with: "\\\"")
    }

    public static func localLanIPv4Addresses() -> [String] {
        var result: [String] = []
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let first = ifaddr else { return result }
        defer { freeifaddrs(first) }

        var cursor: UnsafeMutablePointer<ifaddrs>? = first
        while let current = cursor {
            let interface = current.pointee
            let flags = Int32(interface.ifa_flags)
            if (flags & IFF_UP) != 0, (flags & IFF_LOOPBACK) == 0,
               let sa = interface.ifa_addr, sa.pointee.sa_family == UInt8(AF_INET) {
                let name = String(cString: interface.ifa_name)
                if name.hasPrefix("en") || name.hasPrefix("bridge") {
                    let sin = sa.withMemoryRebound(to: sockaddr_in.self, capacity: 1) { $0.pointee }
                    let ip = ipv4String(from: sin)
                    if LocalNetworkGuard.isAllowedPeerHost(ip) && !result.contains(ip) {
                        result.append(ip)
                    }
                }
            }
            cursor = interface.ifa_next
        }
        return result
    }
}
