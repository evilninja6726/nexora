#!/usr/bin/env python3
from __future__ import annotations
"""
Cross-compiles NEXORA Companion for Windows (64-bit native Win32 GUI .exe + 64-bit XInput bridge DLLs)
and packages dist/NEXORA-Companion-Windows-v1.6.0.zip with zero external runtime dependencies.
"""
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WIN_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "crossover-xinput-bridge"))
from pe_link import build_pe64  # noqa: E402


def compile_coff(src: Path, obj: Path) -> bytes:
    subprocess.run(
        [
            "clang",
            "--target=x86_64-pc-windows-msvc",
            "-c",
            "-O2",
            "-fno-builtin",
            "-fno-asynchronous-unwind-tables",
            "-fno-stack-protector",
            "-mno-stack-arg-probe",
            str(src),
            "-o",
            str(obj),
        ],
        check=True,
    )
    return obj.read_bytes()


def main() -> None:
    build_dir = WIN_DIR / ".build"
    pkg_dir = WIN_DIR / "out" / "NEXORA Companion"
    bridge_dir = pkg_dir / "xinput-bridge"
    dist_dir = ROOT / "dist"

    if pkg_dir.exists():
        shutil.rmtree(pkg_dir)
    build_dir.mkdir(parents=True, exist_ok=True)
    bridge_dir.mkdir(parents=True, exist_ok=True)
    dist_dir.mkdir(parents=True, exist_ok=True)

    # 1. Build 64-bit Windows XInput Bridge DLLs (%LOCALAPPDATA%\NEXORA\xinput_state.bin)
    print("[1/3] Compiling 64-bit Windows XInput Gamepad Bridge DLLs...")
    xinput_coff = compile_coff(WIN_DIR / "nexora_xinput_win.c", build_dir / "nexora_xinput_win.obj")
    xinput_imports = {
        "KERNEL32.dll": [
            "CreateFileA",
            "ReadFile",
            "WriteFile",
            "SetFilePointer",
            "CloseHandle",
            "GetSystemTimeAsFileTime",
            "GetEnvironmentVariableA",
        ]
    }
    dll_variants = [
        (
            "xinput1_3.dll",
            [
                ("XInputGetState", 2, "NexoraXInputGetState"),
                ("XInputSetState", 3, "NexoraXInputSetState"),
                ("XInputGetCapabilities", 4, "NexoraXInputGetCapabilities"),
                ("XInputEnable", 5, "NexoraXInputEnable"),
                ("XInputGetDSoundAudioDeviceGuids", 6, "NexoraXInputGetDSoundAudioDeviceGuids"),
                ("XInputGetBatteryInformation", 7, "NexoraXInputGetBatteryInformation"),
                ("XInputGetKeystroke", 8, "NexoraXInputGetKeystroke"),
                (None, 100, "NexoraXInputGetStateEx"),
            ],
        ),
        (
            "xinput1_4.dll",
            [
                ("XInputGetState", 2, "NexoraXInputGetState"),
                ("XInputSetState", 3, "NexoraXInputSetState"),
                ("XInputGetCapabilities", 4, "NexoraXInputGetCapabilities"),
                ("XInputEnable", 5, "NexoraXInputEnable"),
                ("XInputGetBatteryInformation", 7, "NexoraXInputGetBatteryInformation"),
                ("XInputGetKeystroke", 8, "NexoraXInputGetKeystroke"),
                (None, 100, "NexoraXInputGetStateEx"),
            ],
        ),
        (
            "xinput9_1_0.dll",
            [
                ("XInputGetState", 1, "NexoraXInputGetState"),
                ("XInputSetState", 2, "NexoraXInputSetState"),
                ("XInputGetCapabilities", 3, "NexoraXInputGetCapabilities"),
                ("XInputGetDSoundAudioDeviceGuids", 4, "NexoraXInputGetDSoundAudioDeviceGuids"),
            ],
        ),
    ]
    for dll_name, exports in dll_variants:
        out_dll = bridge_dir / dll_name
        build_pe64(
            xinput_coff,
            out_dll,
            is_dll=True,
            entry_symbol="DllMain",
            imports=xinput_imports,
            exports=exports,
            dll_name=dll_name,
        )
        print(f"  Built {out_dll.name} ({out_dll.stat().st_size} bytes)")

    # 2. Build 64-bit Windows Native GUI NEXORA Companion.exe
    print("[2/3] Compiling 64-bit Windows Native GUI NEXORA Companion.exe...")
    comp_coff = compile_coff(WIN_DIR / "nexora_companion_win.c", build_dir / "nexora_companion_win.obj")
    comp_imports = {
        "KERNEL32.dll": [
            "ExitProcess",
            "GetModuleHandleA",
            "GetModuleFileNameA",
            "GetCommandLineA",
            "GetEnvironmentVariableA",
            "CreateDirectoryA",
            "CreateFileA",
            "ReadFile",
            "WriteFile",
            "SetFilePointer",
            "CloseHandle",
            "CopyFileA",
            "MoveFileExA",
            "DeleteFileA",
            "GetFileAttributesA",
            "GetSystemTimeAsFileTime",
            "GetTickCount64",
            "Sleep",
            "CreateThread",
            "InitializeCriticalSection",
            "EnterCriticalSection",
            "LeaveCriticalSection",
            "GetComputerNameA",
            "LoadLibraryA",
            "GetProcAddress",
        ],
        "BCRYPT.dll": [
            "BCryptGenRandom",
        ],
        "WS2_32.dll": [
            "WSAStartup",
            "socket",
            "bind",
            "listen",
            "accept",
            "connect",
            "getsockname",
            "setsockopt",
            "ioctlsocket",
            "recv",
            "send",
            "recvfrom",
            "sendto",
            "shutdown",
            "closesocket",
        ],
        "USER32.dll": [
            "RegisterClassExA",
            "CreateWindowExA",
            "DefWindowProcA",
            "GetMessageA",
            "TranslateMessage",
            "DispatchMessageA",
            "PostQuitMessage",
            "LoadCursorA",
            "BeginPaint",
            "EndPaint",
            "GetClientRect",
            "InvalidateRect",
            "SetTimer",
            "DrawTextA",
            "FillRect",
            "SendInput",
            "MapVirtualKeyA",
            "MessageBoxA",
        ],
        "GDI32.dll": [
            "CreateCompatibleDC",
            "CreateCompatibleBitmap",
            "BitBlt",
            "DeleteDC",
            "SelectObject",
            "DeleteObject",
            "GetStockObject",
            "CreateSolidBrush",
            "CreatePen",
            "CreateFontA",
            "SetBkMode",
            "SetTextColor",
            "RoundRect",
            "Ellipse",
        ],
        "COMDLG32.dll": [
            "GetOpenFileNameA",
        ],
    }

    exe_path = pkg_dir / "NEXORA Companion.exe"
    build_pe64(
        comp_coff,
        exe_path,
        is_dll=False,
        entry_symbol="NexoraWinMain",
        imports=comp_imports,
        subsystem=2,  # IMAGE_SUBSYSTEM_WINDOWS_GUI (no black console box!)
    )
    print(f"  Built {exe_path.name} ({exe_path.stat().st_size} bytes)")

    guide_txt = (
        "NEXORA Companion for Windows (v1.6.0)\r\n"
        "=====================================\r\n\r\n"
        "1. Keep this 'NEXORA Companion' folder extracted together (do not delete the 'xinput-bridge' folder).\r\n"
        "2. Double-click 'NEXORA Companion.exe'.\r\n"
        "   - If Windows Firewall asks for network access, tick Private Networks and click Allow.\r\n"
        "3. Open NEXORA on your Android phone on the same Wi-Fi, enter the 6-digit PIN once, and tap your PC.\r\n"
        "4. Click 'Enable Controller for a Game...' once and pick your game's .exe file — or click 'Keyboard & Mouse' for older games!\r\n"
    )
    (pkg_dir / "HOW TO PLAY ON WINDOWS.txt").write_bytes(guide_txt.encode("utf-8"))

    # 3. Package dist/NEXORA-Companion-Windows-v1.6.0.zip
    print("[3/3] Packaging dist/NEXORA-Companion-Windows-v1.6.0.zip...")
    zip_path = dist_dir / "NEXORA-Companion-Windows-v1.6.0.zip"
    if zip_path.exists():
        zip_path.unlink()
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        for f in sorted(pkg_dir.rglob("*")):
            if f.is_file():
                zf.write(f, f.relative_to(WIN_DIR / "out").as_posix())
    print(f"Packaged: {zip_path} ({zip_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
