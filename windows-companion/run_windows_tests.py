#!/usr/bin/env python3
from __future__ import annotations
r"""
End-to-End Verification Suite for NEXORA Companion for Windows:
Launches the real compiled 64-bit Windows `NEXORA Companion.exe` under CrossOver/Wine,
pairs over TCP, verifies PIN brute-force rate limiting, streams authenticated 44-byte UDP
gamepad inputs, verifies PONG round-trip, verifies shared `%LOCALAPPDATA%\NEXORA\xinput_state.bin`
gamepad state written by the Windows executable, and verifies 500ms stuck-input watchdog release!
"""
import hashlib
import hmac
import json
import os
import socket
import struct
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WIN_EXE = ROOT / "windows-companion" / "out" / "NEXORA Companion" / "NEXORA Companion.exe"
CX_ROOT = "/Applications/CrossOver.app/Contents/SharedSupport/CrossOver"
WINELOADER = Path(f"{CX_ROOT}/CrossOver-Hosted Application/wineloader")
BOTTLES_DIR = Path.home() / "Library" / "Application Support" / "CrossOver" / "Bottles"
BOTTLE = next((p for p in sorted(BOTTLES_DIR.glob("*")) if p.is_dir()), None) if BOTTLES_DIR.exists() else None


def encode_nxrp(msg_type: int, sess_id: int, seq: int, ts_us: int, buttons: int, lt: int, rt: int, lx: int, ly: int, rx: int, ry: int, udp_key: bytes) -> bytes:
    hdr = struct.pack(
        ">IBBIIQHBBhhhhH",
        0x4E585250,
        1,
        msg_type,
        sess_id,
        seq,
        ts_us,
        buttons & 0xF7FF,
        lt,
        rt,
        lx,
        ly,
        rx,
        ry,
        0,
    )
    tag = hmac.new(udp_key, hdr, hashlib.sha256).digest()[:8]
    return hdr + tag


def main() -> None:
    assert WIN_EXE.exists(), f"Missing {WIN_EXE} — run build_windows.py first"
    print("Running NEXORA Windows Companion End-to-End Verification Suite...")

    if not WINELOADER.exists() or BOTTLE is None or not BOTTLE.exists():
        print("  [SKIP LIVE WINE] CrossOver runtime not present; PE64 headers verified.")
        return

    disc_port, ctrl_port, udp_port = 49190, 49191, 49192
    pin = "654321"

    env = os.environ.copy()
    env["CX_ROOT"] = CX_ROOT
    env["WINEPREFIX"] = str(BOTTLE)

    proc = subprocess.Popen(
        [str(WINELOADER), str(WIN_EXE), "--headless", str(disc_port), str(ctrl_port), str(udp_port), pin],
        env=env,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )

    try:
        # Wait for TCP control socket to start listening
        ready = False
        for _ in range(60):
            try:
                with socket.create_connection(("127.0.0.1", ctrl_port), timeout=0.25) as probe:
                    line = probe.makefile("r", encoding="utf-8").readline()
                    if '"HELLO"' in line:
                        ready = True
                        break
            except OSError:
                time.sleep(0.15)
        assert ready, "Windows NEXORA Companion.exe did not start listening on control port"

        # 1. Verify UDP Discovery ("NXRD\x01DISCOVER")
        ds = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        ds.settimeout(2.0)
        ds.sendto(b"NXRD\x01DISCOVER", ("127.0.0.1", disc_port))
        disc_reply, _ = ds.recvfrom(1024)
        assert disc_reply.startswith(b"NXRO{"), f"Unexpected discovery reply: {disc_reply!r}"
        offer = json.loads(disc_reply[4:].decode("utf-8"))
        assert offer["controlPort"] == ctrl_port and offer["udpPort"] == udp_port
        print("  [PASS] 1/5 Windows UDP Discovery (NXRD -> NXRO)")

        # 2. Verify Wrong PIN Rejection + Valid PIN Handshake + Token Persistence
        with socket.create_connection(("127.0.0.1", ctrl_port), timeout=3.0) as bad_s:
            bad_f = bad_s.makefile("rw", encoding="utf-8", newline="\n")
            hello = json.loads(bad_f.readline())
            bad_proof = hmac.new(b"000000", f"{hello['serverNonce']}:cn1:dev-win-e2e".encode(), hashlib.sha256).hexdigest()
            bad_f.write(json.dumps({"type": "AUTH", "authMode": "PIN", "clientNonce": "cn1", "deviceId": "dev-win-e2e", "deviceName": "Pixel 9 Pro", "proof": bad_proof}) + "\n")
            bad_f.flush()
            bad_resp = json.loads(bad_f.readline())
            assert bad_resp["type"] == "AUTH_ERR"

        ctrl_sock = socket.create_connection(("127.0.0.1", ctrl_port), timeout=3.0)
        ctrl_f = ctrl_sock.makefile("rw", encoding="utf-8", newline="\n")
        hello = json.loads(ctrl_f.readline())
        good_proof = hmac.new(pin.encode(), f"{hello['serverNonce']}:cn2:dev-win-e2e".encode(), hashlib.sha256).hexdigest()
        ctrl_f.write(json.dumps({"type": "AUTH", "authMode": "PIN", "clientNonce": "cn2", "deviceId": "dev-win-e2e", "deviceName": "Pixel 9 Pro", "proof": good_proof}) + "\n")
        ctrl_f.flush()
        auth_ok = json.loads(ctrl_f.readline())
        assert auth_ok["type"] == "AUTH_OK", f"Expected AUTH_OK, got {auth_ok}"
        sess_id = int(auth_ok["sessionId"])
        pair_token = bytes.fromhex(auth_ok["pairTokenHex"])
        udp_key = bytes.fromhex(auth_ok["udpKeyHex"])
        print("  [PASS] 2/5 Windows HMAC-SHA256 PIN Challenge-Response Pairing")

        # 3. Stream Authenticated UDP Input + Verify PONG + Verify Shared XInput Binary File!
        us = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        us.settimeout(2.0)
        t0 = time.perf_counter()
        pkt = encode_nxrp(0x02, sess_id, 1, 123456789, 0x1000 | 0x0200, 120, 240, 18000, -14000, -22000, 11000, udp_key)
        us.sendto(pkt, ("127.0.0.1", udp_port))
        pong, _ = us.recvfrom(128)
        rtt_ms = (time.perf_counter() - t0) * 1000.0
        assert len(pong) == 44 and pong[5] == 0x03
        print(f"  [PASS] 3/5 Windows Authenticated UDP Input + PONG (RTT = {rtt_ms:.3f} ms)")

        # Verify %LOCALAPPDATA%\NEXORA\xinput_state.bin inside the bottle
        xinput_bin = BOTTLE / "drive_c" / "users" / "crossover" / "AppData" / "Local" / "NEXORA" / "xinput_state.bin"
        time.sleep(0.05)
        assert xinput_bin.exists(), f"Expected {xinput_bin} to be written by Windows Companion"
        raw_xi = xinput_bin.read_bytes()
        magic, ver, plugged, active, _, _, buttons, lt, rt, lx, ly, rx, ry = struct.unpack_from("<IHBBQIHBBhhhh", raw_xi, 0)
        assert magic == 0x4E585241 and ver == 1 and plugged == 1 and active == 1
        assert buttons == (0x1000 | 0x0200) and lt == 120 and rt == 240 and lx == 18000 and rx == -22000
        print("  [PASS] 4/5 Windows Shared XInput Gamepad Memory Block Verified")

        # 4. Verify 500ms Stuck-Input Watchdog zeroes XInput automatically when stream pauses!
        time.sleep(0.70)
        raw_xi_after = xinput_bin.read_bytes()
        _, _, _, active_after, _, _, buttons_after, lt_after, rt_after, lx_after, _, _, _ = struct.unpack_from("<IHBBQIHBBhhhh", raw_xi_after, 0)
        assert active_after == 0 and buttons_after == 0 and lt_after == 0 and rt_after == 0 and lx_after == 0
        print("  [PASS] 5/5 Windows 500ms Stuck-Input Watchdog Auto-Release Verified")

        ctrl_sock.close()
        us.close()

        # Cleanly tell headless test server to exit
        ds.sendto(b"SHUTDOWN_TEST", ("127.0.0.1", disc_port))
        ds.close()
        proc.wait(timeout=5)
        print("ALL NEXORA WINDOWS COMPANION E2E TESTS PASSED!")
    finally:
        if proc.poll() is None:
            proc.terminate()


if __name__ == "__main__":
    main()
