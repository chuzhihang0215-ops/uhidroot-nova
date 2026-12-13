# uhidroot

[中文](README.md)

Temporary root for OnePlus / OPPO / realme devices without unlocking the bootloader, based on CVE-2026-99491 and CVE-2026-98499. Reported success rate above 95%, about 3 seconds on the fast path.

## What's inside

| Module | Description |
|---|---|
| Calibration engine | Extracts the kernel from `boot.img`, recovers kallsyms with a custom locator, parses BTF, and generates a 104-key profile — fully offline, no PC needed |
| Execution backend | Command assembly, parameter injection, late-load handoff, guard unloading, exit-code semantics (0 / 4 / other) |
| Exploit integration | Integrates the CVE-2026-99491 native payload (`tool`): offset injection, process orchestration, failure cleanup |
| Device & profile management | 23 built-in kernel-build profiles, selection by `uname -r`, import/export/rename/delete, OTA and `boot.img` parsing |
| UI | Jetpack Compose (based on YuKongA/ghostlock-app), Shizuku channel and execution logs |

## Vulnerabilities

| ID | Location | Purpose |
|---|---|---|
| **CVE-2026-99491** | Use-after-free of the wacom sibling `input_dev` in `/dev/uhid` | Kernel arbitrary write / privilege escalation |
| **CVE-2026-98499** | ToolSerial out-of-bounds read | KASLR base leak |

The exploit chain and native payload come from [woshigenm/CVE-2026-99491](https://github.com/woshigenm/CVE-2026-99491) (5.15 reference implementation); the UI and architecture are based on [YuKongA/ghostlock-app](https://github.com/YuKongA/ghostlock-app) (Apache-2.0). On-device calibration, profile generation, the execution backend, and guard handling are original work in this project.

## Supported devices

23 built-in kernel-build profiles covering 13 models (OnePlus / OPPO / realme, SM8750 family), including OnePlus 13 / 13T / Ace 5 Pro, OPPO Find X8 Ultra / Find N5, and realme GT7 Pro. Profiles are matched exactly by `uname -r` at runtime; on a miss the app refuses to run and asks you to parse a `boot.img` first. See [docs/supported-devices.md](docs/supported-devices.md) for the full list.

## Manager support

- Official KernelSU / SukiSU Ultra: uses `libksud.so` from the manager APK directly.
- SukiSU Nova (`com.sukisu.nova`): its native library name is randomized, so the app and `late-load.sh` identify ksud by content (`late-load` + embedded `_kernelsu.ko`) and confirm with `--version` before running it as uid 0.
- "Auto" picks the installed manager by built-in priority, including Nova-only setups.

On locked devices, `late-load.sh` first unloads `oplus_secure_guard_new` (measured exposure window ~60 ms) so ksud is not killed; if unloading fails, the app reports `[warn]` and exits with code 4 instead of pretending success.

## Build

Requires `local.properties` (`sdk.dir=…`) or `ANDROID_HOME` pointing to the Android SDK.

```bash
./gradlew testDebugUnitTest     # 87 test cases
./gradlew assembleDebug         # debug build (fixed debug certificate)
```

Release builds require signing keys via environment variables (`KEYSTORE_PATH`, `KEYSTORE_PASS`, `KEY_ALIAS`, `KEY_PASSWORD`); without them the build fails rather than falling back to the debug certificate.

## Risk

Kernel-side operations can cause reboots, data loss, or an unusable device. For debugging and recovery on your own devices only, at your own risk; check local laws and vendor terms.

## License

GPL-2.0, see [LICENSE](LICENSE), consistent with the upstream CVE-2026-99491 GPL-2.0-only licensing.
