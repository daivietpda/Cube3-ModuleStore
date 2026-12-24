# Fire TV Cube 3 - Google Voice Search

A Magisk module for the Fire TV Cube 3rd gen (`gazelle`) that makes the remote's Alexa button open Google Voice Search 2.2 instead of Alexa. Used on one Cube 3 (Fire OS PS7718.5826N, Magisk 30.7); marked experimental in the store catalog.

- **Hold the button and talk into the remote**, as with Alexa. This also works with the Cube's own microphones muted, from the screensaver and while the Cube is asleep.
- **Tap the button (under half a second)** and Google listens through the Cube's own microphones instead.
- Saying "Alexa" to the Cube still calls Alexa.

Google Play Services is not needed.

## Install

**Google's app is not included.** You need your own APK of Google Voice Search 2.2 for Android TV:

| | |
| --- | --- |
| Package | `com.google.android.katniss` |
| Version | 2.2.0.138699360 (7200019, armeabi-v7a) |
| SHA-256 | `afdfc6adf679dc094a24285c85b7bcd1f3bed7b11f04fc037332c320af85fa4e` |
| Download | [APKMirror](https://www.apkmirror.com/apk/google-inc/google-app-for-android-tv-android-tv/google-app-for-android-tv-android-tv-2-2-2-0-138699360-release/google-app-for-android-tv-2-2-0-138699360-android-apk-download/) |
| Downloader app code | **`7088764`** (opens the APKMirror page above) |

1. On the Cube, open the Downloader app, enter **`7088764`** and download the APK from the page that opens. **Do not install it, and do not delete it**: as a normal app it gets no microphone. You do not have to move it: the installer finds it in any folder and under any name. You can also copy the APK over from a computer.
2. Turn on Zygisk, install the module from the Cube3 Module Store or Magisk, and restart. The installer checks the APK, copies it and stops if it is missing or another version.
3. If the button does nothing right after a restart, press any other key first so the remote reconnects.

Updates reuse the copy inside the installed module, so the downloaded APK is only needed once.

*Tiếng Việt:* Zip không kèm app của Google. Trên Cube, mở app Downloader, nhập mã **`7088764`** rồi tải APK Google Voice Search 2.2 từ trang APKMirror hiện ra. **Không cài và không xoá file APK đó**, cũng không cần chép đi đâu: trình cài tự tìm thấy. Sau đó cài module và khởi động lại. Giữ nút Alexa và nói vào remote; bấm nhanh thì app nghe bằng micro trên thân Cube.

## Settings

- **Opening sound:** run the module's **Action** (in the Cube3 Module Store or Magisk) to turn off the sound Google makes when it opens, and again to turn it back on. It works at once, without a restart. From a shell: `sh /data/adb/modules/cube3_google_voice/action.sh on` (or `off`, `status`). It is on after install. *Tiếng Việt:* chạy **Action** của module để tắt hoặc bật lại tiếng "bing" khi mở Google.
- **Microphone:** `mic.conf` in the module folder (`/data/adb/modules/cube3_google_voice`) holds `remote` (default, as described above) or `cube`, which always listens through the Cube and has not been tested. It is read when Google Voice Search starts.

An update keeps both settings.

Removing the module and restarting gives the button back to Alexa.

## How it works

- **Permission.** At every boot Fire OS takes the microphone permission away from apps that are not system apps. The module adds the app as a system app and grants the permission.
- **Button.** `jni/voicekey.cpp` watches the button and opens Google Voice Search as it goes down, ending the screensaver first. It sets `debug.ignore.search_intent`, which makes Fire OS skip Alexa for that button. When it is not running, the button belongs to Alexa again.
- **Microphone.** Fire OS connects the app to the remote, which only sends sound while the button is held. `jni/google_voice.cpp` is a Zygisk library, loaded into Google Voice Search only. It adds silence once the remote stops sending, so Google knows you have finished, and switches to the Cube's microphones when the button is not held.
- **Opening sound.** When it is off, the same library hands the app `silence.wav` in place of its own `voice_open.wav`. The APK is not changed, and the app's other sounds stay.

## Build

`./build.sh` makes the zip in `dist/`. It needs the Android NDK and python3.

## License

MIT, see [LICENSE](LICENSE). `jni/zygisk.hpp` is John Wu's Zygisk API header under its own license. Google Voice Search belongs to Google and is not part of this repository. This project is not affiliated with Google or Amazon.
