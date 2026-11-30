import NexoraCore
import SwiftUI

public struct CompanionMainView: View {
    @Bindable var vm: CompanionViewModel

    private let obsidianBg = Color(red: 0.03, green: 0.035, blue: 0.07)
    private let cardBg = Color(red: 0.08, green: 0.095, blue: 0.17)
    private let cardElevated = Color(red: 0.11, green: 0.13, blue: 0.23)
    private let borderCol = Color(red: 0.17, green: 0.20, blue: 0.35)
    private let violet = Color(red: 0.49, green: 0.23, blue: 0.93)
    private let cyan = Color(red: 0.13, green: 0.83, blue: 0.93)
    private let emerald = Color(red: 0.06, green: 0.73, blue: 0.51)
    private let crimson = Color(red: 0.96, green: 0.25, blue: 0.37)
    private let amber = Color(red: 0.96, green: 0.62, blue: 0.04)

    public init(vm: CompanionViewModel) {
        self.vm = vm
    }

    public var body: some View {
        VStack(spacing: 14) {
            headerBar
            if let banner = vm.statusBanner {
                Text(banner)
                    .font(.system(size: 12, weight: .semibold, design: .monospaced))
                    .foregroundStyle(cyan)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(cardElevated, in: RoundedRectangle(cornerRadius: 8))
            }

            HStack(alignment: .top, spacing: 14) {
                VStack(spacing: 14) {
                    connectionAndPinCard
                    liveGamepadVisualizerCard
                }
                .frame(minWidth: 420, maxWidth: .infinity)

                VStack(spacing: 14) {
                    inputModeAndCrossOverCard
                    keyMappingInspectorCard
                }
                .frame(minWidth: 420, maxWidth: .infinity)
            }
        }
        .padding(18)
        .background(obsidianBg)
        .preferredColorScheme(.dark)
    }

    private var headerBar: some View {
        HStack {
            HStack(spacing: 10) {
                Image(systemName: "gamecontroller.fill")
                    .font(.system(size: 22, weight: .bold))
                    .foregroundStyle(cyan)
                VStack(alignment: .leading, spacing: 2) {
                    Text("NEXORA COMPANION")
                        .font(.system(size: 18, weight: .black))
                        .tracking(2)
                        .foregroundStyle(.white)
                    Text("WIRELESS CONTROLLER RECEIVER FOR MACOS & CROSSOVER")
                        .font(.system(size: 10, weight: .semibold, design: .monospaced))
                        .foregroundStyle(cyan)
                }
            }

            Spacer()

            HStack(spacing: 8) {
                Circle()
                    .fill(vm.telemetry.connectedClient != nil ? emerald : (vm.telemetry.isListening ? amber : crimson))
                    .frame(width: 9, height: 9)
                Text(
                    vm.telemetry.connectedClient != nil
                        ? "CONNECTED • \(vm.telemetry.packetsPerSecond) Hz"
                        : (vm.telemetry.isListening ? "LISTENING ON WI-FI" : "OFFLINE")
                )
                .font(.system(size: 11, weight: .bold, design: .monospaced))
                .foregroundStyle(.white)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(cardElevated, in: Capsule())
            .overlay(Capsule().stroke(borderCol, lineWidth: 1))

            Button {
                vm.restartServer()
            } label: {
                Label("Restart Receiver", systemImage: "arrow.clockwise")
                    .font(.system(size: 11, weight: .semibold))
            }
            .buttonStyle(.bordered)
        }
    }

    private var connectionAndPinCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Label("WI-FI CONNECTION & PAIRING", systemImage: "wifi")
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .foregroundStyle(cyan)
                Spacer()
                let ipList = vm.telemetry.localIpAddresses.isEmpty ? "127.0.0.1" : vm.telemetry.localIpAddresses.joined(separator: ", ")
                Text("\(ipList) : \(vm.telemetry.controlPort)")
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .foregroundStyle(.white)
            }

            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("6-DIGIT PAIRING PIN")
                        .font(.system(size: 10, weight: .semibold, design: .monospaced))
                        .foregroundStyle(.secondary)
                    HStack(spacing: 10) {
                        Text(vm.telemetry.pairingPin)
                            .font(.system(size: 24, weight: .black, design: .monospaced))
                            .tracking(4)
                            .foregroundStyle(emerald)
                        Button("New PIN") {
                            vm.regeneratePin()
                        }
                        .controlSize(.small)
                    }
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(cardElevated, in: RoundedRectangle(cornerRadius: 10))

                if let client = vm.telemetry.connectedClient {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("ACTIVE ANDROID CONTROLLER")
                            .font(.system(size: 10, weight: .semibold, design: .monospaced))
                            .foregroundStyle(emerald)
                        Text(client.deviceName)
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(.white)
                        HStack {
                            Text("\(client.ipAddress) • \(client.activeProfileName)")
                                .font(.system(size: 11, design: .monospaced))
                                .foregroundStyle(.secondary)
                            Spacer()
                            Button("Disconnect") {
                                vm.disconnectController()
                            }
                            .controlSize(.small)
                            .tint(crimson)
                        }
                    }
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(cardElevated, in: RoundedRectangle(cornerRadius: 10))
                } else {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("WAITING FOR ANDROID PHONE")
                            .font(.system(size: 10, weight: .semibold, design: .monospaced))
                            .foregroundStyle(amber)
                        Text("Open NEXORA on your phone on the same Wi-Fi and select this Mac or enter the IP & PIN.")
                            .font(.system(size: 11))
                            .foregroundStyle(.secondary)
                    }
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(cardElevated, in: RoundedRectangle(cornerRadius: 10))
                }
            }
        }
        .padding(14)
        .background(cardBg, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(borderCol, lineWidth: 1))
    }

    private var liveGamepadVisualizerCard: some View {
        let s = vm.telemetry.latestSnapshot
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Label("LIVE CONTROLLER TELEMETRY", systemImage: "waveform.path.ecg")
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .foregroundStyle(cyan)
                Spacer()
                Text("Packets: \(vm.telemetry.packetsReceivedTotal)")
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundStyle(.secondary)
            }

            HStack(spacing: 16) {
                TriggerMeter(label: "L2 / LT", value: Double(s.leftTrigger) / 255.0, accent: cyan)
                StickRadarView(label: "LEFT STICK", x: Double(s.leftStickX) / 32767.0, y: Double(s.leftStickY) / 32767.0, accent: cyan)
                StickRadarView(label: "RIGHT STICK", x: Double(s.rightStickX) / 32767.0, y: Double(s.rightStickY) / 32767.0, accent: violet)
                TriggerMeter(label: "R2 / RT", value: Double(s.rightTrigger) / 255.0, accent: violet)
            }
            .frame(maxWidth: .infinity)

            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 5), spacing: 6) {
                ButtonBadge("A", active: (s.buttons & NexoraButtons.a) != 0, color: emerald)
                ButtonBadge("B", active: (s.buttons & NexoraButtons.b) != 0, color: crimson)
                ButtonBadge("X", active: (s.buttons & NexoraButtons.x) != 0, color: cyan)
                ButtonBadge("Y", active: (s.buttons & NexoraButtons.y) != 0, color: amber)
                ButtonBadge("HOME", active: (s.buttons & NexoraButtons.homeGuide) != 0, color: violet)

                ButtonBadge("L1/LB", active: (s.buttons & NexoraButtons.l1) != 0, color: cyan)
                ButtonBadge("R1/RB", active: (s.buttons & NexoraButtons.r1) != 0, color: cyan)
                ButtonBadge("L3", active: (s.buttons & NexoraButtons.l3) != 0, color: violet)
                ButtonBadge("R3", active: (s.buttons & NexoraButtons.r3) != 0, color: violet)
                ButtonBadge("START", active: (s.buttons & NexoraButtons.start) != 0, color: emerald)

                ButtonBadge("SELECT", active: (s.buttons & NexoraButtons.selectBack) != 0, color: emerald)
                ButtonBadge("UP", active: (s.buttons & NexoraButtons.dpadUp) != 0, color: cyan)
                ButtonBadge("DOWN", active: (s.buttons & NexoraButtons.dpadDown) != 0, color: cyan)
                ButtonBadge("LEFT", active: (s.buttons & NexoraButtons.dpadLeft) != 0, color: cyan)
                ButtonBadge("RIGHT", active: (s.buttons & NexoraButtons.dpadRight) != 0, color: cyan)
            }
        }
        .padding(14)
        .frame(maxHeight: .infinity, alignment: .top)
        .background(cardBg, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(borderCol, lineWidth: 1))
    }

    private var inputModeAndCrossOverCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Label("GAME INPUT TRANSLATION ENGINE", systemImage: "cpu")
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .foregroundStyle(cyan)
                Spacer()
                Picker("", selection: Binding(
                    get: { vm.telemetry.inputMode },
                    set: { vm.selectInputMode($0) }
                )) {
                    Text("CrossOver XInput Gamepad").tag(CompanionInputMode.crossoverXInput)
                    Text("Keyboard & Mouse Fallback").tag(CompanionInputMode.keyboardMouse)
                }
                .pickerStyle(.segmented)
                .frame(width: 290)
            }

            if vm.telemetry.inputMode == .crossoverXInput {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("DETECTED CROSSOVER BOTTLES & GAMES")
                            .font(.system(size: 10, weight: .bold, design: .monospaced))
                            .foregroundStyle(.secondary)
                        Spacer()
                        Button("Refresh") { vm.refreshCrossOverTargets() }
                            .controlSize(.mini)
                    }

                    if vm.crossoverTargets.isEmpty {
                        Text("No CrossOver bottles found in ~/Library/Application Support/CrossOver/Bottles.")
                            .font(.system(size: 11))
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(vm.crossoverTargets) { target in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    HStack(spacing: 6) {
                                        Text(target.displayName)
                                            .font(.system(size: 13, weight: .bold))
                                            .foregroundStyle(.white)
                                        Text(target.isBridgeInstalled ? "XINPUT READY" : "BRIDGE NOT INSTALLED")
                                            .font(.system(size: 9, weight: .bold, design: .monospaced))
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background((target.isBridgeInstalled ? emerald : amber).opacity(0.22), in: Capsule())
                                            .foregroundStyle(target.isBridgeInstalled ? emerald : amber)
                                    }
                                    Text(target.gameBinariesPath?.path ?? target.bottlePath.path)
                                        .font(.system(size: 10, design: .monospaced))
                                        .foregroundStyle(.secondary)
                                        .lineLimit(1)
                                }
                                Spacer()
                                Button(target.isBridgeInstalled ? "Restore Original" : "Enable XInput") {
                                    vm.toggleBridgeInstallation(for: target)
                                }
                                .controlSize(.small)

                                if target.gameExecutablePath != nil {
                                    Button("Launch Game") {
                                        vm.launchGameInCrossOver(target)
                                    }
                                    .controlSize(.small)
                                    .buttonStyle(.borderedProminent)
                                    .tint(violet)
                                }
                            }
                            .padding(9)
                            .background(cardElevated, in: RoundedRectangle(cornerRadius: 9))
                        }
                    }
                }
            } else {
                HStack {
                    Image(systemName: vm.isAccessibilityTrusted ? "checkmark.shield.fill" : "exclamationmark.triangle.fill")
                        .foregroundStyle(vm.isAccessibilityTrusted ? emerald : amber)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(vm.isAccessibilityTrusted ? "macOS Accessibility Permission Granted" : "Accessibility Permission Required for Keyboard/Mouse Injection")
                            .font(.system(size: 12, weight: .bold))
                        Text("Grant Accessibility access to NEXORA Companion in System Settings > Privacy & Security > Accessibility.")
                            .font(.system(size: 10))
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    if !vm.isAccessibilityTrusted {
                        Button("Grant Access") {
                            vm.promptAccessibility()
                        }
                        .controlSize(.small)
                    }
                }
                .padding(10)
                .background(cardElevated, in: RoundedRectangle(cornerRadius: 10))
            }
        }
        .padding(14)
        .background(cardBg, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(borderCol, lineWidth: 1))
    }

    private var keyMappingInspectorCard: some View {
        let slots = [
            "MOVE_UP", "MOVE_DOWN", "MOVE_LEFT", "MOVE_RIGHT",
            "A", "B", "X", "Y", "L1", "R1", "L2", "R2", "L3", "R3",
            "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "START", "SELECT", "HOME"
        ]
        let keyOptions = [
            "W", "A", "S", "D", "SPACE", "LEFT_SHIFT", "LEFT_CTRL", "LEFT_ALT",
            "E", "F", "Q", "R", "C", "V", "H", "G", "TAB", "ESCAPE", "ENTER",
            "1", "2", "3", "4", "MOUSE_LEFT", "MOUSE_RIGHT", "SCROLL_UP", "SCROLL_DOWN"
        ]

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label("KEYBOARD / MOUSE FALLBACK MAPPING", systemImage: "keyboard")
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .foregroundStyle(cyan)
                Spacer()
                Button("Reset Outlast 2 Defaults") {
                    vm.resetKeyMappingsToOutlast2()
                }
                .controlSize(.mini)
            }

            ScrollView {
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 6) {
                    ForEach(slots, id: \.self) { slot in
                        HStack {
                            Text(slot)
                                .font(.system(size: 10, weight: .bold, design: .monospaced))
                                .foregroundStyle(.white)
                            Spacer()
                            Picker("", selection: Binding(
                                get: { vm.keyMappings[slot] ?? "SPACE" },
                                set: { vm.updateKeyMapping(slot: slot, keyName: $0) }
                            )) {
                                ForEach(keyOptions, id: \.self) { opt in
                                    Text(opt).tag(opt)
                                }
                            }
                            .labelsHidden()
                            .frame(width: 118)
                            .controlSize(.small)
                        }
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(cardElevated, in: RoundedRectangle(cornerRadius: 7))
                    }
                }
            }
        }
        .padding(14)
        .frame(maxHeight: .infinity)
        .background(cardBg, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(borderCol, lineWidth: 1))
    }
}

private struct StickRadarView: View {
    let label: String
    let x: Double
    let y: Double
    let accent: Color

    var body: some View {
        VStack(spacing: 5) {
            ZStack {
                Circle()
                    .fill(Color.black.opacity(0.45))
                    .frame(width: 84, height: 84)
                Circle()
                    .stroke(accent.opacity(0.45), lineWidth: 1.5)
                    .frame(width: 84, height: 84)
                Circle()
                    .fill(accent)
                    .frame(width: 16, height: 16)
                    .offset(x: x * 32.0, y: -y * 32.0)
            }
            Text("\(label) (\(String(format: "%+.2f, %+.2f", x, y)))")
                .font(.system(size: 9, weight: .semibold, design: .monospaced))
                .foregroundStyle(.secondary)
        }
    }
}

private struct TriggerMeter: View {
    let label: String
    let value: Double
    let accent: Color

    var body: some View {
        VStack(spacing: 5) {
            ZStack(alignment: .bottom) {
                RoundedRectangle(cornerRadius: 7)
                    .fill(Color.black.opacity(0.45))
                    .frame(width: 26, height: 84)
                RoundedRectangle(cornerRadius: 7)
                    .fill(accent)
                    .frame(width: 26, height: max(2, 84 * min(max(value, 0), 1)))
            }
            .overlay(RoundedRectangle(cornerRadius: 7).stroke(accent.opacity(0.4), lineWidth: 1))
            Text(label)
                .font(.system(size: 9, weight: .bold, design: .monospaced))
                .foregroundStyle(.secondary)
        }
    }
}

private struct ButtonBadge: View {
    let title: String
    let active: Bool
    let color: Color

    init(_ title: String, active: Bool, color: Color) {
        self.title = title
        self.active = active
        self.color = color
    }

    var body: some View {
        Text(title)
            .font(.system(size: 10, weight: .bold, design: .monospaced))
            .foregroundStyle(active ? .white : .secondary)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 6)
            .background(active ? color.opacity(0.55) : Color.black.opacity(0.32), in: RoundedRectangle(cornerRadius: 7))
            .overlay(
                RoundedRectangle(cornerRadius: 7)
                    .stroke(active ? color : Color.white.opacity(0.08), lineWidth: active ? 1.5 : 1)
            )
    }
}
