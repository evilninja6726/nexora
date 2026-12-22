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
                    .font(.system(size: 12, weight: .semibold))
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
                    Text("NEXORA")
                        .font(.system(size: 18, weight: .black))
                        .tracking(2)
                        .foregroundStyle(.white)
                    Text("Use your Android phone as a wireless game controller")
                        .font(.system(size: 11, weight: .medium))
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
                        ? "Phone Connected"
                        : (vm.telemetry.isListening ? "Ready to Connect" : "Not Ready")
                )
                .font(.system(size: 12, weight: .bold))
                .foregroundStyle(.white)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(cardElevated, in: Capsule())
            .overlay(Capsule().stroke(borderCol, lineWidth: 1))

            Button {
                vm.restartServer()
            } label: {
                Label("Refresh", systemImage: "arrow.clockwise")
                    .font(.system(size: 11, weight: .semibold))
            }
            .buttonStyle(.bordered)
        }
    }

    private var connectionAndPinCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Label("Connect Your Phone", systemImage: "wifi")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(cyan)
                Spacer()
                let ipList = vm.telemetry.localIpAddresses.isEmpty ? "Check Wi-Fi" : vm.telemetry.localIpAddresses.joined(separator: ", ")
                Text("Mac Wi-Fi Address: \(ipList)")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(.white)
            }

            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("One-Time PIN")
                        .font(.system(size: 11, weight: .semibold))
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
                        Text("Connected Phone")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(emerald)
                        Text(client.deviceName)
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(.white)
                        HStack {
                            Text("Layout: \(client.activeProfileName)")
                                .font(.system(size: 11))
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
                        Text("How to Connect")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(amber)
                        Text("Open NEXORA on your phone on the same Wi-Fi, enter this PIN once, and tap your Mac.")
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
                Label("Test Your Buttons", systemImage: "gamecontroller")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(cyan)
                Spacer()
                Text("Press any button on your phone to test")
                    .font(.system(size: 11))
                    .foregroundStyle(.secondary)
            }

            HStack(spacing: 16) {
                TriggerMeter(label: "L2", value: Double(s.leftTrigger) / 255.0, accent: cyan)
                StickRadarView(label: "Left Stick", x: Double(s.leftStickX) / 32767.0, y: Double(s.leftStickY) / 32767.0, accent: cyan)
                StickRadarView(label: "Right Stick", x: Double(s.rightStickX) / 32767.0, y: Double(s.rightStickY) / 32767.0, accent: violet)
                TriggerMeter(label: "R2", value: Double(s.rightTrigger) / 255.0, accent: violet)
            }
            .frame(maxWidth: .infinity)

            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 5), spacing: 6) {
                ButtonBadge("A", active: (s.buttons & NexoraButtons.a) != 0, color: emerald)
                ButtonBadge("B", active: (s.buttons & NexoraButtons.b) != 0, color: crimson)
                ButtonBadge("X", active: (s.buttons & NexoraButtons.x) != 0, color: cyan)
                ButtonBadge("Y", active: (s.buttons & NexoraButtons.y) != 0, color: amber)
                ButtonBadge("Home", active: (s.buttons & NexoraButtons.homeGuide) != 0, color: violet)

                ButtonBadge("L1", active: (s.buttons & NexoraButtons.l1) != 0, color: cyan)
                ButtonBadge("R1", active: (s.buttons & NexoraButtons.r1) != 0, color: cyan)
                ButtonBadge("L3", active: (s.buttons & NexoraButtons.l3) != 0, color: violet)
                ButtonBadge("R3", active: (s.buttons & NexoraButtons.r3) != 0, color: violet)
                ButtonBadge("Start", active: (s.buttons & NexoraButtons.start) != 0, color: emerald)

                ButtonBadge("Select", active: (s.buttons & NexoraButtons.selectBack) != 0, color: emerald)
                ButtonBadge("Up", active: (s.buttons & NexoraButtons.dpadUp) != 0, color: cyan)
                ButtonBadge("Down", active: (s.buttons & NexoraButtons.dpadDown) != 0, color: cyan)
                ButtonBadge("Left", active: (s.buttons & NexoraButtons.dpadLeft) != 0, color: cyan)
                ButtonBadge("Right", active: (s.buttons & NexoraButtons.dpadRight) != 0, color: cyan)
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
                Label("Game Control Mode", systemImage: "slider.horizontal.3")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(cyan)
                Spacer()
                Picker("", selection: Binding(
                    get: { vm.telemetry.inputMode },
                    set: { vm.selectInputMode($0) }
                )) {
                    Text("Controller Mode").tag(CompanionInputMode.crossoverXInput)
                    Text("Keyboard & Mouse").tag(CompanionInputMode.keyboardMouse)
                }
                .pickerStyle(.segmented)
                .frame(width: 260)
            }

            if vm.telemetry.inputMode == .crossoverXInput {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Your CrossOver Games")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(.secondary)
                        Spacer()
                        Button("Choose Folder...") { vm.pickAndEnableCustomGameFolder() }
                            .controlSize(.mini)
                        Button("Refresh List") { vm.refreshCrossOverTargets() }
                            .controlSize(.mini)
                    }

                    if vm.crossoverTargets.isEmpty {
                        Text("No CrossOver games found yet. Install a game in CrossOver or click Choose Folder.")
                            .font(.system(size: 11))
                            .foregroundStyle(.secondary)
                    } else {
                        ScrollView {
                            VStack(spacing: 6) {
                                ForEach(vm.crossoverTargets) { target in
                                    HStack {
                                        VStack(alignment: .leading, spacing: 3) {
                                            HStack(spacing: 6) {
                                                Text(target.displayName)
                                                    .font(.system(size: 13, weight: .bold))
                                                    .foregroundStyle(.white)
                                                Text(target.isBridgeInstalled ? "Ready to Play" : "Setup Needed")
                                                    .font(.system(size: 10, weight: .bold))
                                                    .padding(.horizontal, 7)
                                                    .padding(.vertical, 2)
                                                    .background((target.isBridgeInstalled ? emerald : amber).opacity(0.22), in: Capsule())
                                                    .foregroundStyle(target.isBridgeInstalled ? emerald : amber)
                                            }
                                            Text(
                                                target.isBridgeInstalled
                                                    ? "Controller ready (use Keyboard & Mouse if game is PC-keyboard only)"
                                                    : "Click Enable Controller once before playing"
                                            )
                                            .font(.system(size: 11))
                                            .foregroundStyle(.secondary)
                                            .lineLimit(1)
                                        }
                                        Spacer()
                                        Button(target.isBridgeInstalled ? "Turn Off" : "Enable Controller") {
                                            vm.toggleBridgeInstallation(for: target)
                                        }
                                        .controlSize(.small)

                                        if target.gameExecutablePath != nil {
                                            Button("Play Game") {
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
                        .frame(maxHeight: 175)
                    }
                }
            } else {
                HStack {
                    Image(systemName: "checkmark.shield.fill")
                        .foregroundStyle(emerald)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Keyboard & Mouse Mode Ready for CrossOver Games!")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(.white)
                        Text(
                            vm.isAccessibilityTrusted
                                ? "Works in both CrossOver games (like Iblis 3) and native Mac games."
                                : "CrossOver games (like Iblis 3) work automatically with no extra permission! (Click Open Settings only for non-CrossOver Mac apps.)"
                        )
                        .font(.system(size: 11))
                        .foregroundStyle(.secondary)
                    }
                    Spacer()
                    if !vm.isAccessibilityTrusted {
                        Button("Open Settings") {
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
        let slots: [(id: String, label: String)] = [
            ("MOVE_UP", "Move Forward"),
            ("MOVE_DOWN", "Move Back"),
            ("MOVE_LEFT", "Move Left"),
            ("MOVE_RIGHT", "Move Right"),
            ("A", "A Button"),
            ("B", "B Button"),
            ("X", "X Button"),
            ("Y", "Y Button"),
            ("L1", "L1 Button"),
            ("R1", "R1 Button"),
            ("L2", "L2 Trigger"),
            ("R2", "R2 Trigger"),
            ("L3", "Left Stick Press"),
            ("R3", "Right Stick Press"),
            ("DPAD_UP", "D-Pad Up"),
            ("DPAD_DOWN", "D-Pad Down"),
            ("DPAD_LEFT", "D-Pad Left"),
            ("DPAD_RIGHT", "D-Pad Right"),
            ("START", "Start / Pause"),
            ("SELECT", "Select / Map"),
            ("HOME", "Home")
        ]
        let keyOptions: [(id: String, label: String)] = [
            ("W", "W"), ("A", "A"), ("S", "S"), ("D", "D"),
            ("SPACE", "Spacebar"),
            ("LEFT_SHIFT", "Shift"),
            ("LEFT_CTRL", "Ctrl"),
            ("LEFT_ALT", "Option / Alt"),
            ("E", "E"), ("F", "F"), ("Q", "Q"), ("R", "R"),
            ("C", "C"), ("V", "V"), ("H", "H"), ("G", "G"),
            ("TAB", "Tab"),
            ("ESCAPE", "Esc"),
            ("ENTER", "Enter"),
            ("1", "1"), ("2", "2"), ("3", "3"), ("4", "4"),
            ("MOUSE_LEFT", "Left Click"),
            ("MOUSE_RIGHT", "Right Click"),
            ("SCROLL_UP", "Scroll Up"),
            ("SCROLL_DOWN", "Scroll Down")
        ]

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label("Keyboard & Mouse Shortcuts (Backup Mode)", systemImage: "keyboard")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(cyan)
                Spacer()
                Button("Reset Defaults") {
                    vm.resetKeyMappingsToOutlast2()
                }
                .controlSize(.mini)
            }

            ScrollView {
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 6) {
                    ForEach(slots, id: \.id) { slot in
                        HStack {
                            Text(slot.label)
                                .font(.system(size: 11, weight: .semibold))
                                .foregroundStyle(.white)
                            Spacer()
                            Picker("", selection: Binding(
                                get: { vm.keyMappings[slot.id] ?? "SPACE" },
                                set: { vm.updateKeyMapping(slot: slot.id, keyName: $0) }
                            )) {
                                ForEach(keyOptions, id: \.id) { opt in
                                    Text(opt.label).tag(opt.id)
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
            Text(label)
                .font(.system(size: 10, weight: .semibold))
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
                .font(.system(size: 10, weight: .bold))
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
            .font(.system(size: 11, weight: .semibold))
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
