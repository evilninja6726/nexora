# NEXORA — Known Limitations & Compatibility Documentation

## 1. macOS Kernel-Level Virtual HID (`IOHIDUserDevice` / DriverKit)
- **Empirical Finding**: On modern macOS (including macOS 26.7.3 on Apple Silicon), `IOHIDUserDeviceCreateWithProperties` and `DriverKit` `IOUserHIDDevice` require Apple's restricted `com.apple.developer.hid.virtual.device` entitlement, which cannot be used by unentitled user-space applications without a paid Apple Developer DriverKit approval and System Extension installation.
- **NEXORA's Practical Solution**:
  1. **CrossOver Native 64-Bit XInput Bridge (`xinput1_3.dll` / `xinput1_4.dll` / `xinput9_1_0.dll`)**: Delivers **genuine Xbox 360 controller input** (true 16-bit 360° analog thumbsticks, 8-bit analog triggers, native Xbox HUD prompts, and bidirectional game rumble) directly to 64-bit XInput Windows games running inside CrossOver — with **zero kernel drivers, zero SIP modifications, and zero Accessibility permissions**.
  2. **Universal `CGEvent` Keyboard & Mouse Emulation Fallback**: Supports non-XInput games, DirectInput-only games, 32-bit legacy titles, game launchers, and native macOS games once macOS Accessibility permission is granted to `NEXORA Companion.app`.

## 2. 32-Bit Legacy Windows Games & DirectInput-Only Titles
- The bundled `xinput1_3.dll`, `xinput1_4.dll`, and `xinput9_1_0.dll` bridge targets **64-bit (`x86_64` PE32+)** XInput Windows games (which covers virtually all modern PC games released since ~2014, including *Outlast 2*).
- Older 32-bit (`i386`) games or legacy DirectInput-only games (`dinput8.dll` without XInput) automatically work via NEXORA's **Keyboard & Mouse Fallback** mode (`CGEventInputInjector`).

## 3. Anti-Cheat Protected Games
- Single-player and co-op CrossOver titles (such as *Outlast 2*) work seamlessly with the bottle/game-directory XInput DLL bridge.
- Online competitive games using strict file-integrity or kernel anti-cheat systems may reject modified `xinput1_3.dll` files in the game binary folder; for those titles, click **Restore Original** in `NEXORA Companion.app` and switch to **Keyboard & Mouse Fallback** mode.

## 4. Network & Router Considerations
- **AP / Client Isolation**: Public/guest Wi-Fi networks (hotels, university dorms) often block peer-to-peer traffic between wireless clients. On isolated networks, connect your MacBook to your Android phone's **Personal Wi-Fi Hotspot** for direct ultra-low-latency (`<2 ms`) wireless play.
- **5 GHz / Wi-Fi 6 Recommended**: 2.4 GHz Wi-Fi shares spectrum with Bluetooth and microwaves and can experience periodic 15–40 ms jitter spikes; 5 GHz or 6 GHz Wi-Fi provides consistent `<3 ms` LAN latency.
- **Single Player Slot**: NEXORA currently emulates **Player 1 (`dwUserIndex = 0`)** for single-controller wireless play. Bluetooth transport is not implemented in v1.0 in order to keep the local Wi-Fi UDP stack ultra-clean and dependency-free.
