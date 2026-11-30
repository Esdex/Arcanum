/*
 * Arcanum - VeraCrypt-compatible encrypted vault manager for Android
 *
 * Copyright (C) 2026 Esdex
 * Licensed under Apache License 2.0
 * SPDX-License-Identifier: Apache-2.0
 *
 * The rename guard of #208 (app/src/main/cpp/vault_path.h), built from the same header
 * the app compiles. Then the guard in front of FatFs's own f_rename on a real exFAT and
 * FAT32 image: the folder has to survive a move into itself, and an ordinary move next
 * to it still has to go through.
 */
#include <stdio.h>
#include <string.h>
#include "ff.h"
#include "vault_path.h"

int  host_disk_open(const char *path);
void host_disk_close(void);

static int bad;
static void expect(const char *path, const char *folder, bool want)
{
    bool got = vault_path_is_inside(path, folder);
    if (got != want) { printf("WRONG inside(%s, %s) = %d\n", path, folder, got); bad++; }
}

/* What nativeRenameFile does, minus JNI: the guard, then f_rename. */
static int guarded_rename(const char *from, const char *to)
{
    if (vault_path_is_inside(to + 2, from + 2)) return -1;   /* past the "0:" drive prefix */
    return (int)f_rename(from, to);
}

static int exists(const char *path) { FILINFO fno; return f_stat(path, &fno) == FR_OK; }

int main(int argc, char **argv)
{
    expect("/Photos/Photos", "/Photos", true);
    expect("/Photos/Cats/Photos", "/Photos", true);
    expect("/photos/Cats", "/Photos", true);         /* FAT names have no case */
    expect("/Photos/x", "/Photos/", true);
    expect("/Photos", "/Photos", false);              /* a case-only rename names itself */
    expect("/photos", "/Photos", false);
    expect("/Photos 2/x", "/Photos", false);          /* a neighbour that starts the same */
    expect("/PhotosOld", "/Photos", false);
    expect("/Cats", "/Photos", false);
    expect("/Photos", "/Photos/Cats", false);         /* moving out of a folder is fine */
    expect("/a", "/", true);
    expect("/", "/", false);
    if (argc < 2) { printf(bad ? "FAIL %d\n" : "OK table\n", bad); return bad ? 3 : 0; }

    static BYTE work[4096];
    static FATFS fs;
    const char *kinds[] = { "exfat", "fat32" };
    for (int k = 0; k < 2; k++) {
        if (host_disk_open(argv[1]) != 0) { perror(argv[1]); return 1; }
        MKFS_PARM opt = { k == 0 ? (FM_EXFAT | FM_SFD) : (FM_FAT32 | FM_SFD), 1, 0, 0, 4096 };
        if (f_mkfs("0:", &opt, work, sizeof work) || f_mount(&fs, "0:", 1)) { printf("setup failed\n"); return 1; }
        f_mkdir("0:/Photos"); f_mkdir("0:/Photos/Cats"); f_mkdir("0:/Other");
        int r1 = guarded_rename("0:/Photos", "0:/Photos/Photos");
        int r2 = guarded_rename("0:/Photos", "0:/Photos/Cats/Photos");
        int r3 = guarded_rename("0:/Photos", "0:/Other/Photos");      /* ordinary: must work */
        int ok = r1 != 0 && r2 != 0 && r3 == 0 && exists("0:/Other/Photos/Cats") && !exists("0:/Photos");
        printf("%s %s: into itself %d, into its own %d, elsewhere %d\n", ok ? "OK" : "FAIL", kinds[k], r1, r2, r3);
        if (!ok) bad++;
        f_unmount("0:");
        host_disk_close();
    }
    return bad ? 3 : 0;
}
