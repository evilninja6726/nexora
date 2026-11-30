# NEXORA — Technical Research & Empirical Findings

All technical assumptions were tested directly on the target machine (**MacBook Air Apple Silicon `arm64`, macOS 26.7.3 Build 25G342, CrossOver 26.3.0 Build 39832, Bottle: `Outlast 2`**) prior to implementation.

## 1. macOS Kernel Virtual HID vs. CrossOver XInput Bridge

### A. Empirical Test: macOS `IOHIDUserDevice` (`IOKit.hid`)
- **Experiment**: Compiled and executed an Objective-C / Swift probe calling `IOHIDUserDeviceCreateWithProperties` with a standard USB HID Gamepad Report Descriptor (`Usage Page 0x01`, `Usage 0x05`) and checked `systemextensionsctl list`.
- **Result**: `IOHIDUserDeviceCreateWithProperties` returned `NULL`, and `systemextensionsctl list` reported `0 extension(s)`.
- **Root Cause**: On modern macOS (macOS 11 Big Sur through macOS 26+), creating a kernel-visible virtual HID device requires Apple's restricted `com.apple.developer.hid.virtual.device` or `com.apple.developer.driverkit.family.hid.device` entitlement, which Apple grants only upon manual DriverKit entitlement approval on a paid Apple Developer account (plus user System Extension approval).

### B. Empirical Test: CrossOver `winebus.so` & Windows `XInput` Architecture
- **Inspection**: Analyzed `/Applications/CrossOver.app/Contents/SharedSupport/CrossOver/lib/wine/x86_64-unix/winebus.so` and `/Users/rajat/personal/games/Outlast 2/Binaries/Win64/Outlast2.exe`.
  - `Outlast2.exe` is a 64-bit PE32+ executable (`x86-64`) that imports `XINPUT1_3.dll` directly and defines full native Xbox 360 (`XboxTypeS_*`) bindings in `OLGame/Config/DefaultInput.ini` (including analog lean on `XboxTypeS_LeftTriggerAxis`/`RightTriggerAxis`, 360° analog movement & camera, and Xbox HUD prompts).
  - CrossOver maps the macOS user's home directory (`$HOME`) to `Y:\` inside every bottle (`dosdevices/y: -> /Users/rajat`).
- **Live Prototype Verification**:
  - Built a freestanding 64-bit PE32+ `xinput1_3.dll` (`nexora_xinput.c` compiled via Apple Clang `--target=x86_64-pc-windows-msvc` and linked via `tools/pe_link.py`) exporting `XInputGetState` (@2), `XInputSetState` (@3), `XInputGetCapabilities` (@4), `XInputEnable` (@5), `XInputGetDSoundAudioDeviceGuids` (@6), `XInputGetBatteryInformation` (@7), `XInputGetKeystroke` (@8), and `XInputGetStateEx` (@100).
  - Executed a 64-bit Windows test harness (`xinput_probe.exe`) inside the live `Outlast 2` CrossOver bottle (`WINEDLLOVERRIDES="xinput1_3=n"`).
  - **Result**: `XINPUT_CROSSOVER_VERIFIED_OK` (`EXIT=0`), confirming both sub-millisecond 16-bit analog thumbstick / 8-bit trigger / button delivery into CrossOver AND reverse `XInputSetState` rumble motor readback (`40000, 20000`) back to macOS — with **zero kernel extensions, zero SIP changes, and zero modifications to `/Applications/CrossOver.app`**.

### C. Universal Fallback: macOS `CGEvent` Keyboard & Relative Mouse Injection
- **Experiment**: Verified `AXIsProcessTrusted()` and `CGPreflightPostEventAccess()` via `ApplicationServices`.
- **Design**: Built full `CGEvent` keyboard + sub-pixel accumulated relative mouse delta (`mouseEventDeltaX` / `mouseEventDeltaY`) + mouse button injection into `NEXORA Companion.app` as a universal fallback for non-XInput games, DirectInput-only titles, game launchers, and native macOS games, complete with guided Accessibility permission onboarding (`AXIsProcessTrustedWithOptions`).

---

## 2. Transport Protocol Selection

| Candidate | Pros | Cons | Verdict |
|---|---|---|---|
| **Hybrid TCP Control + Fixed 44-Byte Binary UDP Input** | TCP (`47991`) guarantees reliable PIN pairing, profile sync, and clean session teardown; Binary UDP (`47992`) eliminates head-of-line blocking with `<1 ms` LAN latency and zero GC churn | Requires sequence numbering + HMAC per datagram | **Selected** |
| Pure TCP / WebSocket | Simple stream | TCP retransmissions & Nagle/delayed-ACK cause 30–200 ms latency spikes during Wi-Fi jitter ("input rubber-banding") | Rejected for live analog sticks |
| Pure JSON over UDP | Human-readable | 5–8x larger payload, string allocation GC pressure at 120 Hz on Android | Rejected for hot path |

### Wire Protocol Summary (`NEXORA v1`)
- **Discovery**: Dual mDNS/Bonjour (`_nexora._udp.`) + UDP Broadcast (`47990`, `NXRD` magic) + Manual IP/Port fallback.
- **Control & Pairing**: Line-delimited JSON over TCP (`47991`, max frame `16384` bytes), 6-digit PIN `HMAC-SHA256` challenge-response, issuing `sessionId` (`UInt32`), persistent `pairToken` (`32 B`), and ephemeral `udpSessionKey` (`32 B`).
- **Real-Time Input & Telemetry**: 44-byte big-endian binary UDP datagrams (`47992`, `NXRP` magic `0x4E585250`) signed with 64-bit `HMAC-SHA256` (`hmacTag8`), carrying monotonic `sequence`, microsecond RTT timestamp, 16-bit button bitmask, 2x 8-bit analog triggers, and 4x 16-bit signed analog stick axes at up to **120 Hz** (plus immediate edge bursts on button press/release and `250 ms` heartbeats).
