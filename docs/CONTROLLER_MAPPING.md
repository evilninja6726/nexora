# NEXORA — Controller Layout, Customization & Game Mapping Reference

## 1. Complete Console Controller Surface

NEXORA implements a full 15-button + 2-analog-stick + 2-analog-trigger Xbox/Console layout:

| Control | Location | XInput Gamepad Output | Default `Outlast 2` Action (XInput) | Default Keyboard/Mouse Fallback (`Outlast 2`) |
|---|---|---|---|---|
| **Left Stick** | Left Primary | `sThumbLX`, `sThumbLY` (`-32767..32767`, 360°) | 360° Analog Walk / Strafe | `W` / `S` / `A` / `D` |
| **L3** | Lower-Left | `XINPUT_GAMEPAD_LEFT_THUMB` (`0x0040`) | Toggle Sprint / Run | `LEFT_SHIFT` |
| **D-Pad (8-Way)** | Lower-Inner Left | `DPAD_UP/DOWN/LEFT/RIGHT` (`0x0001..0x0008`) | Camcorder Zoom In/Out, Mic | `SCROLL_UP` / `SCROLL_DOWN` / `V` / `H` |
| **Right Stick** | Lower-Inner Right | `sThumbRX`, `sThumbRY` (`-32767..32767`, 360°) | 360° Smooth Camera Look | Sub-Pixel Relative Mouse Look |
| **R3** | Lower-Right | `XINPUT_GAMEPAD_RIGHT_THUMB` (`0x0080`) | Toggle Night Vision | `F` |
| **A (South)** | Right Diamond Bottom | `XINPUT_GAMEPAD_A` (`0x1000`) | Jump / Confirm | `SPACE` |
| **B (East)** | Right Diamond Right | `XINPUT_GAMEPAD_B` (`0x2000`) | Crouch / Back | `LEFT_CTRL` |
| **X (West)** | Right Diamond Left | `XINPUT_GAMEPAD_X` (`0x4000`) | Interact / Use | `MOUSE_LEFT` |
| **Y (North)** | Right Diamond Top | `XINPUT_GAMEPAD_Y` (`0x8000`) | Reload Camcorder Battery | `R` |
| **L1 / LB** | Top-Left Bumper | `XINPUT_GAMEPAD_LEFT_SHOULDER` (`0x0100`) | Look Back Behind | `LEFT_ALT` |
| **R1 / RB** | Top-Right Bumper | `XINPUT_GAMEPAD_RIGHT_SHOULDER` (`0x0200`) | Raise / Lower Camcorder | `MOUSE_RIGHT` |
| **L2 / LT** | Top-Left Trigger | `bLeftTrigger` (`0..255` Analog Pull) | Analog Peek / Lean Left | `Q` |
| **R2 / RT** | Top-Right Trigger | `bRightTrigger` (`0..255` Analog Pull) | Analog Peek / Lean Right | `E` |
| **Select / Back** | Center Left | `XINPUT_GAMEPAD_BACK` (`0x0020`) | Inventory / Recordings | `TAB` |
| **Home / Guide** | Center Emblem | `XINPUT_GAMEPAD_GUIDE` (`0x0400` via `@100`) | Guide / Crawl Toggle | `C` |
| **Start** | Center Right | `XINPUT_GAMEPAD_START` (`0x0010`) | Pause / Game Menu | `ESCAPE` |

---

## 2. Analog Joysticks & Trigger Mechanics

- **Simultaneous Multi-Touch**: Driven by a raw `PointerId`-keyed multi-pointer state machine (`MultiTouchControllerEngine`). You can move with the Left Stick, aim with the Right Stick, pull `R2` analog lean, and chord `A + X` with 4–5 fingers simultaneously without pointer stealing.
- **Analog Triggers (`L2 / LT` & `R2 / RT`)**: Tap near the top of the trigger zone for a quick actuation, or slide downward through the trigger bar to smoothly modulate `0%` to `100%` (`0..255`) analog output (with a mechanical haptic detent at `95%` pull).
- **Stick Response Curves**:
  - **Linear**: Direct `1:1` proportional deflection after radial dead-zone rescaling.
  - **Precision**: Gentle exponential curve ($t^{1.85}$) for fine-grained camera aiming near center.
  - **Aggressive**: Fast ramp ($t^{0.65}$) for rapid turn-arounds.
  - **S-Curve**: Smooth Hermite cubic ($3t^2 - 2t^3$) balancing center precision with smooth outer acceleration.

---

## 3. Customizing Layouts, Profiles & Key Bindings

1. **Repositioning Controls (Drag-and-Drop)**:
   - On the Android Controller screen, tap the **Crosshair / Move icon** in the top HUD pill to enter **Layout Edit Mode**.
   - Drag any control cluster (`Left Stick`, `Right Stick`, `D-Pad`, `ABXY`, `L1/R1`, `L2/R2`, `L3/R3`, `Center`) to your preferred thumb position.
   - Tap the **Reset icon** anytime to snap back to factory console ergonomics.
2. **Controller Studio (`Tune / Sliders icon`)**:
   - **Layout & Profiles Tab**: Adjust **Button Scale (`70%–150%`)**, **Joystick Scale (`70%–150%`)**, **Control Opacity (`25%–100%`)**, **Right-Handed vs. Left-Handed** mirrored layout, **Haptic Feedback & XInput Rumble**, and save unlimited per-game profiles.
   - **Analog Sticks Tab**: Independently tune Left and Right Stick **Dead-Zone (`0%–40%`)**, **Sensitivity (`0.35x–2.20x`)**, and **Response Curve**.
   - **Keyboard Mapping Tab**: Customize every button's macOS keyboard/mouse fallback binding (immediately synced over TCP to `NEXORA Companion.app`).
