#!/usr/bin/env bash
# Arcanum - VeraCrypt-compatible encrypted vault manager for Android
#
# Copyright (C) 2026 Esdex
# Licensed under Apache License 2.0
# SPDX-License-Identifier: Apache-2.0
#
# Host stands for the FatFs that ships in the app - PC-only, not shipped. The sources
# are compiled from app/src/main/cpp/fatfs as they are, so there is one copy and no
# drift; only the disk layer is the host's own. exfatprogs (fsck.exfat) is the
# outside oracle, run as a separate process, never linked.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
FATFS_DIR="${FATFS_DIR:-$HERE/../../app/src/main/cpp/fatfs}"
CC="${CC:-cc}"
FLAGS="${FLAGS:--O1 -g -Wall -Wno-unused-function -std=gnu99} -I$FATFS_DIR"

$CC $FLAGS -o "$HERE/movestress" "$HERE/movestress.c" "$HERE/diskio_host.c" \
    "$FATFS_DIR/ff.c" "$FATFS_DIR/ffunicode.c" "$FATFS_DIR/ffsystem.c"
$CC $FLAGS -o "$HERE/selfmove" "$HERE/selfmove.c" "$HERE/diskio_host.c" \
    "$FATFS_DIR/ff.c" "$FATFS_DIR/ffunicode.c" "$FATFS_DIR/ffsystem.c"
# The rename guard of #208 lives in the app's cpp tree, one level above FatFs.
$CC $FLAGS -I"$FATFS_DIR/.." -o "$HERE/pathguard" "$HERE/pathguard.c" "$HERE/diskio_host.c" \
    "$FATFS_DIR/ff.c" "$FATFS_DIR/ffunicode.c" "$FATFS_DIR/ffsystem.c"
# ChaN's patch 2 (CVE-2026-6682/6683/6687): under AddressSanitizer, so an overflow stops
# the run instead of passing quietly. bpbcheck.py drives it.
$CC -O1 -g -std=gnu99 -w -fsanitize=address,undefined -fno-omit-frame-pointer -I"$FATFS_DIR" \
    -o "$HERE/badbpb" "$HERE/badbpb.c" "$HERE/diskio_host.c" \
    "$FATFS_DIR/ff.c" "$FATFS_DIR/ffunicode.c" "$FATFS_DIR/ffsystem.c"
