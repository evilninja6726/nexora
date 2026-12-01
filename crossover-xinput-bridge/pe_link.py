#!/usr/bin/env python3
from __future__ import annotations
"""
Minimal, deterministic COFF (x86_64-pc-windows-msvc) -> PE32+ (.dll / .exe) linker
for freestanding C modules compiled with `clang --target=x86_64-pc-windows-msvc -c -O2 -fno-asynchronous-unwind-tables -mno-stack-arg-probe`.
Supports:
- IMAGE_REL_AMD64_REL32 (4), REL32_1..5 (5..9), ADDR64 (1), ADDR32NB (3)
- KERNEL32.dll (and arbitrary DLL) imports via __imp_<sym> or direct <sym> thunks
- Named + explicit-ordinal exports (e.g. XInputGetStateEx @100)
- Base relocations (.reloc) for ASLR / DLL rebasing in Wine/Windows
"""
import struct
import sys
from pathlib import Path

IMAGE_FILE_MACHINE_AMD64 = 0x8664
IMAGE_REL_AMD64_ADDR64 = 0x0001
IMAGE_REL_AMD64_ADDR32NB = 0x0003
IMAGE_REL_AMD64_REL32 = 0x0004
IMAGE_REL_AMD64_REL32_1 = 0x0005
IMAGE_REL_AMD64_REL32_2 = 0x0006
IMAGE_REL_AMD64_REL32_3 = 0x0007
IMAGE_REL_AMD64_REL32_4 = 0x0008
IMAGE_REL_AMD64_REL32_5 = 0x0009


def align_up(val: int, align: int) -> int:
    return (val + align - 1) & ~(align - 1)


def parse_coff(data: bytes):
    machine, num_sections, _, sym_ptr, num_syms, opt_hdr_sz, _ = struct.unpack_from("<HHIIIHH", data, 0)
    assert machine == IMAGE_FILE_MACHINE_AMD64, f"Expected AMD64 COFF, got {hex(machine)}"

    strtab_off = sym_ptr + num_syms * 18
    strtab_sz = struct.unpack_from("<I", data, strtab_off)[0] if strtab_off + 4 <= len(data) else 4

    def get_name(raw8: bytes) -> str:
        if raw8[:4] == b"\x00\x00\x00\x00":
            off = struct.unpack_from("<I", raw8, 4)[0]
            end = data.index(b"\x00", strtab_off + off)
            return data[strtab_off + off : end].decode("ascii")
        return raw8.rstrip(b"\x00").decode("ascii")

    def get_sec_name(raw8: bytes) -> str:
        s = raw8.rstrip(b"\x00").decode("ascii")
        if s.startswith("/"):
            off = int(s[1:])
            end = data.index(b"\x00", strtab_off + off)
            return data[strtab_off + off : end].decode("ascii")
        return s

    sections = []
    sec_hdr_off = 20 + opt_hdr_sz
    for i in range(num_sections):
        off = sec_hdr_off + i * 40
        raw_name, vsize, vaddr, raw_sz, raw_ptr, rel_ptr, _, num_rels, _, chars = struct.unpack_from(
            "<8sIIIIIIHHI", data, off
        )
        name = get_sec_name(raw_name)
        is_bss = (chars & 0x80) != 0 and raw_ptr == 0
        content = bytearray(raw_sz) if is_bss else bytearray(data[raw_ptr : raw_ptr + raw_sz])
        rels = []
        for r in range(num_rels):
            r_vaddr, r_sym, r_type = struct.unpack_from("<IIH", data, rel_ptr + r * 10)
            rels.append((r_vaddr, r_sym, r_type))
        sections.append(
            {
                "name": name,
                "content": content,
                "rels": rels,
                "chars": chars,
                "is_bss": is_bss,
            }
        )

    symbols = []
    idx = 0
    while idx < num_syms:
        off = sym_ptr + idx * 18
        raw_name, value, sec_num, sym_type, storage_cls, num_aux = struct.unpack_from("<8sIhHBB", data, off)
        sec_signed = struct.unpack("<h", struct.pack("<h", sec_num))[0]
        symbols.append(
            {
                "name": get_name(raw_name),
                "value": value,
                "sec": sec_signed,
                "type": sym_type,
                "cls": storage_cls,
            }
        )
        for _ in range(num_aux):
            idx += 1
            symbols.append(None)
        idx += 1

    return sections, symbols


def build_pe64(
    coff_bytes: bytes,
    out_path: Path,
    *,
    is_dll: bool,
    entry_symbol: str,
    imports: dict[str, list[str]],
    exports: list[tuple[str | None, int, str]] | None = None,
    dll_name: str = "xinput1_3.dll",
    subsystem: int = 3,
):
    sections, symbols = parse_coff(coff_bytes)
    image_base = 0x180000000 if is_dll else 0x140000000
    sec_align = 0x1000
    file_align = 0x200

    # Group relevant COFF sections into .text, .rdata, .data
    text_buf = bytearray()
    rdata_buf = bytearray()
    data_buf = bytearray()
    sec_Placement = {}  # coff_sec_idx (1-based) -> (bucket_name, offset_in_bucket)

    for i, sec in enumerate(sections):
        sname = sec["name"]
        if sname.startswith(".debug") or sname.startswith(".pdata") or sname.startswith(".xdata") or sname == ".drectve":
            continue
        chars = sec["chars"]
        if chars & 0x20000000:  #MEM_EXECUTE
            text_buf.extend(b"\x00" * (align_up(len(text_buf), 16) - len(text_buf)))
            off = len(text_buf)
            text_buf.extend(sec["content"])
            sec_Placement[i + 1] = ("text", off)
        elif chars & 0x80000000:  # MEM_WRITE
            data_buf.extend(b"\x00" * (align_up(len(data_buf), 16) - len(data_buf)))
            off = len(data_buf)
            data_buf.extend(sec["content"])
            sec_Placement[i + 1] = ("data", off)
        else:
            rdata_buf.extend(b"\x00" * (align_up(len(rdata_buf), 16) - len(rdata_buf)))
            off = len(rdata_buf)
            rdata_buf.extend(sec["content"])
            sec_Placement[i + 1] = ("rdata", off)

    # Allocate any COFF COMMON symbols (sec == 0, value > 0) in data_buf
    common_sym_offsets = {}
    for idx_sym, sym in enumerate(symbols):
        if sym and sym["sec"] == 0 and sym["value"] > 0 and sym["name"] not in {s for syms in imports.values() for s in syms}:
            data_buf.extend(b"\x00" * (align_up(len(data_buf), 16) - len(data_buf)))
            common_sym_offsets[idx_sym] = len(data_buf)
            data_buf.extend(b"\x00" * sym["value"])

    # Check if any direct imported calls need jump thunks in .text (FF 25 rel32 -> __imp_sym)
    all_import_syms = {sym: dll for dll, syms in imports.items() for sym in syms}
    thunk_offsets_in_text = {}
    for sym in symbols:
        if sym and sym["sec"] == 0 and sym["name"] in all_import_syms:
            text_buf.extend(b"\x00" * (align_up(len(text_buf), 8) - len(text_buf)))
            thunk_offsets_in_text[sym["name"]] = len(text_buf)
            text_buf.extend(b"\xff\x25\x00\x00\x00\x00\x90\x90")

    # Assign RVAs for .text, .rdata, .data, .idata, (.edata), .reloc
    cur_rva = sec_align
    text_rva = cur_rva
    cur_rva += align_up(max(len(text_buf), 1), sec_align)

    rdata_rva = cur_rva
    if len(rdata_buf) == 0:
        rdata_buf.extend(b"\x00" * 16)
    cur_rva += align_up(len(rdata_buf), sec_align)

    data_rva = cur_rva
    if len(data_buf) == 0:
        data_buf.extend(b"\x00" * 16)
    cur_rva += align_up(len(data_buf), sec_align)

    # Build .idata
    idata_rva = cur_rva
    idata_buf = bytearray()
    num_dlls = len(imports)
    # Import Directory Table: (num_dlls + 1) * 20 bytes
    idt_size = (num_dlls + 1) * 20
    idata_buf.extend(b"\x00" * idt_size)

    ilt_offsets = {}
    iat_offsets = {}
    imp_sym_rva = {}

    dll_list = list(imports.items())
    for dll, syms in dll_list:
        idata_buf.extend(b"\x00" * (align_up(len(idata_buf), 8) - len(idata_buf)))
        ilt_offsets[dll] = len(idata_buf)
        idata_buf.extend(b"\x00" * ((len(syms) + 1) * 8))

    iat_start_off = len(idata_buf)
    for dll, syms in dll_list:
        idata_buf.extend(b"\x00" * (align_up(len(idata_buf), 8) - len(idata_buf)))
        iat_offsets[dll] = len(idata_buf)
        for s in syms:
            imp_sym_rva[s] = idata_rva + len(idata_buf)
            idata_buf.extend(b"\x00" * 8)
        idata_buf.extend(b"\x00" * 8)
    iat_total_size = len(idata_buf) - iat_start_off

    for idx_dll, (dll, syms) in enumerate(dll_list):
        for s_idx, s in enumerate(syms):
            if len(idata_buf) % 2:
                idata_buf.append(0)
            hn_rva = idata_rva + len(idata_buf)
            idata_buf.extend(struct.pack("<H", 0) + s.encode("ascii") + b"\x00")
            struct.pack_into("<Q", idata_buf, ilt_offsets[dll] + s_idx * 8, hn_rva)
            struct.pack_into("<Q", idata_buf, iat_offsets[dll] + s_idx * 8, hn_rva)
        dll_name_rva = idata_rva + len(idata_buf)
        idata_buf.extend(dll.encode("ascii") + b"\x00")
        struct.pack_into(
            "<IIIII",
            idata_buf,
            idx_dll * 20,
            idata_rva + ilt_offsets[dll],
            0,
            0,
            dll_name_rva,
            idata_rva + iat_offsets[dll],
        )

    cur_rva += align_up(len(idata_buf), sec_align)

    def bucket_rva(bname: str) -> int:
        return {"text": text_rva, "rdata": rdata_rva, "data": data_rva}[bname]

    def bucket_buf(bname: str) -> bytearray:
        return {"text": text_buf, "rdata": rdata_buf, "data": data_buf}[bname]

    def resolve_sym_rva(sym_name: str) -> int:
        if sym_name.startswith("__imp_"):
            base = sym_name[6:]
            if base in imp_sym_rva:
                return imp_sym_rva[base]
        if sym_name in thunk_offsets_in_text:
            return text_rva + thunk_offsets_in_text[sym_name]
        for s in symbols:
            if s and s["name"] == sym_name and s["sec"] > 0:
                bname, boff = sec_Placement[s["sec"]]
                return bucket_rva(bname) + boff + s["value"]
        raise KeyError(f"Unresolved symbol: {sym_name}")

    # Patch jump thunks in .text
    for sname, toff in thunk_offsets_in_text.items():
        target_rva = imp_sym_rva[sname]
        next_rip_rva = text_rva + toff + 6
        struct.pack_into("<i", text_buf, toff + 2, target_rva - next_rip_rva)

    # Apply COFF relocations & collect 64-bit base relocations
    abs64_reloc_rvas = []
    for i, sec in enumerate(sections):
        if (i + 1) not in sec_Placement:
            continue
        bname, boff = sec_Placement[i + 1]
        buf = bucket_buf(bname)
        base_rva = bucket_rva(bname) + boff
        for r_vaddr, r_sym_idx, r_type in sec["rels"]:
            sym = symbols[r_sym_idx]
            assert sym is not None
            if sym["sec"] > 0:
                tb, toff = sec_Placement[sym["sec"]]
                sym_rva = bucket_rva(tb) + toff + sym["value"]
            elif r_sym_idx in common_sym_offsets:
                sym_rva = data_rva + common_sym_offsets[r_sym_idx]
            else:
                sym_rva = resolve_sym_rva(sym["name"])

            patch_off = boff + r_vaddr
            patch_rva = base_rva + r_vaddr

            if r_type == IMAGE_REL_AMD64_ADDR64:
                addend = struct.unpack_from("<q", buf, patch_off)[0]
                struct.pack_into("<Q", buf, patch_off, image_base + sym_rva + addend)
                abs64_reloc_rvas.append(patch_rva)
            elif r_type == IMAGE_REL_AMD64_ADDR32NB:
                addend = struct.unpack_from("<i", buf, patch_off)[0]
                struct.pack_into("<I", buf, patch_off, sym_rva + addend)
            elif IMAGE_REL_AMD64_REL32 <= r_type <= IMAGE_REL_AMD64_REL32_5:
                extra = r_type - IMAGE_REL_AMD64_REL32
                addend = struct.unpack_from("<i", buf, patch_off)[0]
                disp = (sym_rva + addend) - (patch_rva + 4 + extra)
                struct.pack_into("<i", buf, patch_off, disp)
            else:
                raise ValueError(f"Unsupported relocation type {r_type} for {sym['name']}")

    # Build .edata if exports present
    edata_rva = 0
    edata_buf = bytearray()
    if is_dll and exports:
        edata_rva = cur_rva
        min_ord = min(o for _, o, _ in exports)
        max_ord = max(o for _, o, _ in exports)
        eat_count = max_ord - min_ord + 1
        named_exports = sorted([(name, ord_num, target) for name, ord_num, target in exports if name is not None], key=lambda x: x[0])

        edata_buf.extend(b"\x00" * 40)  # Export Directory Table
        eat_off = len(edata_buf)
        edata_buf.extend(b"\x00" * (eat_count * 4))
        npt_off = len(edata_buf)
        edata_buf.extend(b"\x00" * (len(named_exports) * 4))
        ot_off = len(edata_buf)
        edata_buf.extend(b"\x00" * (len(named_exports) * 2))

        dll_name_rva = edata_rva + len(edata_buf)
        edata_buf.extend(dll_name.encode("ascii") + b"\x00")

        for name, ord_num, target in exports:
            fn_rva = resolve_sym_rva(target)
            struct.pack_into("<I", edata_buf, eat_off + (ord_num - min_ord) * 4, fn_rva)

        for n_idx, (name, ord_num, _) in enumerate(named_exports):
            name_rva = edata_rva + len(edata_buf)
            edata_buf.extend(name.encode("ascii") + b"\x00")
            struct.pack_into("<I", edata_buf, npt_off + n_idx * 4, name_rva)
            struct.pack_into("<H", edata_buf, ot_off + n_idx * 2, ord_num - min_ord)

        struct.pack_into(
            "<IIHHIIIIIII",
            edata_buf,
            0,
            0,
            0,
            0,
            0,
            dll_name_rva,
            min_ord,
            eat_count,
            len(named_exports),
            edata_rva + eat_off,
            edata_rva + npt_off,
            edata_rva + ot_off,
        )
        cur_rva += align_up(len(edata_buf), sec_align)

    # Build .reloc (always include at least a dummy block so Windows/Wine ASLR loader is happy)
    reloc_rva = cur_rva
    reloc_buf = bytearray()
    if not abs64_reloc_rvas:
        # Single dummy ABSOLUTE(0) entry on page text_rva
        reloc_buf.extend(struct.pack("<IIHH", text_rva, 12, 0, 0))
    else:
        by_page: dict[int, list[int]] = {}
        for rva in sorted(abs64_reloc_rvas):
            by_page.setdefault(rva & ~0xFFF, []).append(rva & 0xFFF)
        for page_rva, offs in sorted(by_page.items()):
            entries = [((10 << 12) | off) for off in offs]  # IMAGE_REL_BASED_DIR64 = 10
            if len(entries) % 2:
                entries.append(0)
            block_sz = 8 + len(entries) * 2
            reloc_buf.extend(struct.pack("<II", page_rva, block_sz))
            for e in entries:
                reloc_buf.extend(struct.pack("<H", e))
    cur_rva += align_up(len(reloc_buf), sec_align)
    size_of_image = cur_rva

    entry_rva = resolve_sym_rva(entry_symbol)

    pe_sections = [
        (b".text\x00\x00\x00", text_rva, text_buf, 0x60000020),
        (b".rdata\x00\x00", rdata_rva, rdata_buf, 0x40000040),
        (b".data\x00\x00\x00", data_rva, data_buf, 0xC0000040),
        (b".idata\x00\x00", idata_rva, idata_buf, 0xC0000040),
    ]
    if edata_rva:
        pe_sections.append((b".edata\x00\x00", edata_rva, edata_buf, 0x40000040))
    pe_sections.append((b".reloc\x00\x00", reloc_rva, reloc_buf, 0x42000040))

    # DOS Header + PE Signature + COFF Header + Optional Header (PE32+) + Section Headers
    dos_hdr = bytearray(0x80)
    dos_hdr[0:2] = b"MZ"
    struct.pack_into("<I", dos_hdr, 0x3C, 0x80)

    characteristics = 0x0022 | (0x2000 if is_dll else 0x0002)
    coff_hdr = struct.pack(
        "<4sHHIIIHH",
        b"PE\x00\x00",
        IMAGE_FILE_MACHINE_AMD64,
        len(pe_sections),
        0,
        0,
        0,
        240,  # SizeOfOptionalHeader for PE32+
        characteristics,
    )

    headers_raw_end = 0x80 + len(coff_hdr) + 240 + len(pe_sections) * 40
    size_of_headers = align_up(headers_raw_end, file_align)

    opt_hdr = bytearray(240)
    struct.pack_into(
        "<HBBIIIIIQIIHHHHHHIIIIHHQQQQII",
        opt_hdr,
        0,
        0x20B,  # PE32+
        14,
        0,
        align_up(len(text_buf), file_align),
        align_up(len(rdata_buf) + len(data_buf) + len(idata_buf) + len(edata_buf) + len(reloc_buf), file_align),
        0,
        entry_rva,
        text_rva,
        image_base,
        sec_align,
        file_align,
        6,
        0,
        0,
        0,
        6,
        0,
        0,
        size_of_image,
        size_of_headers,
        0,
        subsystem,
        0x0160,  # HIGH_ENTROPY_VA | DYNAMIC_BASE | NX_COMPAT
        0x100000,
        0x1000,
        0x100000,
        0x1000,
        0,
        16,
    )

    # Data directories (start at offset 112 in PE32+ Optional Header)
    if edata_rva:
        struct.pack_into("<II", opt_hdr, 112 + 0 * 8, edata_rva, len(edata_buf))
    struct.pack_into("<II", opt_hdr, 112 + 1 * 8, idata_rva, idt_size)
    struct.pack_into("<II", opt_hdr, 112 + 5 * 8, reloc_rva, len(reloc_buf))
    struct.pack_into("<II", opt_hdr, 112 + 12 * 8, idata_rva + iat_start_off, iat_total_size)

    out = bytearray()
    out.extend(dos_hdr)
    out.extend(coff_hdr)
    out.extend(opt_hdr)

    sec_hdrs_pos = len(out)
    out.extend(b"\x00" * (len(pe_sections) * 40))
    out.extend(b"\x00" * (size_of_headers - len(out)))

    for idx_s, (sname, srva, sbuf, schars) in enumerate(pe_sections):
        raw_ptr = len(out)
        raw_sz = align_up(len(sbuf), file_align)
        out.extend(sbuf)
        out.extend(b"\x00" * (raw_sz - len(sbuf)))
        struct.pack_into(
            "<8sIIIIIIHHI",
            out,
            sec_hdrs_pos + idx_s * 40,
            sname,
            len(sbuf),
            srva,
            raw_sz,
            raw_ptr,
            0,
            0,
            0,
            0,
            schars,
        )

    out_path.write_bytes(out)


if __name__ == "__main__":
    print("pe_link module ready")
