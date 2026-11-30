import CryptoKit
import Foundation

public enum NexoraMessageType: UInt8, Sendable {
    case inputState = 0x01
    case ping       = 0x02
    case pong       = 0x03
    case rumble     = 0x04
    case disconnect = 0x05
}

public enum NexoraButtons {
    public static let dpadUp: UInt16     = 0x0001
    public static let dpadDown: UInt16   = 0x0002
    public static let dpadLeft: UInt16   = 0x0004
    public static let dpadRight: UInt16  = 0x0008
    public static let start: UInt16      = 0x0010
    public static let selectBack: UInt16 = 0x0020
    public static let l3: UInt16         = 0x0040
    public static let r3: UInt16         = 0x0080
    public static let l1: UInt16         = 0x0100
    public static let r1: UInt16         = 0x0200
    public static let homeGuide: UInt16  = 0x0400
    public static let a: UInt16          = 0x1000
    public static let b: UInt16          = 0x2000
    public static let x: UInt16          = 0x4000
    public static let y: UInt16          = 0x8000
    public static let validMask: UInt16  = 0xF7FF
}

public struct GamepadSnapshot: Equatable, Sendable {
    public var buttons: UInt16
    public var leftTrigger: UInt8
    public var rightTrigger: UInt8
    public var leftStickX: Int16
    public var leftStickY: Int16
    public var rightStickX: Int16
    public var rightStickY: Int16

    public init(
        buttons: UInt16 = 0,
        leftTrigger: UInt8 = 0,
        rightTrigger: UInt8 = 0,
        leftStickX: Int16 = 0,
        leftStickY: Int16 = 0,
        rightStickX: Int16 = 0,
        rightStickY: Int16 = 0
    ) {
        self.buttons = buttons
        self.leftTrigger = leftTrigger
        self.rightTrigger = rightTrigger
        self.leftStickX = leftStickX
        self.leftStickY = leftStickY
        self.rightStickX = rightStickX
        self.rightStickY = rightStickY
    }

    public static let neutral = GamepadSnapshot()

    public var isNeutral: Bool {
        buttons == 0 && leftTrigger == 0 && rightTrigger == 0 &&
        leftStickX == 0 && leftStickY == 0 && rightStickX == 0 && rightStickY == 0
    }
}

public struct VerifiedNexoraDatagram: Equatable, Sendable {
    public let msgType: NexoraMessageType
    public let sessionId: UInt32
    public let sequence: UInt32
    public let timestampUs: UInt64
    public let snapshot: GamepadSnapshot
    public let reserved: UInt16
}

public enum LocalNetworkGuard {
    /// Strictly enforces local Wi-Fi / RFC1918 / loopback peers and blocks public IPs or cloud metadata.
    public static func isAllowedPeerHost(_ rawHost: String) -> Bool {
        var host = rawHost.trimmingCharacters(in: .whitespacesAndNewlines)
        if let pct = host.firstIndex(of: "%") {
            host = String(host[..<pct])
        }
        if host.hasPrefix("::ffff:") {
            host = String(host.dropFirst("::ffff:".count))
        }
        if host.isEmpty || host.count > 64 { return false }
        if host == "::1" || host.lowercased() == "localhost" { return true }
        if host.lowercased().hasPrefix("fe80:") { return true }

        let parts = host.split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count == 4 else { return false }
        var octets: [Int] = []
        octets.reserveCapacity(4)
        for p in parts {
            guard let v = Int(p), (0...255).contains(v) else { return false }
            octets.append(v)
        }
        let a = octets[0], b = octets[1], c = octets[2], d = octets[3]
        if a == 169 && b == 254 && c == 169 && d == 254 { return false } // Cloud metadata blocked
        if a == 127 { return true }
        if a == 10 { return true }
        if a == 172 && (16...31).contains(b) { return true }
        if a == 192 && b == 168 { return true }
        if a == 169 && b == 254 { return true }
        return false
    }
}

public enum NexoraCrypto {
    public static func hmacSHA256(key: Data, message: Data) -> Data {
        let symKey = SymmetricKey(data: key)
        let mac = HMAC<SHA256>.authenticationCode(for: message, using: symKey)
        return Data(mac)
    }

    public static func computeAuthProofHex(
        secret: Data,
        serverNonce: String,
        clientNonce: String,
        deviceId: String
    ) -> String {
        let payload = Data("\(serverNonce):\(clientNonce):\(deviceId)".utf8)
        return hmacSHA256(key: secret, message: payload).hexEncodedString()
    }

    public static func constantTimeEquals(_ a: Data, _ b: Data) -> Bool {
        guard a.count == b.count else { return false }
        var diff: UInt8 = 0
        for i in 0..<a.count {
            diff |= (a[a.startIndex + i] ^ b[b.startIndex + i])
        }
        return diff == 0
    }

    public static func randomBytes(_ count: Int) -> Data {
        var bytes = [UInt8](repeating: 0, count: count)
        _ = SecRandomCopyBytes(kSecRandomDefault, count, &bytes)
        return Data(bytes)
    }

    public static func generateSixDigitPin() -> String {
        let raw = randomBytes(4).withUnsafeBytes { $0.load(as: UInt32.self) }
        let code = 100_000 + Int(raw % 900_000)
        return String(code)
    }
}

extension Data {
    public func hexEncodedString() -> String {
        let hexDigits = Array("0123456789abcdef".utf8)
        var chars = [UInt8]()
        chars.reserveCapacity(count * 2)
        for byte in self {
            chars.append(hexDigits[Int(byte >> 4)])
            chars.append(hexDigits[Int(byte & 0x0F)])
        }
        return String(decoding: chars, as: UTF8.self)
    }

    public init?(hexString: String) {
        let clean = hexString.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty, clean.count % 2 == 0 else { return nil }
        var data = Data(capacity: clean.count / 2)
        var index = clean.startIndex
        while index < clean.endIndex {
            let next = clean.index(index, offsetBy: 2)
            guard let byte = UInt8(clean[index..<next], radix: 16) else { return nil }
            data.append(byte)
            index = next
        }
        self = data
    }
}

public final class ReplayWindow: @unchecked Sendable {
    private let lock = NSLock()
    private var highestSeq: UInt64 = 0
    private var bitmap: UInt64 = 0

    public init() {}

    public func accept(_ sequence: UInt32) -> Bool {
        let seq = UInt64(sequence)
        guard seq > 0 else { return false }
        lock.lock()
        defer { lock.unlock() }

        if highestSeq == 0 {
            highestSeq = seq
            bitmap = 1
            return true
        }
        if seq > highestSeq {
            let diff = seq - highestSeq
            bitmap = diff >= 64 ? 1 : ((bitmap << diff) | 1)
            highestSeq = seq
            return true
        }
        let back = highestSeq - seq
        if back >= 64 { return false }
        let mask: UInt64 = 1 << back
        if (bitmap & mask) != 0 { return false }
        bitmap |= mask
        return true
    }

    public func reset() {
        lock.lock()
        highestSeq = 0
        bitmap = 0
        lock.unlock()
    }
}

public final class AuthRateLimiter: @unchecked Sendable {
    private let lock = NSLock()
    private var failuresByIp: [String: [TimeInterval]] = [:]
    private let maxFailures: Int
    private let windowSeconds: TimeInterval

    public init(maxFailures: Int = 5, windowSeconds: TimeInterval = 60.0) {
        self.maxFailures = maxFailures
        self.windowSeconds = windowSeconds
    }

    public func isAllowed(ip: String, now: TimeInterval = Date().timeIntervalSince1970) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        let recent = (failuresByIp[ip] ?? []).filter { now - $0 < windowSeconds }
        failuresByIp[ip] = recent
        return recent.count < maxFailures
    }

    public func recordFailure(ip: String, now: TimeInterval = Date().timeIntervalSince1970) {
        lock.lock()
        var recent = (failuresByIp[ip] ?? []).filter { now - $0 < windowSeconds }
        recent.append(now)
        failuresByIp[ip] = recent
        lock.unlock()
    }

    public func reset(ip: String) {
        lock.lock()
        failuresByIp.removeValue(forKey: ip)
        lock.unlock()
    }
}

public enum NexoraPacketCodec {
    public static let packetSize = 44
    public static let headerPayloadSize = 36
    public static let tagSize = 8
    public static let magic: UInt32 = 0x4E585250 // "NXRP"
    public static let version: UInt8 = 0x01

    public static func encode(
        msgType: NexoraMessageType,
        sessionId: UInt32,
        sequence: UInt32,
        timestampUs: UInt64,
        snapshot: GamepadSnapshot,
        udpSessionKey: Data,
        reserved: UInt16 = 0
    ) -> Data {
        var data = Data(capacity: packetSize)
        data.appendBigEndian(magic)
        data.append(version)
        data.append(msgType.rawValue)
        data.appendBigEndian(sessionId)
        data.appendBigEndian(sequence)
        data.appendBigEndian(timestampUs)
        data.appendBigEndian(snapshot.buttons & NexoraButtons.validMask)
        data.append(snapshot.leftTrigger)
        data.append(snapshot.rightTrigger)
        data.appendBigEndian(UInt16(bitPattern: snapshot.leftStickX))
        data.appendBigEndian(UInt16(bitPattern: snapshot.leftStickY))
        data.appendBigEndian(UInt16(bitPattern: snapshot.rightStickX))
        data.appendBigEndian(UInt16(bitPattern: snapshot.rightStickY))
        data.appendBigEndian(reserved)

        let fullMac = NexoraCrypto.hmacSHA256(key: udpSessionKey, message: data)
        data.append(fullMac.prefix(tagSize))
        return data
    }

    public static func decodeAndVerify(
        _ data: Data,
        expectedSessionId: UInt32,
        udpSessionKey: Data,
        replayWindow: ReplayWindow? = nil
    ) -> VerifiedNexoraDatagram? {
        guard data.count == packetSize, !udpSessionKey.isEmpty else { return nil }

        let magicVal = data.readUInt32BE(at: 0)
        guard magicVal == magic else { return nil }
        guard data[data.startIndex + 4] == version else { return nil }
        guard let msgType = NexoraMessageType(rawValue: data[data.startIndex + 5]) else { return nil }

        let sessionId = data.readUInt32BE(at: 6)
        guard sessionId == expectedSessionId else { return nil }

        let headerSlice = data.prefix(headerPayloadSize)
        let expectedTag = NexoraCrypto.hmacSHA256(key: udpSessionKey, message: headerSlice).prefix(tagSize)
        let actualTag = data.suffix(tagSize)
        guard NexoraCrypto.constantTimeEquals(Data(expectedTag), Data(actualTag)) else { return nil }

        let seq = data.readUInt32BE(at: 10)
        if let replayWindow, !replayWindow.accept(seq) {
            return nil
        }

        let tsUs = data.readUInt64BE(at: 14)
        let buttons = data.readUInt16BE(at: 22) & NexoraButtons.validMask
        let lt = data[data.startIndex + 24]
        let rt = data[data.startIndex + 25]
        let lx = Int16(bitPattern: data.readUInt16BE(at: 26))
        let ly = Int16(bitPattern: data.readUInt16BE(at: 28))
        let rx = Int16(bitPattern: data.readUInt16BE(at: 30))
        let ry = Int16(bitPattern: data.readUInt16BE(at: 32))
        let reserved = data.readUInt16BE(at: 34)

        return VerifiedNexoraDatagram(
            msgType: msgType,
            sessionId: sessionId,
            sequence: seq,
            timestampUs: tsUs,
            snapshot: GamepadSnapshot(
                buttons: buttons,
                leftTrigger: lt,
                rightTrigger: rt,
                leftStickX: lx,
                leftStickY: ly,
                rightStickX: rx,
                rightStickY: ry
            ),
            reserved: reserved
        )
    }
}

private extension Data {
    mutating func appendBigEndian(_ v: UInt16) {
        var be = v.bigEndian
        Swift.withUnsafeBytes(of: &be) { append(contentsOf: $0) }
    }

    mutating func appendBigEndian(_ v: UInt32) {
        var be = v.bigEndian
        Swift.withUnsafeBytes(of: &be) { append(contentsOf: $0) }
    }

    mutating func appendBigEndian(_ v: UInt64) {
        var be = v.bigEndian
        Swift.withUnsafeBytes(of: &be) { append(contentsOf: $0) }
    }

    func readUInt16BE(at offset: Int) -> UInt16 {
        let s = startIndex + offset
        return (UInt16(self[s]) << 8) | UInt16(self[s + 1])
    }

    func readUInt32BE(at offset: Int) -> UInt32 {
        let s = startIndex + offset
        return (UInt32(self[s]) << 24) |
               (UInt32(self[s + 1]) << 16) |
               (UInt32(self[s + 2]) << 8) |
               UInt32(self[s + 3])
    }

    func readUInt64BE(at offset: Int) -> UInt64 {
        let hi = UInt64(readUInt32BE(at: offset))
        let lo = UInt64(readUInt32BE(at: offset + 4))
        return (hi << 32) | lo
    }
}
