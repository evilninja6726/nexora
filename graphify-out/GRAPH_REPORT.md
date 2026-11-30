# Graph Report - nexora  (2026-11-30)

## Corpus Check
- Corpus is ~31,752 words - fits in a single context window. You may not need a graph.

## Summary
- 756 nodes · 1628 edges · 40 communities (21 shown, 19 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 85 edges (avg confidence: 0.85)
- Token cost: 2,400 input · 950 output

## Community Hubs (Navigation)
- macOS Companion SwiftUI Dashboard
- Android Multi-Touch Gamepad Engine
- Android Multi-Touch Gamepad Engine
- macOS Companion SwiftUI Dashboard
- macOS Companion SwiftUI Dashboard
- NEXORA PairingTrustStore.kt
- CrossOver 64-Bit XInput Bridge
- Android UDP/TCP Wireless Client
- NEXORA Binary Protocol & Crypto
- macOS Companion SwiftUI Dashboard
- NEXORA Binary Protocol & Crypto
- NEXORA MainActivity.kt
- Android Multi-Touch Gamepad Engine
- macOS Companion SwiftUI Dashboard
- PE32+ Windows DLL Linker
- Android UDP/TCP Wireless Client
- NEXORA NexoraViewModel.kt
- macOS Companion UDP/TCP Server
- Android UDP/TCP Wireless Client
- Android UDP/TCP Wireless Client
- Android Connection & Discovery Hub
- NEXORA Binary Protocol & Crypto
- Android Multi-Touch Gamepad Engine
- Android Controller Customization UI
- NEXORA NexoraTheme.kt
- NEXORA Binary Protocol & Crypto
- macOS CGEvent Keyboard/Mouse Injector
- Android UDP/TCP Wireless Client
- NEXORA ConnectionPhase
- NEXORA Package.swift
- NEXORA package_app.sh
- NEXORA run_tests.sh

## God Nodes (most connected - your core abstractions)
1. `NexoraCompanionServer` - 59 edges
2. `ControllerProfile` - 35 edges
3. `NexoraViewModel` - 31 edges
4. `NexoraNetworkClient` - 28 edges
5. `CompanionViewModel` - 28 edges
6. `XInputBridgeManager` - 24 edges
7. `GamepadSnapshot` - 23 edges
8. `CGEventInputInjector` - 21 edges
9. `ControlZoneId` - 20 edges
10. `ControllerScreen()` - 19 edges

## Surprising Connections (you probably didn't know these)
- `macOS IOHIDUserDevice Entitlement Restriction` --rationale_for--> `CGEventInputInjector`  [EXTRACTED]
  docs/TECHNICAL_RESEARCH.md → macos-companion/Sources/NexoraCore/CGEventInputInjector.swift
- `NexoraCompanionServer` --implements--> `6-Digit PIN HMAC Challenge-Response Pairing (TCP 47991)`  [EXTRACTED]
  macos-companion/Sources/NexoraCore/NexoraCompanionServer.swift → docs/ARCHITECTURE.md
- `NexoraNetworkClient` --implements--> `6-Digit PIN HMAC Challenge-Response Pairing (TCP 47991)`  [EXTRACTED]
  android-app/app/src/main/java/com/nexora/controller/data/network/NexoraNetworkClient.kt → docs/ARCHITECTURE.md
- `NexoraPacketCodec` --implements--> `NEXORA v1 Binary UDP Wire Protocol (44B NXRP)`  [EXTRACTED]
  android-app/app/src/main/java/com/nexora/controller/data/protocol/NexoraProtocol.kt → docs/ARCHITECTURE.md
- `NexoraPacketCodec` --semantically_similar_to--> `NexoraPacketCodec`  [INFERRED] [semantically similar]
  android-app/app/src/main/java/com/nexora/controller/data/protocol/NexoraProtocol.kt → macos-companion/Sources/NexoraCore/NexoraProtocol.swift

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **NEXORA End-to-End Touch-to-CrossOver Input Pipeline** — android_app_app_src_main_java_com_nexora_controller_ui_controller_multitouchcontrollerengine_multitouchcontrollerengine, android_app_app_src_main_java_com_nexora_controller_data_network_nexoranetworkclient_nexoranetworkclient, docs_architecture_nxrp_wire_protocol, macos_companion_sources_nexoracore_nexoracompanionserver_nexoracompanionserver, macos_companion_sources_nexoracore_xinputbridgemanager_xinputbridgemanager, crossover_xinput_bridge_nexora_xinput_nexoraxinputgetstate [EXTRACTED 1.00]

## Communities (40 total, 19 thin omitted)

### Community 0 - "macOS Companion SwiftUI Dashboard"
Cohesion: 0.05
Nodes (21): ApplicationServices, ButtonBadge, .body, CompanionMainView, .body, .connectionAndPinCard, .headerBar, .keyMappingInspectorCard (+13 more)

### Community 1 - "Android Multi-Touch Gamepad Engine"
Cohesion: 0.07
Nodes (33): CircleZone, ControllerLayoutMetrics, ControllerLayoutZones, RectZone, Vec2, ControllerScreen(), drawActionButton(), drawAnalogStick() (+25 more)

### Community 2 - "Android Multi-Touch Gamepad Engine"
Cohesion: 0.06
Nodes (29): ControllerButtons, ControllerProfile, ControlZoneId, ABXY_CLUSTER, CENTER_BAR, DPAD, L1, L2 (+21 more)

### Community 3 - "macOS Companion SwiftUI Dashboard"
Cohesion: 0.08
Nodes (16): AppKit, Darwin, Foundation, EmulatedMouseButton, left, middle, right, RecordingEventSink (+8 more)

### Community 6 - "NEXORA PairingTrustStore.kt"
Cohesion: 0.12
Nodes (4): PairingTrustStore, TrustStoreData, ProfileStorage, StoredProfileBundle

### Community 7 - "CrossOver 64-Bit XInput Bridge"
Cohesion: 0.11
Nodes (14): current_unix_ms(), DllMain(), NexoraXInputEnable(), NexoraXInputGetBatteryInformation(), NexoraXInputGetCapabilities(), NexoraXInputGetDSoundAudioDeviceGuids(), NexoraXInputGetKeystroke(), NexoraXInputGetState() (+6 more)

### Community 8 - "Android UDP/TCP Wireless Client"
Cohesion: 0.08
Nodes (3): AuthRequestFrame, DiscoveryOfferPayload, ProfileSyncFrame

### Community 9 - "NEXORA Binary Protocol & Crypto"
Cohesion: 0.14
Nodes (16): NexoraPacketCodec, CryptoKit, NEXORA v1 Binary UDP Wire Protocol (44B NXRP), GamepadSnapshot, .isNeutral, LocalNetworkGuard, NexoraButtons, NexoraMessageType (+8 more)

### Community 12 - "macOS Companion SwiftUI Dashboard"
Cohesion: 0.16
Nodes (3): .inputModeAndCrossOverCard, CrossOverTarget, XInputBridgeManager

### Community 13 - "NEXORA Binary Protocol & Crypto"
Cohesion: 0.18
Nodes (3): AuthRateLimiter, Data, NexoraCrypto

### Community 14 - "NEXORA MainActivity.kt"
Cohesion: 0.13
Nodes (3): MainActivity, NexoraRootApp(), NexoraTheme()

### Community 15 - "Android Multi-Touch Gamepad Engine"
Cohesion: 0.16
Nodes (3): ControllerVisualSnapshot, NexoraViewModel, Quint

### Community 16 - "macOS Companion SwiftUI Dashboard"
Cohesion: 0.15
Nodes (8): AuthResponseFrame, CompanionInputMode, crossoverXInput, keyboardMouse, CompanionTelemetry, ConnectedControllerClient, HelloFrame, Network

### Community 17 - "PE32+ Windows DLL Linker"
Cohesion: 0.18
Nodes (7): ensure_local_linker(), main(), align_up(), build_pe64(), bucket_rva(), resolve_sym_rva(), parse_coff()

### Community 19 - "NEXORA NexoraViewModel.kt"
Cohesion: 0.15
Nodes (4): ActiveScreen, CONNECTION_HUB, CONTROLLER_PAD, NexoraUiState

### Community 21 - "Android UDP/TCP Wireless Client"
Cohesion: 0.24
Nodes (3): ReplayWindow, ControllerState, NexoraProtocolAndSecurityTest

### Community 23 - "Android Connection & Discovery Hub"
Cohesion: 0.31
Nodes (5): DiscoveredHost, ConnectionScreen(), DiscoveredHostRow(), StatusPill(), textFieldColors()

### Community 26 - "Android Controller Customization UI"
Cohesion: 0.38
Nodes (7): CustomizationDialog(), KeyBindingSelectorCard(), KeyMappingTab(), LayoutAndProfilesTab(), SliderSetting(), StickColumnEditor(), StickTuningTab()

### Community 29 - "macOS CGEvent Keyboard/Mouse Injector"
Cohesion: 0.28
Nodes (3): CGEventInputInjector, .currentlyHeldKeyCount, NexoraCompanionTests

### Community 30 - "Android UDP/TCP Wireless Client"
Cohesion: 0.38
Nodes (4): SessionOutcome, FatalAuth, TransientDrop, UserDisconnected

### Community 31 - "NEXORA ConnectionPhase"
Cohesion: 0.33
Nodes (6): ConnectionPhase, AuthFailed, Connected, Connecting, Disconnected, Reconnecting

## Knowledge Gaps
- **51 isolated node(s):** `UserDisconnected`, `LINEAR`, `PRECISION`, `AGGRESSIVE`, `S_CURVE` (+46 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 229 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **19 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NexoraCompanionServer` connect `macOS Companion SwiftUI Dashboard` to `macOS Companion SwiftUI Dashboard`, `NEXORA Binary Protocol & Crypto`, `macOS Companion SwiftUI Dashboard`, `NEXORA Binary Protocol & Crypto`, `macOS Companion SwiftUI Dashboard`, `Android UDP/TCP Wireless Client`, `macOS Companion UDP/TCP Server`, `macOS CGEvent Keyboard/Mouse Injector`?**
  _High betweenness centrality (0.428) - this node is a cross-community bridge._
- **Are the 7 inferred relationships involving `NexoraCompanionServer` (e.g. with `CompanionViewModel` and `.resetKeyMappingsToOutlast2()`) actually correct?**
  _`NexoraCompanionServer` has 7 INFERRED edges - model-reasoned connections that need verification._
- **What connects `UserDisconnected`, `LINEAR`, `PRECISION` to the rest of the system?**
  _51 weakly-connected nodes found - possible missing edges._
- **Should `macOS Companion SwiftUI Dashboard` be split into smaller, more focused modules?**
  _Cohesion score 0.05357142857142857 - nodes in this community are weakly interconnected._
- **Why does `NexoraNetworkClient` connect `Android UDP/TCP Wireless Client` to `NEXORA PairingTrustStore.kt`, `Android UDP/TCP Wireless Client`, `Android Multi-Touch Gamepad Engine`, `NEXORA NexoraViewModel.kt`, `Android UDP/TCP Wireless Client`, `Android Connection & Discovery Hub`, `Android Multi-Touch Gamepad Engine`, `Android UDP/TCP Wireless Client`, `NEXORA ConnectionPhase`?**
  _High betweenness centrality (0.404) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `CompanionViewModel` (e.g. with `.keyMappingInspectorCard` and `CompanionTelemetry`) actually correct?**
  _`CompanionViewModel` has 4 INFERRED edges - model-reasoned connections that need verification._
- **Should `Android Multi-Touch Gamepad Engine` be split into smaller, more focused modules?**
  _Cohesion score 0.06504494976203067 - nodes in this community are weakly interconnected._