/*
 * Arcanum - VeraCrypt-compatible encrypted vault manager for Android
 *
 * Copyright (C) 2026 Esdex
 * Licensed under Apache License 2.0
 * SPDX-License-Identifier: Apache-2.0
 *
 * Host disk layer for the FatFs stands - PC-only, not shipped in the app. Drive 0 is a
 * plain image file, read and written a sector at a time with no cache of its own, so
 * what the stand sees on disk is exactly what FatFs wrote. The app's own diskio.cpp
 * sits on the encrypted volume and cannot come to the host; FatFs never sees the
 * difference, which is what makes this a fair stand-in.
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>
#include <fcntl.h>

#include "ff.h"
#include "diskio.h"

static int g_fd = -1;
static LBA_t g_sectors;

/* The image the stand works on. Called before f_mount / f_mkfs. */
int host_disk_open(const char *path)
{
    struct stat st;
    g_fd = open(path, O_RDWR);
    if (g_fd < 0 || fstat(g_fd, &st) != 0) return -1;
    g_sectors = (LBA_t)(st.st_size / FF_MAX_SS);
    return 0;
}

void host_disk_close(void)
{
    if (g_fd >= 0) { fsync(g_fd); close(g_fd); }
    g_fd = -1;
}

DSTATUS disk_initialize(BYTE pdrv) { return (pdrv == 0 && g_fd >= 0) ? 0 : STA_NOINIT; }
DSTATUS disk_status(BYTE pdrv)     { return (pdrv == 0 && g_fd >= 0) ? 0 : STA_NOINIT; }

DRESULT disk_read(BYTE pdrv, BYTE *buff, LBA_t sector, UINT count)
{
    if (pdrv != 0 || g_fd < 0 || sector + count > g_sectors) return RES_PARERR;
    ssize_t n = pread(g_fd, buff, (size_t)count * FF_MAX_SS, (off_t)sector * FF_MAX_SS);
    return (n == (ssize_t)count * FF_MAX_SS) ? RES_OK : RES_ERROR;
}

DRESULT disk_write(BYTE pdrv, const BYTE *buff, LBA_t sector, UINT count)
{
    if (pdrv != 0 || g_fd < 0 || sector + count > g_sectors) return RES_PARERR;
    ssize_t n = pwrite(g_fd, buff, (size_t)count * FF_MAX_SS, (off_t)sector * FF_MAX_SS);
    return (n == (ssize_t)count * FF_MAX_SS) ? RES_OK : RES_ERROR;
}

DRESULT disk_ioctl(BYTE pdrv, BYTE cmd, void *buff)
{
    if (pdrv != 0 || g_fd < 0) return RES_PARERR;
    switch (cmd) {
    case CTRL_SYNC:        return RES_OK;
    case GET_SECTOR_COUNT: *(LBA_t *)buff = g_sectors; return RES_OK;
    case GET_SECTOR_SIZE:  *(WORD *)buff = FF_MAX_SS;  return RES_OK;
    case GET_BLOCK_SIZE:   *(DWORD *)buff = 1;          return RES_OK;
    default:               return RES_PARERR;
    }
}

/* A fixed time: the stands compare listings, and a clock would only add noise. */
DWORD get_fattime(void)
{
    return ((DWORD)(2026 - 1980) << 25) | ((DWORD)11 << 21) | ((DWORD)30 << 16);
}
