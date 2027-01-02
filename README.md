# Cube3 Module Store

A small store app for the **Amazon Fire TV Cube 3rd gen (gazelle)** rooted with Magisk. It lets people without a computer install, update, turn off and remove Magisk modules with the remote.

*Tiếng Việt ở bên dưới.*

## What it does

- Checks the device: Cube 3, root access, Magisk 30+, Zygisk, the Dolby Vision FEL driver.
- Shows the modules in [`catalog/index.json`](catalog/index.json), grouped by category.
- Downloads each zip from its author's own GitHub release, checks its SHA-256, then installs it with `magisk --install-module`.
- Lists every installed module (from `/data/adb/modules`), with turn off, turn on, remove and keep.
- Tells you when a newer version is in the catalog, and reads each module's `updateJson`.
- Asks before restarting the Cube.

## Modules in the store

| Module | Author | License | Source |
| --- | --- | --- | --- |
| Fire TV AV (passthrough + DV FEL) | signde | MIT, GPL kernel helpers, LGPL Frida | [signde/firetv-passthrough](https://github.com/signde/firetv-passthrough) |
| Nuvio DV FEL | kushmint, daivietpda | GPL-2.0-or-later | [Cube3-NuvioPatchModule](https://github.com/daivietpda/Cube3-NuvioPatchModule) |
| Stremio DV FEL | kushmint, daivietpda | GPL-2.0-or-later | [Cube3-StremioPatchModule](https://github.com/daivietpda/Cube3-StremioPatchModule) |
| Kodi DV FEL | kushmint, daivietpda | GPL-2.0-or-later | [Cube3-KodiPatchModule](https://github.com/daivietpda/Cube3-KodiPatchModule) |
| Vietnamese language & region (vi-VN) | daivietpda | MIT | [Cube3-ViVnLocaleModule](https://github.com/daivietpda/Cube3-ViVnLocaleModule) |
| Internal Speaker (test build) | daivietpda | MIT | [modules/cube3-speaker](modules/cube3-speaker) |
| Google Voice Search button (Google's APK not included) | daivietpda | MIT | [modules/cube3-google-voice](modules/cube3-google-voice) |
| USB exFAT | daivietpda | GPL-2.0-or-later (with mkfs.exfat from exfatprogs) | [modules/cube3-exfat](modules/cube3-exfat) |
| Recent Apps | daivietpda | MIT | [modules/cube3-recent-apps](modules/cube3-recent-apps) |
| Hardware Monitor | daivietpda | MIT | [modules/cube3-hardware-monitor](modules/cube3-hardware-monitor) |

The store does not rehost anyone's zip. It downloads the exact file from the author's release and credits the author on the module page. The FEL modules need Fire TV AV (for `dvfel.ko`) and Zygisk.

## Install

**On the Cube, with the Downloader app:** enter the code **`2611205`**. It always gets the newest release.

The code points to `https://github.com/daivietpda/Cube3-ModuleStore/releases/latest/download/Cube3ModuleStore.apk` ([all releases](https://github.com/daivietpda/Cube3-ModuleStore/releases)). Each release also has a `Cube3ModuleStore.apk.sha256` file to check the download against.

**From a computer:**

```sh
adb connect <cube-ip>:5555
adb install -r Cube3ModuleStore.apk
```

Debug builds are available from the **Build** workflow runs (Actions tab, artifact `Cube3ModuleStore-debug`; you need to be signed in to GitHub to download it). The debug build and the signed release build have different signatures: uninstall the debug build once before installing a release.

## The SEI500VT box

`SEI500VTModuleStore.apk`, in the same releases, is this store for the SEI500VT TV box: Android 9, or the Android 10 of its sister SEI500C, where the box calls itself `tai`. It needs a ROM with Magisk. It has its own catalog and shows only modules for that box. It always is at `https://github.com/daivietpda/Cube3-ModuleStore/releases/latest/download/SEI500VTModuleStore.apk`.

Its modules, both by daivietpda under the MIT license: [Google Voice Search and karaoke](modules/sei500vt-google-voice) and [Recent Apps](modules/sei500vt-recent-apps).

*SEI500VT Module Store là bản dành riêng cho box SEI500VT (Android 9 hoặc Android 10 của SEI500C), chỉ hiện module của box này.*

## The DV8535 box (ViettelTV 4K BOX)

`DV8535ModuleStore.apk`, in the same releases, is this store for the DV8535 with Android 12, where the box calls itself `VTTV-SD4K-20`. It needs a ROM with Magisk 27 or newer. It has its own catalog and shows only modules for that box. It always is at `https://github.com/daivietpda/Cube3-ModuleStore/releases/latest/download/DV8535ModuleStore.apk`.

Its modules, both by daivietpda under the MIT license: [Google Voice Search and karaoke](modules/dv8535-google-voice) and [Recent Apps](modules/dv8535-recent-apps).

*DV8535 Module Store là bản dành riêng cho box DV8535 (ViettelTV 4K BOX, Android 12), chỉ hiện module của box này.*

## If a module stops the Cube from starting

Keep ADB debugging on. From a computer:

```sh
adb wait-for-device shell magisk --remove-modules
```

## Development

- Kotlin, Jetpack Compose for TV, [libsu](https://github.com/topjohnwu/libsu) for root, OkHttp, kotlinx.serialization.
- `minSdk 28` (Fire OS 7), `targetSdk 35`. Package `io.github.daivietpda.cube3store`.
- `./gradlew testCube3DebugUnitTest testSei500vtDebugUnitTest testDv8535DebugUnitTest assembleDebug`
- Three stores come from this code: `cube3` (`catalog/index.json`), `sei500vt` (`catalog/sei500vt.json`) and `dv8535` (`catalog/dv8535.json`), see `productFlavors` in `app/build.gradle.kts`. Each shows only the modules whose `devices` name its own device.
- `python3 scripts/check_catalog.py catalog/index.json` checks the catalog and verifies every zip.

### Releasing

Push a tag like `v0.1.0`. The **Release** workflow builds a signed `Cube3ModuleStore.apk`, `SEI500VTModuleStore.apk` and `DV8535ModuleStore.apk` and attaches them to a GitHub Release. It needs these repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

The stable download link for the newest release (for the Downloader code) is:

`https://github.com/daivietpda/Cube3-ModuleStore/releases/latest/download/Cube3ModuleStore.apk`

### Adding a module to the catalog

Add an entry to `catalog/index.json`, `catalog/sei500vt.json` for the SEI500VT box or `catalog/dv8535.json` for the DV8535, with the release zip URL and its SHA-256, then let the **Catalog check** workflow confirm the zip downloads, matches, and that its `module.prop` id and versionCode agree. Only add modules whose author agrees and whose license allows it.

---

## Tiếng Việt

Cube3 Module Store là app cửa hàng module Magisk cho **Fire TV Cube thế hệ 3 (gazelle)** đã root. Người không có máy tính vẫn cài, cập nhật, tắt và gỡ module được bằng remote.

- App tải zip từ đúng release của tác giả, kiểm tra SHA-256, rồi cài bằng `magisk --install-module`.
- Module FEL cho Nuvio, Stremio và Kodi cần Fire TV AV (để có `dvfel.ko`) và Zygisk.
- **Cài bằng app Downloader trên Cube: nhập mã `2611205`.** Mã này luôn tải bản phát hành mới nhất (`releases/latest/download/Cube3ModuleStore.apk`).
- Bản debug lấy từ tab Actions, workflow **Build**, mục artifact `Cube3ModuleStore-debug` (cần đăng nhập GitHub).
- Bản debug và bản release khác chữ ký: gỡ bản debug một lần trước khi cài bản release.
- Nếu module làm Cube không khởi động được, chạy `adb wait-for-device shell magisk --remove-modules` từ máy tính.
