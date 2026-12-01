#include <stdint.h>
#include <stddef.h>

/* ============================================================================
 * Freestanding memory primitives (prevents unresolved MSVC CRT symbols)
 * ============================================================================ */
void* memcpy(void* dst, const void* src, size_t n) {
    uint8_t* d = (uint8_t*)dst;
    const uint8_t* s = (const uint8_t*)src;
    for (size_t i = 0; i < n; i++) d[i] = s[i];
    return dst;
}

void* memset(void* dst, int c, size_t n) {
    uint8_t* d = (uint8_t*)dst;
    uint8_t v = (uint8_t)c;
    for (size_t i = 0; i < n; i++) d[i] = v;
    return dst;
}

static int nx_strlen(const char* s) {
    if (!s) return 0;
    int n = 0;
    while (s[n] != '\0') n++;
    return n;
}

static void nx_strcpy(char* dst, int cap, const char* src) {
    if (cap <= 0) return;
    int i = 0;
    if (src) {
        while (i < cap - 1 && src[i] != '\0') {
            dst[i] = src[i];
            i++;
        }
    }
    dst[i] = '\0';
}

static void nx_strcat(char* dst, int cap, const char* suffix) {
    int i = nx_strlen(dst);
    int j = 0;
    while (i < cap - 1 && suffix && suffix[j] != '\0') {
        dst[i++] = suffix[j++];
    }
    if (cap > 0) dst[i < cap ? i : cap - 1] = '\0';
}

static int nx_streq(const char* a, const char* b) {
    if (!a || !b) return 0;
    int i = 0;
    while (a[i] != '\0' && b[i] != '\0') {
        if (a[i] != b[i]) return 0;
        i++;
    }
    return a[i] == b[i];
}

static int nx_starts_with(const char* s, const char* prefix) {
    int i = 0;
    while (prefix[i] != '\0') {
        if (s[i] != prefix[i]) return 0;
        i++;
    }
    return 1;
}

static void nx_u32_to_str(uint32_t v, char* out) {
    char tmp[16];
    int n = 0;
    if (v == 0) {
        out[0] = '0'; out[1] = '\0';
        return;
    }
    while (v > 0) {
        tmp[n++] = (char)('0' + (v % 10));
        v /= 10;
    }
    for (int i = 0; i < n; i++) out[i] = tmp[n - 1 - i];
    out[n] = '\0';
}

/* ============================================================================
 * Win32 / Winsock2 / GDI32 / User32 / BCrypt x64 ABI Declarations
 * ============================================================================ */
typedef uint32_t DWORD;
typedef uint16_t WORD;
typedef uint8_t  BYTE;
typedef int32_t  BOOL;
typedef int32_t  LONG;
typedef uint32_t UINT;
typedef int64_t  LONG_PTR;
typedef uint64_t ULONG_PTR;
typedef uint64_t UINT_PTR;
typedef LONG_PTR LRESULT;
typedef UINT_PTR WPARAM;
typedef LONG_PTR LPARAM;
typedef void*    HANDLE;
typedef void*    HWND;
typedef void*    HDC;
typedef void*    HBRUSH;
typedef void*    HPEN;
typedef void*    HFONT;
typedef void*    HGDIOBJ;
typedef void*    HBITMAP;
typedef void*    HINSTANCE;
typedef void*    HICON;
typedef void*    HCURSOR;
typedef void*    HMENU;
typedef void*    HMODULE;
typedef const char* LPCSTR;
typedef char*       LPSTR;
typedef uint64_t SOCKET;
typedef DWORD    COLORREF;

#define INVALID_HANDLE_VALUE ((HANDLE)(intptr_t)-1)
#define INVALID_SOCKET       ((SOCKET)(~0ULL))
#define SOCKET_ERROR         (-1)

#define AF_INET        2
#define SOCK_STREAM    1
#define SOCK_DGRAM     2
#define IPPROTO_TCP    6
#define IPPROTO_UDP    17
#define SOL_SOCKET     0xFFFF
#define SO_REUSEADDR   0x0004
#define SO_BROADCAST   0x0020
#define SO_RCVTIMEO    0x1006
#define TCP_NODELAY    0x0001
#define FIONBIO        0x8004667EU
#define SD_BOTH        2

#define GENERIC_READ          0x80000000U
#define GENERIC_WRITE         0x40000000U
#define FILE_SHARE_READ       0x00000001U
#define FILE_SHARE_WRITE      0x00000002U
#define CREATE_ALWAYS         2U
#define OPEN_EXISTING         3U
#define OPEN_ALWAYS           4U
#define FILE_ATTRIBUTE_NORMAL 0x00000080U
#define FILE_BEGIN            0U

#define WS_OVERLAPPED   0x00000000U
#define WS_CAPTION      0x00C00000U
#define WS_SYSMENU      0x00080000U
#define WS_MINIMIZEBOX  0x00020000U
#define WS_VISIBLE      0x10000000U
#define CW_USEDEFAULT   ((int)0x80000000)

#define WM_CREATE       0x0001
#define WM_DESTROY      0x0002
#define WM_PAINT        0x000F
#define WM_CLOSE        0x0010
#define WM_ERASEBKGND   0x0014
#define WM_TIMER        0x0113
#define WM_LBUTTONDOWN  0x0201
#define IDC_ARROW       ((LPCSTR)(uintptr_t)32512)
#define TRANSPARENT_BK  1
#define PS_SOLID        0
#define FW_MEDIUM       500
#define FW_BOLD         700
#define FW_BLACK        900
#define DEFAULT_CHARSET 1
#define CLEARTYPE_QUALITY 5
#define DT_LEFT         0x0000
#define DT_CENTER       0x0001
#define DT_RIGHT        0x0002
#define DT_VCENTER      0x0004
#define DT_SINGLELINE   0x0020
#define DT_WORDBREAK    0x0010
#define NULL_BRUSH      5

#define INPUT_MOUSE     0
#define INPUT_KEYBOARD  1
#define KEYEVENTF_KEYUP       0x0002
#define KEYEVENTF_SCANCODE    0x0008
#define MOUSEEVENTF_MOVE      0x0001
#define MOUSEEVENTF_LEFTDOWN  0x0002
#define MOUSEEVENTF_LEFTUP    0x0004
#define MOUSEEVENTF_RIGHTDOWN 0x0008
#define MOUSEEVENTF_RIGHTUP   0x0010
#define MOUSEEVENTF_MIDDLEDOWN 0x0020
#define MOUSEEVENTF_MIDDLEUP  0x0040
#define MOUSEEVENTF_WHEEL     0x0800

#define OFN_FILEMUSTEXIST 0x00001000U
#define OFN_PATHMUSTEXIST 0x00000800U
#define OFN_NOCHANGEDIR   0x00000008U

#define MB_OK              0x00000000U
#define MB_ICONINFORMATION 0x00000040U
#define MB_ICONWARNING     0x00000030U

#define RGB(r,g,b) ((COLORREF)(((BYTE)(r)|((WORD)((BYTE)(g))<<8))|(((DWORD)(BYTE)(b))<<16)))

typedef struct _FILETIME { DWORD dwLowDateTime; DWORD dwHighDateTime; } FILETIME;
typedef struct _CRITICAL_SECTION { uint8_t opaque[40]; } CRITICAL_SECTION;
typedef struct _RECT { LONG left; LONG top; LONG right; LONG bottom; } RECT;
typedef struct _POINT { LONG x; LONG y; } POINT;

typedef struct _PAINTSTRUCT {
    HDC  hdc;
    BOOL fErase;
    RECT rcPaint;
    BOOL fRestore;
    BOOL fIncUpdate;
    BYTE rgbReserved[32];
} PAINTSTRUCT;

typedef struct _MSG {
    HWND   hwnd;
    UINT   message;
    WPARAM wParam;
    LPARAM lParam;
    DWORD  time;
    POINT  pt;
    DWORD  lPrivate;
} MSG;

typedef LRESULT (__stdcall *WNDPROC)(HWND, UINT, WPARAM, LPARAM);

typedef struct _WNDCLASSEXA {
    UINT      cbSize;
    UINT      style;
    WNDPROC   lpfnWndProc;
    int       cbClsExtra;
    int       cbWndExtra;
    HINSTANCE hInstance;
    HICON     hIcon;
    HCURSOR   hCursor;
    HBRUSH    hbrBackground;
    LPCSTR    lpszMenuName;
    LPCSTR    lpszClassName;
    HICON     hIconSm;
} WNDCLASSEXA;

typedef struct _sockaddr_in {
    int16_t  sin_family;
    uint16_t sin_port;
    uint32_t sin_addr;
    char     sin_zero[8];
} sockaddr_in;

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

/* Exact 152-byte x64 OPENFILENAMEA structure for GetOpenFileNameA */
typedef struct _OPENFILENAMEA_X64 {
    DWORD     lStructSize;
    DWORD     _pad0;
    HWND      hwndOwner;
    HINSTANCE hInstance;
    LPCSTR    lpstrFilter;
    LPSTR     lpstrCustomFilter;
    DWORD     nMaxCustFilter;
    DWORD     nFilterIndex;
    LPSTR     lpstrFile;
    DWORD     nMaxFile;
    DWORD     _pad1;
    LPSTR     lpstrFileTitle;
    DWORD     nMaxFileTitle;
    DWORD     _pad2;
    LPCSTR    lpstrInitialDir;
    LPCSTR    lpstrTitle;
    DWORD     Flags;
    WORD      nFileOffset;
    WORD      nFileExtension;
    LPCSTR    lpstrDefExt;
    ULONG_PTR lCustData;
    void*     lpfnHook;
    LPCSTR    lpTemplateName;
    void*     pvReserved;
    DWORD     dwReserved;
    DWORD     FlagsEx;
} OPENFILENAMEA_X64;

/* KERNEL32 imports */
__declspec(dllimport) void __stdcall ExitProcess(UINT uExitCode);
__declspec(dllimport) HMODULE __stdcall GetModuleHandleA(LPCSTR lpModuleName);
__declspec(dllimport) DWORD __stdcall GetModuleFileNameA(HMODULE hModule, LPSTR lpFilename, DWORD nSize);
__declspec(dllimport) LPSTR __stdcall GetCommandLineA(void);
__declspec(dllimport) DWORD __stdcall GetEnvironmentVariableA(LPCSTR lpName, LPSTR lpBuffer, DWORD nSize);
__declspec(dllimport) BOOL __stdcall CreateDirectoryA(LPCSTR lpPathName, void* lpSecurityAttributes);
__declspec(dllimport) HANDLE __stdcall CreateFileA(LPCSTR lpFileName, DWORD dwDesiredAccess, DWORD dwShareMode, void* lpSec, DWORD dwDisp, DWORD dwFlags, HANDLE hTemplate);
__declspec(dllimport) BOOL __stdcall ReadFile(HANDLE hFile, void* lpBuf, DWORD nToRead, DWORD* lpRead, void* lpOverlapped);
__declspec(dllimport) BOOL __stdcall WriteFile(HANDLE hFile, const void* lpBuf, DWORD nToWrite, DWORD* lpWritten, void* lpOverlapped);
__declspec(dllimport) DWORD __stdcall SetFilePointer(HANDLE hFile, LONG lDist, LONG* lpDistHigh, DWORD dwMethod);
__declspec(dllimport) BOOL __stdcall CloseHandle(HANDLE hObject);
__declspec(dllimport) BOOL __stdcall CopyFileA(LPCSTR lpExisting, LPCSTR lpNew, BOOL bFailIfExists);
__declspec(dllimport) BOOL __stdcall MoveFileExA(LPCSTR lpExisting, LPCSTR lpNew, DWORD dwFlags);
__declspec(dllimport) BOOL __stdcall DeleteFileA(LPCSTR lpFileName);
__declspec(dllimport) DWORD __stdcall GetFileAttributesA(LPCSTR lpFileName);
__declspec(dllimport) void __stdcall GetSystemTimeAsFileTime(FILETIME* lpTime);
__declspec(dllimport) uint64_t __stdcall GetTickCount64(void);
__declspec(dllimport) void __stdcall Sleep(DWORD dwMilliseconds);
__declspec(dllimport) HANDLE __stdcall CreateThread(void* lpAttr, size_t dwStack, DWORD (__stdcall *lpStart)(void*), void* lpParam, DWORD dwFlags, DWORD* lpThreadId);
__declspec(dllimport) void __stdcall InitializeCriticalSection(CRITICAL_SECTION* lpcs);
__declspec(dllimport) void __stdcall EnterCriticalSection(CRITICAL_SECTION* lpcs);
__declspec(dllimport) void __stdcall LeaveCriticalSection(CRITICAL_SECTION* lpcs);
__declspec(dllimport) BOOL __stdcall GetComputerNameA(LPSTR lpBuffer, DWORD* nSize);
__declspec(dllimport) HMODULE __stdcall LoadLibraryA(LPCSTR lpLibFileName);
__declspec(dllimport) void* __stdcall GetProcAddress(HMODULE hModule, LPCSTR lpProcName);

/* BCRYPT imports */
__declspec(dllimport) int32_t __stdcall BCryptGenRandom(HANDLE hAlg, BYTE* pbBuffer, uint32_t cbBuffer, uint32_t dwFlags);

/* WS2_32 imports */
__declspec(dllimport) int __stdcall WSAStartup(WORD wVersionRequested, void* lpWSAData);
__declspec(dllimport) SOCKET __stdcall socket(int af, int type, int protocol);
__declspec(dllimport) int __stdcall bind(SOCKET s, const void* name, int namelen);
__declspec(dllimport) int __stdcall listen(SOCKET s, int backlog);
__declspec(dllimport) SOCKET __stdcall accept(SOCKET s, void* addr, int* addrlen);
__declspec(dllimport) int __stdcall connect(SOCKET s, const void* name, int namelen);
__declspec(dllimport) int __stdcall getsockname(SOCKET s, void* name, int* namelen);
__declspec(dllimport) int __stdcall setsockopt(SOCKET s, int level, int optname, const char* optval, int optlen);
__declspec(dllimport) int __stdcall ioctlsocket(SOCKET s, uint32_t cmd, uint32_t* argp);
__declspec(dllimport) int __stdcall recv(SOCKET s, char* buf, int len, int flags);
__declspec(dllimport) int __stdcall send(SOCKET s, const char* buf, int len, int flags);
__declspec(dllimport) int __stdcall recvfrom(SOCKET s, char* buf, int len, int flags, void* from, int* fromlen);
__declspec(dllimport) int __stdcall sendto(SOCKET s, const char* buf, int len, int flags, const void* to, int tolen);
__declspec(dllimport) int __stdcall shutdown(SOCKET s, int how);
__declspec(dllimport) int __stdcall closesocket(SOCKET s);

/* USER32 imports */
__declspec(dllimport) WORD __stdcall RegisterClassExA(const WNDCLASSEXA* lpwcx);
__declspec(dllimport) HWND __stdcall CreateWindowExA(DWORD dwExStyle, LPCSTR lpClassName, LPCSTR lpWindowName, DWORD dwStyle, int X, int Y, int nW, int nH, HWND hParent, HMENU hMenu, HINSTANCE hInst, void* lpParam);
__declspec(dllimport) LRESULT __stdcall DefWindowProcA(HWND hWnd, UINT Msg, WPARAM wParam, LPARAM lParam);
__declspec(dllimport) BOOL __stdcall GetMessageA(MSG* lpMsg, HWND hWnd, UINT min, UINT max);
__declspec(dllimport) BOOL __stdcall TranslateMessage(const MSG* lpMsg);
__declspec(dllimport) LRESULT __stdcall DispatchMessageA(const MSG* lpMsg);
__declspec(dllimport) void __stdcall PostQuitMessage(int nExitCode);
__declspec(dllimport) HCURSOR __stdcall LoadCursorA(HINSTANCE hInst, LPCSTR lpCursorName);
__declspec(dllimport) HDC __stdcall BeginPaint(HWND hWnd, PAINTSTRUCT* lpPaint);
__declspec(dllimport) BOOL __stdcall EndPaint(HWND hWnd, const PAINTSTRUCT* lpPaint);
__declspec(dllimport) BOOL __stdcall GetClientRect(HWND hWnd, RECT* lpRect);
__declspec(dllimport) BOOL __stdcall InvalidateRect(HWND hWnd, const RECT* lpRect, BOOL bErase);
__declspec(dllimport) UINT_PTR __stdcall SetTimer(HWND hWnd, UINT_PTR nIDEvent, UINT uElapse, void* lpTimerFunc);
__declspec(dllimport) int __stdcall DrawTextA(HDC hdc, LPCSTR lpchText, int cchText, RECT* lprc, UINT format);
__declspec(dllimport) int __stdcall FillRect(HDC hDC, const RECT* lprc, HBRUSH hbr);
__declspec(dllimport) UINT __stdcall SendInput(UINT cInputs, INPUT_X64* pInputs, int cbSize);
__declspec(dllimport) UINT __stdcall MapVirtualKeyA(UINT uCode, UINT uMapType);
__declspec(dllimport) int __stdcall MessageBoxA(HWND hWnd, LPCSTR lpText, LPCSTR lpCaption, UINT uType);

/* GDI32 imports */
__declspec(dllimport) HDC __stdcall CreateCompatibleDC(HDC hdc);
__declspec(dllimport) HBITMAP __stdcall CreateCompatibleBitmap(HDC hdc, int cx, int cy);
__declspec(dllimport) BOOL __stdcall BitBlt(HDC hdc, int x, int y, int cx, int cy, HDC hdcSrc, int x1, int y1, DWORD rop);
__declspec(dllimport) BOOL __stdcall DeleteDC(HDC hdc);
__declspec(dllimport) HGDIOBJ __stdcall SelectObject(HDC hdc, HGDIOBJ h);
__declspec(dllimport) BOOL __stdcall DeleteObject(HGDIOBJ ho);
__declspec(dllimport) HGDIOBJ __stdcall GetStockObject(int i);
__declspec(dllimport) HBRUSH __stdcall CreateSolidBrush(COLORREF color);
__declspec(dllimport) HPEN __stdcall CreatePen(int iStyle, int cWidth, COLORREF color);
__declspec(dllimport) HFONT __stdcall CreateFontA(int cH, int cW, int cEsc, int cOri, int cWeight, DWORD bItalic, DWORD bUnder, DWORD bStrike, DWORD iCharSet, DWORD iOut, DWORD iClip, DWORD iQual, DWORD iPitch, LPCSTR pszFace);
__declspec(dllimport) int __stdcall SetBkMode(HDC hdc, int mode);
__declspec(dllimport) COLORREF __stdcall SetTextColor(HDC hdc, COLORREF color);
__declspec(dllimport) BOOL __stdcall RoundRect(HDC hdc, int left, int top, int right, int bottom, int width, int height);
__declspec(dllimport) BOOL __stdcall Ellipse(HDC hdc, int left, int top, int right, int bottom);

/* COMDLG32 imports */
__declspec(dllimport) BOOL __stdcall GetOpenFileNameA(OPENFILENAMEA_X64* lpofn);

/* ============================================================================
 * Pure-C SHA-256 & HMAC-SHA256 (FIPS 180-4 / RFC 2104)
 * ============================================================================ */
static const uint32_t K256[64] = {
    0x428a2f98U,0x71374491U,0xb5c0fbcfU,0xe9b5dba5U,0x3956c25bU,0x59f111f1U,0x923f82a4U,0xab1c5ed5U,
    0xd807aa98U,0x12835b01U,0x243185beU,0x550c7dc3U,0x72be5d74U,0x80deb1feU,0x9bdc06a7U,0xc19bf174U,
    0xe49b69c1U,0xefbe4786U,0x0fc19dc6U,0x240ca1ccU,0x2de92c6fU,0x4a7484aaU,0x5cb0a9dcU,0x76f988daU,
    0x983e5152U,0xa831c66dU,0xb00327c8U,0xbf597fc7U,0xc6e00bf3U,0xd5a79147U,0x06ca6351U,0x14292967U,
    0x27b70a85U,0x2e1b2138U,0x4d2c6dfcU,0x53380d13U,0x650a7354U,0x766a0abbU,0x81c2c92eU,0x92722c85U,
    0xa2bfe8a1U,0xa81a664bU,0xc24b8b70U,0xc76c51a3U,0xd192e819U,0xd6990624U,0xf40e3585U,0x106aa070U,
    0x19a4c116U,0x1e376c08U,0x2748774cU,0x34b0bcb5U,0x391c0cb3U,0x4ed8aa4aU,0x5b9cca4fU,0x682e6ff3U,
    0x748f82eeU,0x78a5636fU,0x84c87814U,0x8cc70208U,0x90befffaU,0xa4506cebU,0xbef9a3f7U,0xc67178f2U
};

static uint32_t rotr32(uint32_t x, int n) { return (x >> n) | (x << (32 - n)); }

typedef struct {
    uint32_t state[8];
    uint64_t bitlen;
    uint8_t  buf[64];
    uint32_t buflen;
} Sha256Ctx;

static void sha256_transform(Sha256Ctx* ctx, const uint8_t data[64]) {
    uint32_t w[64];
    for (int i = 0; i < 16; i++) {
        w[i] = ((uint32_t)data[i * 4] << 24) | ((uint32_t)data[i * 4 + 1] << 16) |
               ((uint32_t)data[i * 4 + 2] << 8) | (uint32_t)data[i * 4 + 3];
    }
    for (int i = 16; i < 64; i++) {
        uint32_t s0 = rotr32(w[i - 15], 7) ^ rotr32(w[i - 15], 18) ^ (w[i - 15] >> 3);
        uint32_t s1 = rotr32(w[i - 2], 17) ^ rotr32(w[i - 2], 19) ^ (w[i - 2] >> 10);
        w[i] = w[i - 16] + s0 + w[i - 7] + s1;
    }
    uint32_t a = ctx->state[0], b = ctx->state[1], c = ctx->state[2], d = ctx->state[3];
    uint32_t e = ctx->state[4], f = ctx->state[5], g = ctx->state[6], h = ctx->state[7];
    for (int i = 0; i < 64; i++) {
        uint32_t S1 = rotr32(e, 6) ^ rotr32(e, 11) ^ rotr32(e, 25);
        uint32_t ch = (e & f) ^ ((~e) & g);
        uint32_t t1 = h + S1 + ch + K256[i] + w[i];
        uint32_t S0 = rotr32(a, 2) ^ rotr32(a, 13) ^ rotr32(a, 22);
        uint32_t maj = (a & b) ^ (a & c) ^ (b & c);
        uint32_t t2 = S0 + maj;
        h = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2;
    }
    ctx->state[0] += a; ctx->state[1] += b; ctx->state[2] += c; ctx->state[3] += d;
    ctx->state[4] += e; ctx->state[5] += f; ctx->state[6] += g; ctx->state[7] += h;
}

static void sha256_init(Sha256Ctx* ctx) {
    ctx->state[0] = 0x6a09e667U; ctx->state[1] = 0xbb67ae85U;
    ctx->state[2] = 0x3c6ef372U; ctx->state[3] = 0xa54ff53aU;
    ctx->state[4] = 0x510e527fU; ctx->state[5] = 0x9b05688cU;
    ctx->state[6] = 0x1f83d9abU; ctx->state[7] = 0x5be0cd19U;
    ctx->bitlen = 0;
    ctx->buflen = 0;
}

static void sha256_update(Sha256Ctx* ctx, const uint8_t* data, size_t len) {
    for (size_t i = 0; i < len; i++) {
        ctx->buf[ctx->buflen++] = data[i];
        if (ctx->buflen == 64) {
            sha256_transform(ctx, ctx->buf);
            ctx->bitlen += 512;
            ctx->buflen = 0;
        }
    }
}

static void sha256_final(Sha256Ctx* ctx, uint8_t hash[32]) {
    uint32_t i = ctx->buflen;
    ctx->bitlen += (uint64_t)i * 8ULL;
    ctx->buf[i++] = 0x80;
    if (i > 56) {
        while (i < 64) ctx->buf[i++] = 0;
        sha256_transform(ctx, ctx->buf);
        i = 0;
    }
    while (i < 56) ctx->buf[i++] = 0;
    for (int b = 0; b < 8; b++) {
        ctx->buf[63 - b] = (uint8_t)(ctx->bitlen >> (b * 8));
    }
    sha256_transform(ctx, ctx->buf);
    for (int j = 0; j < 8; j++) {
        hash[j * 4]     = (uint8_t)(ctx->state[j] >> 24);
        hash[j * 4 + 1] = (uint8_t)(ctx->state[j] >> 16);
        hash[j * 4 + 2] = (uint8_t)(ctx->state[j] >> 8);
        hash[j * 4 + 3] = (uint8_t)(ctx->state[j]);
    }
}

static void hmac_sha256(const uint8_t* key, size_t keyLen, const uint8_t* msg, size_t msgLen, uint8_t out[32]) {
    uint8_t kpad[64];
    memset(kpad, 0, 64);
    if (keyLen > 64) {
        Sha256Ctx kh;
        sha256_init(&kh);
        sha256_update(&kh, key, keyLen);
        sha256_final(&kh, kpad);
    } else {
        memcpy(kpad, key, keyLen);
    }
    uint8_t ipad[64], opad[64];
    for (int i = 0; i < 64; i++) {
        ipad[i] = kpad[i] ^ 0x36;
        opad[i] = kpad[i] ^ 0x5c;
    }
    uint8_t inner[32];
    Sha256Ctx ctx;
    sha256_init(&ctx);
    sha256_update(&ctx, ipad, 64);
    sha256_update(&ctx, msg, msgLen);
    sha256_final(&ctx, inner);

    sha256_init(&ctx);
    sha256_update(&ctx, opad, 64);
    sha256_update(&ctx, inner, 32);
    sha256_final(&ctx, out);
}

static int ct_memeq(const uint8_t* a, const uint8_t* b, size_t n) {
    uint8_t diff = 0;
    for (size_t i = 0; i < n; i++) diff |= (a[i] ^ b[i]);
    return diff == 0;
}

static void bytes_to_hex(const uint8_t* src, size_t len, char* out) {
    static const char HEX[] = "0123456789abcdef";
    for (size_t i = 0; i < len; i++) {
        out[i * 2]     = HEX[src[i] >> 4];
        out[i * 2 + 1] = HEX[src[i] & 0x0F];
    }
    out[len * 2] = '\0';
}

static int hex_val(char c) {
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'a' && c <= 'f') return 10 + (c - 'a');
    if (c >= 'A' && c <= 'F') return 10 + (c - 'A');
    return -1;
}

static int hex_to_bytes(const char* hex, uint8_t* out, size_t maxBytes) {
    int len = nx_strlen(hex);
    if (len <= 0 || (len % 2) != 0 || (size_t)(len / 2) > maxBytes) return -1;
    for (int i = 0; i < len / 2; i++) {
        int hi = hex_val(hex[i * 2]);
        int lo = hex_val(hex[i * 2 + 1]);
        if (hi < 0 || lo < 0) return -1;
        out[i] = (uint8_t)((hi << 4) | lo);
    }
    return len / 2;
}

static void csprng_bytes(uint8_t* buf, uint32_t len) {
    /* BCryptGenRandom with BCRYPT_USE_SYSTEM_PREFERRED_RNG (0x00000002) */
    if (BCryptGenRandom(0, buf, len, 0x00000002U) != 0) {
        uint64_t t = GetTickCount64();
        for (uint32_t i = 0; i < len; i++) {
            t = t * 6364136223846793005ULL + 1442695040888963407ULL;
            buf[i] = (uint8_t)(t >> 32);
        }
    }
}

/* ============================================================================
 * Byte Order & Network Guard Helpers
 * ============================================================================ */
static uint16_t bswap16(uint16_t v) { return (uint16_t)((v >> 8) | (v << 8)); }
static uint32_t bswap32(uint32_t v) {
    return ((v >> 24) & 0xFFU) | ((v >> 8) & 0xFF00U) | ((v << 8) & 0xFF0000U) | ((v << 24) & 0xFF000000U);
}
static uint16_t read_be16(const uint8_t* p) { return (uint16_t)(((uint16_t)p[0] << 8) | p[1]); }
static uint32_t read_be32(const uint8_t* p) {
    return ((uint32_t)p[0] << 24) | ((uint32_t)p[1] << 16) | ((uint32_t)p[2] << 8) | (uint32_t)p[3];
}
static uint64_t read_be64(const uint8_t* p) {
    return ((uint64_t)read_be32(p) << 32) | (uint64_t)read_be32(p + 4);
}
static void write_be16(uint8_t* p, uint16_t v) { p[0] = (uint8_t)(v >> 8); p[1] = (uint8_t)v; }
static void write_be32(uint8_t* p, uint32_t v) {
    p[0] = (uint8_t)(v >> 24); p[1] = (uint8_t)(v >> 16); p[2] = (uint8_t)(v >> 8); p[3] = (uint8_t)v;
}
static void write_be64(uint8_t* p, uint64_t v) {
    write_be32(p, (uint32_t)(v >> 32));
    write_be32(p + 4, (uint32_t)v);
}

static int is_allowed_lan_ipv4(uint32_t addr_net_order) {
    uint32_t h = bswap32(addr_net_order);
    uint8_t a = (uint8_t)(h >> 24);
    uint8_t b = (uint8_t)(h >> 16);
    uint8_t c = (uint8_t)(h >> 8);
    uint8_t d = (uint8_t)(h);
    if (a == 169 && b == 254 && c == 169 && d == 254) return 0; /* Block cloud metadata */
    if (a == 127) return 1;
    if (a == 10) return 1;
    if (a == 172 && b >= 16 && b <= 31) return 1;
    if (a == 192 && b == 168) return 1;
    if (a == 169 && b == 254) return 1;
    return 0;
}

static void ipv4_to_str(uint32_t addr_net_order, char* out) {
    uint32_t h = bswap32(addr_net_order);
    char part[16];
    out[0] = '\0';
    for (int i = 3; i >= 0; i--) {
        nx_u32_to_str((h >> (i * 8)) & 0xFFU, part);
        nx_strcat(out, 32, part);
        if (i > 0) nx_strcat(out, 32, ".");
    }
}

static void detect_primary_lan_ip(char* outIp) {
    SOCKET s = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (s != INVALID_SOCKET) {
        sockaddr_in dst;
        memset(&dst, 0, sizeof(dst));
        dst.sin_family = AF_INET;
        dst.sin_port = bswap16(53);
        dst.sin_addr = bswap32((192U << 24) | (168U << 16) | (1U << 8) | 1U);
        if (connect(s, &dst, sizeof(dst)) == 0) {
            sockaddr_in local;
            int namelen = sizeof(local);
            memset(&local, 0, sizeof(local));
            if (getsockname(s, &local, &namelen) == 0 && local.sin_addr != 0) {
                ipv4_to_str(local.sin_addr, outIp);
                closesocket(s);
                return;
            }
        }
        closesocket(s);
    }
    nx_strcpy(outIp, 32, "127.0.0.1");
}

/* ============================================================================
 * Shared XInput + Optional ViGEmClient + Win32 SendInput Keyboard/Mouse Engine
 * ============================================================================ */
#define BTN_DPAD_UP     0x0001U
#define BTN_DPAD_DOWN   0x0002U
#define BTN_DPAD_LEFT   0x0004U
#define BTN_DPAD_RIGHT  0x0008U
#define BTN_START       0x0010U
#define BTN_SELECT      0x0020U
#define BTN_L3          0x0040U
#define BTN_R3          0x0080U
#define BTN_L1          0x0100U
#define BTN_R1          0x0200U
#define BTN_HOME        0x0400U
#define BTN_A           0x1000U
#define BTN_B           0x2000U
#define BTN_X           0x4000U
#define BTN_Y           0x8000U
#define BTN_VALID_MASK  0xF7FFU

typedef struct {
    uint16_t buttons;
    uint8_t  lt;
    uint8_t  rt;
    int16_t  lx;
    int16_t  ly;
    int16_t  rx;
    int16_t  ry;
} GamepadSnapshot;

typedef struct {
    uint32_t magic;
    uint16_t version;
    uint8_t  virtualPadPlugged;
    uint8_t  inputActive;
    uint64_t updatedUnixMs;
    uint32_t packetNumber;
    uint16_t buttons;
    uint8_t  leftTrigger;
    uint8_t  rightTrigger;
    int16_t  thumbLX;
    int16_t  thumbLY;
    int16_t  thumbRX;
    int16_t  thumbRY;
    uint8_t  reserved[32];
} NexoraSharedXInput;

typedef struct {
    uint32_t magic;
    uint16_t leftMotor;
    uint16_t rightMotor;
    uint32_t sequence;
    uint32_t reserved;
} NexoraSharedRumble;

/* Optional ViGEmClient dynamic bindings (works automatically if ViGEmBus is installed!) */
typedef struct {
    uint16_t wButtons;
    uint8_t  bLeftTrigger;
    uint8_t  bRightTrigger;
    int16_t  sThumbLX;
    int16_t  sThumbLY;
    int16_t  sThumbRX;
    int16_t  sThumbRY;
} XUSB_REPORT;

typedef void* (*PFN_vigem_alloc)(void);
typedef uint32_t (*PFN_vigem_connect)(void*);
typedef void* (*PFN_vigem_target_x360_alloc)(void);
typedef uint32_t (*PFN_vigem_target_add)(void*, void*);
typedef uint32_t (*PFN_vigem_target_x360_update)(void*, void*, XUSB_REPORT);

static void* g_vigemClient = 0;
static void* g_vigemPad = 0;
static PFN_vigem_target_x360_update g_vigemUpdate = 0;
static int g_vigemActive = 0;

static void try_init_vigem(void) {
    HMODULE mod = LoadLibraryA("ViGEmClient.dll");
    if (!mod) return;
    PFN_vigem_alloc fnAlloc = (PFN_vigem_alloc)GetProcAddress(mod, "vigem_alloc");
    PFN_vigem_connect fnConn = (PFN_vigem_connect)GetProcAddress(mod, "vigem_connect");
    PFN_vigem_target_x360_alloc fnPad = (PFN_vigem_target_x360_alloc)GetProcAddress(mod, "vigem_target_x360_alloc");
    PFN_vigem_target_add fnAdd = (PFN_vigem_target_add)GetProcAddress(mod, "vigem_target_add");
    PFN_vigem_target_x360_update fnUpd = (PFN_vigem_target_x360_update)GetProcAddress(mod, "vigem_target_x360_update");
    if (!fnAlloc || !fnConn || !fnPad || !fnAdd || !fnUpd) return;
    void* client = fnAlloc();
    if (!client) return;
    if (fnConn(client) == 0x20000000U) {
        void* pad = fnPad();
        if (pad && fnAdd(client, pad) == 0x20000000U) {
            g_vigemClient = client;
            g_vigemPad = pad;
            g_vigemUpdate = fnUpd;
            g_vigemActive = 1;
        }
    }
}

/* Global Companion State */
static CRITICAL_SECTION g_lock;
static char g_storageDir[520] = {0};
static char g_statePath[520] = {0};
static char g_rumblePath[520] = {0};
static char g_trustPath[520] = {0};
static char g_exeDir[520] = {0};
static HANDLE g_stateFile = INVALID_HANDLE_VALUE;
static uint32_t g_xinputPacketNum = 1;
static uint32_t g_lastRumbleSeq = 0;

static char g_serverId[48] = "nxr-win-companion";
static char g_hostName[64] = "Windows PC";
static char g_localIp[32] = "127.0.0.1";
static char g_pairingPin[16] = "123456";
static int  g_inputMode = 0; /* 0 = Controller Mode (XInput), 1 = Keyboard & Mouse */
static int  g_isRunning = 1;
static int  g_headlessMode = 0;

static uint16_t g_discPort = 47990;
static uint16_t g_ctrlPort = 47991;
static uint16_t g_udpPort  = 47992;

static SOCKET g_discSock = INVALID_SOCKET;
static SOCKET g_ctrlListenSock = INVALID_SOCKET;
static SOCKET g_udpSock = INVALID_SOCKET;
static SOCKET g_activeTcpSock = INVALID_SOCKET;

static uint32_t g_activeSessionId = 0;
static uint8_t  g_activeUdpKey[32] = {0};
static sockaddr_in g_activeUdpPeer;
static int      g_hasUdpPeer = 0;
static uint64_t g_lastPacketTickMs = 0;
static uint64_t g_replayHighest = 0;
static uint64_t g_replayBitmap = 0;
static uint32_t g_rumbleSendSeq = 1;

static char g_clientDeviceName[64] = {0};
static char g_clientProfileName[64] = {0};
static char g_statusBanner[160] = {0};
static GamepadSnapshot g_latestSnap = {0};

/* Trusted Devices Cache (up to 16 paired phones persisted to trusted_devices.json) */
typedef struct {
    char    deviceId[84];
    uint8_t token[32];
    int     used;
} TrustedDeviceEntry;

static TrustedDeviceEntry g_trustedDevices[16];

/* Brute-force Rate Limiter (5 failures / 60s per IP) */
typedef struct {
    uint32_t ipNet;
    int      failures;
    uint64_t windowStartMs;
} RateLimitEntry;

static RateLimitEntry g_rateLimits[16];

static uint64_t current_unix_ms(void) {
    FILETIME ft;
    GetSystemTimeAsFileTime(&ft);
    uint64_t ticks = ((uint64_t)ft.dwHighDateTime << 32) | (uint64_t)ft.dwLowDateTime;
    if (ticks < 116444736000000000ULL) return 0;
    return (ticks - 116444736000000000ULL) / 10000ULL;
}

static void generate_new_pin(void) {
    uint8_t rnd[4];
    csprng_bytes(rnd, 4);
    uint32_t v = ((uint32_t)rnd[0] << 24) | ((uint32_t)rnd[1] << 16) | ((uint32_t)rnd[2] << 8) | rnd[3];
    uint32_t code = 100000U + (v % 900000U);
    nx_u32_to_str(code, g_pairingPin);
}

static void write_shared_xinput(const GamepadSnapshot* snap, int active) {
    if (g_stateFile == INVALID_HANDLE_VALUE) {
        g_stateFile = CreateFileA(
            g_statePath,
            GENERIC_READ | GENERIC_WRITE,
            FILE_SHARE_READ | FILE_SHARE_WRITE,
            0,
            OPEN_ALWAYS,
            FILE_ATTRIBUTE_NORMAL,
            0
        );
    }
    if (g_stateFile != INVALID_HANDLE_VALUE) {
        NexoraSharedXInput blk;
        memset(&blk, 0, sizeof(blk));
        blk.magic = 0x4E585241U;
        blk.version = 1U;
        blk.virtualPadPlugged = 1U;
        blk.inputActive = active ? 1U : 0U;
        blk.updatedUnixMs = current_unix_ms();
        blk.packetNumber = ++g_xinputPacketNum;
        if (active && snap) {
            blk.buttons      = snap->buttons;
            blk.leftTrigger  = snap->lt;
            blk.rightTrigger = snap->rt;
            blk.thumbLX      = snap->lx;
            blk.thumbLY      = snap->ly;
            blk.thumbRX      = snap->rx;
            blk.thumbRY      = snap->ry;
        }
        DWORD written = 0;
        SetFilePointer(g_stateFile, 0, 0, FILE_BEGIN);
        WriteFile(g_stateFile, &blk, sizeof(blk), &written, 0);
    }

    if (g_vigemActive && g_vigemUpdate) {
        XUSB_REPORT rep;
        memset(&rep, 0, sizeof(rep));
        if (active && snap) {
            rep.wButtons      = snap->buttons & 0xFBFFU;
            rep.bLeftTrigger  = snap->lt;
            rep.bRightTrigger = snap->rt;
            rep.sThumbLX      = snap->lx;
            rep.sThumbLY      = snap->ly;
            rep.sThumbRX      = snap->rx;
            rep.sThumbRY      = snap->ry;
        }
        g_vigemUpdate(g_vigemClient, g_vigemPad, rep);
    }
}

static int poll_shared_rumble(uint8_t* outLeft8, uint8_t* outRight8) {
    HANDLE f = CreateFileA(g_rumblePath, GENERIC_READ, FILE_SHARE_READ | FILE_SHARE_WRITE, 0, OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, 0);
    if (f == INVALID_HANDLE_VALUE) return 0;
    NexoraSharedRumble pkt;
    DWORD nRead = 0;
    BOOL ok = ReadFile(f, &pkt, sizeof(pkt), &nRead, 0);
    CloseHandle(f);
    if (!ok || nRead < sizeof(pkt) || pkt.magic != 0x4E585242U) return 0;
    if (pkt.sequence == g_lastRumbleSeq) return 0;
    g_lastRumbleSeq = pkt.sequence;
    *outLeft8  = (uint8_t)(pkt.leftMotor >> 8);
    *outRight8 = (uint8_t)(pkt.rightMotor >> 8);
    return 1;
}

/* ============================================================================
 * Win32 SendInput Keyboard & Mouse Injector (for non-XInput Windows games)
 * ============================================================================ */
typedef struct {
    char slot[16];
    char binding[20];
} KeySlotBinding;

static KeySlotBinding g_keyMap[21] = {
    {"MOVE_UP", "W"}, {"MOVE_DOWN", "S"}, {"MOVE_LEFT", "A"}, {"MOVE_RIGHT", "D"},
    {"A", "SPACE"}, {"B", "LEFT_CTRL"}, {"X", "MOUSE_LEFT"}, {"Y", "R"},
    {"L1", "LEFT_ALT"}, {"R1", "MOUSE_RIGHT"}, {"L2", "Q"}, {"R2", "E"},
    {"L3", "LEFT_SHIFT"}, {"R3", "F"},
    {"DPAD_UP", "SCROLL_UP"}, {"DPAD_DOWN", "SCROLL_DOWN"}, {"DPAD_LEFT", "V"}, {"DPAD_RIGHT", "H"},
    {"START", "ESCAPE"}, {"SELECT", "TAB"}, {"HOME", "C"}
};

static uint8_t g_heldVk[256] = {0};
static int g_heldMouseLeft = 0;
static int g_heldMouseRight = 0;
static int g_heldMouseMiddle = 0;

static uint16_t binding_to_vk(const char* name) {
    if (nx_strlen(name) == 1) {
        char c = name[0];
        if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) return (uint16_t)c;
    }
    if (nx_streq(name, "SPACE")) return 0x20;
    if (nx_streq(name, "LEFT_SHIFT")) return 0xA0;
    if (nx_streq(name, "LEFT_CTRL")) return 0xA2;
    if (nx_streq(name, "LEFT_ALT")) return 0xA4;
    if (nx_streq(name, "TAB")) return 0x09;
    if (nx_streq(name, "ESCAPE")) return 0x1B;
    if (nx_streq(name, "ENTER")) return 0x0D;
    if (nx_streq(name, "UP_ARROW")) return 0x26;
    if (nx_streq(name, "DOWN_ARROW")) return 0x28;
    if (nx_streq(name, "LEFT_ARROW")) return 0x25;
    if (nx_streq(name, "RIGHT_ARROW")) return 0x27;
    return 0;
}

static void send_vk_state(uint16_t vk, int down) {
    if (vk == 0 || vk >= 256) return;
    if (down && g_heldVk[vk]) return;
    if (!down && !g_heldVk[vk]) return;
    g_heldVk[vk] = (uint8_t)(down ? 1 : 0);

    INPUT_X64 inp;
    memset(&inp, 0, sizeof(inp));
    inp.type = INPUT_KEYBOARD;
    inp.u.ki.wVk = vk;
    inp.u.ki.wScan = (uint16_t)MapVirtualKeyA(vk, 0);
    inp.u.ki.dwFlags = (inp.u.ki.wScan ? KEYEVENTF_SCANCODE : 0) | (down ? 0 : KEYEVENTF_KEYUP);
    SendInput(1, &inp, sizeof(INPUT_X64));
}

static void send_mouse_btn(int which, int down) {
    INPUT_X64 inp;
    memset(&inp, 0, sizeof(inp));
    inp.type = INPUT_MOUSE;
    if (which == 0) {
        if (g_heldMouseLeft == down) return;
        g_heldMouseLeft = down;
        inp.u.mi.dwFlags = down ? MOUSEEVENTF_LEFTDOWN : MOUSEEVENTF_LEFTUP;
    } else if (which == 1) {
        if (g_heldMouseRight == down) return;
        g_heldMouseRight = down;
        inp.u.mi.dwFlags = down ? MOUSEEVENTF_RIGHTDOWN : MOUSEEVENTF_RIGHTUP;
    } else {
        if (g_heldMouseMiddle == down) return;
        g_heldMouseMiddle = down;
        inp.u.mi.dwFlags = down ? MOUSEEVENTF_MIDDLEDOWN : MOUSEEVENTF_MIDDLEUP;
    }
    SendInput(1, &inp, sizeof(INPUT_X64));
}

static void release_all_win_inputs(void) {
    for (int vk = 1; vk < 256; vk++) {
        if (g_heldVk[vk]) send_vk_state((uint16_t)vk, 0);
    }
    if (g_heldMouseLeft) send_mouse_btn(0, 0);
    if (g_heldMouseRight) send_mouse_btn(1, 0);
    if (g_heldMouseMiddle) send_mouse_btn(2, 0);
}

static const char* lookup_binding(const char* slot) {
    for (int i = 0; i < 21; i++) {
        if (nx_streq(g_keyMap[i].slot, slot)) return g_keyMap[i].binding;
    }
    return "";
}

static void apply_keyboard_mouse_snapshot(const GamepadSnapshot* s) {
    int slotActive[21];
    slotActive[0]  = (s->ly > 9000);
    slotActive[1]  = (s->ly < -9000);
    slotActive[2]  = (s->lx < -9000);
    slotActive[3]  = (s->lx > 9000);
    slotActive[4]  = (s->buttons & BTN_A) != 0;
    slotActive[5]  = (s->buttons & BTN_B) != 0;
    slotActive[6]  = (s->buttons & BTN_X) != 0;
    slotActive[7]  = (s->buttons & BTN_Y) != 0;
    slotActive[8]  = (s->buttons & BTN_L1) != 0;
    slotActive[9]  = (s->buttons & BTN_R1) != 0;
    slotActive[10] = (s->lt > 90);
    slotActive[11] = (s->rt > 90);
    slotActive[12] = (s->buttons & BTN_L3) != 0;
    slotActive[13] = (s->buttons & BTN_R3) != 0;
    slotActive[14] = (s->buttons & BTN_DPAD_UP) != 0;
    slotActive[15] = (s->buttons & BTN_DPAD_DOWN) != 0;
    slotActive[16] = (s->buttons & BTN_DPAD_LEFT) != 0;
    slotActive[17] = (s->buttons & BTN_DPAD_RIGHT) != 0;
    slotActive[18] = (s->buttons & BTN_START) != 0;
    slotActive[19] = (s->buttons & BTN_SELECT) != 0;
    slotActive[20] = (s->buttons & BTN_HOME) != 0;

    uint8_t wantVk[256];
    memset(wantVk, 0, sizeof(wantVk));
    int wantML = 0, wantMR = 0, wantMM = 0;

    for (int i = 0; i < 21; i++) {
        if (!slotActive[i]) continue;
        const char* b = lookup_binding(g_keyMap[i].slot);
        if (nx_streq(b, "MOUSE_LEFT")) wantML = 1;
        else if (nx_streq(b, "MOUSE_RIGHT")) wantMR = 1;
        else if (nx_streq(b, "MOUSE_MIDDLE")) wantMM = 1;
        else {
            uint16_t vk = binding_to_vk(b);
            if (vk > 0 && vk < 256) wantVk[vk] = 1;
        }
    }

    for (int vk = 1; vk < 256; vk++) {
        if (wantVk[vk] != g_heldVk[vk]) send_vk_state((uint16_t)vk, wantVk[vk]);
    }
    send_mouse_btn(0, wantML);
    send_mouse_btn(1, wantMR);
    send_mouse_btn(2, wantMM);

    /* Right stick / Touch-swipe camera -> smooth relative mouse movement */
    int32_t mdx = (int32_t)(s->rx / 1450);
    int32_t mdy = (int32_t)(-s->ry / 1450);
    if (mdx != 0 || mdy != 0) {
        INPUT_X64 inp;
        memset(&inp, 0, sizeof(inp));
        inp.type = INPUT_MOUSE;
        inp.u.mi.dx = mdx;
        inp.u.mi.dy = mdy;
        inp.u.mi.dwFlags = MOUSEEVENTF_MOVE;
        SendInput(1, &inp, sizeof(INPUT_X64));
    }
}

/* ============================================================================
 * Minimal JSON String Field Extractor & Trusted Device Persistence
 * ============================================================================ */
static int json_get_string(const char* json, const char* key, char* out, int outCap) {
    char pattern[64];
    pattern[0] = '"'; pattern[1] = '\0';
    nx_strcat(pattern, 64, key);
    nx_strcat(pattern, 64, "\"");
    int plen = nx_strlen(pattern);

    for (int i = 0; json[i] != '\0'; i++) {
        int match = 1;
        for (int k = 0; k < plen; k++) {
            if (json[i + k] != pattern[k]) { match = 0; break; }
        }
        if (!match) continue;
        int p = i + plen;
        while (json[p] == ' ' || json[p] == '\t') p++;
        if (json[p] != ':') continue;
        p++;
        while (json[p] == ' ' || json[p] == '\t') p++;
        if (json[p] != '"') return 0;
        p++;
        int w = 0;
        while (json[p] != '\0' && json[p] != '"' && w < outCap - 1) {
            if (json[p] == '\\' && json[p + 1] != '\0') p++;
            out[w++] = json[p++];
        }
        out[w] = '\0';
        return 1;
    }
    return 0;
}

static int json_get_bool(const char* json, const char* key, int defaultVal) {
    char pattern[64];
    pattern[0] = '"'; pattern[1] = '\0';
    nx_strcat(pattern, 64, key);
    nx_strcat(pattern, 64, "\"");
    int plen = nx_strlen(pattern);
    for (int i = 0; json[i] != '\0'; i++) {
        int match = 1;
        for (int k = 0; k < plen; k++) {
            if (json[i + k] != pattern[k]) { match = 0; break; }
        }
        if (!match) continue;
        int p = i + plen;
        while (json[p] == ' ' || json[p] == '\t' || json[p] == ':') p++;
        if (nx_starts_with(json + p, "true")) return 1;
        if (nx_starts_with(json + p, "false")) return 0;
    }
    return defaultVal;
}

static void save_trusted_devices(void) {
    char buf[4096];
    buf[0] = '\0';
    nx_strcat(buf, 4096, "{\"serverId\":\"");
    nx_strcat(buf, 4096, g_serverId);
    nx_strcat(buf, 4096, "\",\"devices\":[");
    int first = 1;
    for (int i = 0; i < 16; i++) {
        if (!g_trustedDevices[i].used) continue;
        if (!first) nx_strcat(buf, 4096, ",");
        first = 0;
        char hex[68];
        bytes_to_hex(g_trustedDevices[i].token, 32, hex);
        nx_strcat(buf, 4096, "{\"id\":\"");
        nx_strcat(buf, 4096, g_trustedDevices[i].deviceId);
        nx_strcat(buf, 4096, "\",\"tok\":\"");
        nx_strcat(buf, 4096, hex);
        nx_strcat(buf, 4096, "\"}");
    }
    nx_strcat(buf, 4096, "]}\n");

    HANDLE f = CreateFileA(g_trustPath, GENERIC_WRITE, 0, 0, CREATE_ALWAYS, FILE_ATTRIBUTE_NORMAL, 0);
    if (f != INVALID_HANDLE_VALUE) {
        DWORD w = 0;
        WriteFile(f, buf, (DWORD)nx_strlen(buf), &w, 0);
        CloseHandle(f);
    }
}

static void load_trusted_devices(void) {
    HANDLE f = CreateFileA(g_trustPath, GENERIC_READ, FILE_SHARE_READ, 0, OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, 0);
    if (f == INVALID_HANDLE_VALUE) {
        uint8_t r[6];
        csprng_bytes(r, 6);
        char hex[16];
        bytes_to_hex(r, 6, hex);
        nx_strcpy(g_serverId, 48, "nxr-");
        nx_strcat(g_serverId, 48, hex);
        save_trusted_devices();
        return;
    }
    char buf[4096];
    memset(buf, 0, sizeof(buf));
    DWORD nRead = 0;
    ReadFile(f, buf, 4095, &nRead, 0);
    CloseHandle(f);

    json_get_string(buf, "serverId", g_serverId, 48);
    int idx = 0;
    for (int i = 0; buf[i] != '\0' && idx < 16; i++) {
        if (nx_starts_with(buf + i, "{\"id\":\"")) {
            char id[84], tokHex[68];
            if (json_get_string(buf + i, "id", id, 84) && json_get_string(buf + i, "tok", tokHex, 68)) {
                if (hex_to_bytes(tokHex, g_trustedDevices[idx].token, 32) == 32) {
                    nx_strcpy(g_trustedDevices[idx].deviceId, 84, id);
                    g_trustedDevices[idx].used = 1;
                    idx++;
                }
            }
        }
    }
}

static int find_trusted_token(const char* deviceId, uint8_t outToken[32]) {
    for (int i = 0; i < 16; i++) {
        if (g_trustedDevices[i].used && nx_streq(g_trustedDevices[i].deviceId, deviceId)) {
            memcpy(outToken, g_trustedDevices[i].token, 32);
            return 1;
        }
    }
    return 0;
}

static void store_trusted_token(const char* deviceId, const uint8_t token[32]) {
    for (int i = 0; i < 16; i++) {
        if (g_trustedDevices[i].used && nx_streq(g_trustedDevices[i].deviceId, deviceId)) {
            memcpy(g_trustedDevices[i].token, token, 32);
            save_trusted_devices();
            return;
        }
    }
    for (int i = 0; i < 16; i++) {
        if (!g_trustedDevices[i].used) {
            nx_strcpy(g_trustedDevices[i].deviceId, 84, deviceId);
            memcpy(g_trustedDevices[i].token, token, 32);
            g_trustedDevices[i].used = 1;
            save_trusted_devices();
            return;
        }
    }
}

static int rate_limit_allow(uint32_t ipNet) {
    uint64_t now = GetTickCount64();
    for (int i = 0; i < 16; i++) {
        if (g_rateLimits[i].ipNet == ipNet) {
            if (now - g_rateLimits[i].windowStartMs > 60000ULL) {
                g_rateLimits[i].failures = 0;
                g_rateLimits[i].windowStartMs = now;
                return 1;
            }
            return g_rateLimits[i].failures < 5;
        }
    }
    return 1;
}

static void rate_limit_fail(uint32_t ipNet) {
    uint64_t now = GetTickCount64();
    int emptySlot = 0;
    for (int i = 0; i < 16; i++) {
        if (g_rateLimits[i].ipNet == ipNet) {
            if (now - g_rateLimits[i].windowStartMs > 60000ULL) {
                g_rateLimits[i].failures = 1;
                g_rateLimits[i].windowStartMs = now;
            } else {
                g_rateLimits[i].failures++;
            }
            return;
        }
        if (g_rateLimits[i].ipNet == 0) emptySlot = i;
    }
    g_rateLimits[emptySlot].ipNet = ipNet;
    g_rateLimits[emptySlot].failures = 1;
    g_rateLimits[emptySlot].windowStartMs = now;
}

static void rate_limit_reset(uint32_t ipNet) {
    for (int i = 0; i < 16; i++) {
        if (g_rateLimits[i].ipNet == ipNet) g_rateLimits[i].failures = 0;
    }
}

/* ============================================================================
 * NEXORA 44-Byte Binary UDP Codec + Replay Window
 * ============================================================================ */
static int replay_accept(uint32_t seq) {
    if (seq == 0) return 0;
    uint64_t s = seq;
    if (g_replayHighest == 0) {
        g_replayHighest = s;
        g_replayBitmap = 1ULL;
        return 1;
    }
    if (s > g_replayHighest) {
        uint64_t diff = s - g_replayHighest;
        g_replayBitmap = (diff >= 64) ? 1ULL : ((g_replayBitmap << diff) | 1ULL);
        g_replayHighest = s;
        return 1;
    }
    uint64_t back = g_replayHighest - s;
    if (back >= 64) return 0;
    uint64_t mask = 1ULL << back;
    if ((g_replayBitmap & mask) != 0) return 0;
    g_replayBitmap |= mask;
    return 1;
}

static void encode_udp_packet(
    uint8_t out[44],
    uint8_t msgType,
    uint32_t sessionId,
    uint32_t seq,
    uint64_t tsUs,
    const GamepadSnapshot* snap,
    uint16_t reserved,
    const uint8_t udpKey[32]
) {
    memset(out, 0, 44);
    write_be32(out + 0, 0x4E585250U); /* "NXRP" */
    out[4] = 0x01;
    out[5] = msgType;
    write_be32(out + 6, sessionId);
    write_be32(out + 10, seq);
    write_be64(out + 14, tsUs);
    if (snap) {
        write_be16(out + 22, snap->buttons & BTN_VALID_MASK);
        out[24] = snap->lt;
        out[25] = snap->rt;
        write_be16(out + 26, (uint16_t)snap->lx);
        write_be16(out + 28, (uint16_t)snap->ly);
        write_be16(out + 30, (uint16_t)snap->rx);
        write_be16(out + 32, (uint16_t)snap->ry);
    }
    write_be16(out + 34, reserved);
    uint8_t mac[32];
    hmac_sha256(udpKey, 32, out, 36, mac);
    memcpy(out + 36, mac, 8);
}

static void disconnect_active_client(void) {
    EnterCriticalSection(&g_lock);
    SOCKET tcp = g_activeTcpSock;
    uint32_t sess = g_activeSessionId;
    uint8_t uKey[32];
    memcpy(uKey, g_activeUdpKey, 32);
    int hadPeer = g_hasUdpPeer;
    sockaddr_in peer = g_activeUdpPeer;

    g_activeTcpSock = INVALID_SOCKET;
    g_activeSessionId = 0;
    g_hasUdpPeer = 0;
    g_clientDeviceName[0] = '\0';
    g_clientProfileName[0] = '\0';
    memset(&g_latestSnap, 0, sizeof(g_latestSnap));
    LeaveCriticalSection(&g_lock);

    release_all_win_inputs();
    write_shared_xinput(0, 0);

    if (hadPeer && sess != 0 && g_udpSock != INVALID_SOCKET) {
        uint8_t byePkt[44];
        encode_udp_packet(byePkt, 0x05, sess, 1, current_unix_ms() * 1000ULL, 0, 0, uKey);
        sendto(g_udpSock, (const char*)byePkt, 44, 0, &peer, sizeof(peer));
    }
    if (tcp != INVALID_SOCKET) {
        const char* bye = "{\"type\":\"BYE\"}\n";
        send(tcp, bye, nx_strlen(bye), 0);
        shutdown(tcp, SD_BOTH);
        closesocket(tcp);
    }
}

/* ============================================================================
 * Networking Threads: Discovery (47990), TCP Control (47991), UDP Input (47992)
 * ============================================================================ */
static DWORD __stdcall discovery_thread(void* param) {
    (void)param;
    char buf[512];
    while (g_isRunning) {
        sockaddr_in peer;
        int peerLen = sizeof(peer);
        int n = recvfrom(g_discSock, buf, sizeof(buf) - 1, 0, &peer, &peerLen);
        if (n <= 0) {
            Sleep(25);
            continue;
        }
        buf[n] = '\0';
        if (nx_starts_with(buf, "SHUTDOWN_TEST") && g_headlessMode) {
            g_isRunning = 0;
            break;
        }
        if (!is_allowed_lan_ipv4(peer.sin_addr)) continue;
        if (n < 13 || buf[0] != 'N' || buf[1] != 'X' || buf[2] != 'R' || buf[3] != 'D' || buf[4] != 1) continue;

        char reply[512];
        char cport[16], uport[16];
        nx_u32_to_str(g_ctrlPort, cport);
        nx_u32_to_str(g_udpPort, uport);
        reply[0] = '\0';
        nx_strcat(reply, 512, "NXRO{\"magic\":\"NXRO\",\"version\":1,\"serverId\":\"");
        nx_strcat(reply, 512, g_serverId);
        nx_strcat(reply, 512, "\",\"hostName\":\"");
        nx_strcat(reply, 512, g_hostName);
        nx_strcat(reply, 512, "\",\"controlPort\":");
        nx_strcat(reply, 512, cport);
        nx_strcat(reply, 512, ",\"udpPort\":");
        nx_strcat(reply, 512, uport);
        nx_strcat(reply, 512, ",\"requiresPin\":true}");
        sendto(g_discSock, reply, nx_strlen(reply), 0, &peer, peerLen);
    }
    return 0;
}

static int read_tcp_line(SOCKET s, char* out, int maxCap) {
    int pos = 0;
    char ch = 0;
    while (pos < maxCap - 1) {
        int n = recv(s, &ch, 1, 0);
        if (n <= 0) return pos > 0 ? pos : -1;
        if (ch == '\n') break;
        if (ch != '\r') out[pos++] = ch;
    }
    out[pos] = '\0';
    return pos;
}

typedef struct {
    SOCKET sock;
    uint32_t peerIpNet;
} ClientArg;

static ClientArg g_clientSlots[8];
static int g_clientSlotIdx = 0;

static DWORD __stdcall tcp_client_thread(void* param) {
    ClientArg* arg = (ClientArg*)param;
    SOCKET fd = arg->sock;
    uint32_t peerIpNet = arg->peerIpNet;

    /* Winsock2 accepted sockets inherit FIONBIO from listen socket — restore blocking mode! */
    uint32_t blocking = 0;
    ioctlsocket(fd, FIONBIO, &blocking);

    DWORD rcvTimeoutMs = 5000;
    int one = 1;
    setsockopt(fd, IPPROTO_TCP, TCP_NODELAY, (const char*)&one, sizeof(one));
    setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, (const char*)&rcvTimeoutMs, sizeof(rcvTimeoutMs));

    EnterCriticalSection(&g_lock);
    int allowed = rate_limit_allow(peerIpNet);
    LeaveCriticalSection(&g_lock);
    if (!allowed) {
        const char* err = "{\"type\":\"AUTH_ERR\",\"message\":\"Too many PIN attempts. Wait 1 minute.\"}\n";
        send(fd, err, nx_strlen(err), 0);
        shutdown(fd, 1);
        closesocket(fd);
        return 0;
    }

    uint8_t nonceRaw[16];
    csprng_bytes(nonceRaw, 16);
    char serverNonce[36], uportStr[16];
    bytes_to_hex(nonceRaw, 16, serverNonce);
    nx_u32_to_str(g_udpPort, uportStr);

    char hello[512];
    hello[0] = '\0';
    nx_strcat(hello, 512, "{\"type\":\"HELLO\",\"version\":1,\"serverId\":\"");
    nx_strcat(hello, 512, g_serverId);
    nx_strcat(hello, 512, "\",\"serverName\":\"");
    nx_strcat(hello, 512, g_hostName);
    nx_strcat(hello, 512, "\",\"serverNonce\":\"");
    nx_strcat(hello, 512, serverNonce);
    nx_strcat(hello, 512, "\",\"udpPort\":");
    nx_strcat(hello, 512, uportStr);
    nx_strcat(hello, 512, "}\n");
    send(fd, hello, nx_strlen(hello), 0);

    char line[4096];
    if (read_tcp_line(fd, line, sizeof(line)) <= 0) {
        closesocket(fd);
        return 0;
    }

    char msgType[32], authMode[32], clientNonce[80], deviceId[84], deviceName[64], proofHex[80];
    msgType[0] = authMode[0] = clientNonce[0] = deviceId[0] = deviceName[0] = proofHex[0] = '\0';
    json_get_string(line, "type", msgType, sizeof(msgType));
    json_get_string(line, "authMode", authMode, sizeof(authMode));
    json_get_string(line, "clientNonce", clientNonce, sizeof(clientNonce));
    json_get_string(line, "deviceId", deviceId, sizeof(deviceId));
    if (!json_get_string(line, "deviceName", deviceName, sizeof(deviceName))) {
        nx_strcpy(deviceName, sizeof(deviceName), "Android Phone");
    }
    json_get_string(line, "proof", proofHex, sizeof(proofHex));

    if (!nx_streq(msgType, "AUTH") || deviceId[0] == '\0') {
        closesocket(fd);
        return 0;
    }

    char challenge[256];
    challenge[0] = '\0';
    nx_strcat(challenge, 256, serverNonce);
    nx_strcat(challenge, 256, ":");
    nx_strcat(challenge, 256, clientNonce);
    nx_strcat(challenge, 256, ":");
    nx_strcat(challenge, 256, deviceId);

    uint8_t expectedMac[32], providedMac[32], savedToken[32];
    int hasSaved = 0;
    int authValid = 0;

    EnterCriticalSection(&g_lock);
    hasSaved = find_trusted_token(deviceId, savedToken);
    if (nx_streq(authMode, "PIN")) {
        hmac_sha256((const uint8_t*)g_pairingPin, (size_t)nx_strlen(g_pairingPin),
                    (const uint8_t*)challenge, (size_t)nx_strlen(challenge), expectedMac);
        if (hex_to_bytes(proofHex, providedMac, 32) == 32 && ct_memeq(expectedMac, providedMac, 32)) {
            authValid = 1;
        }
    } else if (nx_streq(authMode, "TOKEN") && hasSaved) {
        hmac_sha256(savedToken, 32, (const uint8_t*)challenge, (size_t)nx_strlen(challenge), expectedMac);
        if (hex_to_bytes(proofHex, providedMac, 32) == 32 && ct_memeq(expectedMac, providedMac, 32)) {
            authValid = 1;
        }
    }

    if (!authValid) {
        rate_limit_fail(peerIpNet);
        LeaveCriticalSection(&g_lock);
        const char* err = "{\"type\":\"AUTH_ERR\",\"message\":\"Incorrect 6-digit PIN. Check the PIN shown on your PC.\"}\n";
        send(fd, err, nx_strlen(err), 0);
        shutdown(fd, 1);
        closesocket(fd);
        return 0;
    }

    rate_limit_reset(peerIpNet);
    uint8_t sessBytes[4], pairToken[32], udpKey[32];
    csprng_bytes(sessBytes, 4);
    uint32_t newSess = ((uint32_t)sessBytes[0] << 24) | ((uint32_t)sessBytes[1] << 16) | ((uint32_t)sessBytes[2] << 8) | sessBytes[3];
    if (newSess == 0) newSess = 1;
    if (hasSaved) memcpy(pairToken, savedToken, 32);
    else csprng_bytes(pairToken, 32);
    csprng_bytes(udpKey, 32);
    store_trusted_token(deviceId, pairToken);

    SOCKET oldTcp = g_activeTcpSock;
    g_activeTcpSock = fd;
    g_activeSessionId = newSess;
    memcpy(g_activeUdpKey, udpKey, 32);
    g_replayHighest = 0;
    g_replayBitmap = 0;
    g_lastPacketTickMs = GetTickCount64();
    nx_strcpy(g_clientDeviceName, sizeof(g_clientDeviceName), deviceName);
    nx_strcpy(g_clientProfileName, sizeof(g_clientProfileName), "Layout 1");
    int curMode = g_inputMode;
    LeaveCriticalSection(&g_lock);

    if (oldTcp != INVALID_SOCKET && oldTcp != fd) {
        closesocket(oldTcp);
    }

    char sessStr[16], pairHex[68], udpHex[68], authOk[512];
    nx_u32_to_str(newSess, sessStr);
    bytes_to_hex(pairToken, 32, pairHex);
    bytes_to_hex(udpKey, 32, udpHex);
    authOk[0] = '\0';
    nx_strcat(authOk, 512, "{\"type\":\"AUTH_OK\",\"sessionId\":");
    nx_strcat(authOk, 512, sessStr);
    nx_strcat(authOk, 512, ",\"pairTokenHex\":\"");
    nx_strcat(authOk, 512, pairHex);
    nx_strcat(authOk, 512, "\",\"udpKeyHex\":\"");
    nx_strcat(authOk, 512, udpHex);
    nx_strcat(authOk, 512, "\",\"inputMode\":\"");
    nx_strcat(authOk, 512, curMode == 0 ? "XInput" : "KeyboardMouse");
    nx_strcat(authOk, 512, "\"}\n");
    send(fd, authOk, nx_strlen(authOk), 0);

    DWORD noTimeout = 0;
    setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, (const char*)&noTimeout, sizeof(noTimeout));

    while (g_isRunning && read_tcp_line(fd, line, sizeof(line)) > 0) {
        char t[32];
        t[0] = '\0';
        json_get_string(line, "type", t, sizeof(t));
        if (nx_streq(t, "PROFILE_SYNC")) {
            char pName[64];
            if (json_get_string(line, "profileName", pName, sizeof(pName))) {
                EnterCriticalSection(&g_lock);
                if (g_activeSessionId == newSess) {
                    nx_strcpy(g_clientProfileName, sizeof(g_clientProfileName), pName);
                    g_inputMode = json_get_bool(line, "preferXInput", 1) ? 0 : 1;
                    for (int i = 0; i < 21; i++) {
                        char mapped[20];
                        if (json_get_string(line, g_keyMap[i].slot, mapped, sizeof(mapped))) {
                            nx_strcpy(g_keyMap[i].binding, 20, mapped);
                        }
                    }
                }
                LeaveCriticalSection(&g_lock);
            }
        } else if (nx_streq(t, "BYE")) {
            break;
        }
    }

    EnterCriticalSection(&g_lock);
    int stillActive = (g_activeSessionId == newSess);
    LeaveCriticalSection(&g_lock);
    if (stillActive) disconnect_active_client();
    else closesocket(fd);
    return 0;
}

static DWORD __stdcall tcp_accept_thread(void* param) {
    (void)param;
    while (g_isRunning) {
        sockaddr_in peer;
        int peerLen = sizeof(peer);
        SOCKET client = accept(g_ctrlListenSock, &peer, &peerLen);
        if (client == INVALID_SOCKET) {
            Sleep(25);
            continue;
        }
        if (!is_allowed_lan_ipv4(peer.sin_addr)) {
            closesocket(client);
            continue;
        }
        EnterCriticalSection(&g_lock);
        int slot = (g_clientSlotIdx++) & 7;
        g_clientSlots[slot].sock = client;
        g_clientSlots[slot].peerIpNet = peer.sin_addr;
        LeaveCriticalSection(&g_lock);

        DWORD tid = 0;
        HANDLE h = CreateThread(0, 0, tcp_client_thread, &g_clientSlots[slot], 0, &tid);
        if (h) CloseHandle(h);
    }
    return 0;
}

static DWORD __stdcall udp_input_thread(void* param) {
    (void)param;
    uint8_t buf[128];
    while (g_isRunning) {
        sockaddr_in peer;
        int peerLen = sizeof(peer);
        int n = recvfrom(g_udpSock, (char*)buf, sizeof(buf), 0, &peer, &peerLen);
        if (n <= 0) {
            Sleep(1);
            continue;
        }
        if (n != 44 || !is_allowed_lan_ipv4(peer.sin_addr)) continue;
        if (read_be32(buf) != 0x4E585250U || buf[4] != 0x01) continue;

        uint8_t msgType = buf[5];
        uint32_t pktSess = read_be32(buf + 6);
        uint32_t seq = read_be32(buf + 10);
        uint64_t tsUs = read_be64(buf + 14);

        EnterCriticalSection(&g_lock);
        uint32_t activeSess = g_activeSessionId;
        uint8_t uKey[32];
        memcpy(uKey, g_activeUdpKey, 32);
        int mode = g_inputMode;
        if (activeSess == 0 || pktSess != activeSess) {
            LeaveCriticalSection(&g_lock);
            continue;
        }
        uint8_t expectedMac[32];
        hmac_sha256(uKey, 32, buf, 36, expectedMac);
        if (!ct_memeq(expectedMac, buf + 36, 8) || !replay_accept(seq)) {
            LeaveCriticalSection(&g_lock);
            continue;
        }

        GamepadSnapshot snap;
        snap.buttons = read_be16(buf + 22) & BTN_VALID_MASK;
        snap.lt      = buf[24];
        snap.rt      = buf[25];
        snap.lx      = (int16_t)read_be16(buf + 26);
        snap.ly      = (int16_t)read_be16(buf + 28);
        snap.rx      = (int16_t)read_be16(buf + 30);
        snap.ry      = (int16_t)read_be16(buf + 32);

        g_activeUdpPeer = peer;
        g_hasUdpPeer = 1;
        g_lastPacketTickMs = GetTickCount64();
        if (msgType == 0x01 || msgType == 0x02) {
            g_latestSnap = snap;
        }
        LeaveCriticalSection(&g_lock);

        if (msgType == 0x05) {
            disconnect_active_client();
            continue;
        }
        if (msgType == 0x01 || msgType == 0x02) {
            if (mode == 0) {
                write_shared_xinput(&snap, 1);
            } else {
                write_shared_xinput(0, 0);
                apply_keyboard_mouse_snapshot(&snap);
            }
        }
        if (msgType == 0x02) {
            uint8_t pong[44];
            encode_udp_packet(pong, 0x03, activeSess, seq, tsUs, 0, 0, uKey);
            sendto(g_udpSock, (const char*)pong, 44, 0, &peer, peerLen);
        }
    }
    return 0;
}

static DWORD __stdcall watchdog_thread(void* param) {
    (void)param;
    while (g_isRunning) {
        Sleep(100);
        uint64_t now = GetTickCount64();
        EnterCriticalSection(&g_lock);
        uint32_t sess = g_activeSessionId;
        uint64_t elapsed = now - g_lastPacketTickMs;
        GamepadSnapshot snap = g_latestSnap;
        int mode = g_inputMode;
        int hasPeer = g_hasUdpPeer;
        sockaddr_in peer = g_activeUdpPeer;
        uint8_t uKey[32];
        memcpy(uKey, g_activeUdpKey, 32);
        LeaveCriticalSection(&g_lock);

        if (sess != 0 && elapsed > 500ULL) {
            EnterCriticalSection(&g_lock);
            memset(&g_latestSnap, 0, sizeof(g_latestSnap));
            LeaveCriticalSection(&g_lock);
            release_all_win_inputs();
            write_shared_xinput(0, 0);
        } else if (sess != 0 && mode == 0) {
            write_shared_xinput(&snap, 1);
        } else {
            write_shared_xinput(0, 0);
        }

        if (sess != 0 && hasPeer && g_udpSock != INVALID_SOCKET) {
            uint8_t l8 = 0, r8 = 0;
            if (poll_shared_rumble(&l8, &r8)) {
                uint16_t packed = ((uint16_t)l8 << 8) | (uint16_t)r8;
                uint8_t pkt[44];
                encode_udp_packet(pkt, 0x04, sess, ++g_rumbleSendSeq, current_unix_ms() * 1000ULL, 0, packed, uKey);
                sendto(g_udpSock, (const char*)pkt, 44, 0, &peer, sizeof(peer));
            }
        }
    }
    return 0;
}

static int start_companion_sockets(void) {
    DWORD rcvTo = 40;
    int one = 1;

    g_discSock = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (g_discSock != INVALID_SOCKET) {
        setsockopt(g_discSock, SOL_SOCKET, SO_REUSEADDR, (const char*)&one, sizeof(one));
        setsockopt(g_discSock, SOL_SOCKET, SO_BROADCAST, (const char*)&one, sizeof(one));
        setsockopt(g_discSock, SOL_SOCKET, SO_RCVTIMEO, (const char*)&rcvTo, sizeof(rcvTo));
        sockaddr_in a;
        memset(&a, 0, sizeof(a));
        a.sin_family = AF_INET;
        a.sin_port = bswap16(g_discPort);
        bind(g_discSock, &a, sizeof(a));
    }

    g_udpSock = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (g_udpSock == INVALID_SOCKET) return 0;
    setsockopt(g_udpSock, SOL_SOCKET, SO_REUSEADDR, (const char*)&one, sizeof(one));
    setsockopt(g_udpSock, SOL_SOCKET, SO_RCVTIMEO, (const char*)&rcvTo, sizeof(rcvTo));
    sockaddr_in ua;
    memset(&ua, 0, sizeof(ua));
    ua.sin_family = AF_INET;
    ua.sin_port = bswap16(g_udpPort);
    if (bind(g_udpSock, &ua, sizeof(ua)) != 0) return 0;

    g_ctrlListenSock = socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (g_ctrlListenSock == INVALID_SOCKET) return 0;
    setsockopt(g_ctrlListenSock, SOL_SOCKET, SO_REUSEADDR, (const char*)&one, sizeof(one));
    uint32_t nonBlock = 1;
    ioctlsocket(g_ctrlListenSock, FIONBIO, &nonBlock);
    sockaddr_in ta;
    memset(&ta, 0, sizeof(ta));
    ta.sin_family = AF_INET;
    ta.sin_port = bswap16(g_ctrlPort);
    if (bind(g_ctrlListenSock, &ta, sizeof(ta)) != 0 || listen(g_ctrlListenSock, 8) != 0) return 0;

    write_shared_xinput(0, 0);

    DWORD tid = 0;
    CloseHandle(CreateThread(0, 0, discovery_thread, 0, 0, &tid));
    CloseHandle(CreateThread(0, 0, tcp_accept_thread, 0, 0, &tid));
    CloseHandle(CreateThread(0, 0, udp_input_thread, 0, 0, &tid));
    CloseHandle(CreateThread(0, 0, watchdog_thread, 0, 0, &tid));
    return 1;
}

/* ============================================================================
 * One-Click Windows Game Folder Controller Setup (No Admin / No Drivers Needed!)
 * ============================================================================ */
static void install_or_remove_game_bridge(HWND hwnd, int install) {
    char selectedExe[520];
    memset(selectedExe, 0, sizeof(selectedExe));

    OPENFILENAMEA_X64 ofn;
    memset(&ofn, 0, sizeof(ofn));
    ofn.lStructSize = sizeof(OPENFILENAMEA_X64);
    ofn.hwndOwner = hwnd;
    ofn.lpstrFilter = "Game Executable (*.exe)\0*.exe\0All Files (*.*)\0*.*\0\0";
    ofn.lpstrFile = selectedExe;
    ofn.nMaxFile = 512;
    ofn.lpstrTitle = install
        ? "Select your PC game (.exe) to enable NEXORA Controller"
        : "Select your PC game (.exe) to turn off NEXORA Controller";
    ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST | OFN_NOCHANGEDIR;

    if (!GetOpenFileNameA(&ofn)) return;

    /* Strip filename to get game folder */
    char gameDir[520];
    nx_strcpy(gameDir, 520, selectedExe);
    int lastSlash = -1;
    for (int i = 0; gameDir[i] != '\0'; i++) {
        if (gameDir[i] == '\\' || gameDir[i] == '/') lastSlash = i;
    }
    if (lastSlash < 0) return;
    gameDir[lastSlash] = '\0';

    static const char* DLLS[3] = { "xinput1_3.dll", "xinput1_4.dll", "xinput9_1_0.dll" };
    int okCount = 0;

    for (int i = 0; i < 3; i++) {
        char dst[520], bak[520], src[520];
        nx_strcpy(dst, 520, gameDir); nx_strcat(dst, 520, "\\"); nx_strcat(dst, 520, DLLS[i]);
        nx_strcpy(bak, 520, dst); nx_strcat(bak, 520, ".nexora.bak");
        nx_strcpy(src, 520, g_exeDir); nx_strcat(src, 520, "\\xinput-bridge\\"); nx_strcat(src, 520, DLLS[i]);

        if (install) {
            if (GetFileAttributesA(dst) != 0xFFFFFFFFU && GetFileAttributesA(bak) == 0xFFFFFFFFU) {
                CopyFileA(dst, bak, 1);
            }
            if (CopyFileA(src, dst, 0)) okCount++;
        } else {
            DeleteFileA(dst);
            if (GetFileAttributesA(bak) != 0xFFFFFFFFU) {
                MoveFileExA(bak, dst, 1);
            }
            okCount++;
        }
    }

    EnterCriticalSection(&g_lock);
    if (install && okCount > 0) {
        nx_strcpy(g_statusBanner, sizeof(g_statusBanner), "Controller support is ready for your selected game! Start the game and play.");
    } else if (!install) {
        nx_strcpy(g_statusBanner, sizeof(g_statusBanner), "Turned off controller support for the selected game.");
    } else {
        nx_strcpy(g_statusBanner, sizeof(g_statusBanner), "Could not copy controller files — make sure the xinput-bridge folder is next to NEXORA Companion.exe.");
    }
    LeaveCriticalSection(&g_lock);
}

/* ============================================================================
 * Sleek Dark-Themed Win32 GDI Consumer UI (Matches macOS Companion!)
 * ============================================================================ */
static HFONT g_fontTitle = 0;
static HFONT g_fontPin   = 0;
static HFONT g_fontBold  = 0;
static HFONT g_fontBody  = 0;
static HFONT g_fontSmall = 0;

static RECT g_btnNewPin     = { 210, 146, 286, 174 };
static RECT g_btnDisconnect = { 340, 170, 424, 196 };
static RECT g_btnModeCtrl   = { 616,  92, 742, 120 };
static RECT g_btnModeKey    = { 746,  92, 882, 120 };
static RECT g_btnEnableGame = { 476, 188, 694, 224 };
static RECT g_btnRemoveGame = { 704, 188, 882, 224 };

static int pt_in_rect(int x, int y, const RECT* r) {
    return x >= r->left && x <= r->right && y >= r->top && y <= r->bottom;
}

static void draw_card(HDC dc, int l, int t, int r, int b, int rad, COLORREF fill, COLORREF border) {
    HBRUSH br = CreateSolidBrush(fill);
    HPEN pen = CreatePen(PS_SOLID, 1, border);
    HGDIOBJ ob = SelectObject(dc, br);
    HGDIOBJ op = SelectObject(dc, pen);
    RoundRect(dc, l, t, r, b, rad, rad);
    SelectObject(dc, ob);
    SelectObject(dc, op);
    DeleteObject(br);
    DeleteObject(pen);
}

static void draw_label(HDC dc, HFONT font, COLORREF col, int l, int t, int r, int b, const char* text, UINT fmt) {
    RECT rc = { l, t, r, b };
    SelectObject(dc, font);
    SetTextColor(dc, col);
    DrawTextA(dc, text, -1, &rc, fmt);
}

static void paint_companion_ui(HWND hwnd, HDC targetDc) {
    RECT client;
    GetClientRect(hwnd, &client);
    int W = client.right - client.left;
    int H = client.bottom - client.top;
    if (W <= 0 || H <= 0) return;

    HDC dc = CreateCompatibleDC(targetDc);
    HBITMAP bmp = CreateCompatibleBitmap(targetDc, W, H);
    HGDIOBJ oldBmp = SelectObject(dc, bmp);
    SetBkMode(dc, TRANSPARENT_BK);

    COLORREF colBg       = RGB(8, 9, 18);
    COLORREF colCard     = RGB(20, 24, 43);
    COLORREF colElev     = RGB(28, 33, 59);
    COLORREF colBorder   = RGB(43, 51, 89);
    COLORREF colCyan     = RGB(33, 212, 237);
    COLORREF colViolet   = RGB(125, 59, 237);
    COLORREF colEmerald  = RGB(15, 186, 130);
    COLORREF colCrimson  = RGB(245, 64, 94);
    COLORREF colAmber    = RGB(245, 158, 10);
    COLORREF colWhite    = RGB(246, 248, 255);
    COLORREF colMuted    = RGB(154, 165, 196);

    HBRUSH bgBr = CreateSolidBrush(colBg);
    FillRect(dc, &client, bgBr);
    DeleteObject(bgBr);

    EnterCriticalSection(&g_lock);
    int connected = (g_activeSessionId != 0);
    char pin[16], devName[64], profName[64], banner[160];
    nx_strcpy(pin, sizeof(pin), g_pairingPin);
    nx_strcpy(devName, sizeof(devName), g_clientDeviceName);
    nx_strcpy(profName, sizeof(profName), g_clientProfileName);
    nx_strcpy(banner, sizeof(banner), g_statusBanner);
    int mode = g_inputMode;
    GamepadSnapshot s = g_latestSnap;
    LeaveCriticalSection(&g_lock);

    /* Header */
    draw_label(dc, g_fontTitle, colWhite, 22, 16, 420, 42, "NEXORA", DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_label(dc, g_fontSmall, colCyan,  22, 42, 480, 60, "Use your Android phone as a wireless game controller for Windows", DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    draw_card(dc, W - 196, 20, W - 22, 52, 26, colElev, connected ? colEmerald : colBorder);
    HBRUSH dotBr = CreateSolidBrush(connected ? colEmerald : colAmber);
    HGDIOBJ oldBr = SelectObject(dc, dotBr);
    SelectObject(dc, GetStockObject(NULL_BRUSH));
    SelectObject(dc, dotBr);
    Ellipse(dc, W - 182, 31, W - 172, 41);
    SelectObject(dc, oldBr);
    DeleteObject(dotBr);
    draw_label(dc, g_fontBold, colWhite, W - 164, 20, W - 28, 52, connected ? "Phone Connected" : "Ready to Connect", DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    /* LEFT COLUMN TOP: Connect Your Phone */
    draw_card(dc, 20, 74, 444, 224, 18, colCard, colBorder);
    draw_label(dc, g_fontBold, colCyan, 36, 86, 220, 110, "Connect Your Phone", DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    char ipLine[64];
    ipLine[0] = '\0';
    nx_strcat(ipLine, 64, "PC Wi-Fi Address: ");
    nx_strcat(ipLine, 64, g_localIp);
    draw_label(dc, g_fontSmall, colWhite, 210, 86, 428, 110, ipLine, DT_RIGHT | DT_VCENTER | DT_SINGLELINE);

    /* PIN Box */
    draw_card(dc, 34, 116, 298, 208, 14, colElev, colBorder);
    draw_label(dc, g_fontSmall, colMuted, 48, 124, 200, 142, "One-Time PIN", DT_LEFT | DT_SINGLELINE);
    draw_label(dc, g_fontPin, colEmerald, 48, 146, 206, 196, pin, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_card(dc, g_btnNewPin.left, g_btnNewPin.top, g_btnNewPin.right, g_btnNewPin.bottom, 10, colCard, colCyan);
    draw_label(dc, g_fontSmall, colCyan, g_btnNewPin.left, g_btnNewPin.top, g_btnNewPin.right, g_btnNewPin.bottom, "New PIN", DT_CENTER | DT_VCENTER | DT_SINGLELINE);

    /* Connected Phone / How to Connect Box */
    draw_card(dc, 308, 116, 430, 208, 14, colElev, colBorder);
    if (connected) {
        draw_label(dc, g_fontSmall, colEmerald, 318, 124, 424, 140, "Connected", DT_LEFT | DT_SINGLELINE);
        draw_label(dc, g_fontBold, colWhite, 318, 142, 424, 164, devName, DT_LEFT | DT_SINGLELINE);
        draw_card(dc, g_btnDisconnect.left, g_btnDisconnect.top, g_btnDisconnect.right, g_btnDisconnect.bottom, 8, colCrimson, colCrimson);
        draw_label(dc, g_fontSmall, colWhite, g_btnDisconnect.left, g_btnDisconnect.top, g_btnDisconnect.right, g_btnDisconnect.bottom, "Disconnect", DT_CENTER | DT_VCENTER | DT_SINGLELINE);
    } else {
        draw_label(dc, g_fontSmall, colAmber, 318, 124, 424, 140, "Quick Steps", DT_LEFT | DT_SINGLELINE);
        draw_label(dc, g_fontSmall, colMuted, 318, 142, 424, 204, "Open NEXORA on phone & enter PIN once.", DT_LEFT | DT_WORDBREAK);
    }

    /* LEFT COLUMN BOTTOM: Test Your Buttons */
    draw_card(dc, 20, 238, 444, 540, 18, colCard, colBorder);
    draw_label(dc, g_fontBold, colCyan, 36, 250, 220, 274, "Test Your Buttons", DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_label(dc, g_fontSmall, colMuted, 210, 250, 428, 274, "Press any button on your phone", DT_RIGHT | DT_VCENTER | DT_SINGLELINE);

    /* Trigger Bars & Stick Radars */
    int l2Fill = (int)((s.lt * 80) / 255);
    int r2Fill = (int)((s.rt * 80) / 255);
    draw_card(dc, 46, 286, 76, 368, 8, colBg, colBorder);
    if (l2Fill > 2) draw_card(dc, 46, 368 - l2Fill, 76, 368, 8, colCyan, colCyan);
    draw_label(dc, g_fontSmall, colMuted, 42, 372, 80, 390, "L2", DT_CENTER | DT_SINGLELINE);

    draw_card(dc, 388, 286, 418, 368, 8, colBg, colBorder);
    if (r2Fill > 2) draw_card(dc, 388, 368 - r2Fill, 418, 368, 8, colViolet, colViolet);
    draw_label(dc, g_fontSmall, colMuted, 384, 372, 422, 390, "R2", DT_CENTER | DT_SINGLELINE);

    /* Left & Right Stick Radars */
    draw_card(dc, 114, 286, 196, 368, 82, colBg, colCyan);
    int lkx = 155 + (int)((s.lx * 28) / 32767);
    int lky = 327 - (int)((s.ly * 28) / 32767);
    draw_card(dc, lkx - 8, lky - 8, lkx + 8, lky + 8, 16, colCyan, colWhite);
    draw_label(dc, g_fontSmall, colMuted, 108, 372, 202, 390, "Left Stick", DT_CENTER | DT_SINGLELINE);

    draw_card(dc, 268, 286, 350, 368, 82, colBg, colViolet);
    int rkx = 309 + (int)((s.rx * 28) / 32767);
    int rky = 327 - (int)((s.ry * 28) / 32767);
    draw_card(dc, rkx - 8, rky - 8, rkx + 8, rky + 8, 16, colViolet, colWhite);
    draw_label(dc, g_fontSmall, colMuted, 262, 372, 356, 390, "Right Stick", DT_CENTER | DT_SINGLELINE);

    /* 15 Button Badges (3 rows x 5 cols) */
    static const char* B_NAMES[15] = {
        "A", "B", "X", "Y", "Home",
        "L1", "R1", "L3", "R3", "Start",
        "Select", "Up", "Down", "Left", "Right"
    };
    static const uint16_t B_MASKS[15] = {
        BTN_A, BTN_B, BTN_X, BTN_Y, BTN_HOME,
        BTN_L1, BTN_R1, BTN_L3, BTN_R3, BTN_START,
        BTN_SELECT, BTN_DPAD_UP, BTN_DPAD_DOWN, BTN_DPAD_LEFT, BTN_DPAD_RIGHT
    };
    for (int idx = 0; idx < 15; idx++) {
        int row = idx / 5;
        int col = idx % 5;
        int bx = 36 + col * 80;
        int by = 400 + row * 42;
        int on = (s.buttons & B_MASKS[idx]) != 0;
        draw_card(dc, bx, by, bx + 72, by + 34, 10, on ? colViolet : colElev, on ? colCyan : colBorder);
        draw_label(dc, g_fontSmall, on ? colWhite : colMuted, bx, by, bx + 72, by + 34, B_NAMES[idx], DT_CENTER | DT_VCENTER | DT_SINGLELINE);
    }

    /* RIGHT COLUMN: Game Control Mode & Windows Game Setup */
    draw_card(dc, 460, 74, 898, 244, 18, colCard, colBorder);
    draw_label(dc, g_fontBold, colCyan, 476, 92, 612, 120, "Game Control Mode", DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    draw_card(dc, g_btnModeCtrl.left, g_btnModeCtrl.top, g_btnModeCtrl.right, g_btnModeCtrl.bottom, 10, mode == 0 ? colViolet : colElev, mode == 0 ? colCyan : colBorder);
    draw_label(dc, g_fontSmall, colWhite, g_btnModeCtrl.left, g_btnModeCtrl.top, g_btnModeCtrl.right, g_btnModeCtrl.bottom, "Controller Mode", DT_CENTER | DT_VCENTER | DT_SINGLELINE);

    draw_card(dc, g_btnModeKey.left, g_btnModeKey.top, g_btnModeKey.right, g_btnModeKey.bottom, 10, mode == 1 ? colViolet : colElev, mode == 1 ? colCyan : colBorder);
    draw_label(dc, g_fontSmall, colWhite, g_btnModeKey.left, g_btnModeKey.top, g_btnModeKey.right, g_btnModeKey.bottom, "Keyboard & Mouse", DT_CENTER | DT_VCENTER | DT_SINGLELINE);

    if (mode == 0) {
        draw_label(dc, g_fontBody, colWhite, 476, 132, 882, 180,
            g_vigemActive
                ? "System-wide Xbox controller driver detected and active! Every game works automatically."
                : "Click 'Enable Controller for a Game' once and pick your game's .exe file so it recognizes your phone as a console controller.",
            DT_LEFT | DT_WORDBREAK);

        draw_card(dc, g_btnEnableGame.left, g_btnEnableGame.top, g_btnEnableGame.right, g_btnEnableGame.bottom, 10, colViolet, colCyan);
        draw_label(dc, g_fontBold, colWhite, g_btnEnableGame.left, g_btnEnableGame.top, g_btnEnableGame.right, g_btnEnableGame.bottom, "Enable Controller for a Game...", DT_CENTER | DT_VCENTER | DT_SINGLELINE);

        draw_card(dc, g_btnRemoveGame.left, g_btnRemoveGame.top, g_btnRemoveGame.right, g_btnRemoveGame.bottom, 10, colElev, colBorder);
        draw_label(dc, g_fontSmall, colMuted, g_btnRemoveGame.left, g_btnRemoveGame.top, g_btnRemoveGame.right, g_btnRemoveGame.bottom, "Turn Off for a Game...", DT_CENTER | DT_VCENTER | DT_SINGLELINE);
    } else {
        draw_label(dc, g_fontBody, colEmerald, 476, 136, 882, 162, "Keyboard & Mouse Mode is active!", DT_LEFT | DT_SINGLELINE);
        draw_label(dc, g_fontSmall, colMuted, 476, 164, 882, 224,
            "Works in any Windows game immediately: Left Stick presses W / A / S / D, Right Stick / Touch Screen moves the mouse camera, and buttons press Space, Shift, Click, or custom keys set on your phone.",
            DT_LEFT | DT_WORDBREAK);
    }

    /* RIGHT COLUMN BOTTOM: Quick Guide & Status */
    draw_card(dc, 460, 258, 898, 540, 18, colCard, colBorder);
    draw_label(dc, g_fontBold, colCyan, 476, 272, 882, 296, "How to Play on Windows", DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_label(dc, g_fontBody, colWhite, 476, 306, 882, 456,
        "1. Connect your Windows PC and Android phone to the same Wi-Fi (or your phone's Hotspot).\n\n"
        "2. Open NEXORA on your phone, enter the 6-digit PIN once, and tap this PC's name.\n\n"
        "3. For full console controller support, click 'Enable Controller for a Game...' above once and choose your game's .exe — or switch to 'Keyboard & Mouse' for older games.",
        DT_LEFT | DT_WORDBREAK);

    if (banner[0] != '\0') {
        draw_card(dc, 476, 468, 882, 524, 12, colElev, colEmerald);
        draw_label(dc, g_fontSmall, colCyan, 488, 474, 870, 518, banner, DT_LEFT | DT_WORDBREAK);
    } else if (connected && profName[0] != '\0') {
        char activeLine[128];
        activeLine[0] = '\0';
        nx_strcat(activeLine, 128, "Active Phone Layout: ");
        nx_strcat(activeLine, 128, profName);
        draw_card(dc, 476, 476, 882, 520, 12, colElev, colBorder);
        draw_label(dc, g_fontBold, colEmerald, 490, 476, 870, 520, activeLine, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    }

    BitBlt(targetDc, 0, 0, W, H, dc, 0, 0, 0x00CC0020U /* SRCCOPY */);
    SelectObject(dc, oldBmp);
    DeleteObject(bmp);
    DeleteDC(dc);
}

static LRESULT __stdcall companion_wndproc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    switch (msg) {
        case WM_CREATE:
            SetTimer(hwnd, 1, 33, 0); /* ~30 FPS smooth UI refresh */
            return 0;
        case WM_ERASEBKGND:
            return 1;
        case WM_TIMER:
            InvalidateRect(hwnd, 0, 0);
            return 0;
        case WM_LBUTTONDOWN: {
            int x = (int)(int16_t)(lp & 0xFFFF);
            int y = (int)(int16_t)((lp >> 16) & 0xFFFF);
            if (pt_in_rect(x, y, &g_btnNewPin)) {
                EnterCriticalSection(&g_lock);
                generate_new_pin();
                LeaveCriticalSection(&g_lock);
                InvalidateRect(hwnd, 0, 0);
            } else if (pt_in_rect(x, y, &g_btnDisconnect)) {
                disconnect_active_client();
                InvalidateRect(hwnd, 0, 0);
            } else if (pt_in_rect(x, y, &g_btnModeCtrl)) {
                release_all_win_inputs();
                EnterCriticalSection(&g_lock);
                g_inputMode = 0;
                SOCKET tcp = g_activeTcpSock;
                LeaveCriticalSection(&g_lock);
                if (tcp != INVALID_SOCKET) {
                    const char* m = "{\"type\":\"MODE_UPDATE\",\"inputMode\":\"XInput\"}\n";
                    send(tcp, m, nx_strlen(m), 0);
                }
                InvalidateRect(hwnd, 0, 0);
            } else if (pt_in_rect(x, y, &g_btnModeKey)) {
                write_shared_xinput(0, 0);
                EnterCriticalSection(&g_lock);
                g_inputMode = 1;
                SOCKET tcp = g_activeTcpSock;
                LeaveCriticalSection(&g_lock);
                if (tcp != INVALID_SOCKET) {
                    const char* m = "{\"type\":\"MODE_UPDATE\",\"inputMode\":\"KeyboardMouse\"}\n";
                    send(tcp, m, nx_strlen(m), 0);
                }
                InvalidateRect(hwnd, 0, 0);
            } else if (g_inputMode == 0 && pt_in_rect(x, y, &g_btnEnableGame)) {
                install_or_remove_game_bridge(hwnd, 1);
                InvalidateRect(hwnd, 0, 0);
            } else if (g_inputMode == 0 && pt_in_rect(x, y, &g_btnRemoveGame)) {
                install_or_remove_game_bridge(hwnd, 0);
                InvalidateRect(hwnd, 0, 0);
            }
            return 0;
        }
        case WM_PAINT: {
            PAINTSTRUCT ps;
            HDC hdc = BeginPaint(hwnd, &ps);
            paint_companion_ui(hwnd, hdc);
            EndPaint(hwnd, &ps);
            return 0;
        }
        case WM_CLOSE:
        case WM_DESTROY:
            g_isRunning = 0;
            disconnect_active_client();
            PostQuitMessage(0);
            return 0;
    }
    return DefWindowProcA(hwnd, msg, wp, lp);
}

/* ============================================================================
 * CLI Parsing & Entry Point
 * ============================================================================ */
static uint32_t parse_u32(const char* s) {
    uint32_t v = 0;
    int i = 0;
    while (s[i] >= '0' && s[i] <= '9') {
        v = v * 10U + (uint32_t)(s[i] - '0');
        i++;
    }
    return v;
}

static void parse_cli_args(void) {
    const char* cmd = GetCommandLineA();
    if (!cmd) return;
    /* Look for: --headless <discPort> <ctrlPort> <udpPort> <pin> */
    for (int i = 0; cmd[i] != '\0'; i++) {
        if (nx_starts_with(cmd + i, "--headless")) {
            g_headlessMode = 1;
            int p = i + 10;
            while (cmd[p] == ' ') p++;
            if (cmd[p] >= '0' && cmd[p] <= '9') {
                g_discPort = (uint16_t)parse_u32(cmd + p);
                while (cmd[p] >= '0' && cmd[p] <= '9') p++;
                while (cmd[p] == ' ') p++;
                if (cmd[p] >= '0' && cmd[p] <= '9') {
                    g_ctrlPort = (uint16_t)parse_u32(cmd + p);
                    while (cmd[p] >= '0' && cmd[p] <= '9') p++;
                    while (cmd[p] == ' ') p++;
                    if (cmd[p] >= '0' && cmd[p] <= '9') {
                        g_udpPort = (uint16_t)parse_u32(cmd + p);
                        while (cmd[p] >= '0' && cmd[p] <= '9') p++;
                        while (cmd[p] == ' ') p++;
                        if (cmd[p] >= '0' && cmd[p] <= '9') {
                            int w = 0;
                            while (cmd[p] >= '0' && cmd[p] <= '9' && w < 6) {
                                g_pairingPin[w++] = cmd[p++];
                            }
                            g_pairingPin[w] = '\0';
                        }
                    }
                }
            }
            return;
        }
    }
}

void __stdcall NexoraWinMain(void) {
    InitializeCriticalSection(&g_lock);

    uint8_t wsaBuf[512];
    WSAStartup(0x0202, wsaBuf);

    /* Resolve %LOCALAPPDATA%\NEXORA and executable folder */
    DWORD n = GetEnvironmentVariableA("LOCALAPPDATA", g_storageDir, 440);
    if (n == 0 || n >= 440) GetEnvironmentVariableA("TEMP", g_storageDir, 440);
    if (g_storageDir[0] == '\0') nx_strcpy(g_storageDir, 520, "C:");
    nx_strcat(g_storageDir, 520, "\\NEXORA");
    CreateDirectoryA(g_storageDir, 0);

    nx_strcpy(g_statePath, 520, g_storageDir);  nx_strcat(g_statePath, 520, "\\xinput_state.bin");
    nx_strcpy(g_rumblePath, 520, g_storageDir); nx_strcat(g_rumblePath, 520, "\\xinput_rumble.bin");
    nx_strcpy(g_trustPath, 520, g_storageDir);  nx_strcat(g_trustPath, 520, "\\trusted_devices.json");

    char modulePath[520];
    memset(modulePath, 0, sizeof(modulePath));
    GetModuleFileNameA(0, modulePath, 512);
    nx_strcpy(g_exeDir, 520, modulePath);
    int lastSlash = -1;
    for (int i = 0; g_exeDir[i] != '\0'; i++) {
        if (g_exeDir[i] == '\\' || g_exeDir[i] == '/') lastSlash = i;
    }
    if (lastSlash >= 0) g_exeDir[lastSlash] = '\0';

    DWORD nameCap = 60;
    if (!GetComputerNameA(g_hostName, &nameCap) || g_hostName[0] == '\0') {
        nx_strcpy(g_hostName, sizeof(g_hostName), "Windows PC");
    }
    detect_primary_lan_ip(g_localIp);
    load_trusted_devices();
    generate_new_pin();
    parse_cli_args();

    try_init_vigem();
    start_companion_sockets();

    if (g_headlessMode) {
        while (g_isRunning) {
            Sleep(50);
        }
        disconnect_active_client();
        ExitProcess(0);
    }

    g_fontTitle = CreateFontA(-24, 0, 0, 0, FW_BLACK, 0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, "Segoe UI");
    g_fontPin   = CreateFontA(-32, 0, 0, 0, FW_BLACK, 0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, "Consolas");
    g_fontBold  = CreateFontA(-15, 0, 0, 0, FW_BOLD,  0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, "Segoe UI");
    g_fontBody  = CreateFontA(-14, 0, 0, 0, FW_MEDIUM,0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, "Segoe UI");
    g_fontSmall = CreateFontA(-13, 0, 0, 0, FW_BOLD,  0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, "Segoe UI");

    HINSTANCE hInst = (HINSTANCE)GetModuleHandleA(0);
    WNDCLASSEXA wc;
    memset(&wc, 0, sizeof(wc));
    wc.cbSize = sizeof(WNDCLASSEXA);
    wc.lpfnWndProc = companion_wndproc;
    wc.hInstance = hInst;
    wc.hCursor = LoadCursorA(0, IDC_ARROW);
    wc.lpszClassName = "NexoraWindowsCompanionWnd";
    RegisterClassExA(&wc);

    HWND hwnd = CreateWindowExA(
        0,
        "NexoraWindowsCompanionWnd",
        "NEXORA Companion",
        WS_OVERLAPPED | WS_CAPTION | WS_SYSMENU | WS_MINIMIZEBOX | WS_VISIBLE,
        CW_USEDEFAULT, CW_USEDEFAULT,
        936, 598,
        0, 0, hInst, 0
    );

    MSG msg;
    while (GetMessageA(&msg, 0, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageA(&msg);
    }
    (void)hwnd;
    ExitProcess(0);
}
