#!/usr/bin/env bash
# Arcanum - VeraCrypt-compatible encrypted vault manager for Android
#
# Copyright (C) 2026 Esdex
# Licensed under Apache License 2.0
# SPDX-License-Identifier: Apache-2.0
#
# Can movecheck see a broken exFAT directory at all? Each mutant breaks one thing in a
# copy of the shipped ff.c that a folder needs to survive growing (#208), and the stand
# has to catch it - through its own listing or through fsck.exfat. A mutant nobody
# catches means a clean movecheck run proves nothing about that part.
set -uo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
SRC="$HERE/../../app/src/main/cpp/fatfs"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/fatfs-mutants.XXXXXX")"

mutant() {
    local name="$1" expr="$2" dir="$WORK/$3"
    mkdir -p "$dir"
    cp "$SRC"/* "$dir/"
    sed -i "$expr" "$dir/ff.c"
    if cmp -s "$dir/ff.c" "$SRC/ff.c"; then echo "BAD   $name: the edit did not apply"; return; fi
    cc -O1 -std=gnu99 -w -I"$dir" -o "$dir/movestress" "$HERE/movestress.c" "$HERE/diskio_host.c" \
        "$dir/ff.c" "$dir/ffunicode.c" "$dir/ffsystem.c" || { echo "BAD   $name: does not build"; return; }
    local caught=0 runs=0 last=""
    for au in 512 4096; do
        for seed in 1 2 3; do
            : > "$dir/v.img"; truncate -s 96M "$dir/v.img"
            local out fsck
            out=$(timeout 120 "$dir/movestress" "$dir/v.img" "$seed" --mkfs "$au" \
                  --dirs 3 --files 1500 --ops 2000 --maxsize 3000 2>&1 | tail -1)
            fsck=$(fsck.exfat -n "$dir/v.img" 2>&1 | tail -1)
            runs=$((runs + 1))
            case "$out|$fsck" in OK*"|"*clean*) ;; *) caught=$((caught + 1)); last="$out | $fsck";; esac
        done
    done
    if [ "$caught" -gt 0 ]; then echo "CAUGHT $name: $caught/$runs  (${last:0:120})"
    else echo "MISSED $name: 0/$runs"; fi
}

# A folder that grows must tell its parent its new size...
mutant "grown folder keeps its old size" \
    's|dp->obj.objsize += (DWORD)fs->csize \* SS(fs);|;|' size
# ...write that back...
mutant "grown folder's entry not stored" \
    '/Increase the directory size by cluster size/,/res = store_xdir(&dj);/ s|res = store_xdir(&dj);|res = FR_OK;|' store
# ...and, once it stops being one contiguous run, have its first run put in the FAT.
mutant "first fragment never written to the FAT" \
    '/Has the directory been stretched by new allocation/,/fill_last_frag/ s|res = fill_first_frag(&dp->obj);|res = FR_OK;|' firstfrag
# A rename that forgets to remove the old entry leaves the file in two places.
mutant "rename leaves the old entry" \
    '/^FRESULT f_rename/,/^}/ s|res = dir_remove(&djo);|res = FR_OK;|' oldentry

echo "work dir: $WORK"
