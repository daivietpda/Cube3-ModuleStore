# Fire TV Cube 3 - Google Voice Search

A Magisk module for the Fire TV Cube 3rd gen (`gazelle`) that makes the remote's Alexa button open Google Voice Search 2.2 instead of Alexa. Used on one Cube 3 (Fire OS PS7718.5826N, Magisk 30.7); marked experimental in the store catalog.

- **Hold the button and talk into the remote**, as with Alexa. This also works with the Cube's own microphones muted, from the screensaver and while the Cube is asleep.
- **Tap the button (under half a second)** and Google listens through the Cube's own microphones instead.
- Saying "Alexa" to the Cube still calls Alexa.
- **Films open in Nuvio and Netflix:** next to the YouTube row, the results have a row of films for each of these apps that is on the Cube. See [Rows for apps](#rows-for-apps).
- **Settings on the TV:** the module's Action opens a screen that turns each row and the opening sound on or off.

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

Run the module's **Action** in the Cube3 Module Store or Magisk. It opens the Voice Search app ("Tìm kiếm giọng nói" when the Cube is in Vietnamese) on the TV. Changes work at once, without a restart. The app needs no root permission. Amazon's home screen does not list it, because it is a system app; other launchers may.

- **Show results from:** one switch for each row of films, see below. *Other apps* opens Google's own list for apps that bring a search of their own, such as Spotify. The YouTube row comes from Google's servers and cannot be turned off.
- **Sound when Google opens:** on after install. From a shell: `sh /data/adb/modules/cube3_google_voice/action.sh on` (or `off`, `status`).
- **Microphone:** not in the app. `mic.conf` in the module folder (`/data/adb/modules/cube3_google_voice`) holds `remote` (default, as described above) or `cube`, which always listens through the Cube and has not been tested. It is read when Google Voice Search starts.

*Tiếng Việt:* Chạy **Action** của module (trong Cube3 Module Store hoặc Magisk) để mở trang cài đặt trên TV: bật tắt hàng kết quả của từng app và tiếng "bing" khi mở Google. Có tác dụng ngay, không cần khởi động lại. Hàng YouTube do Google đưa ra nên không tắt được.

An update keeps all settings.

Removing the module and restarting gives the button back to Alexa.

## Rows for apps

Say a title, in English or Vietnamese, also as "tìm phim ..." or "watch the movie ...". An app that is not on the Cube gets no row, and when none is there nothing is sent.

- **Nuvio** ([Nuvio Arc](https://github.com/ysosrs123/NuvioTV-Fork) or [the original](https://github.com/NuvioMedia/NuvioTV)): the first card, *Search in Arc*, opens Arc's own search with your words, so it also covers your addons; the original cannot be opened this way. After it come up to nine films and series, which open in Arc, or in the original when Arc is not installed. Obscure ones without a poster are left out, because Nuvio cannot open most of them. A film in the row may still have no source in your addons.
- **Netflix:** films and series that Netflix has in your country; choosing one opens its page in Netflix. A film that Wikidata has no Netflix number for is missing, which is most likely for new and local ones.

Where the rows come from:

| Server | Gets | For |
| --- | --- | --- |
| [Cinemeta](https://v3-cinemeta.strem.io/manifest.json), Stremio's public film catalogue | **the words you say**, without an account or a device name | the list of films |
| metahub.space | the films in the list | posters |
| netflix.com | the Netflix numbers of films in the list, only with the Netflix row on | whether your country has them |
| [Wikidata](https://www.wikidata.org) | nothing about you; a table of all films once a week, only with the Netflix row on | Netflix numbers |

*Tiếng Việt:* Mỗi app Nuvio (Arc hoặc bản gốc) và Netflix có trên Cube được thêm một hàng phim. Ở hàng Nuvio, thẻ đầu "Tìm trong Arc" mở trang tìm kiếm của Arc. Hàng Netflix chỉ hiện phim xem được ở nước bạn; phim mới hoặc phim ít người biết có thể thiếu vì chưa có mã Netflix trên Wikidata. Câu bạn nói cũng được gửi tới Cinemeta để lấy danh sách phim.

## How it works

- **Permission.** At every boot Fire OS takes the microphone permission away from apps that are not system apps. The module adds the app as a system app and grants the permission.
- **Button.** `jni/voicekey.cpp` watches the button and opens Google Voice Search as it goes down, ending the screensaver first. It sets `debug.ignore.search_intent`, which makes Fire OS skip Alexa for that button. When it is not running, the button belongs to Alexa again.
- **Microphone.** Fire OS connects the app to the remote, which only sends sound while the button is held. `jni/google_voice.cpp` is a Zygisk library, loaded into Google Voice Search only. It adds silence once the remote stops sending, so Google knows you have finished, and switches to the Cube's microphones when the button is not held.
- **Opening sound.** When it is off, the same library hands the app `silence.wav` in place of its own `voice_open.wav`. The APK is not changed, and the app's other sounds stay.
- **Rows for apps.** Google Voice Search asks everything that has registered with Android's search, and neither Nuvio nor Netflix has. `app/` is the Voice Search app: it registers one search per row, answers with films from Cinemeta and passes the chosen one on to its app. Netflix numbers come from Wikidata; `app/assets/netflix.csv` is the first copy.
- **Settings.** Turning a row off disables its search in Android, so Google stops asking it. The opening sound belongs to the module: the app writes its wish to a file in its own folder, and `settings.sh`, started by root, acts on it and answers.

## Build

`./build.sh` makes the zip in `dist/`. It needs the Android NDK, the Android SDK, a JDK and python3. The app is signed with the key in `APP_KEYSTORE` (password in `APP_KEYSTORE_PASS`), or with a throwaway key when that is not set. Run `app/netflix-ids.sh` before a release to renew the Netflix table.

To add a row for another app: a class like `NetflixRow.java` in `Row.ALL`, an alias in `AndroidManifest.xml`, a `res/xml/row_*.xml`, an icon and a label. Its switch then shows up by itself.

## License

MIT, see [LICENSE](LICENSE). `jni/zygisk.hpp` is John Wu's Zygisk API header under its own license. Google Voice Search belongs to Google and is not part of this repository. This project is not affiliated with Google, Amazon, Netflix, Nuvio, Stremio or Wikidata. The Netflix table is [CC0](https://creativecommons.org/publicdomain/zero/1.0/) data from Wikidata.
