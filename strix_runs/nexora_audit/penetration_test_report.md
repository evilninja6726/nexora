# Strix Security & Reliability Audit Report — Project `NEXORA`

- **Audit Timestamp**: `2026-11-30T18:28:38.088393+00:00`
- **Targets Audited**: `android-app/` (Kotlin/Compose), `macos-companion/` (Swift 6/POSIX/Network), `crossover-xinput-bridge/` (C PE32+ XInput DLL)
- **Validated Exploitable Vulnerabilities**: **0 Open**

## 1. Live Adversarial Exploit & Reliability Matrix

| Check ID | Attack / Reliability Vector | Outcome | Measured Evidence |
|---|---|---|---|
| `STRIX-01` | Unauthenticated UDP Input Injection | **BLOCKED** | 0/19 forged packets accepted; XInput state remained 0x0000 |
| `STRIX-02` | TCP Control 120KB Line-Bomb DoS | **BLOCKED** | Oversized frame dropped cleanly at 16,384-byte guard; server remained responsive |
| `STRIX-03` | Command Injection & Path Traversal in Control Frames | **BLOCKED** | Shell metacharacters treated strictly as inert data; zero Process/shell execution paths |
| `STRIX-04` | UDP Replay & 44-Byte Exhaustive Bit-Flip Tampering | **BLOCKED** | 10/10 replays and 44/44 bit-flipped frames rejected by ReplayWindow + constant-time HMAC-SHA256 |
| `STRIX-05` | 1,200-Datagram Malformed UDP Fuzzer (0..2048B) | **BLOCKED** | Zero crashes, hangs, or state corruption |
| `PERF-01` | 2,000-Packet Sustained High-Rate Session & RTT Telemetry | **PASSED** | 2,000 packets processed cleanly; RTT p50=0.070ms, p95=0.135ms, p99=0.223ms |
| `REL-01` | Abrupt Network Drop Stuck-Input Watchdog | **PASSED** | All held buttons/axes auto-released to 0 within 500ms |
| `STRIX-06` | 6-Digit PIN Brute-Force Flood | **BLOCKED** | Locked out attacker IP immediately on attempt 6 |

## 2. Trust Boundary & Defense-in-Depth Summary

1. **Local Network Restriction (`LocalNetworkGuard`)**: Both Android client and macOS Companion reject public routable IPv4/IPv6 addresses and cloud metadata (`169.254.169.254`), permitting only RFC1918 private LAN subnets, non-metadata link-local, and loopback.
2. **Cryptographic Pairing & Datagram Integrity (`NexoraCrypto`)**:
   - First-time pairing requires the 6-digit PIN displayed on the Mac via `HMAC-SHA256` challenge-response (`serverNonce:clientNonce:deviceId`), protected by `AuthRateLimiter` (`5` failures / `60s` lockout).
   - Every 44-byte `NXRP` UDP datagram carries an 8-byte `HMAC-SHA256` authentication tag verified in constant time plus a 64-packet sliding `ReplayWindow`.
3. **Zero Command Execution Surface**: Neither Android nor macOS passes network strings to shells, `Runtime.exec`, `Process`, or reflection; TCP JSON control frames enforce a strict `16,384`-byte line cap.
4. **Triple Stuck-Input Fail-Safe**:
   - Graceful `DISCONNECT` (`0x05`) / `BYE` bursts neutral state on exit.
   - `NexoraCompanionServer` `500 ms` watchdog releases all held `CGEvent` keys/mouse buttons and zeroes `xinput_state.bin` on packet loss.
   - `nexora_xinput.dll` enforces an independent `2000 ms` staleness check on `updatedUnixMs` inside CrossOver even if the Mac companion process is terminated abruptly.
