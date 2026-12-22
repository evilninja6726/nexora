# NEXORA

**Turn your Android phone into a wireless game controller for Mac & Windows.**

Want to play PC or Mac games without using a keyboard and without buying a physical controller? **NEXORA** turns your Android phone's touchscreen into a complete console gamepad over your home Wi-Fi (or phone Hotspot).

No cables, no accounts, no subscriptions, and no complicated setup.

---

## Download NEXORA (`v1.7.0`)

Download the phone app plus the companion app for your computer:

- **For Android Phone**: [**Download `NEXORA-Controller-v1.7.0.apk`**](https://github.com/evilninja6726/nexora/releases/latest/download/NEXORA-Controller-v1.7.0.apk) *(Android 8.0 or newer)*
- **For Mac**: [**Download `NEXORA-Companion-macOS-v1.7.1.zip`**](https://github.com/evilninja6726/nexora/releases/latest/download/NEXORA-Companion-macOS-v1.7.1.zip) *(macOS 14 Sonoma or newer, Apple Silicon)*
- **For Windows PC**: [**Download `NEXORA-Companion-Windows-v1.7.0.zip`**](https://github.com/evilninja6726/nexora/releases/latest/download/NEXORA-Companion-Windows-v1.7.0.zip) *(Windows 10 / Windows 11, 64-bit — no installation needed!)*
- Or view all downloads on the [**Releases Page**](https://github.com/evilninja6726/nexora/releases/latest).

---

## How to Set Up and Play (Takes 1 Minute)

### Step 1: Connect to the Same Wi-Fi
Make sure your **Mac or Windows PC** and your **Android phone** are on the same Wi-Fi network (or your phone's Personal Hotspot).

### Step 2: Open NEXORA Companion on Your Computer

#### On Mac:
1. Unzip **`NEXORA-Companion-macOS-v1.7.0.zip`** and open **NEXORA Companion**.
   - *Tip: If macOS shows a security warning the first time, **Right-click** (or Control-click) **NEXORA Companion** and choose **Open**.*
2. Click **Allow** if macOS asks to find devices on your local network.
3. For **CrossOver** games, click **Enable Controller** once next to your game (or switch to **Keyboard & Mouse** for native Mac games).

#### On Windows PC:
1. Extract **`NEXORA-Companion-Windows-v1.7.0.zip`** and open **`NEXORA Companion.exe`** inside the folder.
   - *Tip: If Windows Firewall asks for access, tick **Private networks** and click **Allow**.*
2. Click **Enable Controller for a Game...** once and pick your game's `.exe` file (or switch to **Keyboard & Mouse** for older games).

### Step 3: Open NEXORA on Your Android Phone
1. Install **`NEXORA-Controller-v1.7.0.apk`** on your phone and open **NEXORA**.
2. Type the **6-digit PIN** shown on your Mac or PC screen (only needed the first time — next time it remembers your computer automatically).
3. Tap your computer's name under **Your Computers on Wi-Fi** and start playing!

---

## Features

- **Recommended Layout + 4 Built-in Layouts + Custom Layouts**:
  - **Recommended** *(Default)*: Ergonomic thumb layout with compact left stick, D-pad, and right-side **Touch-Screen Camera**
  - **Layout 1**: Both thumbsticks at bottom
  - **Layout 2**: Left stick at top + **Touch-Screen Camera** on the right
  - **Layout 3**: Left stick at top, right stick at bottom
  - **Layout 4**: Bottom stick + **Touch-Screen Camera**
  - Create new layouts and **copy settings from any existing layout**.
- **Custom Joystick & Camera Rotation Sensitivity**: Tap the **Speed** icon right in the top bar while playing (or open **Settings → Sensitivity**) to dial in **Joystick Sensitivity (`10%`–`300%`)**, **Camera Rotation Sensitivity (`10%`–`400%`)**, and **Vertical Camera Sensitivity**.
- **Move & Resize Any Button Live on Screen**: Tap the **Move & Resize** icon (`✥`) while playing to drag any individual button anywhere and resize single buttons (`50%`–`200%`) or all controls live on screen.
- **Multi-Finger Gameplay & Phone Vibration**: Walk, aim, pull triggers, and press action buttons all at the same time with haptic & in-game vibration.
- **Keyboard & Mouse Mode**: Switch to **Keyboard & Mouse** on Mac or Windows to play older games that don't support game controllers.
- **Safe Stop Protection**: If Wi-Fi drops or your phone locks, NEXORA automatically releases all buttons in half a second so your character never gets stuck moving.

---

<details>
<summary><strong>For Developers (Build from Source & Technical Docs)</strong></summary>

- **Android App (`android-app/`)**: Kotlin 2.0 + Jetpack Compose (`JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleRelease`)
- **macOS Companion (`macos-companion/`)**: Swift 6 + SwiftUI (`./macos-companion/package_app.sh` and `./macos-companion/run_tests.sh`)
- **Windows Companion (`windows-companion/`)**: Freestanding 64-bit Win32 C (`python3 windows-companion/build_windows.py` and `python3 windows-companion/run_windows_tests.py`)
- **CrossOver XInput Bridge (`crossover-xinput-bridge/`)**: 64-bit Windows XInput DLLs (`python3 crossover-xinput-bridge/build_bridge.py`)
- **Detailed Docs**: [Setup & Pairing](docs/SETUP_AND_PAIRING.md) · [Controller Mapping](docs/CONTROLLER_MAPPING.md) · [Architecture & Protocol](docs/ARCHITECTURE.md) · [Technical Research](docs/TECHNICAL_RESEARCH.md) · [Known Limitations](docs/KNOWN_LIMITATIONS.md) · [Test & Security Verification](docs/TEST_AND_VERIFICATION_REPORT.md)

</details>
