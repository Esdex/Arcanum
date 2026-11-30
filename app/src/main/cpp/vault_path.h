/*
 * Arcanum - VeraCrypt-compatible encrypted vault manager for Android
 *
 * Copyright (C) 2026 Esdex
 * Licensed under Apache License 2.0
 * SPDX-License-Identifier: Apache-2.0
 */
#pragma once

#include <stdbool.h>
#include <string.h>

/*
 * Whether `path` lies inside `folder` - strictly inside, not `folder` itself, which a
 * rename may well name again to change the case of its letters. Letters compare without
 * case, as FAT and exFAT names do; non-ASCII ones compare as written, which is how the
 * app's own listings hand them back.
 *
 * Kept free of FatFs and JNI so the host stand (tools/fatfs) builds the same lines the
 * app runs.
 */
static inline bool vault_path_is_inside(const char *path, const char *folder)
{
    size_t n = strlen(folder);
    while (n > 1 && folder[n - 1] == '/') n--;      /* "/Photos/" names "/Photos" */
    if (n == 1 && folder[0] == '/') return path[0] == '/' && path[1] != '\0';
    if (strlen(path) <= n || path[n] != '/') return false;
    for (size_t i = 0; i < n; i++) {
        unsigned char a = (unsigned char)path[i], b = (unsigned char)folder[i];
        if (a >= 'a' && a <= 'z') a = (unsigned char)(a - 32);
        if (b >= 'a' && b <= 'z') b = (unsigned char)(b - 32);
        if (a != b) return false;
    }
    return true;
}
