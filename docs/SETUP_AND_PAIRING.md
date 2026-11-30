# NEXORA — Setup, Connection & Wireless Pairing Guide

Keep installation and gameplay under **60 seconds**: install the APK on your Android phone, open `NEXORA Companion.app` on your MacBook, pair once with the 6-digit PIN, and launch your game in CrossOver.

---

## 1. Quick-Start Installation

### A. Install on macOS (MacBook)
1. Locate the pre-built macOS app bundle at:
   - `dist/NEXORA Companion.app` (you can launch it right in place or drag it into `/Applications`).
   - To rebuild from source anytime: `./macos-companion/package_app.sh`
2. Open **`NEXORA Companion.app`**.
   - macOS may prompt: *"NEXORA Companion would like to find and connect to devices on your local network."* Click **Allow**.
   - Note the **Local Wi-Fi IP** (e.g., `192.168.1.20 : 47991`) and the **6-Digit Pairing PIN** shown on the dashboard.
3. **Enable CrossOver Native XInput Gamepad**:
   - Under **Detected CrossOver Bottles & Games**, confirm your bottle/game (e.g., **`Outlast 2`**) shows **`XINPUT READY`** (click **Enable XInput** if not yet enabled).
   - *(Optional)* If you plan to use **Keyboard & Mouse Fallback** mode for non-XInput games, switch the segmented toggle to **Keyboard & Mouse Fallback** and click **Grant Access** to enable `NEXORA Companion` under **System Settings -> Privacy & Security -> Accessibility**.

### B. Install on Android Smartphone
1. Copy **`dist/NEXORA-Controller-v1.0.0.apk`** (`1.1 MB` signed release APK) or `dist/NEXORA-Controller-debug.apk` to your Android phone (via AirDrop/Blip, Google Drive, local transfer, or USB `adb install dist/NEXORA-Controller-v1.0.0.apk`).
   - To open or build in Android Studio: open the `android-app/` folder in Android Studio, or run `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleRelease` inside `android-app/`.
2. Launch **NEXORA** on your Android phone (opens automatically in immersive landscape orientation).

---

## 2. Wireless Discovery, Pairing & Auto-Reconnect

### Automatic Discovery (Recommended)
1. Ensure your Android phone and MacBook are connected to the **same Wi-Fi network**.
2. On the Android **NEXORA Connection Hub**, your Mac appears automatically under **Nearby Mac Companions** (discovered via dual mDNS `_nexora._udp.` + UDP broadcast on port `47990`).
3. **First-Time Pairing**:
   - Enter the **6-Digit Pairing PIN** displayed on `NEXORA Companion.app` into the **6-Digit Mac Pairing PIN** box on Android.
   - Tap your Mac's card in **Nearby Mac Companions**.
   - Once paired, Mac issues a cryptographic 256-bit trust token (`pairToken`) saved locally on both devices (`PAIRED` badge appears).
4. **Subsequent Sessions & Temporary Wi-Fi Drops**:
   - You **never need to re-enter the PIN** unless you click **New PIN** / reset trust.
   - Tapping a `PAIRED` Mac connects immediately, and temporary Wi-Fi drops automatically recover via exponential backoff while releasing any held game inputs within `500 ms` so characters never get stuck moving.

### Manual IP & Port Fallback
If your Wi-Fi router enables **AP / Client Isolation** or blocks multicast/broadcast packets:
1. Read the IP address and port from the top of `NEXORA Companion.app` (e.g., `192.168.1.20` and port `47991`).
2. Enter the IP, Port (`47991`), and 6-Digit PIN (first time only) in the right-hand **Pairing & Direct IP Link** panel on Android.
3. Tap **CONNECT WIRELESSLY**.

---

## 3. Firewall & Network Ports Summary

| Port | Protocol | Purpose | Scope |
|---|---|---|---|
| `47990` | UDP | Automatic LAN Discovery Broadcast (`NXRD` / `NXRO`) | Local LAN (`RFC1918`) only |
| `47991` | TCP | Control Channel, 6-Digit PIN Challenge-Response & Profile Sync | Local LAN (`RFC1918`) only |
| `47992` | UDP | Real-Time 44-Byte Binary Input (`100 Hz`), RTT Ping & Rumble | Local LAN (`RFC1918`) only |
