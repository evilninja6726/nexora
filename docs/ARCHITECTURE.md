# NEXORA — System Architecture & Wire Protocol Specification

## 1. High-Level Overview

NEXORA transforms an Android smartphone into a low-latency wireless console controller for macOS and CrossOver PC games over local Wi-Fi, with zero cloud services, accounts, or kernel extensions.

```mermaid
flowchart LR
    subgraph Android["NEXORA Android Controller (Kotlin + Jetpack Compose)"]
        Touch["MultiTouchControllerEngine\n(PointerId Simultaneous Tracking)"]
        Stick["StickProcessor\n(Deadzone, Curve, Sensitivity)"]
        CodecA["NexoraPacketCodec + HMAC-SHA256\n(44-Byte Binary UDP @ 120Hz)"]
        DiscA["NsdManager (_nexora._udp) +\nUDP Broadcast Discovery (47990)"]
        Haptic["Android Vibrator\n(Tactile + Game XInput Rumble)"]
    end

    subgraph LAN["Local Wi-Fi Network (RFC1918 Restricted)"]
        TCP["TCP Control & PIN Pairing\nPort 47991 (Challenge-Response)"]
        UDP["UDP Input & Rumble Stream\nPort 47992 (44-Byte Binary + HMAC)"]
    end

    subgraph Mac["NEXORA macOS Companion (Swift 6 + SwiftUI)"]
        Server["NexoraCompanionServer\n(NWListener Bonjour + POSIX UDP)"]
        Watchdog["InputWatchdog\n(500ms Fail-Safe Release)"]
        XBridge["XInputBridgeWriter\n(64B Shared State + Rumble Reader)"]
        CGE["CGEventInputInjector\n(Keyboard + Sub-Pixel Mouse Fallback)"]
    end

    subgraph CrossOver["CrossOver 26 Bottle (Windows x86_64)"]
        DLL["nexora_xinput.dll\n(xinput1_3 / 1_4 / 9_1_0)"]
        Game["PC Game (e.g., Outlast 2)"]
    end

    Touch --> Stick --> CodecA --> UDP --> Server
    DiscA <--> TCP <--> Server
    Server --> Watchdog
    Server --> XBridge
    Server --> CGE
    XBridge <-->|"Y:\\Library\\Application Support\\NEXORA\\xinput_*.bin"| DLL <--> Game
    Server -->|"UDP 0x04 RUMBLE"| Haptic
    CGE -->|"HID Keyboard / Mouse Delta"| Game
```

---

## 2. Wire Protocol Specification (`NEXORA v1`)

### 2.1 Discovery (UDP Port `47990` + Bonjour `_nexora._udp.`)
- **Bonjour / mDNS**: macOS advertises `_nexora._udp.` on port `47992` with TXT record `ctrl=47991;v=1`.
- **UDP Broadcast Probe**: Android sends `NXRD\x01DISCOVER` (`13` bytes) to `255.255.255.255:47990` and subnet broadcast.
- **UDP Offer Reply**: macOS responds unicast with JSON prefixed by `NXRO`:
  ```json
  {"magic":"NXRO","version":1,"hostName":"Rajats-MacBook-Air","controlPort":47991,"udpPort":47992,"requiresPin":true,"serverId":"..."}
  ```

### 2.2 Control & Pairing Handshake (TCP Port `47991`)
Line-delimited UTF-8 JSON (`\n`, maximum `16,384` bytes per line; oversized frames immediately drop connection):
1. **Server -> Client (`HELLO`)**:
   ```json
   {"type":"HELLO","version":1,"serverName":"Rajats-MacBook-Air","serverNonce":"<hex32>","udpPort":47992}
   ```
2. **Client -> Server (`AUTH`)**:
   - First-time PIN pairing: `authMode = "PIN"`, `proof = HMAC-SHA256(key = pinCodeUtf8, msg = serverNonce + ":" + clientNonce + ":" + deviceId)`
   - Reconnect with saved trust token: `authMode = "TOKEN"`, `proof = HMAC-SHA256(key = pairTokenBytes, msg = serverNonce + ":" + clientNonce + ":" + deviceId)`
3. **Server -> Client (`AUTH_OK` or `AUTH_ERR`)**:
   - On success, issues `sessionId` (`UInt32`), `pairTokenHex` (`64` hex chars = `32` bytes for automatic future reconnects), `udpKeyHex` (`64` hex chars = `32` bytes ephemeral key for signing UDP datagrams), and active Mac profile metadata.
   - Rate limiter blocks any IP exceeding `5` failed `AUTH` attempts within `60` seconds.
4. **Control Messages**:
   - `PROFILE_SYNC`: Syncs custom keyboard/mouse mappings and game profile selection from Android to Mac.
   - `PING` / `PONG` / `BYE`: Clean TCP session keepalive and graceful disconnect.

### 2.3 Real-Time Binary UDP Datagram (Port `47992`, Exact `44` Bytes, Big-Endian)

| Byte Offset | Type | Field | Description |
|---|---|---|---|
| `0..3` | `UInt32` | `magic` | `0x4E585250` (`"NXRP"`) |
| `4` | `UInt8` | `version` | `0x01` |
| `5` | `UInt8` | `msgType` | `0x01` Input, `0x02` Ping, `0x03` Pong, `0x04` Rumble, `0x05` Disconnect |
| `6..9` | `UInt32` | `sessionId` | Active authenticated session ID |
| `10..13` | `UInt32` | `sequence` | Strictly increasing packet counter (64-packet sliding replay window) |
| `14..21` | `UInt64` | `timestampUs` | Sender monotonic/epoch timestamp in microseconds (echoed in `Pong` for RTT) |
| `22..23` | `UInt16` | `buttons` | Standard XInput button bitmask + `0x0400` Home/Guide |
| `24` | `UInt8` | `leftTrigger` | Analog L2 / LT (`0..255`) |
| `25` | `UInt8` | `rightTrigger` | Analog R2 / RT (`0..255`) |
| `26..27` | `Int16` | `leftStickX` | Analog Left Stick X (`-32767..32767`, right positive) |
| `28..29` | `Int16` | `leftStickY` | Analog Left Stick Y (`-32767..32767`, up positive — XInput convention) |
| `30..31` | `Int16` | `rightStickX` | Analog Right Stick X (`-32767..32767`, right positive) |
| `32..33` | `Int16` | `rightStickY` | Analog Right Stick Y (`-32767..32767`, up positive — XInput convention) |
| `34..35` | `UInt16` | `reserved` | For `Rumble` (`0x04`): `leftMotor8` (`[34]`) & `rightMotor8` (`[35]`) |
| `36..43` | `Bytes[8]` | `hmacTag8` | First 8 bytes of `HMAC-SHA256(udpSessionKey, bytes[0..35])` |

### 2.4 Button Bitmask (`UInt16`)

| Bit | Hex | Controller Button |
|---|---|---|
| `0` | `0x0001` | D-Pad Up |
| `1` | `0x0002` | D-Pad Down |
| `2` | `0x0004` | D-Pad Left |
| `3` | `0x0008` | D-Pad Right |
| `4` | `0x0010` | Start |
| `5` | `0x0020` | Select / Back |
| `6` | `0x0040` | L3 (Left Stick Click) |
| `7` | `0x0080` | R3 (Right Stick Click) |
| `8` | `0x0100` | L1 / LB |
| `9` | `0x0200` | R1 / RB |
| `10` | `0x0400` | Home / Guide |
| `12` | `0x1000` | A (South) |
| `13` | `0x2000` | B (East) |
| `14` | `0x4000` | X (West) |
| `15` | `0x8000` | Y (North) |
