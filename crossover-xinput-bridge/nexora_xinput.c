#include <stdint.h>

typedef uint32_t DWORD;
typedef uint16_t WORD;
typedef uint16_t WCHAR;
typedef uint8_t  BYTE;
typedef int16_t  SHORT;
typedef int32_t  BOOL;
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

/* Standard Microsoft x64 ABI XInput structures (natural alignment) */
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

/* Exact 64-byte naturally aligned IPC block shared with NEXORA macOS Companion */
typedef struct _NexoraSharedXInput {
    uint32_t magic;              /* 0x4E585241 ("NXRA") */
    uint16_t version;            /* 1 */
    uint8_t  virtualPadPlugged;  /* 1 = report Xbox 360 pad connected, 0 = unplugged */
    uint8_t  inputActive;        /* 1 = phone actively streaming, 0 = zero all inputs */
    uint64_t updatedUnixMs;      /* UTC epoch milliseconds from macOS Companion */
    uint32_t packetNumber;       /* Monotonic XInput packet number */
    uint16_t buttons;            /* XInput wButtons bitmask (+ 0x0400 Guide) */
    uint8_t  leftTrigger;        /* 0..255 */
    uint8_t  rightTrigger;       /* 0..255 */
    int16_t  thumbLX;            /* -32768..32767 */
    int16_t  thumbLY;            /* -32768..32767 */
    int16_t  thumbRX;            /* -32768..32767 */
    int16_t  thumbRY;            /* -32768..32767 */
    uint8_t  reserved[32];       /* Pad to 64 bytes */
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

static BOOL g_enabled = 1;
static HANDLE g_stateHandle = INVALID_HANDLE_VALUE;
static HANDLE g_rumbleHandle = INVALID_HANDLE_VALUE;
static HANDLE g_proofHandle = INVALID_HANDLE_VALUE;
static uint32_t g_rumbleSeq = 0;
static uint32_t g_getStateCalls = 0;
static uint32_t g_getCapsCalls = 0;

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
        return ERROR_DEVICE_NOT_CONNECTED;
    }
    if (!shared.virtualPadPlugged) {
        return ERROR_DEVICE_NOT_CONNECTED;
    }

    pState->dwPacketNumber = shared.packetNumber;
    g_getStateCalls++;
    uint64_t nowMs = current_unix_ms();
    /* Fail-safe: zero all buttons/axes if companion deactivated input or stopped heartbeat > 2000ms */
    if (!g_enabled || !shared.inputActive ||
        (nowMs > shared.updatedUnixMs && (nowMs - shared.updatedUnixMs) > 2000ULL)) {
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
