/*
 * Arcanum - VeraCrypt-compatible encrypted vault manager for Android
 *
 * Copyright (C) 2026 Esdex
 * Licensed under Apache License 2.0
 * SPDX-License-Identifier: Apache-2.0
 *
 * Host driver for issue #208 - PC-only, not shipped in the app. What f_rename does
 * when a folder is moved into itself or into a folder of its own: FatFs does not
 * check for it (ff.c f_rename), so the folder's entry goes into the folder and its
 * entry in the parent is removed. Nothing can reach it any more, and everything in it
 * is lost from view while its clusters stay allocated.
 *
 *   selfmove IMAGE exfat|fat32 FROM TO
 * Formats IMAGE, makes /Photos with three files and /Photos/Cats with one, renames
 * FROM to TO, and reports what the root and /Photos list afterwards. fsck is run on
 * the image by the caller.
 */
#include <stdio.h>
#include <string.h>
#include "ff.h"

int  host_disk_open(const char *path);
void host_disk_close(void);

static void put(const char *path)
{
    FIL f; UINT bw;
    if (f_open(&f, path, FA_WRITE | FA_CREATE_NEW) == FR_OK) { f_write(&f, path, (UINT)strlen(path), &bw); f_close(&f); }
}

static void list(const char *path)
{
    DIR d; FILINFO fno;
    int fr = f_opendir(&d, path);
    printf("  %-14s", path);
    if (fr) { printf(" cannot open (fr=%d)\n", fr); return; }
    while (f_readdir(&d, &fno) == FR_OK && fno.fname[0]) printf(" [%s%s]", fno.fname, (fno.fattrib & AM_DIR) ? "/" : "");
    f_closedir(&d);
    printf("\n");
}

int main(int argc, char **argv)
{
    if (argc != 5) { fprintf(stderr, "usage: selfmove IMAGE exfat|fat32 FROM TO\n"); return 1; }
    static BYTE work[4096];
    static FATFS fs;
    if (host_disk_open(argv[1]) != 0) { perror(argv[1]); return 1; }
    MKFS_PARM opt = { strcmp(argv[2], "exfat") == 0 ? (FM_EXFAT | FM_SFD) : (FM_FAT32 | FM_SFD), 1, 0, 0, 4096 };
    if (f_mkfs("0:", &opt, work, sizeof work) || f_mount(&fs, "0:", 1)) { printf("setup failed\n"); return 1; }
    f_mkdir("0:/Photos"); f_mkdir("0:/Photos/Cats");
    put("0:/Photos/a.jpg"); put("0:/Photos/b.jpg"); put("0:/Photos/c.jpg"); put("0:/Photos/Cats/d.jpg");
    printf("rename %s -> %s: fr=%d\n", argv[3], argv[4], (int)f_rename(argv[3], argv[4]));
    list("0:/"); list("0:/Photos");
    f_unmount("0:");
    host_disk_close();
    return 0;
}
