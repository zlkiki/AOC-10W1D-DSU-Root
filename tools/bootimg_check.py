#!/usr/bin/env python3
"""Android boot image(header v0~v2) 섹션 비교 및 무결성(ID + Rockchip RSCE) 검증 도구.

사용법:
  python bootimg_check.py info   boot.img
  python bootimg_check.py verify boot.img
  python bootimg_check.py diff   stock_boot.img patched_boot.img [--max-size 67108864]

verify 합격 기준 (boot 직접 수정 시 부트루프 사전 방지):
  - boot 헤더 id(SHA-1)와 실제 섹션(kernel/ramdisk/second/recovery_dtbo/dtb) 해시 일치
  - second 영역이 Rockchip RSCE인 경우 모든 엔트리(특히 rk-kernel.dtb)의 SHA-1/256 일치
  - header v2 dtb와 RSCE rk-kernel.dtb 바이트 일치 및 FDT(0xd00dfeed) 매직 정상

diff 합격 기준 (Magisk 패치 정상):
  - 헤더 버전·page size 동일, ramdisk만 변경, 나머지 섹션 해시 동일
  - 전체 크기 <= 파티션 크기(기본 64MB)
.gz 입력 허용.
"""
from __future__ import annotations

import gzip
import hashlib
import struct
import sys
from pathlib import Path


def load(p: str) -> bytes:
    d = Path(p).read_bytes()
    return gzip.decompress(d) if p.endswith(".gz") else d


def align(n: int, page: int) -> int:
    return (n + page - 1) // page * page


def parse(d: bytes) -> dict:
    if d[:8] != b"ANDROID!":
        raise ValueError("ANDROID! 매직 아님")
    (k_size, _k_addr, r_size, _r_addr, s_size, _s_addr, _tags, page, ver, _osv) = struct.unpack_from("<10I", d, 8)
    cmdline = d[64:576].split(b"\0", 1)[0].decode(errors="replace")
    info = dict(version=ver, page=page, cmdline=cmdline, hdr_id=d[576:596])
    off = page
    secs = [("kernel", k_size), ("ramdisk", r_size), ("second", s_size)]
    if ver >= 1:
        rd_size, = struct.unpack_from("<I", d, 1632)
        secs.append(("recovery_dtbo", rd_size))
    if ver >= 2:
        dtb_size, = struct.unpack_from("<I", d, 1648)
        secs.append(("dtb", dtb_size))
    sections = {}
    for name, size in secs:
        sections[name] = dict(off=off, size=size, sha=hashlib.sha256(d[off:off + size]).hexdigest(), head=d[off:off + 4].hex())
        off += align(size, page)
    info["sections"] = sections
    info["used"] = off
    return info


def verify_integrity(d: bytes, info: dict | None = None) -> tuple[bool, list[tuple[str, bool, str]]]:
    """boot 헤더 id(SHA-1) 및 Rockchip RSCE(rk-kernel.dtb 등) 내부 해시를 검증한다."""
    info = info or parse(d)
    secs = info["sections"]
    checks: list[tuple[str, bool, str]] = []

    h = hashlib.sha1()
    for name in ("kernel", "ramdisk", "second", "recovery_dtbo", "dtb"):
        if name in secs:
            s = secs[name]
            h.update(d[s["off"]:s["off"] + s["size"]])
            h.update(struct.pack("<I", s["size"]))
    calc_id = h.digest()
    hdr_id = info["hdr_id"]
    checks.append((
        "boot 헤더 id(SHA-1)",
        calc_id == hdr_id,
        f"hdr={hdr_id.hex()[:12]}.. calc={calc_id.hex()[:12]}..",
    ))

    sec_info = secs.get("second", {"off": 0, "size": 0})
    sec = d[sec_info["off"]:sec_info["off"] + sec_info["size"]]
    rsce_dtb: bytes | None = None
    if len(sec) >= 16 and sec[:4] == b"RSCE":
        _ver, _cset, hdr_blk, ent_blk, _res, ent_cnt = struct.unpack_from("<HHBBHI", sec, 4)
        if hdr_blk == 0 or ent_blk == 0:
            checks.append(("RSCE 헤더", False, f"hdr_blk={hdr_blk}, ent_blk={ent_blk}"))
        else:
            all_ok = True
            bad_names: list[str] = []
            for idx in range(ent_cnt):
                ent_off = hdr_blk * 512 + idx * ent_blk * 512
                ent = sec[ent_off:ent_off + ent_blk * 512]
                if len(ent) < 268 or ent[:4] != b"ENTR":
                    all_ok = False
                    bad_names.append(f"entry#{idx}(bad magic)")
                    continue
                name = ent[4:224].split(b"\0", 1)[0].decode(errors="replace")
                stored_hash = ent[224:256]
                hash_sz, blk_off, data_sz = struct.unpack_from("<III", ent, 256)
                data_start = blk_off * 512
                payload = sec[data_start:data_start + data_sz]
                if len(payload) != data_sz:
                    all_ok = False
                    bad_names.append(f"{name}(oob)")
                    continue
                if hash_sz == 20:
                    actual = hashlib.sha1(payload).digest()
                elif hash_sz == 32:
                    actual = hashlib.sha256(payload).digest()
                else:
                    all_ok = False
                    bad_names.append(f"{name}(hash_sz={hash_sz})")
                    continue
                if actual != stored_hash[:hash_sz]:
                    all_ok = False
                    bad_names.append(f"{name}(hdr={stored_hash[:hash_sz].hex()[:12]}.. actual={actual.hex()[:12]}..)")
                if name == "rk-kernel.dtb":
                    rsce_dtb = payload
            detail = f"{ent_cnt}개 엔트리 일치" if all_ok else f"불일치: {', '.join(bad_names)}"
            checks.append(("RSCE 엔트리 해시", all_ok, detail))

    dtb_info = secs.get("dtb")
    v2_dtb = d[dtb_info["off"]:dtb_info["off"] + dtb_info["size"]] if dtb_info and dtb_info["size"] > 0 else None
    for label, blob in (("RSCE rk-kernel.dtb FDT", rsce_dtb), ("header v2 dtb FDT", v2_dtb)):
        if blob is not None:
            magic, total_sz = struct.unpack_from(">II", blob, 0) if len(blob) >= 8 else (0, 0)
            ok_fdt = (magic == 0xD00DFEED and 8 <= total_sz <= len(blob))
            checks.append((label, ok_fdt, f"magic=0x{magic:08x} total={total_sz} len={len(blob)}"))

    if rsce_dtb is not None and v2_dtb is not None:
        checks.append((
            "RSCE rk-kernel.dtb == header v2 dtb",
            rsce_dtb == v2_dtb,
            "바이트 일치" if rsce_dtb == v2_dtb else "내용 불일치",
        ))

    return all(ok for _, ok, _ in checks), checks


def show(name: str, info: dict):
    print(f"{name}: header v{info['version']} page={info['page']} used={info['used']}B")
    for k, s in info["sections"].items():
        print(f"  {k:<14} off=0x{s['off']:08x} size={s['size']:>10} head={s['head']} sha256={s['sha'][:16]}")


def main(argv):
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if len(argv) >= 2 and argv[0] == "info":
        d = load(argv[1])
        info = parse(d)
        show(argv[1], info)
        ok, checks = verify_integrity(d, info)
        for label, res, detail in checks:
            print(f"  [{'PASS' if res else 'FAIL'}] {label}: {detail}")
        return 0 if ok else 1
    if len(argv) >= 2 and argv[0] == "verify":
        d = load(argv[1])
        info = parse(d)
        show(argv[1], info)
        ok, checks = verify_integrity(d, info)
        for label, res, detail in checks:
            print(f"  [{'PASS' if res else 'FAIL'}] {label}: {detail}")
        print("판정:", "합격 (무결성 정상)" if ok else "불합격 (플래싱 금지 — 부트루프 위험)")
        return 0 if ok else 1
    if len(argv) >= 3 and argv[0] == "diff":
        max_size = 64 * 1024 * 1024
        if "--max-size" in argv:
            max_size = int(argv[argv.index("--max-size") + 1])
        a, b = load(argv[1]), load(argv[2])
        ia, ib = parse(a), parse(b)
        show("stock", ia)
        show("patched", ib)
        ok = True
        checks = [("header version", ia["version"] == ib["version"]), ("page size", ia["page"] == ib["page"])]
        for k in ia["sections"]:
            same = ia["sections"][k]["sha"] == ib["sections"].get(k, {}).get("sha")
            if k == "ramdisk":
                checks.append(("ramdisk 변경됨(패치 적용)", not same))
            elif ia["sections"][k]["size"] == 0 and ib["sections"].get(k, {}).get("size", 0) == 0:
                continue
            else:
                checks.append((f"{k} 동일", same))
        checks.append((f"파일 크기 {len(b)} <= {max_size}", len(b) <= max_size))
        checks.append(("cmdline 동일", ia["cmdline"] == ib["cmdline"]))
        for label, res in checks:
            print(f"  [{'PASS' if res else 'FAIL'}] {label}")
            ok &= res
        ok_int, int_checks = verify_integrity(b, ib)
        for label, res, detail in int_checks:
            print(f"  [{'PASS' if res else 'FAIL'}] {label}: {detail}")
            ok &= res
        print("판정:", "합격" if ok else "불합격")
        return 0 if ok else 1
    print(__doc__)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
