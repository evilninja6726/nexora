#include <stdint.h>

typedef uint32_t DWORD;
typedef uint16_t WORD;
typedef uint16_t WCHAR;
typedef uint8_t  BYTE;
typedef int16_t  SHORT;
typedef int32_t  BOOL;
typedef uint32_t UINT;
typedef uint64_t ULONG_PTR;
typedef void*    HANDLE;
typedef const char* LPCSTR;

#define INVALID_HANDLE_VALUE ((HANDLE)(intptr_t)-1)
#define GENERIC_READ  0x80000000U
#define GENERIC_WRITE 0x40000000U
#define FILE_SHARE_READ  0x00000001U
#define FILE_SHARE_WRITE 0x00000002U
#define OPEN_EXISTING 3U
#define OPEN_ALWAYS   4U
#define FILE_ATTRIBUTE_NORMAL 0x00000080U
#define FILE_BEGIN    0U

#define ERROR_SUCCESS 0U
#define ERROR_DEVICE_NOT_CONNECTED 1167U
#define ERROR_EMPTY 4306U

#define XINPUT_DEVTYPE_GAMEPAD 0x01
#define XINPUT_DEVSUBTYPE_GAMEPAD 0x01
#define BATTERY_TYPE_WIRED 0x01
#define BATTERY_LEVEL_FULL 0x03

#define INPUT_MOUSE     0U
#define INPUT_KEYBOARD  1U
#define KEYEVENTF_KEYUP       0x0002U
#define KEYEVENTF_SCANCODE    0x0008U
#define MOUSEEVENTF_MOVE      0x0001U
#define MOUSEEVENTF_LEFTDOWN  0x0002U
#define MOUSEEVENTF_LEFTUP    0x0004U
#define MOUSEEVENTF_RIGHTDOWN 0x0008U
#define MOUSEEVENTF_RIGHTUP   0x0010U
#define MOUSEEVENTF_MIDDLEDOWN 0x0020U
#define MOUSEEVENTF_MIDDLEUP  0x0040U
#define MOUSEEVENTF_WHEEL     0x0800U

/* Standard Microsoft x64 ABI XInput structures */
typedef struct _XINPUT_GAMEPAD {
    WORD  wButtons;
    BYTE  bLeftTrigger;
    BYTE  bRightTrigger;
    SHORT sThumbLX;
    SHORT sThumbLY;
    SHORT sThumbRX;
    SHORT sThumbRY;
} XINPUT_GAMEPAD;

typedef struct _XINPUT_STATE {
    DWORD          dwPacketNumber;
    XINPUT_GAMEPAD Gamepad;
} XINPUT_STATE;

typedef struct _XINPUT_VIBRATION {
    WORD wLeftMotorSpeed;
    WORD wRightMotorSpeed;
} XINPUT_VIBRATION;

typedef struct _XINPUT_CAPABILITIES {
    BYTE             Type;
    BYTE             SubType;
    WORD             Flags;
    XINPUT_GAMEPAD   Gamepad;
    XINPUT_VIBRATION Vibration;
} XINPUT_CAPABILITIES;

typedef struct _XINPUT_BATTERY_INFORMATION {
    BYTE BatteryType;
    BYTE BatteryLevel;
} XINPUT_BATTERY_INFORMATION;

typedef struct _XINPUT_KEYSTROKE {
    WORD  VirtualKey;
    WCHAR Unicode;
    WORD  Flags;
    BYTE  UserIndex;
    BYTE  HidCode;
} XINPUT_KEYSTROKE;

typedef struct _GUID {
    uint32_t Data1;
    uint16_t Data2;
    uint16_t Data3;
    uint8_t  Data4[8];
} GUID;

typedef struct _FILETIME {
    DWORD dwLowDateTime;
    DWORD dwHighDateTime;
} FILETIME;

/* Exact 40-byte x64 Win32 INPUT structure for SendInput */
typedef struct _MOUSEINPUT_X64 {
    int32_t   dx;
    int32_t   dy;
    uint32_t  mouseData;
    uint32_t  dwFlags;
    uint32_t  time;
    uint32_t  _pad0;
    ULONG_PTR dwExtraInfo;
} MOUSEINPUT_X64;

typedef struct _KEYBDINPUT_X64 {
    uint16_t  wVk;
    uint16_t  wScan;
    uint32_t  dwFlags;
    uint32_t  time;
    uint32_t  _pad0;
    ULONG_PTR dwExtraInfo;
} KEYBDINPUT_X64;

typedef struct _INPUT_X64 {
    uint32_t type;
    uint32_t _padHeader;
    union {
        MOUSEINPUT_X64 mi;
        KEYBDINPUT_X64 ki;
    } u;
} INPUT_X64;

/*
 * Exact 64-byte naturally aligned IPC block shared with NEXORA macOS Companion:
 * - reserved[0] = kmActive (1 = inject Win32 SendInput Keyboard/Mouse directly inside CrossOver!)
 * - reserved[1..21] = 21 Win32 VK/Mouse action codes for slots 0..20
 */
typedef struct _NexoraSharedXInput {
    uint32_t magic;              /* 0x4E585241 ("NXRA") */
    uint16_t version;            /* 1 */
    uint8_t  virtualPadPlugged;  /* 1 = report Xbox 360 pad connected, 0 = unplugged */
    uint8_t  inputActive;        /* 1 = XInput controller mode active, 0 = zero XInput */
    uint64_t updatedUnixMs;      /* UTC epoch milliseconds from macOS Companion */
    uint32_t packetNumber;       /* Monotonic XInput packet number */
    uint16_t buttons;            /* XInput wButtons bitmask (+ 0x0400 Guide) */
    uint8_t  leftTrigger;        /* 0..255 */
    uint8_t  rightTrigger;       /* 0..255 */
    int16_t  thumbLX;            /* -32768..32767 */
    int16_t  thumbLY;            /* -32768..32767 */
    int16_t  thumbRX;            /* -32768..32767 */
    int16_t  thumbRY;            /* -32768..32767 */
    uint8_t  reserved[32];       /* [0]=kmActive, [1..21]=slotVkCodes */
} NexoraSharedXInput;

typedef struct _NexoraSharedRumble {
    uint32_t magic;              /* 0x4E585242 ("NXRB") */
    uint16_t leftMotor;
    uint16_t rightMotor;
    uint32_t sequence;
    uint32_t reserved;
} NexoraSharedRumble;

__declspec(dllimport) HANDLE __stdcall CreateFileA(
    LPCSTR lpFileName, DWORD dwDesiredAccess, DWORD dwShareMode,
    void* lpSecurityAttributes, DWORD dwCreationDisposition,
    DWORD dwFlagsAndAttributes, HANDLE hTemplateFile);
__declspec(dllimport) BOOL __stdcall ReadFile(
    HANDLE hFile, void* lpBuffer, DWORD nNumberOfBytesToRead,
    DWORD* lpNumberOfBytesRead, void* lpOverlapped);
__declspec(dllimport) BOOL __stdcall WriteFile(
    HANDLE hFile, const void* lpBuffer, DWORD nNumberOfBytesToWrite,
    DWORD* lpNumberOfBytesWritten, void* lpOverlapped);
__declspec(dllimport) DWORD __stdcall SetFilePointer(
    HANDLE hFile, int32_t lDistanceToMove, int32_t* lpDistanceToMoveHigh, DWORD dwMoveMethod);
__declspec(dllimport) BOOL __stdcall CloseHandle(HANDLE hObject);
__declspec(dllimport) void __stdcall GetSystemTimeAsFileTime(FILETIME* lpSystemTimeAsFileTime);
__declspec(dllimport) UINT __stdcall SendInput(UINT cInputs, INPUT_X64* pInputs, int cbSize);
__declspec(dllimport) UINT __stdcall MapVirtualKeyA(UINT uCode, UINT uMapType);

static BOOL g_enabled = 1;
static HANDLE g_stateHandle = INVALID_HANDLE_VALUE;
static HANDLE g_rumbleHandle = INVALID_HANDLE_VALUE;
static HANDLE g_proofHandle = INVALID_HANDLE_VALUE;
static uint32_t g_rumbleSeq = 0;
static uint32_t g_getStateCalls = 0;
static uint32_t g_getCapsCalls = 0;

/* In-process Win32 Keyboard & Mouse tracking state (zero macOS Accessibility permissions needed!) */
static uint8_t  g_heldVk[256] = {0};
static uint8_t  g_heldMouseLeft = 0;
static uint8_t  g_heldMouseRight = 0;
static uint8_t  g_heldMouseMid = 0;
static uint8_t  g_scrollUpLatch = 0;
static uint8_t  g_scrollDownLatch = 0;
static uint8_t  g_anyKmHeld = 0;
static uint64_t g_lastKmTickMs = 0;
static int32_t  g_subpixelRx = 0;
static int32_t  g_subpixelRy = 0;

/* Default 21 slot VK codes if companion didn't populate reserved[1..21] */
static const uint8_t DEFAULT_SLOT_VKS[21] = {
    0x57, /* 0: MOVE_UP -> W */
    0x53, /* 1: MOVE_DOWN -> S */
    0x41, /* 2: MOVE_LEFT -> A */
    0x44, /* 3: MOVE_RIGHT -> D */
    0x20, /* 4: A -> SPACE */
    0xA2, /* 5: B -> LEFT_CTRL */
    0x01, /* 6: X -> MOUSE_LEFT */
    0x52, /* 7: Y -> R */
    0xA4, /* 8: L1 -> LEFT_ALT */
    0x02, /* 9: R1 -> MOUSE_RIGHT */
    0x51, /* 10: L2 -> Q */
    0x45, /* 11: R2 -> E */
    0xA0, /* 12: L3 -> LEFT_SHIFT */
    0x46, /* 13: R3 -> F */
    0xFE, /* 14: DPAD_UP -> SCROLL_UP */
    0xFF, /* 15: DPAD_DOWN -> SCROLL_DOWN */
    0x56, /* 16: DPAD_LEFT -> V */
    0x48, /* 17: DPAD_RIGHT -> H */
    0x1B, /* 18: START -> ESCAPE */
    0x09, /* 19: SELECT -> TAB */
    0x43  /* 20: HOME -> C */
};

typedef struct _NexoraGameProof {
    uint32_t magic;        /* 0x4E585256 ("NXRV") */
    uint32_t getCapsCalls;
    uint32_t getStateCalls;
    uint16_t lastButtons;
    uint8_t  lastLT;
    uint8_t  lastRT;
    int16_t  lastLX;
    int16_t  lastLY;
    int16_t  lastRX;
    int16_t  lastRY;
} NexoraGameProof;

static void mem_zero(void* ptr, uint32_t len) {
    uint8_t* p = (uint8_t*)ptr;
    for (uint32_t i = 0; i < len; i++) p[i] = 0;
}

static void send_win_key(uint8_t vk, uint8_t down) {
    if (vk < 0x08 || vk >= 0xF0) return;
    if (g_heldVk[vk] == down) return;
    g_heldVk[vk] = down;

    INPUT_X64 inp;
    mem_zero(&inp, sizeof(inp));
    inp.type = INPUT_KEYBOARD;
    inp.u.ki.wVk = (uint16_t)vk;
    inp.u.ki.wScan = (uint16_t)MapVirtualKeyA((UINT)vk, 0U);
    inp.u.ki.dwFlags = (inp.u.ki.wScan ? KEYEVENTF_SCANCODE : 0U) | (down ? 0U : KEYEVENTF_KEYUP);
    SendInput(1U, &inp, (int)sizeof(INPUT_X64));
}

static void send_win_mouse_btn(int btn, uint8_t down) {
    INPUT_X64 inp;
    mem_zero(&inp, sizeof(inp));
    inp.type = INPUT_MOUSE;
    if (btn == 1) {
        if (g_heldMouseLeft == down) return;
        g_heldMouseLeft = down;
        inp.u.mi.dwFlags = down ? MOUSEEVENTF_LEFTDOWN : MOUSEEVENTF_LEFTUP;
    } else if (btn == 2) {
        if (g_heldMouseRight == down) return;
        g_heldMouseRight = down;
        inp.u.mi.dwFlags = down ? MOUSEEVENTF_RIGHTDOWN : MOUSEEVENTF_RIGHTUP;
    } else {
        if (g_heldMouseMid == down) return;
        g_heldMouseMid = down;
        inp.u.mi.dwFlags = down ? MOUSEEVENTF_MIDDLEDOWN : MOUSEEVENTF_MIDDLEUP;
    }
    SendInput(1U, &inp, (int)sizeof(INPUT_X64));
}

static void send_win_wheel(int32_t wheelDelta) {
    INPUT_X64 inp;
    mem_zero(&inp, sizeof(inp));
    inp.type = INPUT_MOUSE;
    inp.u.mi.mouseData = (uint32_t)wheelDelta;
    inp.u.mi.dwFlags = MOUSEEVENTF_WHEEL;
    SendInput(1U, &inp, (int)sizeof(INPUT_X64));
}

static void release_all_km_inputs(void) {
    if (!g_anyKmHeld) return;
    for (int vk = 8; vk < 240; vk++) {
        if (g_heldVk[vk]) send_win_key((uint8_t)vk, 0);
    }
    if (g_heldMouseLeft) send_win_mouse_btn(1, 0);
    if (g_heldMouseRight) send_win_mouse_btn(2, 0);
    if (g_heldMouseMid) send_win_mouse_btn(3, 0);
    g_scrollUpLatch = 0;
    g_scrollDownLatch = 0;
    g_subpixelRx = 0;
    g_subpixelRy = 0;
    g_anyKmHeld = 0;
}

static void inject_win32_km_from_shared(const NexoraSharedXInput* s, uint64_t nowMs) {
    uint8_t slotOn[21];
    slotOn[0]  = (s->thumbLY > 10500) ? 1 : 0;
    slotOn[1]  = (s->thumbLY < -10500) ? 1 : 0;
    slotOn[2]  = (s->thumbLX < -10500) ? 1 : 0;
    slotOn[3]  = (s->thumbLX > 10500) ? 1 : 0;
    slotOn[4]  = (s->buttons & 0x1000U) ? 1 : 0; /* A */
    slotOn[5]  = (s->buttons & 0x2000U) ? 1 : 0; /* B */
    slotOn[6]  = (s->buttons & 0x4000U) ? 1 : 0; /* X */
    slotOn[7]  = (s->buttons & 0x8000U) ? 1 : 0; /* Y */
    slotOn[8]  = (s->buttons & 0x0100U) ? 1 : 0; /* L1 */
    slotOn[9]  = (s->buttons & 0x0200U) ? 1 : 0; /* R1 */
    slotOn[10] = (s->leftTrigger >= 90U) ? 1 : 0; /* L2 */
    slotOn[11] = (s->rightTrigger >= 90U) ? 1 : 0; /* R2 */
    slotOn[12] = (s->buttons & 0x0040U) ? 1 : 0; /* L3 */
    slotOn[13] = (s->buttons & 0x0080U) ? 1 : 0; /* R3 */
    slotOn[14] = (s->buttons & 0x0001U) ? 1 : 0; /* DPAD_UP */
    slotOn[15] = (s->buttons & 0x0002U) ? 1 : 0; /* DPAD_DOWN */
    slotOn[16] = (s->buttons & 0x0004U) ? 1 : 0; /* DPAD_LEFT */
    slotOn[17] = (s->buttons & 0x0008U) ? 1 : 0; /* DPAD_RIGHT */
    slotOn[18] = (s->buttons & 0x0010U) ? 1 : 0; /* START */
    slotOn[19] = (s->buttons & 0x0020U) ? 1 : 0; /* SELECT */
    slotOn[20] = (s->buttons & 0x0400U) ? 1 : 0; /* HOME */

    uint8_t wantVk[256];
    mem_zero(wantVk, sizeof(wantVk));
    uint8_t wantML = 0, wantMR = 0, wantMM = 0, wantSU = 0, wantSD = 0;

    int hasCustomTable = (s->reserved[1] != 0 || s->reserved[5] != 0);
    for (int i = 0; i < 21; i++) {
        if (!slotOn[i]) continue;
        uint8_t code = hasCustomTable ? s->reserved[1 + i] : DEFAULT_SLOT_VKS[i];
        if (code == 0x01) wantML = 1;
        else if (code == 0x02) wantMR = 1;
        else if (code == 0x04) wantMM = 1;
        else if (code == 0xFE) wantSU = 1;
        else if (code == 0xFF) wantSD = 1;
        else if (code >= 0x08 && code < 0xF0) wantVk[code] = 1;
    }

    uint8_t anyActive = wantML | wantMR | wantMM;
    for (int vk = 8; vk < 240; vk++) {
        if (wantVk[vk]) anyActive = 1;
        if (wantVk[vk] != g_heldVk[vk]) send_win_key((uint8_t)vk, wantVk[vk]);
    }
    send_win_mouse_btn(1, wantML);
    send_win_mouse_btn(2, wantMR);
    send_win_mouse_btn(3, wantMM);

    if (wantSU && !g_scrollUpLatch) send_win_wheel(120);
    g_scrollUpLatch = wantSU;
    if (wantSD && !g_scrollDownLatch) send_win_wheel(-120);
    g_scrollDownLatch = wantSD;
    if (anyActive) g_anyKmHeld = 1;

    /* Frame-rate independent relative 3D RawInput mouse movement from Right Stick / Touch-Swipe Camera */
    uint64_t dtMs = (g_lastKmTickMs == 0 || nowMs <= g_lastKmTickMs) ? 16ULL : (nowMs - g_lastKmTickMs);
    if (dtMs > 50ULL) dtMs = 50ULL;
    g_lastKmTickMs = nowMs;

    int32_t rx = (int32_t)s->thumbRX;
    int32_t ry = (int32_t)s->thumbRY;
    if (rx > 400 || rx < -400 || ry > 400 || ry < -400) {
        /* At full deflection (32767) and 16ms frame: 32767 * 16 * 26 / 32767 / 16 = ~26 px/frame (~1600 px/sec) */
        g_subpixelRx += rx * (int32_t)dtMs * 26;
        g_subpixelRy += (-ry) * (int32_t)dtMs * 26;
        int32_t divisor = 32767 * 16;
        int32_t mdx = g_subpixelRx / divisor;
        int32_t mdy = g_subpixelRy / divisor;
        if (mdx != 0 || mdy != 0) {
            g_subpixelRx -= mdx * divisor;
            g_subpixelRy -= mdy * divisor;
            INPUT_X64 minp;
            mem_zero(&minp, sizeof(minp));
            minp.type = INPUT_MOUSE;
            minp.u.mi.dx = mdx;
            minp.u.mi.dy = mdy;
            minp.u.mi.dwFlags = MOUSEEVENTF_MOVE;
            SendInput(1U, &minp, (int)sizeof(INPUT_X64));
        }
    } else {
        g_subpixelRx = 0;
        g_subpixelRy = 0;
    }
}

static void write_game_proof(const XINPUT_GAMEPAD* gp) {
    if (g_proofHandle == INVALID_HANDLE_VALUE) {
        g_proofHandle = CreateFileA(
            "Y:\\Library\\Application Support\\NEXORA\\xinput_game_proof.bin",
            GENERIC_WRITE,
            FILE_SHARE_READ | FILE_SHARE_WRITE,
            0,
            OPEN_ALWAYS,
            FILE_ATTRIBUTE_NORMAL,
            0
        );
    }
    if (g_proofHandle != INVALID_HANDLE_VALUE) {
        NexoraGameProof p;
        p.magic = 0x4E585256U;
        p.getCapsCalls = g_getCapsCalls;
        p.getStateCalls = g_getStateCalls;
        p.lastButtons = gp ? gp->wButtons : 0;
        p.lastLT = gp ? gp->bLeftTrigger : 0;
        p.lastRT = gp ? gp->bRightTrigger : 0;
        p.lastLX = gp ? gp->sThumbLX : 0;
        p.lastLY = gp ? gp->sThumbLY : 0;
        p.lastRX = gp ? gp->sThumbRX : 0;
        p.lastRY = gp ? gp->sThumbRY : 0;
        DWORD w = 0;
        SetFilePointer(g_proofHandle, 0, 0, FILE_BEGIN);
        WriteFile(g_proofHandle, &p, sizeof(p), &w, 0);
    }
}

static uint64_t current_unix_ms(void) {
    FILETIME ft;
    GetSystemTimeAsFileTime(&ft);
    uint64_t ticks = ((uint64_t)ft.dwHighDateTime << 32) | (uint64_t)ft.dwLowDateTime;
    if (ticks < 116444736000000000ULL) return 0;
    return (ticks - 116444736000000000ULL) / 10000ULL;
}

static void zero_gamepad(XINPUT_GAMEPAD* gp) {
    gp->wButtons = 0;
    gp->bLeftTrigger = 0;
    gp->bRightTrigger = 0;
    gp->sThumbLX = 0;
    gp->sThumbLY = 0;
    gp->sThumbRX = 0;
    gp->sThumbRY = 0;
}

static int read_shared_state(NexoraSharedXInput* out) {
    if (g_stateHandle == INVALID_HANDLE_VALUE) {
        g_stateHandle = CreateFileA(
            "Y:\\Library\\Application Support\\NEXORA\\xinput_state.bin",
            GENERIC_READ,
            FILE_SHARE_READ | FILE_SHARE_WRITE,
            0,
            OPEN_EXISTING,
            FILE_ATTRIBUTE_NORMAL,
            0
        );
        if (g_stateHandle == INVALID_HANDLE_VALUE) {
            return 0;
        }
    }
    SetFilePointer(g_stateHandle, 0, 0, FILE_BEGIN);
    DWORD nRead = 0;
    BOOL ok = ReadFile(g_stateHandle, out, sizeof(NexoraSharedXInput), &nRead, 0);
    if (!ok || nRead < 32) {
        CloseHandle(g_stateHandle);
        g_stateHandle = INVALID_HANDLE_VALUE;
        return 0;
    }
    if (out->magic != 0x4E585241U || out->version != 1U) {
        return 0;
    }
    return 1;
}

BOOL __stdcall DllMain(HANDLE hInst, DWORD reason, void* reserved) {
    (void)hInst; (void)reserved;
    if (reason == 0 /* DLL_PROCESS_DETACH */) {
        release_all_km_inputs();
        if (g_stateHandle != INVALID_HANDLE_VALUE) {
            CloseHandle(g_stateHandle);
            g_stateHandle = INVALID_HANDLE_VALUE;
        }
        if (g_rumbleHandle != INVALID_HANDLE_VALUE) {
            CloseHandle(g_rumbleHandle);
            g_rumbleHandle = INVALID_HANDLE_VALUE;
        }
        if (g_proofHandle != INVALID_HANDLE_VALUE) {
            CloseHandle(g_proofHandle);
            g_proofHandle = INVALID_HANDLE_VALUE;
        }
    }
    return 1;
}

static DWORD read_xinput_internal(DWORD dwUserIndex, XINPUT_STATE* pState, WORD buttonMask) {
    if (!pState) return ERROR_DEVICE_NOT_CONNECTED;
    zero_gamepad(&pState->Gamepad);
    pState->dwPacketNumber = 0;
    if (dwUserIndex != 0) return ERROR_DEVICE_NOT_CONNECTED;

    NexoraSharedXInput shared;
    if (!read_shared_state(&shared)) {
        release_all_km_inputs();
        return ERROR_DEVICE_NOT_CONNECTED;
    }
    if (!shared.virtualPadPlugged) {
        release_all_km_inputs();
        return ERROR_DEVICE_NOT_CONNECTED;
    }

    pState->dwPacketNumber = shared.packetNumber;
    g_getStateCalls++;
    uint64_t nowMs = current_unix_ms();
    int isFresh = !(nowMs > shared.updatedUnixMs && (nowMs - shared.updatedUnixMs) > 2000ULL);

    /* In-process Win32 Keyboard & Mouse Mode for PC-keyboard-only CrossOver games (like Iblis 3)! */
    if (shared.reserved[0] == 1U) {
        if (g_enabled && isFresh) {
            inject_win32_km_from_shared(&shared, nowMs);
        } else {
            release_all_km_inputs();
        }
        if ((g_getStateCalls & 0x0FU) == 1U) {
            write_game_proof(&pState->Gamepad);
        }
        return ERROR_SUCCESS;
    } else {
        release_all_km_inputs();
    }

    if (!g_enabled || !shared.inputActive || !isFresh) {
        if ((g_getStateCalls & 0x1FU) == 1U) {
            write_game_proof(&pState->Gamepad);
        }
        return ERROR_SUCCESS;
    }

    pState->Gamepad.wButtons      = (WORD)(shared.buttons & buttonMask);
    pState->Gamepad.bLeftTrigger  = shared.leftTrigger;
    pState->Gamepad.bRightTrigger = shared.rightTrigger;
    pState->Gamepad.sThumbLX      = shared.thumbLX;
    pState->Gamepad.sThumbLY      = shared.thumbLY;
    pState->Gamepad.sThumbRX      = shared.thumbRX;
    pState->Gamepad.sThumbRY      = shared.thumbRY;
    if ((g_getStateCalls & 0x07U) == 1U || pState->Gamepad.wButtons != 0 || pState->Gamepad.sThumbLX != 0) {
        write_game_proof(&pState->Gamepad);
    }
    return ERROR_SUCCESS;
}

DWORD __stdcall NexoraXInputGetState(DWORD dwUserIndex, XINPUT_STATE* pState) {
    return read_xinput_internal(dwUserIndex, pState, 0xFBFFU);
}

DWORD __stdcall NexoraXInputGetStateEx(DWORD dwUserIndex, XINPUT_STATE* pState) {
    return read_xinput_internal(dwUserIndex, pState, 0xFFFFU);
}

DWORD __stdcall NexoraXInputSetState(DWORD dwUserIndex, XINPUT_VIBRATION* pVibration) {
    if (dwUserIndex != 0) return ERROR_DEVICE_NOT_CONNECTED;
    if (!pVibration) return ERROR_SUCCESS;

    if (g_rumbleHandle == INVALID_HANDLE_VALUE) {
        g_rumbleHandle = CreateFileA(
            "Y:\\Library\\Application Support\\NEXORA\\xinput_rumble.bin",
            GENERIC_WRITE,
            FILE_SHARE_READ | FILE_SHARE_WRITE,
            0,
            OPEN_ALWAYS,
            FILE_ATTRIBUTE_NORMAL,
            0
        );
    }
    if (g_rumbleHandle != INVALID_HANDLE_VALUE) {
        NexoraSharedRumble pkt;
        pkt.magic = 0x4E585242U;
        pkt.leftMotor = pVibration->wLeftMotorSpeed;
        pkt.rightMotor = pVibration->wRightMotorSpeed;
        pkt.sequence = ++g_rumbleSeq;
        pkt.reserved = 0;
        DWORD written = 0;
        SetFilePointer(g_rumbleHandle, 0, 0, FILE_BEGIN);
        WriteFile(g_rumbleHandle, &pkt, sizeof(pkt), &written, 0);
    }
    return ERROR_SUCCESS;
}

DWORD __stdcall NexoraXInputGetCapabilities(DWORD dwUserIndex, DWORD dwFlags, XINPUT_CAPABILITIES* pCapabilities) {
    (void)dwFlags;
    if (dwUserIndex != 0 || !pCapabilities) return ERROR_DEVICE_NOT_CONNECTED;
    NexoraSharedXInput shared;
    if (!read_shared_state(&shared) || !shared.virtualPadPlugged) {
        return ERROR_DEVICE_NOT_CONNECTED;
    }
    pCapabilities->Type = XINPUT_DEVTYPE_GAMEPAD;
    pCapabilities->SubType = XINPUT_DEVSUBTYPE_GAMEPAD;
    pCapabilities->Flags = 0;
    pCapabilities->Gamepad.wButtons = 0xF3FFU;
    pCapabilities->Gamepad.bLeftTrigger = 0xFFU;
    pCapabilities->Gamepad.bRightTrigger = 0xFFU;
    pCapabilities->Gamepad.sThumbLX = (SHORT)-64;
    pCapabilities->Gamepad.sThumbLY = (SHORT)-64;
    pCapabilities->Gamepad.sThumbRX = (SHORT)-64;
    pCapabilities->Gamepad.sThumbRY = (SHORT)-64;
    pCapabilities->Vibration.wLeftMotorSpeed = 0xFFFFU;
    pCapabilities->Vibration.wRightMotorSpeed = 0xFFFFU;
    g_getCapsCalls++;
    write_game_proof(0);
    return ERROR_SUCCESS;
}

void __stdcall NexoraXInputEnable(BOOL enable) {
    g_enabled = enable ? 1 : 0;
    if (!g_enabled) release_all_km_inputs();
}

DWORD __stdcall NexoraXInputGetDSoundAudioDeviceGuids(DWORD dwUserIndex, GUID* pRenderGuid, GUID* pCaptureGuid) {
    if (dwUserIndex != 0) return ERROR_DEVICE_NOT_CONNECTED;
    if (pRenderGuid) {
        pRenderGuid->Data1 = 0; pRenderGuid->Data2 = 0; pRenderGuid->Data3 = 0;
        for (int i = 0; i < 8; i++) pRenderGuid->Data4[i] = 0;
    }
    if (pCaptureGuid) {
        pCaptureGuid->Data1 = 0; pCaptureGuid->Data2 = 0; pCaptureGuid->Data3 = 0;
        for (int i = 0; i < 8; i++) pCaptureGuid->Data4[i] = 0;
    }
    return ERROR_SUCCESS;
}

DWORD __stdcall NexoraXInputGetBatteryInformation(DWORD dwUserIndex, BYTE devType, XINPUT_BATTERY_INFORMATION* pBatteryInformation) {
    (void)devType;
    if (dwUserIndex != 0 || !pBatteryInformation) return ERROR_DEVICE_NOT_CONNECTED;
    pBatteryInformation->BatteryType = BATTERY_TYPE_WIRED;
    pBatteryInformation->BatteryLevel = BATTERY_LEVEL_FULL;
    return ERROR_SUCCESS;
}

DWORD __stdcall NexoraXInputGetKeystroke(DWORD dwUserIndex, DWORD dwReserved, XINPUT_KEYSTROKE* pKeystroke) {
    (void)dwReserved; (void)pKeystroke;
    if (dwUserIndex != 0) return ERROR_DEVICE_NOT_CONNECTED;
    return ERROR_EMPTY;
}
