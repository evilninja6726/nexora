import AppKit
import Foundation
import NexoraCore
import Observation

@MainActor
@Observable
public final class CompanionViewModel {
    public private(set) var telemetry = CompanionTelemetry()
    public private(set) var crossoverTargets: [CrossOverTarget] = []
    public private(set) var isAccessibilityTrusted: Bool = AccessibilityPermissionHelper.isTrusted()
    public private(set) var statusBanner: String? = nil
    public var keyMappings: [String: String] = MacKeyCatalog.defaultOutlast2Mappings()

    private let server = NexoraCompanionServer()
    private var permissionPollTask: Task<Void, Never>?

    public init() {
        server.onTelemetryChanged = { [weak self] snap in
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.telemetry = snap
                self.keyMappings = self.server.keyInjector.currentMappings()
            }
        }
        startServer()
        refreshCrossOverTargets()
        startAccessibilityMonitor()
    }

    public func startServer() {
        do {
            try server.start()
            telemetry = server.snapshotTelemetry()
            statusBanner = nil
        } catch {
            statusBanner = "Server bind error: \(error.localizedDescription)"
        }
    }

    public func restartServer() {
        server.stop()
        startServer()
    }

    public func disconnectController() {
        server.disconnectActiveClient()
    }

    public func regeneratePin() {
        _ = server.regeneratePin()
    }

    public func selectInputMode(_ mode: CompanionInputMode) {
        server.setInputMode(mode)
    }

    public func updateKeyMapping(slot: String, keyName: String) {
        var next = keyMappings
        next[slot] = keyName
        keyMappings = next
        server.keyInjector.updateMappings(next)
    }

    public func resetKeyMappingsToOutlast2() {
        let defaults = MacKeyCatalog.defaultOutlast2Mappings()
        keyMappings = defaults
        server.keyInjector.updateMappings(defaults)
    }

    public func refreshCrossOverTargets() {
        crossoverTargets = XInputBridgeManager.discoverCrossOverTargets()
    }

    public func toggleBridgeInstallation(for target: CrossOverTarget) {
        do {
            if target.isBridgeInstalled {
                try XInputBridgeManager.uninstallBridge(from: target)
                statusBanner = "Restored original DLLs in \(target.displayName)."
            } else {
                guard let dllDir = XInputBridgeManager.locateBundledDllDirectory() else {
                    statusBanner = "Bundled XInput bridge DLLs not found."
                    return
                }
                try XInputBridgeManager.installBridge(into: target, dllSourceDir: dllDir)
                statusBanner = "Installed NEXORA 64-bit XInput Gamepad Bridge into \(target.displayName)!"
            }
            refreshCrossOverTargets()
        } catch {
            statusBanner = "Bridge error: \(error.localizedDescription)"
        }
    }

    public func launchGameInCrossOver(_ target: CrossOverTarget) {
        guard let exe = target.gameExecutablePath else {
            NSWorkspace.shared.open(URL(fileURLWithPath: "/Applications/CrossOver.app"))
            return
        }
        let cxRoot = "/Applications/CrossOver.app/Contents/SharedSupport/CrossOver"
        let wineloader = URL(fileURLWithPath: "\(cxRoot)/CrossOver-Hosted Application/wineloader")
        guard FileManager.default.isExecutableFile(atPath: wineloader.path) else {
            NSWorkspace.shared.open(URL(fileURLWithPath: "/Applications/CrossOver.app"))
            return
        }
        let proc = Process()
        proc.executableURL = wineloader
        proc.arguments = [exe.path]
        var env = ProcessInfo.processInfo.environment
        env["CX_ROOT"] = cxRoot
        env["WINEPREFIX"] = target.bottlePath.path
        env["WINEDLLOVERRIDES"] = "xinput1_3,xinput1_4,xinput9_1_0=n,b"
        proc.environment = env
        if let dir = target.gameBinariesPath {
            proc.currentDirectoryURL = dir
        }
        try? proc.run()
        statusBanner = "Launching \(target.displayName) via CrossOver..."
    }

    public func promptAccessibility() {
        _ = AccessibilityPermissionHelper.promptForAccessibility()
        if let url = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility") {
            NSWorkspace.shared.open(url)
        }
    }

    private func startAccessibilityMonitor() {
        permissionPollTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(2))
                guard let self else { break }
                self.isAccessibilityTrusted = AccessibilityPermissionHelper.isTrusted()
            }
        }
    }
}
