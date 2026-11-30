import Darwin
import Foundation

public struct CrossOverTarget: Identifiable, Equatable, Sendable {
    public let id: String
    public let displayName: String
    public let bottlePath: URL
    public let gameBinariesPath: URL?
    public let gameExecutablePath: URL?
    public var isBridgeInstalled: Bool

    public init(
        id: String,
        displayName: String,
        bottlePath: URL,
        gameBinariesPath: URL?,
        gameExecutablePath: URL?,
        isBridgeInstalled: Bool
    ) {
        self.id = id
        self.displayName = displayName
        self.bottlePath = bottlePath
        self.gameBinariesPath = gameBinariesPath
        self.gameExecutablePath = gameExecutablePath
        self.isBridgeInstalled = isBridgeInstalled
    }
}

/// Manages the lock-free 64-byte shared state file (`~/Library/Application Support/NEXORA/xinput_state.bin`)
/// read by `nexora_xinput.dll` inside CrossOver bottles (`Y:\Library\Application Support\NEXORA\xinput_state.bin`),
/// plus bidirectional XInput rumble readback and one-click CrossOver bottle/game bridge installation.
public final class XInputBridgeManager: @unchecked Sendable {
    public static let stateMagic: UInt32 = 0x4E585241  // "NXRA"
    public static let rumbleMagic: UInt32 = 0x4E585242 // "NXRB"
    public static let sharedStateBytes = 64

    public let ipcDirectory: URL
    public let stateFileURL: URL
    public let rumbleFileURL: URL

    private let lock = NSLock()
    private var stateFd: Int32 = -1
    private var packetCounter: UInt32 = 0
    private var lastRumbleSeq: UInt32 = 0
    private var virtualPadPlugged: Bool = true

    public init(baseDirectory: URL? = nil) {
        let defaultDir = FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/Application Support/NEXORA", isDirectory: true)
        self.ipcDirectory = baseDirectory ?? defaultDir
        self.stateFileURL = ipcDirectory.appendingPathComponent("xinput_state.bin")
        self.rumbleFileURL = ipcDirectory.appendingPathComponent("xinput_rumble.bin")
        ensureStateFileReady()
        writeSnapshot(.neutral, inputActive: false)
    }

    deinit {
        setVirtualPadPlugged(false)
        lock.lock()
        if stateFd >= 0 {
            Darwin.close(stateFd)
            stateFd = -1
        }
        lock.unlock()
    }

    public func setVirtualPadPlugged(_ plugged: Bool) {
        lock.lock()
        virtualPadPlugged = plugged
        lock.unlock()
        writeSnapshot(.neutral, inputActive: false)
    }

    public func writeSnapshot(_ snapshot: GamepadSnapshot, inputActive: Bool) {
        lock.lock()
        defer { lock.unlock() }

        if stateFd < 0 {
            ensureStateFileReadyLocked()
            if stateFd < 0 { return }
        }

        packetCounter &+= 1
        let nowUnixMs = UInt64(Date().timeIntervalSince1970 * 1000.0)

        var block = [UInt8](repeating: 0, count: Self.sharedStateBytes)
        block.withUnsafeMutableBytes { raw in
            raw.storeBytes(of: Self.stateMagic.littleEndian, toByteOffset: 0, as: UInt32.self)
            raw.storeBytes(of: UInt16(1).littleEndian, toByteOffset: 4, as: UInt16.self)
            raw[6] = virtualPadPlugged ? 1 : 0
            raw[7] = inputActive ? 1 : 0
            raw.storeBytes(of: nowUnixMs.littleEndian, toByteOffset: 8, as: UInt64.self)
            raw.storeBytes(of: packetCounter.littleEndian, toByteOffset: 16, as: UInt32.self)
            raw.storeBytes(of: snapshot.buttons.littleEndian, toByteOffset: 20, as: UInt16.self)
            raw[22] = snapshot.leftTrigger
            raw[23] = snapshot.rightTrigger
            raw.storeBytes(of: snapshot.leftStickX.littleEndian, toByteOffset: 24, as: Int16.self)
            raw.storeBytes(of: snapshot.leftStickY.littleEndian, toByteOffset: 26, as: Int16.self)
            raw.storeBytes(of: snapshot.rightStickX.littleEndian, toByteOffset: 28, as: Int16.self)
            raw.storeBytes(of: snapshot.rightStickY.littleEndian, toByteOffset: 30, as: Int16.self)
        }

        _ = block.withUnsafeBytes { ptr in
            Darwin.pwrite(stateFd, ptr.baseAddress, Self.sharedStateBytes, 0)
        }
    }

    /// Reads any newly written XInputSetState rumble frame from the running CrossOver game.
    public func pollPendingRumble() -> (leftMotor8: UInt8, rightMotor8: UInt8)? {
        guard let data = try? Data(contentsOf: rumbleFileURL), data.count >= 12 else {
            return nil
        }
        let magic = data.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 0, as: UInt32.self).littleEndian }
        guard magic == Self.rumbleMagic else { return nil }
        let left16 = data.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 4, as: UInt16.self).littleEndian }
        let right16 = data.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 6, as: UInt16.self).littleEndian }
        let seq = data.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 8, as: UInt32.self).littleEndian }

        lock.lock()
        let isNew = seq != lastRumbleSeq
        if isNew { lastRumbleSeq = seq }
        lock.unlock()

        guard isNew else { return nil }
        return (UInt8(left16 >> 8), UInt8(right16 >> 8))
    }

    private func ensureStateFileReady() {
        lock.lock()
        defer { lock.unlock() }
        ensureStateFileReadyLocked()
    }

    private func ensureStateFileReadyLocked() {
        try? FileManager.default.createDirectory(
            at: ipcDirectory,
            withIntermediateDirectories: true,
            attributes: [.posixPermissions: 0o700]
        )
        let fd = Darwin.open(stateFileURL.path, O_RDWR | O_CREAT, S_IRUSR | S_IWUSR)
        if fd >= 0 {
            _ = Darwin.ftruncate(fd, off_t(Self.sharedStateBytes))
            stateFd = fd
        }
    }

    // MARK: - CrossOver Bottle & Game Bridge Discovery / Installation

    public static func locateBundledDllDirectory() -> URL? {
        let candidates: [URL?] = [
            Bundle.main.resourceURL?.appendingPathComponent("xinput-bridge", isDirectory: true),
            URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
                .appendingPathComponent("crossover-xinput-bridge/out", isDirectory: true),
            URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
                .deletingLastPathComponent()
                .appendingPathComponent("crossover-xinput-bridge/out", isDirectory: true),
        ]
        for case let url? in candidates {
            if FileManager.default.fileExists(atPath: url.appendingPathComponent("xinput1_3.dll").path) {
                return url
            }
        }
        return nil
    }

    public static func discoverCrossOverTargets() -> [CrossOverTarget] {
        let fm = FileManager.default
        let home = fm.homeDirectoryForCurrentUser
        let bottlesRoot = home.appendingPathComponent("Library/Application Support/CrossOver/Bottles", isDirectory: true)
        guard let bottleNames = try? fm.contentsOfDirectory(atPath: bottlesRoot.path) else {
            return []
        }

        let gamesSearchRoots = [
            home.appendingPathComponent("personal/games", isDirectory: true),
            home.appendingPathComponent("Games", isDirectory: true),
        ]

        var targets: [CrossOverTarget] = []
        for name in bottleNames.sorted() where !name.hasPrefix(".") {
            let bottleURL = bottlesRoot.appendingPathComponent(name, isDirectory: true)
            var isDir: ObjCBool = false
            guard fm.fileExists(atPath: bottleURL.path, isDirectory: &isDir), isDir.boolValue else { continue }

            var matchedBinDir: URL?
            var matchedExe: URL?
            for root in gamesSearchRoots {
                let candidateGameRoot = root.appendingPathComponent(name, isDirectory: true)
                let win64 = candidateGameRoot.appendingPathComponent("Binaries/Win64", isDirectory: true)
                if fm.fileExists(atPath: win64.path) {
                    matchedBinDir = win64
                    if let items = try? fm.contentsOfDirectory(atPath: win64.path),
                       let exeName = items.first(where: { $0.lowercased().hasSuffix(".exe") }) {
                        matchedExe = win64.appendingPathComponent(exeName)
                    }
                    break
                } else if fm.fileExists(atPath: candidateGameRoot.path) {
                    matchedBinDir = candidateGameRoot
                    if let items = try? fm.contentsOfDirectory(atPath: candidateGameRoot.path),
                       let exeName = items.first(where: { $0.lowercased().hasSuffix(".exe") }) {
                        matchedExe = candidateGameRoot.appendingPathComponent(exeName)
                    }
                    break
                }
            }

            let markerInSys32 = bottleURL.appendingPathComponent("drive_c/windows/system32/nexora_xinput.installed")
            let markerInGame = matchedBinDir?.appendingPathComponent("nexora_xinput.installed")
            let installed = fm.fileExists(atPath: markerInSys32.path) ||
                (markerInGame.map { fm.fileExists(atPath: $0.path) } ?? false)

            targets.append(
                CrossOverTarget(
                    id: name,
                    displayName: name,
                    bottlePath: bottleURL,
                    gameBinariesPath: matchedBinDir,
                    gameExecutablePath: matchedExe,
                    isBridgeInstalled: installed
                )
            )
        }
        return targets
    }

    public static func installBridge(into target: CrossOverTarget, dllSourceDir: URL) throws {
        let fm = FileManager.default
        let dllNames = ["xinput1_3.dll", "xinput1_4.dll", "xinput9_1_0.dll"]

        // 1. Install into bottle system32
        let sys32 = target.bottlePath.appendingPathComponent("drive_c/windows/system32", isDirectory: true)
        if fm.fileExists(atPath: sys32.path) {
            try deployDllSet(from: dllSourceDir, to: sys32, dllNames: dllNames)
        }

        // 2. If game has its own Binaries/Win64 folder (which Windows searches before system32!), back up and deploy there too
        if let gameBin = target.gameBinariesPath, fm.fileExists(atPath: gameBin.path) {
            try deployDllSet(from: dllSourceDir, to: gameBin, dllNames: dllNames)
        }

        // 3. Ensure Wine DllOverrides in bottle user.reg sets native,builtin for xinput1_3 / 1_4 / 9_1_0
        let userReg = target.bottlePath.appendingPathComponent("user.reg")
        if fm.fileExists(atPath: userReg.path),
           var regText = try? String(contentsOf: userReg, encoding: .utf8),
           !regText.contains("\"*xinput1_3\"=\"native,builtin\"") {
            let entries = "\"*xinput1_3\"=\"native,builtin\"\n\"*xinput1_4\"=\"native,builtin\"\n\"*xinput9_1_0\"=\"native,builtin\"\n"
            if let range = regText.range(of: "[Software\\\\Wine\\\\DllOverrides]") {
                if let lineEnd = regText[range.upperBound...].firstIndex(of: "\n") {
                    let afterHeader = regText.index(after: lineEnd)
                    if regText[afterHeader...].hasPrefix("#time="),
                       let afterTime = regText[afterHeader...].firstIndex(of: "\n") {
                        regText.insert(contentsOf: entries, at: regText.index(after: afterTime))
                    } else {
                        regText.insert(contentsOf: entries, at: afterHeader)
                    }
                    try regText.write(to: userReg, atomically: true, encoding: .utf8)
                }
            }
        }
    }

    public static func uninstallBridge(from target: CrossOverTarget) throws {
        let dllNames = ["xinput1_3.dll", "xinput1_4.dll", "xinput9_1_0.dll"]
        let sys32 = target.bottlePath.appendingPathComponent("drive_c/windows/system32", isDirectory: true)
        restoreDllSet(in: sys32, dllNames: dllNames)
        if let gameBin = target.gameBinariesPath {
            restoreDllSet(in: gameBin, dllNames: dllNames)
        }
    }

    private static func deployDllSet(from srcDir: URL, to destDir: URL, dllNames: [String]) throws {
        let fm = FileManager.default
        let marker = destDir.appendingPathComponent("nexora_xinput.installed")
        let alreadyInstalled = fm.fileExists(atPath: marker.path)

        for name in dllNames {
            let src = srcDir.appendingPathComponent(name)
            guard fm.fileExists(atPath: src.path) else { continue }
            let dst = destDir.appendingPathComponent(name)
            let bak = destDir.appendingPathComponent("\(name).nexora.bak")

            if fm.fileExists(atPath: dst.path) && !alreadyInstalled && !fm.fileExists(atPath: bak.path) {
                try fm.moveItem(at: dst, to: bak)
            } else if fm.fileExists(atPath: dst.path) {
                try fm.removeItem(at: dst)
            }
            try fm.copyItem(at: src, to: dst)
        }
        try Data("NEXORA_XINPUT_V1\n".utf8).write(to: marker, options: .atomic)
    }

    private static func restoreDllSet(in destDir: URL, dllNames: [String]) {
        let fm = FileManager.default
        let marker = destDir.appendingPathComponent("nexora_xinput.installed")
        guard fm.fileExists(atPath: marker.path) else { return }

        for name in dllNames {
            let dst = destDir.appendingPathComponent(name)
            let bak = destDir.appendingPathComponent("\(name).nexora.bak")
            try? fm.removeItem(at: dst)
            if fm.fileExists(atPath: bak.path) {
                try? fm.moveItem(at: bak, to: dst)
            }
        }
        try? fm.removeItem(at: marker)
    }
}
