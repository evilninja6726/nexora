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

    private static let orderedSlots: [String] = [
        "MOVE_UP", "MOVE_DOWN", "MOVE_LEFT", "MOVE_RIGHT",
        "A", "B", "X", "Y", "L1", "R1", "L2", "R2", "L3", "R3",
        "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "START", "SELECT", "HOME"
    ]

    private static func win32VkCode(for macKeyName: String) -> UInt8 {
        let k = macKeyName.uppercased()
        if k.count == 1, let ascii = k.utf8.first,
           (ascii >= 0x41 && ascii <= 0x5A) || (ascii >= 0x30 && ascii <= 0x39) {
            return ascii
        }
        return switch k {
        case "MOUSE_LEFT":   0x01
        case "MOUSE_RIGHT":  0x02
        case "MOUSE_MIDDLE": 0x04
        case "SCROLL_UP":    0xFE
        case "SCROLL_DOWN":  0xFF
        case "TAB":          0x09
        case "ENTER", "RETURN": 0x0D
        case "ESCAPE":       0x1B
        case "SPACE":        0x20
        case "LEFT_ARROW":   0x25
        case "UP_ARROW":     0x26
        case "RIGHT_ARROW":  0x27
        case "DOWN_ARROW":   0x28
        case "LEFT_SHIFT":   0xA0
        case "LEFT_CTRL":    0xA2
        case "LEFT_ALT":     0xA4
        default:             0x00
        }
    }

    public func isCrossOverGameActivelyPolling(maxAgeSeconds: TimeInterval = 1.5) -> Bool {
        let proofURL = ipcDirectory.appendingPathComponent("xinput_game_proof.bin")
        guard let attrs = try? FileManager.default.attributesOfItem(atPath: proofURL.path),
              let mtime = attrs[.modificationDate] as? Date else {
            return false
        }
        return Date().timeIntervalSince(mtime) <= maxAgeSeconds
    }

    public func writeSnapshot(
        _ snapshot: GamepadSnapshot,
        inputActive: Bool,
        keyboardMouseActive: Bool = false,
        keyMappings: [String: String]? = nil
    ) {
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
            raw[32] = keyboardMouseActive ? 1 : 0
            if let map = keyMappings {
                for (idx, slot) in Self.orderedSlots.enumerated() where idx < 21 {
                    if let name = map[slot] {
                        raw[33 + idx] = Self.win32VkCode(for: name)
                    }
                }
            }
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

    private static func isNexoraDll(at url: URL) -> Bool {
        guard let data = try? Data(contentsOf: url), data.count < 32_768 else {
            return false
        }
        return data.range(of: Data("xinput_state.bin".utf8)) != nil
    }

    private static func isBridgeActive(in dir: URL) -> Bool {
        isNexoraDll(at: dir.appendingPathComponent("xinput1_3.dll")) &&
        isNexoraDll(at: dir.appendingPathComponent("xinput1_4.dll"))
    }

    private static func findGameBinaryAndExe(in gameRoot: URL) -> (binDir: URL, exeURL: URL?) {
        let fm = FileManager.default
        let candidateBinDirs: [URL] = [
            gameRoot.appendingPathComponent("Binaries/Win64", isDirectory: true),
            gameRoot.appendingPathComponent("Engine/Binaries/Win64", isDirectory: true),
        ]
        for dir in candidateBinDirs where fm.fileExists(atPath: dir.path) {
            let exe = findPrimaryExe(in: gameRoot) ?? findPrimaryExe(in: dir)
            return (dir, exe)
        }
        // Check 1-level nested subfolder (e.g. "Tomb Raider GOTY/Tomb Raider/TombRaider.exe")
        if let children = try? fm.contentsOfDirectory(at: gameRoot, includingPropertiesForKeys: [.isDirectoryKey], options: [.skipsHiddenFiles]) {
            for child in children {
                let win64 = child.appendingPathComponent("Binaries/Win64", isDirectory: true)
                if fm.fileExists(atPath: win64.path) {
                    return (win64, findPrimaryExe(in: win64) ?? findPrimaryExe(in: gameRoot))
                }
                if let exe = findPrimaryExe(in: child) {
                    return (child, exe)
                }
            }
        }
        return (gameRoot, findPrimaryExe(in: gameRoot))
    }

    private static func findPrimaryExe(in dir: URL) -> URL? {
        guard let items = try? FileManager.default.contentsOfDirectory(atPath: dir.path) else { return nil }
        let ignored = ["unins", "crash", "dxsetup", "prereq", "redist", "fixer", "unitycrash"]
        let exes = items.filter { name in
            let low = name.lowercased()
            guard low.hasSuffix(".exe") else { return false }
            return !ignored.contains(where: { low.contains($0) })
        }.sorted()
        return exes.first.map { dir.appendingPathComponent($0) }
    }

    public static func discoverCrossOverTargets() -> [CrossOverTarget] {
        let fm = FileManager.default
        let home = fm.homeDirectoryForCurrentUser
        let bottlesRoot = home.appendingPathComponent("Library/Application Support/CrossOver/Bottles", isDirectory: true)
        let bottleNames = (try? fm.contentsOfDirectory(atPath: bottlesRoot.path))?.sorted().filter { !$0.hasPrefix(".") } ?? []

        var bottleURLs: [URL] = []
        for name in bottleNames {
            let url = bottlesRoot.appendingPathComponent(name, isDirectory: true)
            var isDir: ObjCBool = false
            if fm.fileExists(atPath: url.path, isDirectory: &isDir), isDir.boolValue {
                bottleURLs.append(url)
            }
        }
        guard let defaultBottle = bottleURLs.first else { return [] }

        var targets: [CrossOverTarget] = []
        var seenGameDirs: Set<String> = []

        // 1. Add CrossOver Bottles themselves (verifying actual NEXORA DLL signature in system32!)
        for bottleURL in bottleURLs {
            let name = bottleURL.lastPathComponent
            let sys32 = bottleURL.appendingPathComponent("drive_c/windows/system32", isDirectory: true)
            let installed = isBridgeActive(in: sys32)
            targets.append(
                CrossOverTarget(
                    id: "bottle-\(name)",
                    displayName: "\(name) (CrossOver Bottle)",
                    bottlePath: bottleURL,
                    gameBinariesPath: nil,
                    gameExecutablePath: nil,
                    isBridgeInstalled: installed
                )
            )
        }

        // 2. Auto-scan all game folders inside ~/personal/games and ~/Games
        let gamesSearchRoots = [
            home.appendingPathComponent("personal/games", isDirectory: true),
            home.appendingPathComponent("Games", isDirectory: true),
        ]
        for root in gamesSearchRoots {
            guard let gameFolders = try? fm.contentsOfDirectory(at: root, includingPropertiesForKeys: [.isDirectoryKey], options: [.skipsHiddenFiles]) else {
                continue
            }
            for folder in gameFolders.sorted(by: { $0.lastPathComponent < $1.lastPathComponent }) {
                var isDir: ObjCBool = false
                guard fm.fileExists(atPath: folder.path, isDirectory: &isDir), isDir.boolValue else { continue }
                let (binDir, exeURL) = findGameBinaryAndExe(in: folder)
                guard exeURL != nil else { continue }
                if seenGameDirs.contains(binDir.path) { continue }
                seenGameDirs.insert(binDir.path)

                let matchingBottle = bottleURLs.first { $0.lastPathComponent.caseInsensitiveCompare(folder.lastPathComponent) == .orderedSame } ?? defaultBottle
                let sys32 = matchingBottle.appendingPathComponent("drive_c/windows/system32", isDirectory: true)
                let installed = isBridgeActive(in: binDir) && isBridgeActive(in: sys32)

                targets.append(
                    CrossOverTarget(
                        id: "game-\(folder.lastPathComponent)",
                        displayName: folder.lastPathComponent,
                        bottlePath: matchingBottle,
                        gameBinariesPath: binDir,
                        gameExecutablePath: exeURL,
                        isBridgeInstalled: installed
                    )
                )
            }
        }
        return targets
    }

    public static func installBridgeIntoCustomFolder(_ folderURL: URL) throws -> String {
        guard let dllDir = locateBundledDllDirectory() else {
            throw NSError(domain: "NEXORA", code: 1, userInfo: [NSLocalizedDescriptionKey: "Bundled controller files not found."])
        }
        let (binDir, _) = findGameBinaryAndExe(in: folderURL)
        let dllNames = ["xinput1_3.dll", "xinput1_4.dll", "xinput9_1_0.dll"]
        try deployDllSet(from: dllDir, to: binDir, dllNames: dllNames)
        // Also repair all CrossOver bottles' system32 in case DirectX overwrote xinput1_3.dll
        for target in discoverCrossOverTargets() where target.id.hasPrefix("bottle-") {
            try? installBridge(into: target, dllSourceDir: dllDir)
        }
        return folderURL.lastPathComponent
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

        for name in dllNames {
            let src = srcDir.appendingPathComponent(name)
            guard fm.fileExists(atPath: src.path) else { continue }
            let dst = destDir.appendingPathComponent(name)
            let bak = destDir.appendingPathComponent("\(name).nexora.bak")

            if fm.fileExists(atPath: dst.path) {
                // Back up original non-NEXORA DLL if no backup exists yet
                if !isNexoraDll(at: dst) && !fm.fileExists(atPath: bak.path) {
                    try fm.moveItem(at: dst, to: bak)
                } else {
                    try fm.removeItem(at: dst)
                }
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
