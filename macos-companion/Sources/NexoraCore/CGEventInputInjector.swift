import ApplicationServices
import Foundation

public enum EmulatedMouseButton: String, Hashable, Sendable {
    case left
    case right
    case middle
}

/// Focused protocol abstracting macOS HID event posting for deterministic unit testing (`swift-protocol-di-testing`).
public protocol DesktopEventSink: Sendable {
    func postKey(virtualKey: UInt16, keyDown: Bool)
    func postMouseButton(_ button: EmulatedMouseButton, down: Bool)
    func postRelativeMouseDelta(dx: Int32, dy: Int32, heldButtons: Set<EmulatedMouseButton>)
    func postScrollWheel(deltaY: Int32)
}

public struct MacCGEventSink: DesktopEventSink {
    public init() {}

    public func postKey(virtualKey: UInt16, keyDown: Bool) {
        guard let src = CGEventSource(stateID: .hidSystemState),
              let ev = CGEvent(keyboardEventSource: src, virtualKey: CGKeyCode(virtualKey), keyDown: keyDown) else {
            return
        }
        ev.post(tap: .cghidEventTap)
    }

    public func postMouseButton(_ button: EmulatedMouseButton, down: Bool) {
        let loc = CGEvent(source: nil)?.location ?? .zero
        guard let src = CGEventSource(stateID: .hidSystemState) else { return }
        let (type, cgBtn): (CGEventType, CGMouseButton) = switch button {
        case .left:   (down ? .leftMouseDown : .leftMouseUp, .left)
        case .right:  (down ? .rightMouseDown : .rightMouseUp, .right)
        case .middle: (down ? .otherMouseDown : .otherMouseUp, .center)
        }
        guard let ev = CGEvent(mouseEventSource: src, mouseType: type, mouseCursorPosition: loc, mouseButton: cgBtn) else {
            return
        }
        ev.post(tap: .cghidEventTap)
    }

    public func postRelativeMouseDelta(dx: Int32, dy: Int32, heldButtons: Set<EmulatedMouseButton>) {
        guard dx != 0 || dy != 0 else { return }
        let loc = CGEvent(source: nil)?.location ?? .zero
        let bounds = CGDisplayBounds(CGMainDisplayID())
        let maxX = max(bounds.maxX - 1.0, 1.0)
        let maxY = max(bounds.maxY - 1.0, 1.0)
        let nextLoc = CGPoint(
            x: min(max(loc.x + CGFloat(dx), 0.0), maxX),
            y: min(max(loc.y + CGFloat(dy), 0.0), maxY)
        )
        guard let src = CGEventSource(stateID: .hidSystemState) else { return }
        let (type, cgBtn): (CGEventType, CGMouseButton) = if heldButtons.contains(.left) {
            (.leftMouseDragged, .left)
        } else if heldButtons.contains(.right) {
            (.rightMouseDragged, .right)
        } else {
            (.mouseMoved, .left)
        }
        guard let ev = CGEvent(mouseEventSource: src, mouseType: type, mouseCursorPosition: nextLoc, mouseButton: cgBtn) else {
            return
        }
        ev.setIntegerValueField(.mouseEventDeltaX, value: Int64(dx))
        ev.setIntegerValueField(.mouseEventDeltaY, value: Int64(dy))
        ev.post(tap: .cghidEventTap)
    }

    public func postScrollWheel(deltaY: Int32) {
        guard let src = CGEventSource(stateID: .hidSystemState),
              let ev = CGEvent(scrollWheelEvent2Source: src, units: .line, wheelCount: 1, wheel1: deltaY, wheel2: 0, wheel3: 0) else {
            return
        }
        ev.post(tap: .cghidEventTap)
    }
}

public enum AccessibilityPermissionHelper {
    public static func isTrusted() -> Bool {
        AXIsProcessTrusted()
    }

    public static func promptForAccessibility() -> Bool {
        let promptKey = "AXTrustedCheckOptionPrompt" as CFString
        let options = [promptKey: true] as CFDictionary
        return AXIsProcessTrustedWithOptions(options)
    }
}

public enum MacKeyCatalog {
    public static let nameToKeyCode: [String: UInt16] = [
        "A": 0x00, "S": 0x01, "D": 0x02, "F": 0x03, "H": 0x04, "G": 0x05, "Z": 0x06, "X": 0x07,
        "C": 0x08, "V": 0x09, "B": 0x0B, "Q": 0x0C, "W": 0x0D, "E": 0x0E, "R": 0x0F,
        "Y": 0x10, "T": 0x11, "1": 0x12, "2": 0x13, "3": 0x14, "4": 0x15, "6": 0x16, "5": 0x17,
        "RETURN": 0x24, "ENTER": 0x24, "M": 0x2E, "TAB": 0x30, "SPACE": 0x31, "ESCAPE": 0x35,
        "LEFT_SHIFT": 0x38, "LEFT_ALT": 0x3A, "LEFT_CTRL": 0x3B,
        "LEFT_ARROW": 0x7B, "RIGHT_ARROW": 0x7C, "DOWN_ARROW": 0x7D, "UP_ARROW": 0x7E,
    ]

    public static func defaultOutlast2Mappings() -> [String: String] {
        [
            "MOVE_UP": "W",
            "MOVE_DOWN": "S",
            "MOVE_LEFT": "A",
            "MOVE_RIGHT": "D",
            "A": "SPACE",
            "B": "LEFT_CTRL",
            "X": "MOUSE_LEFT",
            "Y": "R",
            "L1": "LEFT_ALT",
            "R1": "MOUSE_RIGHT",
            "L2": "Q",
            "R2": "E",
            "L3": "LEFT_SHIFT",
            "R3": "F",
            "DPAD_UP": "SCROLL_UP",
            "DPAD_DOWN": "SCROLL_DOWN",
            "DPAD_LEFT": "V",
            "DPAD_RIGHT": "H",
            "START": "ESCAPE",
            "SELECT": "TAB",
            "HOME": "C",
        ]
    }
}

/// Translates `GamepadSnapshot` updates into keyboard/mouse events with guaranteed stuck-key release.
public final class CGEventInputInjector: @unchecked Sendable {
    private let sink: DesktopEventSink
    private let lock = NSLock()

    private var mappings: [String: String]
    private var mouseLookSpeedPxPerTick: Double = 22.0
    private var heldKeyCodes: Set<UInt16> = []
    private var heldMouseButtons: Set<EmulatedMouseButton> = []
    private var scrollUpLatched = false
    private var scrollDownLatched = false
    private var subpixelDx: Double = 0
    private var subpixelDy: Double = 0

    public init(
        sink: DesktopEventSink = MacCGEventSink(),
        mappings: [String: String] = MacKeyCatalog.defaultOutlast2Mappings()
    ) {
        self.sink = sink
        self.mappings = mappings
    }

    public func updateMappings(_ newMappings: [String: String]) {
        // Release any keys held under the previous mapping before switching
        releaseAllHeldInputs()
        lock.lock()
        self.mappings = newMappings
        lock.unlock()
    }

    public func currentMappings() -> [String: String] {
        lock.lock()
        defer { lock.unlock() }
        return mappings
    }

    public func applySnapshot(_ snap: GamepadSnapshot) {
        lock.lock()
        defer { lock.unlock() }

        var desiredKeys: Set<UInt16> = []
        var desiredMouse: Set<EmulatedMouseButton> = []
        var wantScrollUp = false
        var wantScrollDown = false

        func activateSlot(_ slot: String) {
            guard let target = mappings[slot]?.uppercased() else { return }
            switch target {
            case "MOUSE_LEFT":   desiredMouse.insert(.left)
            case "MOUSE_RIGHT":  desiredMouse.insert(.right)
            case "MOUSE_MIDDLE": desiredMouse.insert(.middle)
            case "SCROLL_UP":    wantScrollUp = true
            case "SCROLL_DOWN":  wantScrollDown = true
            default:
                if let code = MacKeyCatalog.nameToKeyCode[target] {
                    desiredKeys.insert(code)
                }
            }
        }

        // Left stick directional threshold (approx 34% of 32767)
        let stickThreshold: Int16 = 11_100
        if snap.leftStickY > stickThreshold  { activateSlot("MOVE_UP") }
        if snap.leftStickY < -stickThreshold { activateSlot("MOVE_DOWN") }
        if snap.leftStickX < -stickThreshold { activateSlot("MOVE_LEFT") }
        if snap.leftStickX > stickThreshold  { activateSlot("MOVE_RIGHT") }

        // Analog triggers threshold (~35% pull)
        if snap.leftTrigger >= 90  { activateSlot("L2") }
        if snap.rightTrigger >= 90 { activateSlot("R2") }

        let b = snap.buttons
        if (b & NexoraButtons.a) != 0          { activateSlot("A") }
        if (b & NexoraButtons.b) != 0          { activateSlot("B") }
        if (b & NexoraButtons.x) != 0          { activateSlot("X") }
        if (b & NexoraButtons.y) != 0          { activateSlot("Y") }
        if (b & NexoraButtons.l1) != 0         { activateSlot("L1") }
        if (b & NexoraButtons.r1) != 0         { activateSlot("R1") }
        if (b & NexoraButtons.l3) != 0         { activateSlot("L3") }
        if (b & NexoraButtons.r3) != 0         { activateSlot("R3") }
        if (b & NexoraButtons.dpadUp) != 0     { activateSlot("DPAD_UP") }
        if (b & NexoraButtons.dpadDown) != 0   { activateSlot("DPAD_DOWN") }
        if (b & NexoraButtons.dpadLeft) != 0   { activateSlot("DPAD_LEFT") }
        if (b & NexoraButtons.dpadRight) != 0  { activateSlot("DPAD_RIGHT") }
        if (b & NexoraButtons.start) != 0      { activateSlot("START") }
        if (b & NexoraButtons.selectBack) != 0 { activateSlot("SELECT") }
        if (b & NexoraButtons.homeGuide) != 0  { activateSlot("HOME") }

        // Release keys no longer active, then press newly active keys
        for releasedKey in heldKeyCodes.subtracting(desiredKeys) {
            sink.postKey(virtualKey: releasedKey, keyDown: false)
        }
        for pressedKey in desiredKeys.subtracting(heldKeyCodes) {
            sink.postKey(virtualKey: pressedKey, keyDown: true)
        }
        heldKeyCodes = desiredKeys

        // Mouse buttons
        for releasedBtn in heldMouseButtons.subtracting(desiredMouse) {
            sink.postMouseButton(releasedBtn, down: false)
        }
        for pressedBtn in desiredMouse.subtracting(heldMouseButtons) {
            sink.postMouseButton(pressedBtn, down: true)
        }
        heldMouseButtons = desiredMouse

        // Edge-triggered scroll wheel
        if wantScrollUp && !scrollUpLatched {
            sink.postScrollWheel(deltaY: 3)
        }
        scrollUpLatched = wantScrollUp

        if wantScrollDown && !scrollDownLatched {
            sink.postScrollWheel(deltaY: -3)
        }
        scrollDownLatched = wantScrollDown

        // Right Stick -> Smooth sub-pixel relative mouse delta (XInput +Y is Up => macOS screen delta -Y is Up)
        let normRx = Double(snap.rightStickX) / 32767.0
        let normRy = -Double(snap.rightStickY) / 32767.0
        if abs(normRx) > 0.02 || abs(normRy) > 0.02 {
            subpixelDx += normRx * mouseLookSpeedPxPerTick
            subpixelDy += normRy * mouseLookSpeedPxPerTick
            let intDx = Int32(subpixelDx.rounded(.towardZero))
            let intDy = Int32(subpixelDy.rounded(.towardZero))
            if intDx != 0 || intDy != 0 {
                subpixelDx -= Double(intDx)
                subpixelDy -= Double(intDy)
                sink.postRelativeMouseDelta(dx: intDx, dy: intDy, heldButtons: heldMouseButtons)
            }
        } else {
            subpixelDx = 0
            subpixelDy = 0
        }
    }

    public func releaseAllHeldInputs() {
        lock.lock()
        let keysToRelease = heldKeyCodes
        let mouseToRelease = heldMouseButtons
        heldKeyCodes.removeAll()
        heldMouseButtons.removeAll()
        scrollUpLatched = false
        scrollDownLatched = false
        subpixelDx = 0
        subpixelDy = 0
        lock.unlock()

        for k in keysToRelease {
            sink.postKey(virtualKey: k, keyDown: false)
        }
        for m in mouseToRelease {
            sink.postMouseButton(m, down: false)
        }
    }

    public var currentlyHeldKeyCount: Int {
        lock.lock()
        defer { lock.unlock() }
        return heldKeyCodes.count + heldMouseButtons.count
    }
}
