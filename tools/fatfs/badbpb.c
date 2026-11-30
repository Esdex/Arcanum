/*
 * Arcanum - VeraCrypt-compatible encrypted vault manager for Android
 *
 * Copyright (C) 2026 Esdex
 * Licensed under Apache License 2.0
 * SPDX-License-Identifier: Apache-2.0
 *
 * Host driver for ChaN's R0.16 patch 2 (CVE-2026-6682, -6683, -6687) - PC-only, not
 * shipped. Built with AddressSanitizer by build.sh, so a read or write outside a buffer
 * stops the run instead of passing quietly. It mounts IMAGE the way the app does after
 * a vault is decrypted, reads the volume label (f_getlabel, which the app calls) and
 * the free space (f_getfree), and prints what FatFs said. bpbcheck.py makes the broken
 * images and judges the outcome.
 */
#include <stdio.h>
#include "ff.h"

int  host_disk_open(const char *path);
void host_disk_close(void);

int main(int argc, char **argv)
{
    if (argc != 2) { fprintf(stderr, "usage: badbpb IMAGE\n"); return 1; }
    static FATFS fs;
    if (host_disk_open(argv[1]) != 0) { perror(argv[1]); return 1; }
    int fr = f_mount(&fs, "0:", 1);
    printf("mount fr=%d\n", fr);
    if (fr == FR_OK) {
        char label[64]; DWORD vsn = 0, nclst = 0; FATFS *p;
        fr = f_getlabel("0:", label, &vsn);
        printf("label fr=%d\n", fr);
        fr = f_getfree("0:", &nclst, &p);
        printf("free fr=%d clusters=%lu\n", fr, (unsigned long)nclst);
        f_unmount("0:");
    }
    host_disk_close();
    return 0;
}
