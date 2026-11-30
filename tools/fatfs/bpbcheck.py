#!/usr/bin/env python3
# Arcanum - VeraCrypt-compatible encrypted vault manager for Android
#
# Copyright (C) 2026 Esdex
# Licensed under Apache License 2.0
# SPDX-License-Identifier: Apache-2.0
#
# ChaN's R0.16 patch 2, as it applies to the FatFs in the app. Each case is a volume made
# by mkfs.exfat / mkfs.fat (exfatprogs, dosfstools - outside FatFs) and then broken in one
# field, the way a hostile volume would be; badbpb mounts it under AddressSanitizer.
#   CVE-2026-6687  exFAT label entry claiming more than 11 characters: buffer overflow
#   CVE-2026-6683  exFAT cluster count of 0 or 1: divide by zero
#   CVE-2026-6682  FAT size so large that FAT size x FAT count wraps: a bogus layout
# A case passes when FatFs does what the case asks - refuses the volume, or reads it - without
# touching memory it does not own. The untouched volumes have to mount and read as before.
# The cluster count is guarded at the divide, not with patch 2's floor of 256 clusters, so a
# small exFAT volume (VeraCrypt makes them) still has to open.
import os, struct, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
BAD = os.path.join(HERE, "badbpb")


def run(img):
    p = subprocess.run([BAD, img], capture_output=True, text=True, timeout=60,
                       env=dict(os.environ, ASAN_OPTIONS="detect_leaks=0", UBSAN_OPTIONS="halt_on_error=1"))
    return p.returncode, p.stdout + p.stderr


def fresh(path, kind):
    with open(path, "wb") as f:
        f.truncate(64 << 20)
    if kind == "exfat":
        subprocess.run(["mkfs.exfat", "-q", "-L", "Vault", path], check=True, capture_output=True)
    else:
        subprocess.run(["mkfs.fat", "-F", "32", "-n", "VAULT", path], check=True, capture_output=True)


def patch(path, off, data):
    with open(path, "r+b") as f:
        f.seek(off); f.write(data)


def exfat_label_entry(path):
    with open(path, "rb") as f:
        boot = f.read(512)
        heap, root = struct.unpack_from("<II", boot, 88)[0], struct.unpack_from("<I", boot, 96)[0]
        bps, spc = 1 << boot[108], 1 << boot[109]
        base = (heap + (root - 2) * spc) * bps
        f.seek(base)
        cluster = f.read(spc * bps)
    for i in range(0, len(cluster), 32):
        if cluster[i] == 0x83:
            return base + i
    raise SystemExit("no label entry in " + path)


def main():
    if not os.path.exists(BAD):
        raise SystemExit("build badbpb first: ./build.sh")
    work = tempfile.mkdtemp(prefix="bpbcheck.", dir=os.environ.get("TMPDIR"))
    img = os.path.join(work, "v.img")
    failed = 0

    def case(name, kind, breaker, want="any"):
        nonlocal failed
        fresh(img, kind)
        if breaker:
            breaker(img)
        rc, out = run(img)
        asan = "AddressSanitizer" in out or "runtime error" in out
        mounted = "mount fr=0" in out
        reads = mounted and "label fr=0" in out and "free fr=0" in out
        ok = rc == 0 and not asan and {
            "reads": reads, "refuses": "mount fr=13" in out, "any": True}[want]
        verdict = "ok  " if ok else "FAIL"
        if not ok:
            failed += 1
        summary = " ".join(l for l in out.splitlines() if l.startswith(("mount", "label", "free")))
        if asan:
            summary += " | " + next(l for l in out.splitlines() if "Sanitizer" in l or "runtime error" in l)[:110]
        print(f"{verdict} {name}: {summary}")

    case("exFAT untouched", "exfat", None, "reads")
    case("FAT32 untouched", "fat32", None, "reads")
    # 6687: the label entry says 255 characters; the field has room for 11
    case("exFAT label length 255", "exfat", lambda p: patch(p, exfat_label_entry(p) + 1, b"\xff"), "reads")
    case("exFAT label length 12", "exfat", lambda p: patch(p, exfat_label_entry(p) + 1, b"\x0c"), "reads")
    # 6683: no clusters at all, and one
    case("exFAT cluster count 0", "exfat", lambda p: patch(p, 92, struct.pack("<I", 0)), "refuses")
    case("exFAT cluster count 1", "exfat", lambda p: patch(p, 92, struct.pack("<I", 1)), "refuses")
    case("exFAT of 200 clusters still opens", "exfat", lambda p: patch(p, 92, struct.pack("<I", 200)), "reads")
    # 6682: 0x80000001 sectors per FAT, x2 FATs wraps to 2 in 32 bits
    case("FAT32 FAT size 0x80000001", "fat32", lambda p: patch(p, 36, struct.pack("<I", 0x80000001)), "refuses")
    case("FAT32 FAT size 0x00200000", "fat32", lambda p: patch(p, 36, struct.pack("<I", 0x00200000)), "refuses")
    print("work dir:", work)
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
