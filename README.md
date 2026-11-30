# NEXORA

**Turn your Android phone into a wireless game controller for your Mac.**

Want to play PC games on your MacBook (through **CrossOver** or native Mac games) without using a keyboard and without buying a physical controller? **NEXORA** turns your Android phone's touchscreen into a complete console gamepad over your home Wi-Fi.

No cables, no accounts, no subscriptions, and no complicated setup.

---

## Download NEXORA

Download both apps directly from the latest release:

- **For Android Phone**: [**Download `NEXORA-Controller-v1.1.0.apk`**](https://github.com/evilninja6726/nexora/releases/latest/download/NEXORA-Controller-v1.1.0.apk) *(Android 8.0 or newer)*
- **For Mac**: [**Download `NEXORA-Companion-macOS-v1.1.0.zip`**](https://github.com/evilninja6726/nexora/releases/latest/download/NEXORA-Companion-macOS-v1.1.0.zip) *(macOS 14 Sonoma or newer, Apple Silicon)*
- Or view all downloads on the [**Releases Page**](https://github.com/evilninja6726/nexora/releases/latest).

---

## How to Set Up and Play (Takes 1 Minute)

### Step 1: Connect to the Same Wi-Fi
Make sure your **Mac** and your **Android phone** are connected to the same Wi-Fi network.

### Step 2: Open NEXORA Companion on Your Mac
1. Unzip **`NEXORA-Companion-macOS-v1.0.0.zip`** and open **NEXORA Companion**.
   - *Tip: If macOS shows a security warning the first time you open it, **Right-click** (or Control-click) **NEXORA Companion** and choose **Open**.*
2. If macOS asks *"Allow NEXORA Companion to find devices on local networks?"*, click **Allow**.
3. If you play games through **CrossOver**, find your game in the list and click **Enable XInput** so your game sees a real Xbox controller.
4. Keep an eye on the **6-digit PIN** shown on the Mac window.

### Step 3: Open NEXORA on Your Android Phone
1. Install **`NEXORA-Controller-v1.0.0.apk`** on your phone and open **NEXORA**.
2. Type the **6-digit PIN** from your Mac screen (you only have to enter this once — next time it remembers your Mac automatically).
3. Tap your Mac's name under **Nearby Mac Companions**.

### Step 4: Start Your Game and Play!
Launch your game in **CrossOver** (or click **Launch Game** right inside the Mac app). Your phone is now a wireless controller!

---

## Features

- **Complete Console Layout**: Left & right 360° analog thumbsticks, `A / B / X / Y` buttons, `D-Pad`, `L1 / R1` shoulder buttons, analog `L2 / R2` triggers, `L3 / R3` stick-click buttons, `Start`, `Select`, and `Home`.
- **Multi-Finger Gameplay**: Move, look around, pull triggers, and press action buttons all at the same time smoothly.
- **Game Vibration & Haptics**: Feel button clicks and real in-game rumble on your phone.
- **Make It Yours**:
  - Resize buttons and joysticks (`70%` to `150%`).
  - Drag and move any button or stick anywhere on your screen.
  - Change button transparency.
  - Switch between right-handed and left-handed layouts.
  - Adjust joystick sensitivity and dead-zones.
  - Save different layouts for different games.
- **Keyboard & Mouse Backup Mode**: Playing an older game that doesn't support controllers? Switch the Mac app to **Keyboard & Mouse Fallback** mode to map controller buttons to any keyboard keys and smooth mouse movement.
- **Safe Stop Protection**: If your Wi-Fi drops or your phone locks, NEXORA automatically releases all buttons in half a second so your character never gets stuck walking.

---

## Common Questions

**My Mac doesn't show up automatically on my phone. What should I do?**
Look at the top of the **NEXORA Companion** window on your Mac to see its IP address (for example, `192.168.1.20`). Type that number into the **Mac Local IP** box on your phone, keep Port as `47991`, enter the 6-digit PIN, and tap **Connect Wirelessly**.

**When do I need macOS Accessibility permission?**
- For **CrossOver XInput Gamepad mode** (default), **no** extra Mac permissions are needed.
- Only if you switch to **Keyboard & Mouse Fallback** mode will macOS ask you to allow **NEXORA Companion** in **System Settings → Privacy & Security → Accessibility** so it can press keys and move the mouse for you.

**Can I play when I don't have home Wi-Fi?**
Yes! Turn on your Android phone's **Personal Wi-Fi Hotspot** and connect your MacBook to it.

---

<details>
<summary><strong>For Developers (Build from Source & Technical Docs)</strong></summary>

- **Android App (`android-app/`)**: Kotlin 2.0 + Jetpack Compose (`JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleRelease`)
- **macOS Companion (`macos-companion/`)**: Swift 6 + SwiftUI (`./macos-companion/package_app.sh` and `./macos-companion/run_tests.sh`)
- **CrossOver XInput Bridge (`crossover-xinput-bridge/`)**: 64-bit Windows XInput DLLs (`python3 crossover-xinput-bridge/build_bridge.py`)
- **Detailed Docs**: [Setup & Pairing](docs/SETUP_AND_PAIRING.md) · [Controller Mapping](docs/CONTROLLER_MAPPING.md) · [Architecture & Protocol](docs/ARCHITECTURE.md) · [Technical Research](docs/TECHNICAL_RESEARCH.md) · [Known Limitations](docs/KNOWN_LIMITATIONS.md) · [Test & Security Verification](docs/TEST_AND_VERIFICATION_REPORT.md)

</details>
