# Arcanum Security Audit

**Date:** 2 December 2026
**Auditor:** Claude Opus 5.5
**Type:** Leak and data-loss audit of everything built since v1.7.0 (sixth in series; follows 16, 19 and 20 June, 9 September and 18 October 2026)
**Scope:** 53 commits, 145 files, ~4,000 inserted lines between `v1.7.0` and `28bc737` - opened as a step of preparing the 1.7.1 release

---

## Goal

The question of the last two audits, **can anything that belongs inside a vault get out of it?**, and a second one this cycle made necessary: **can a file be lost?** New ways to copy, move and import came in, and several of them end by deleting the original. A fingerprint switch came in too, so the way into the app was read again from the start.

---

## Threat Model

**Primary attacker:** someone who has the phone and can unlock it, but does not know Arcanum's PIN. **Secondary:** someone with a copy of what is on the phone (app-private storage, a bug report, an `adb logcat` capture), and another app installed on it. **And no attacker at all:** an ordinary operation that deletes the only good copy of a file.

**Out of scope:** the cryptography (unchanged since v1.7.0), rooted-device attacks against the Keystore, and the purely visual changes of the cycle, which were not read line by line.

---

## Method

- `git diff v1.7.0..28bc737` for the file set, then a reading of every changed path that authenticates, imports, copies, moves or deletes. The findings came from **reading**; what was then run is said under each one.
- Every line added to Kotlin between `v1.7.0` and the `v1.7.1` tag searched for logging (`Log.*`, `println`, `printStackTrace`) and clipboard use. **Measured: none.**
- The native library inside the **published** 1.7.1 APK searched for the ext4 driver's debug strings, with the debug library as the control.
- Each shipped finding looked up in the tagged sources, to say how long it had been there.

---

## Summary of Findings

| ID | Description | Severity | In a release before 1.7.1 | Status |
|----|-------------|----------|---------------------------|--------|
| H-1 | A fingerprint newly added to the phone could open the app without the PIN | High | 1.5.0 to 1.7.0 | FIXED (`162abea`) |
| H-2 | Importing a folder with "Delete source files after import" deleted what had not come in | High | yes, to 1.7.0 | FIXED (`fa25a74`), device-verified |
| H-3 | A move to another vault deleted the original without checking the copy | High | yes, to 1.7.0 | FIXED (`8ca56fa`), unit-tested |
| M-1 | Turning fingerprint unlock on did not ask for the PIN | Medium | no | FIXED (`81ebcce`) |
| L-1 | Originals that could not be deleted went unmentioned when an import was stopped or failed | Low | no | FIXED (`54e4623`) |
| L-2 | Empty files were counted as imported and never made | Low | yes, to 1.7.0 | FIXED (`611a3cb`) |
| L-3 | After a new fingerprint, no vault could save its password behind the fingerprint again | Low | yes, to 1.7.0 | FIXED (`89d690a`) |

No Critical findings. All seven are fixed in 1.7.1. M-1, L-1 and one half of H-3 were introduced in this cycle and never shipped.

---

## Findings

### High

#### H-1: A newly added fingerprint could open the app without the PIN

- **Files:** `setup/PinEntryViewModel.kt` (`authenticate`), `core/security/AppEntryBiometricManager.kt`
- **Description:** adding a finger in Android invalidates the Keystore key behind app entry, as intended, and the app then cleared its unlock token. The setting stayed on, though, and the PIN screen treated "on, but no token" as a first run: the next successful fingerprint was **registered** and let in. The path was a migration for installs older than the Keystore binding (#89).
- **Impact:** it defeated `setInvalidatedByBiometricEnrollment` for app entry. It needed the phone's own PIN or password, which Android asks for before adding a finger, and app-entry fingerprint turned on. It gave the vault list and any vault already mounted. A closed vault still needed its own password or its own Keystore-bound fingerprint, whose key is invalidated the same way.
- **Fix applied:** the PIN screen never registers anything. With no valid token the setting turns itself off and the PIN is the only way in; it is turned on again from Settings > Security, inside the app.
- **Verification:** on a phone, with the token's file deleted through `run-as` while the setting was on: no fingerprint prompt, PIN only, and the setting was off afterwards. **Not checked: really adding a finger in Android.**

#### H-2: Importing a folder deleted what had not come in

- **File:** `arcanum/files/ui/FileManagerViewModel.kt` (`importFolderRecursive` and its caller)
- **Description:** with **Delete source files after import** on, the source folder was deleted as a whole when at least one file had come in and no write had failed. Files answered with **Skip** were not looked at, and neither were children with no usable name or files that would not open.
- **Impact:** loss of the only copy of those files.
- **Fix applied:** what was left out is counted, a subfolder that would not list included, and the folder is deleted only when everything in it came in.
- **Verification:** on a phone, the source watched over adb: kept whole with one file skipped, deleted with none.

#### H-3: A move to another vault deleted the original unchecked

- **Files:** `arcanum/files/ui/FileManagerViewModel.kt` (`moveFile`), `arcanum/files/VaultFileCopy.kt` (new)
- **Description:** the native read returns an empty array, not null, when a file will not open, and the loop took any short read for the end of the file. The original was then deleted whatever had been written. The gallery's new Move (`a9c3a79`, never shipped) made it easier to reach: it passed the size from the media index, which can be older than the file.
- **Impact:** loss of part or all of a file that could not be read properly.
- **Fix applied:** one `VaultFileCopy` for the move and both copies. An empty read before the end is a failure, the bytes written must equal the size, and sizes come from the vault. The original is deleted only after that.
- **Verification:** `VaultFileCopyTest`, 8 tests; 6 of them fail on the old loop, and deliberately broken versions of the new one are caught. Ordinary moves were walked on a phone. A file that cannot be read was not staged on a phone.

### Medium

#### M-1: Turning fingerprint unlock on did not ask for the PIN

- **File:** `settings/SecuritySettings.kt`
- **Description:** the new switch (#198) needed only an open app and an enrolled finger. The way it replaced had verified the PIN, and changing the PIN asks for the current one.
- **Impact:** a moment with an unlocked app was enough to add a lasting way in.
- **Fix applied:** the switch asks for the PIN first. Walked on a phone.

### Low

#### L-1: Kept originals went unmentioned after a stopped or failed import

- **File:** `arcanum/files/ui/FileManagerViewModel.kt`
- **Description:** some apps and cloud drives do not let their files be deleted. Only a finished import said how many originals were still outside the vault.
- **Fix applied:** a stopped or failed import says it too, as its own notification. **Not checked on a phone.**

#### L-2: Empty files were never made

- **File:** `arcanum/files/ui/FileManagerViewModel.kt`
- **Description:** a 0-byte file was counted as imported and never created, and a move to another vault deleted its original. Nothing but a name could be lost.
- **Fix applied:** import makes the file (`611a3cb`), and so does a move or a copy (`8ca56fa`).

#### L-3: A vault's fingerprint could not be saved again

- **File:** `core/security/BiometricCryptoManager.kt`
- **Description:** the per-vault key was correctly refused after a new finger, but it was never removed, so saving a fingerprint failed for every vault from then on. It failed closed: nothing opened that should not have.
- **Fix applied:** saving drops the dead key and the credentials it had encrypted, which nothing can read any more, and makes a new key. **Not checked on a phone: it needs a finger really added.**

---

## Part-by-Part Notes

### Part 1 - The system log

**Clean, measured.** No logging was added in Kotlin or in the native code. `libarcanum-native.so` from the published APK (sha256 `b0be001b6d50d2ec62a3f37fdb4dbecd631f0bfb8c71f3e41094034d2d20b372`) holds **0** of the ext4 driver's `resolve '` / `unlink '` strings and of its `Arcanum-ext4` tag, for both ABIs; the same search finds **11** lines in the arm64 debug library.

### Part 2 - What other apps can reach

**Clean.** No manifest changed, so no new permission and no new exported component. **Import from an app** sends a chooser that carries only the type `*/*`, and reads what comes back as a copy.

### Part 3 - What is written outside a vault

**Clean, by reading.** The new settings (the fingerprint switch, the video loop, the music repeat) hold nothing of a vault. The settings backup leaves the fingerprint switch out, so a restored phone does not arrive with it on.

### Part 4 - The native layer

Three files changed: `fatfs/ff.c`, `jni_files.cpp` and the new `vault_path.h`. They carry the FatFs author's R0.16 patch 2 (without its exFAT size floor) and the refusal to move a folder into itself (#208). Their stands are in `tools/fatfs`. This audit did not repeat that work.

### Part 5 - Dependencies

Lottie is gone and nothing was added.

---

## How Long the Shipped Ones Were There

Read from the tagged sources, not reproduced on old builds. The registration on the PIN screen (H-1) is in 1.5.0 and not in 1.4.1. The unchecked delete after a move (H-3) and the whole-folder delete (H-2) are both in 1.4.1 already; earlier releases were not dated. L-2 and L-3 were not dated.

---

## Release Readiness Assessment

**Verdict: 1.7.1 is safe to ship, and 1.7.0 and earlier should be updated.**

189 unit tests pass. What is still unproven is said above: a finger really added in Android (H-1, L-3), an unreadable file during a move (H-3), and the message after a stopped import (L-1).

---

## Conclusion

Nothing that belongs in a vault was found leaving it. What the audit found instead was the app trusting a step it had not checked: that a short read was the end of a file, that a folder without errors was a folder that came in, and that a missing token meant a first run. Three of the seven had shipped with High severity, and the oldest of them predates the audits of September and October, which asked only what leaks out.
