#!/usr/bin/env python3
from __future__ import annotations
"""Builds 64-bit PE32+ XInput bridge DLLs (xinput1_3.dll, xinput1_4.dll, xinput9_1_0.dll) and verification harness."""
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SCRATCH_LINKER = Path("/Users/rajat/.gemini/antigravity/brain/47e562e3-3cc9-4e43-a3bd-a0db566100ca/scratch/pe_link.py")


def ensure_local_linker() -> Path:
    local = ROOT / "pe_link.py"
    if not local.exists() and SCRATCH_LINKER.exists():
        local.write_text(SCRATCH_LINKER.read_text(encoding="utf-8"), encoding="utf-8")
    return local


def main() -> None:
    ensure_local_linker()
    sys.path.insert(0, str(ROOT))
    from pe_link import build_pe64

    out_dir = ROOT / "out"
    out_dir.mkdir(parents=True, exist_ok=True)
    obj_path = out_dir / "nexora_xinput.obj"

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
            str(ROOT / "nexora_xinput.c"),
            "-o",
            str(obj_path),
        ],
        check=True,
    )

    coff_bytes = obj_path.read_bytes()
    kernel_imports = {
        "KERNEL32.dll": [
            "CreateFileA",
            "ReadFile",
            "WriteFile",
            "SetFilePointer",
            "CloseHandle",
            "GetSystemTimeAsFileTime",
        ],
        "USER32.dll": [
            "SendInput",
            "MapVirtualKeyA",
        ],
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
        out_dll = out_dir / dll_name
        build_pe64(
            coff_bytes,
            out_dll,
            is_dll=True,
            entry_symbol="DllMain",
            imports=kernel_imports,
            exports=exports,
            dll_name=dll_name,
        )
        print(f"Built {out_dll} ({out_dll.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
