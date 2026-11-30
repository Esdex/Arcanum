/*
 * Arcanum - VeraCrypt-compatible encrypted vault manager for Android
 *
 * Copyright (C) 2026 Esdex
 * Licensed under Apache License 2.0
 * SPDX-License-Identifier: Apache-2.0
 *
 * Host driver for issue #208 - PC-only, not shipped in the app. A folder disappeared
 * from an exFAT vault after several hundred photos were moved between folders. In
 * the app a move inside one vault is a single f_rename (FileManagerViewModel
 * .moveSelected -> nativeRenameFile), and a move that replaces a file of the same
 * name is f_unlink then f_rename. This driver does that, many times over, against
 * the FatFs that ships (app/src/main/cpp/fatfs), and keeps a model of where every
 * file should be. Every few operations it lists every folder through FatFs and
 * compares; at the end it reads every file back. movecheck.py runs it and then hands
 * the image to fsck.exfat, which shares no code with FatFs.
 *
 *   movestress IMAGE SEED [options]
 *     --mkfs AU      format the image first with FatFs itself, AU bytes per cluster
 *                    (0 = FatFs's own choice, which is what the app passes)
 *     --dirs N       folders to start with                 (default 6)
 *     --files N      files to start with                   (default 300)
 *     --ops N        operations to run                     (default 2000)
 *     --check N      list and compare every N operations   (default 25)
 *     --maxsize N    largest file in bytes                 (default 20000)
 *
 * Exit: 0 all as modelled, 2 a FatFs call failed, 3 the volume disagrees with the
 * model (the #208 symptom), 1 usage or setup.
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>

#include "ff.h"

int  host_disk_open(const char *path);
void host_disk_close(void);

#define MAX_DIRS   256
#define MAX_FILES  8192
#define NAME_LEN   96
#define PATH_LEN   512

typedef struct { char path[PATH_LEN]; int alive; } Dir;
typedef struct { char name[NAME_LEN]; int dir; uint32_t size, tag; int alive; } File;

static Dir  dirs[MAX_DIRS];   static int ndirs;
static File files[MAX_FILES]; static int nfiles;
static uint64_t rng;
static long op_no;
static FATFS fs;

static uint64_t rnd(void) { rng ^= rng << 13; rng ^= rng >> 7; rng ^= rng << 17; return rng; }
static int pick(int n) { return (int)(rnd() % (uint64_t)n); }

static uint8_t pat(uint32_t tag, uint32_t i) { return (uint8_t)(tag * 31u + i * 7u + (i >> 8)); }

static void fpath(char *out, int f)
{
    snprintf(out, PATH_LEN, "0:%s/%s", dirs[files[f].dir].path, files[f].name);
}

static void fail(int code, const char *what, int fr)
{
    printf("FAIL op=%ld %s fr=%d\n", op_no, what, fr);
    fflush(stdout);
    exit(code);
}

/* A camera-like name. Lengths cross the 15-character step where exFAT needs a second
 * name entry, and the 30-character step where it needs a third. */
static void make_name(char *out)
{
    static const char *pre[] = { "IMG_", "PXL_", "Screenshot_", "photo_", "DSC" };
    static const char *ext[] = { ".jpg", ".png", ".webp", ".heic" };
    int kind = pick(4);
    unsigned a = (unsigned)pick(100000000), b = (unsigned)pick(1000000);
    switch (kind) {
    case 0:  snprintf(out, NAME_LEN, "%s%05u%s", pre[4], a % 100000, ext[pick(4)]); break;
    case 1:  snprintf(out, NAME_LEN, "%s%08u_%06u%s", pre[pick(2)], a, b, ext[pick(4)]); break;
    case 2:  snprintf(out, NAME_LEN, "%s%08u-%06u_%u%s", pre[2], a, b, (unsigned)pick(1000), ext[pick(4)]); break;
    default: snprintf(out, NAME_LEN, "%s%u%s", pre[3], a % 1000, ext[0]); break;
    }
}

static int name_in_dir(const char *name, int d)
{
    for (int f = 0; f < nfiles; f++)
        if (files[f].alive && files[f].dir == d && strcmp(files[f].name, name) == 0) return f;
    for (int e = 0; e < ndirs; e++) {   /* a folder of that name in d */
        if (!dirs[e].alive || e == d) continue;
        const char *slash = strrchr(dirs[e].path, '/');
        size_t plen = (size_t)(slash - dirs[e].path);
        const char *parent = dirs[d].path;
        if (strlen(parent) == plen && strncmp(parent, dirs[e].path, plen) == 0
                && strcmp(slash + 1, name) == 0) return -2;
    }
    return -1;
}

static void write_file(int f)
{
    char p[PATH_LEN]; FIL fil; UINT bw; uint8_t buf[4096];
    fpath(p, f);
    int fr = f_open(&fil, p, FA_WRITE | FA_CREATE_NEW);
    if (fr) fail(2, "f_open(create)", fr);
    for (uint32_t off = 0; off < files[f].size; ) {
        uint32_t n = files[f].size - off; if (n > sizeof buf) n = sizeof buf;
        for (uint32_t i = 0; i < n; i++) buf[i] = pat(files[f].tag, off + i);
        fr = f_write(&fil, buf, n, &bw);
        if (fr || bw != n) fail(2, "f_write", fr);
        off += n;
    }
    fr = f_close(&fil);
    if (fr) fail(2, "f_close", fr);
}

static int new_file(int d)
{
    if (nfiles >= MAX_FILES) return -1;
    int f = nfiles;
    do make_name(files[f].name); while (name_in_dir(files[f].name, d) != -1);
    files[f].dir = d; files[f].size = (uint32_t)pick(0x7fffffff); files[f].alive = 1;
    files[f].tag = (uint32_t)rnd();
    nfiles++;
    return f;
}

static int new_dir(int parent)
{
    if (ndirs >= MAX_DIRS) return -1;
    int d = ndirs;
    for (;;) {
        char name[NAME_LEN];
        /* Folder names as people give them, long enough to need two name entries now and then. */
        static const char *w[] = { "Holidays", "Family", "Cats", "Receipts", "Screens", "2024", "Best of the summer trip" };
        snprintf(name, sizeof name, "%s %d", w[pick(7)], pick(100));
        if (name_in_dir(name, parent) != -1) continue;
        snprintf(dirs[d].path, PATH_LEN, "%s/%s", parent == 0 ? "" : dirs[parent].path, name);
        break;
    }
    char p[PATH_LEN]; snprintf(p, sizeof p, "0:%s", dirs[d].path);
    int fr = f_mkdir(p);
    if (fr) fail(2, "f_mkdir", fr);
    dirs[d].alive = 1; ndirs++;
    return d;
}

/* Every folder listed through FatFs must hold exactly what the model says, and every
 * folder the model has must open. The second half is the #208 symptom itself. */
static void compare_all(void)
{
    static char seen[MAX_FILES];
    for (int d = 0; d < ndirs; d++) {
        if (!dirs[d].alive) continue;
        char p[PATH_LEN]; DIR dj; FILINFO fno;
        snprintf(p, sizeof p, "0:%s", d == 0 ? "/" : dirs[d].path);
        int fr = f_opendir(&dj, p);
        if (fr) { printf("MISSING folder %s fr=%d\n", dirs[d].path, fr); fail(3, "folder gone", fr); }
        memset(seen, 0, sizeof seen);
        int subdirs = 0;
        for (;;) {
            fr = f_readdir(&dj, &fno);
            if (fr) fail(2, "f_readdir", fr);
            if (fno.fname[0] == 0) break;
            if (fno.fattrib & AM_DIR) { subdirs++; continue; }
            int f = name_in_dir(fno.fname, d);
            if (f < 0) { printf("UNEXPECTED %s in %s\n", fno.fname, dirs[d].path); fail(3, "stray entry", 0); }
            if (seen[f]++) { printf("TWICE %s in %s\n", fno.fname, dirs[d].path); fail(3, "duplicate entry", 0); }
            if (fno.fsize != files[f].size) {
                printf("SIZE %s in %s: %llu, model %u\n", fno.fname, dirs[d].path,
                       (unsigned long long)fno.fsize, files[f].size);
                fail(3, "size changed", 0);
            }
        }
        f_closedir(&dj);
        int want_dirs = 0;
        for (int e = 0; e < ndirs; e++) {
            if (!dirs[e].alive || e == 0 || e == d) continue;
            const char *slash = strrchr(dirs[e].path, '/');
            size_t plen = (size_t)(slash - dirs[e].path);
            const char *parent = d == 0 ? "" : dirs[d].path;
            if (strlen(parent) == plen && strncmp(parent, dirs[e].path, plen) == 0) want_dirs++;
        }
        if (subdirs != want_dirs) {
            printf("SUBDIRS in %s: %d, model %d\n", dirs[d].path, subdirs, want_dirs);
            fail(3, "folder count", 0);
        }
        for (int f = 0; f < nfiles; f++)
            if (files[f].alive && files[f].dir == d && !seen[f]) {
                printf("LOST %s from %s\n", files[f].name, dirs[d].path);
                fail(3, "file gone", 0);
            }
    }
}

static void read_back_all(void)
{
    uint8_t buf[4096];
    for (int f = 0; f < nfiles; f++) {
        if (!files[f].alive) continue;
        char p[PATH_LEN]; FIL fil; UINT br;
        fpath(p, f);
        int fr = f_open(&fil, p, FA_READ);
        if (fr) { printf("OPEN %s\n", p); fail(3, "file will not open", fr); }
        for (uint32_t off = 0; off < files[f].size; ) {
            uint32_t n = files[f].size - off; if (n > sizeof buf) n = sizeof buf;
            fr = f_read(&fil, buf, n, &br);
            if (fr || br != n) fail(3, "short read", fr);
            for (uint32_t i = 0; i < n; i++)
                if (buf[i] != pat(files[f].tag, off + i)) { printf("DATA %s @%u\n", p, off + i); fail(3, "content changed", 0); }
            off += n;
        }
        f_close(&fil);
    }
}

int main(int argc, char **argv)
{
    if (argc < 3) { fprintf(stderr, "usage: movestress IMAGE SEED [options]\n"); return 1; }
    long mkfs_au = -1, ndir0 = 6, nfile0 = 300, nops = 2000, every = 25, maxsize = 20000;
    for (int i = 3; i + 1 < argc; i += 2) {
        long v = atol(argv[i + 1]);
        if      (!strcmp(argv[i], "--mkfs"))    mkfs_au = v;
        else if (!strcmp(argv[i], "--dirs"))    ndir0 = v;
        else if (!strcmp(argv[i], "--files"))   nfile0 = v;
        else if (!strcmp(argv[i], "--ops"))     nops = v;
        else if (!strcmp(argv[i], "--check"))   every = v;
        else if (!strcmp(argv[i], "--maxsize")) maxsize = v;
        else { fprintf(stderr, "unknown option %s\n", argv[i]); return 1; }
    }
    rng = 0x9E3779B97F4A7C15ull ^ (uint64_t)atoll(argv[2]) * 0xBF58476D1CE4E5B9ull;
    if (!rng) rng = 1;
    if (host_disk_open(argv[1]) != 0) { perror(argv[1]); return 1; }

    int fr;
    if (mkfs_au >= 0) {
        /* As jni_volume.cpp formats an exFAT vault: FM_EXFAT|FM_SFD, one FAT. */
        static BYTE work[4096];
        MKFS_PARM opt = { FM_EXFAT | FM_SFD, 1, 0, 0, (DWORD)mkfs_au };
        fr = f_mkfs("0:", &opt, work, sizeof work);
        if (fr) fail(2, "f_mkfs", fr);
    }
    fr = f_mount(&fs, "0:", 1);
    if (fr) fail(2, "f_mount", fr);
    if (fs.fs_type != FS_EXFAT) { printf("not exFAT (%d)\n", fs.fs_type); return 1; }

    strcpy(dirs[0].path, ""); dirs[0].alive = 1; ndirs = 1;   /* the root */
    for (int i = 0; i < ndir0; i++) new_dir(pick(ndirs) < 2 ? 0 : pick(ndirs));
    for (int i = 0; i < nfile0; i++) {
        int f = new_file(pick(ndirs));
        files[f].size = (uint32_t)pick((int)maxsize + 1);
        write_file(f);
    }
    compare_all();

    long moves = 0, replaces = 0, renames = 0, deletes = 0, mkdirs = 0, creates = 0;
    for (op_no = 1; op_no <= nops; op_no++) {
        int r = pick(100);
        int f; do f = pick(nfiles); while (!files[f].alive);
        char from[PATH_LEN], to[PATH_LEN];
        fpath(from, f);
        if (r < 80) {                                       /* a move to another folder */
            int d; do d = pick(ndirs); while (!dirs[d].alive || d == files[f].dir);
            int clash = name_in_dir(files[f].name, d);
            if (clash == -2) continue;                       /* a folder of that name: the app refuses */
            if (clash >= 0) {                                /* "Replace": unlink, then rename */
                char victim[PATH_LEN]; fpath(victim, clash);
                fr = f_unlink(victim);
                if (fr) fail(2, "f_unlink(replace)", fr);
                files[clash].alive = 0; replaces++;
            }
            snprintf(to, sizeof to, "0:%s/%s", dirs[d].path, files[f].name);
            fr = f_rename(from, to);
            if (fr) { printf("%s -> %s\n", from, to); fail(2, "f_rename(move)", fr); }
            files[f].dir = d; moves++;
        } else if (r < 88) {                                 /* a rename in place */
            char name[NAME_LEN];
            do make_name(name); while (name_in_dir(name, files[f].dir) != -1);
            snprintf(to, sizeof to, "0:%s/%s", dirs[files[f].dir].path, name);
            fr = f_rename(from, to);
            if (fr) fail(2, "f_rename(name)", fr);
            strcpy(files[f].name, name); renames++;
        } else if (r < 93) {                                 /* a new photo arrives */
            int nf = new_file(pick(ndirs));
            if (nf >= 0) { files[nf].size = (uint32_t)pick((int)maxsize + 1); write_file(nf); creates++; }
        } else if (r < 98) {                                 /* one is deleted */
            fr = f_unlink(from);
            if (fr) fail(2, "f_unlink", fr);
            files[f].alive = 0; deletes++;
        } else {                                             /* a new folder */
            if (new_dir(pick(ndirs)) >= 0) mkdirs++;
        }
        if (op_no % every == 0) compare_all();
    }
    compare_all();
    read_back_all();
    fr = f_unmount("0:");
    host_disk_close();
    int alive = 0; for (int f = 0; f < nfiles; f++) alive += files[f].alive;
    printf("OK moves=%ld replaces=%ld renames=%ld creates=%ld deletes=%ld mkdirs=%ld dirs=%d files=%d\n",
           moves, replaces, renames, creates, deletes, mkdirs, ndirs, alive);
    return 0;
}
