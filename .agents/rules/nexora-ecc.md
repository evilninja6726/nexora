# NEXORA — ECC Project Rules & Engineering Charter

## 1. Architectural Boundaries (ECC Clean Architecture)
- **Android (`android-app/`)**:
  - `domain/`: Pure Kotlin models (`ControllerState`, `JoystickConfig`, `ResponseCurve`, `ControllerProfile`, `LayoutElementOffset`, `CustomKeyMapping`, `ConnectionState`), math processors (`StickProcessor`), and repository/transport interfaces. Zero Android framework imports.
  - `data/`: Binary wire codec (`NexoraPacketCodec`), HMAC-SHA256 pairing/session authenticator (`NexoraCrypto`), LAN IP validator (`LocalNetworkGuard`), UDP/TCP/NSD discovery & transport (`NexoraNetworkClient`), and persistent JSON profile/layout store (`ProfileRepositoryImpl`).
  - `ui/`: Jetpack Compose Dark-First Hardware Aesthetic (`NexoraTheme`, `ConnectionScreen`, `ControllerScreen`, `LayoutEditorOverlay`, `ProfileCustomizationSheet`) using phase-deferred Canvas drawing (`Modifier.drawWithCache`) and unified `PointerId` multi-touch tracking (`MultiTouchControllerEngine`).
- **macOS (`macos-companion/`)**:
  - `NexoraCore` library target (testable via `swift test`):
    - `Protocol/`: `NexoraPacketCodec`, `NexoraCrypto`, `LocalNetworkGuard`, `ConnectionSession`
    - `Discovery/`: Bonjour `_nexora._udp` advertiser + UDP broadcast responder (`47990`)
    - `Input/`:
      1. `XInputBridgeWriter` — Lock-free `pwrite` shared binary state (`~/Library/Application Support/NEXORA/xinput_state.bin`, `0700` dir) + bidirectional rumble reader (`xinput_rumble.bin`) + CrossOver bottle/game installer (`CrossOverBridgeManager`)
      2. `CGEventInputInjector` — Reliable macOS Keyboard + Sub-pixel Relative Mouse Delta fallback (`CGEvent`) with customizable `GameMappingProfile`s (including `Outlast 2`, `FPS`, `Action`, `Custom`)
      3. `InputWatchdog` — Stuck-key / stuck-button auto-release on disconnect or `500 ms` heartbeat timeout
  - `NexoraCompanionApp` executable target: Native SwiftUI macOS 26 dark hardware dashboard + menu bar / window status, live visual gamepad tester, latency telemetry, CrossOver XInput Bridge one-click toggle, and keymap editor.
- **CrossOver XInput Bridge (`crossover-xinput-bridge/`)**:
  - Self-contained C + deterministic Python PE32+ compiler (`nexora_xinput.c` + `pe_link.py`) producing `xinput1_3.dll`, `xinput1_4.dll`, and `xinput9_1_0.dll` for 64-bit CrossOver Windows games with built-in `2000 ms` fail-safe input zeroing.

## 2. Security Invariants (Strix & ECC Security Review)
1. **LAN-Only Enforcement**: Reject any TCP/UDP peer outside loopback (`127.0.0.0/8`), RFC1918 (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), or IPv4 link-local (`169.254.0.0/16`).
2. **Authenticated Pairing & Packets**:
   - 6-digit PIN challenge-response (`HMAC-SHA256`) over TCP (`47991`) with brute-force rate limiting (max 5 failed attempts / 60s per IP).
   - Every 44-byte UDP input datagram (`47992`) carries a monotonic `sequence` (sliding anti-replay window) + 64-bit `HMAC-SHA256` tag (`hmacTag8`).
3. **Zero RCE Surface**: Never pass network data to shell/process execution, reflection, or untrusted deserializers; bound TCP JSON control frames strictly to `<= 16 KB`.
4. **Guaranteed Input Release**: Release all pressed keys, mouse buttons, triggers, and thumbsticks on explicit disconnect, socket close, `500 ms` watchdog expiry, or `2000 ms` XInput DLL staleness.
