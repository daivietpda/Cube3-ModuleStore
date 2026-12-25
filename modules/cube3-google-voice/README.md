# Fire TV Cube 3 - Google Voice Search

A Magisk module for the Fire TV Cube 3rd gen (`gazelle`) that makes the remote's Alexa button open Google Voice Search 2.2 instead of Alexa. Used on one Cube 3 (Fire OS PS7718.5826N, Magisk 30.7); marked experimental in the store catalog.

- **Hold the button and talk into the remote**, as with Alexa. This also works with the Cube's own microphones muted, from the screensaver and while the Cube is asleep.
- **Tap the button (under half a second)** and Google listens through the Cube's own microphones instead.
- Saying "Alexa" to the Cube still calls Alexa.
- **Films open in Nuvio and Netflix:** next to the YouTube row, the results have a row of films for each of these apps that is on the Cube. See [Rows for apps](#rows-for-apps).
- **TV channels open in TiviMate, FPT Play and TV360:** say "VTV1" and choose where to watch it, or have the channel open at once. See [TV channels](#tv-channels).
- **Settings on the TV:** the module's Action opens a screen that turns each row, opening channels at once and the opening sound on or off.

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

- **Show results from:** one switch for each app that is on the Cube, see below. An app you install later shows up by itself, and one that is not there is not listed. *Other apps* opens Google's own list for apps that bring a search of their own, such as Spotify. The YouTube row comes from Google's servers and cannot be turned off.
- **Open the channel at once:** off after install. Each press moves on to the next of TiviMate, FPT Play and TV360 that is on the Cube and has its row on, then back to off. See [TV channels](#tv-channels).
- **Sound when Google opens:** on after install. From a shell: `sh /data/adb/modules/cube3_google_voice/action.sh on` (or `off`, `status`).
- **Microphone:** not in the app. `mic.conf` in the module folder (`/data/adb/modules/cube3_google_voice`) holds `remote` (default, as described above) or `cube`, which always listens through the Cube and has not been tested. It is read when Google Voice Search starts.

*Tiếng Việt:* Chạy **Action** của module (trong Cube3 Module Store hoặc Magisk) để mở trang cài đặt trên TV: bật tắt hàng kết quả của từng app đã cài (app chưa cài thì không hiện ra, cài xong tự có), chọn app để mở luôn kênh TV, và bật tắt tiếng "bing" khi mở Google. Có tác dụng ngay, không cần khởi động lại. Hàng YouTube do Google đưa ra nên không tắt được.

An update keeps all settings.

Removing the module and restarting gives the button back to Alexa.

## Rows for apps

Say a title, in English or Vietnamese, also as "tìm phim ..." or "watch the movie ...". An app that is not on the Cube gets no row, and when none is there nothing is sent.

- **Nuvio** ([Nuvio Arc](https://github.com/ysosrs123/NuvioTV-Fork) or [the original](https://github.com/NuvioMedia/NuvioTV)): the first card, *Search in Arc*, opens Arc's own search with your words, so it also covers your addons; the original cannot be opened this way. After it come up to nine films and series, which open in Arc, or in the original when Arc is not installed. Obscure ones without a poster are left out, because Nuvio cannot open most of them. A film in the row may still have no source in your addons.
- **TiviMate, FPT Play and TV360:** TV channels, see [below](#tv-channels). FPT Play's row ends with *Search in FPT Play*, which opens its own search with your words. TV360's row also has the films of its public pages, from a list that the app renews once a week.
- **Netflix:** films and series that Netflix has in your country; choosing one opens its page in Netflix. A film that Wikidata has no Netflix number for is missing, which is most likely for new and local ones.

Where the rows come from:

| Server | Gets | For |
| --- | --- | --- |
| [Cinemeta](https://v3-cinemeta.strem.io/manifest.json), Stremio's public film catalogue | **the words you say**, without an account or a device name | the list of films |
| metahub.space | the films in the list | posters |
| netflix.com | the Netflix numbers of films in the list, only with the Netflix row on | whether your country has them |
| tv360.vn | the numbers of films in the list, only with the TV360 row on; its list of channels is read once a week | whether TV360 still has them |
| [This repository](https://github.com/daivietpda/Cube3-ModuleStore/tree/main/modules/cube3-google-voice/app/assets) (raw.githubusercontent.com) | nothing about you; once a week, only the lists of FPT Play and TV360 that are on the Cube with their row on | FPT Play's channels, TV360's films |
| The channel's logo address | nothing about you | logos; TiviMate's come from where your playlist says |
| [Wikidata](https://www.wikidata.org) | nothing about you; a table of all films once a week, only with the Netflix row on | Netflix numbers |

*Tiếng Việt:* Mỗi app Nuvio (Arc hoặc bản gốc) và Netflix có trên Cube được thêm một hàng phim. Ở hàng Nuvio, thẻ đầu "Tìm trong Arc" mở trang tìm kiếm của Arc. Hàng Netflix chỉ hiện phim xem được ở nước bạn; phim mới hoặc phim ít người biết có thể thiếu vì chưa có mã Netflix trên Wikidata. Câu bạn nói cũng được gửi tới Cinemeta để lấy danh sách phim.

## TV channels

Say a channel's name, as "VTV1", "VTV ba", "kênh Discovery" or "open channel HBO". Each of these apps that is on the Cube and has the channel gets a row:

| App | Channels | Opening one |
| --- | --- | --- |
| TiviMate (`ar.tvplayer.tv`, tried with 6.0.0) | those of your own playlists that are on, except hidden ones | about 6 seconds. TiviMate offers no way in, so the module restarts it and types the channel's number. Afterwards its guide shows "All channels". While TiviMate records it is not restarted, and opening may fail |
| FPT Play (`net.fptplay.ottbox`, 7.35.12) | 93, renewed weekly | opens the channel's link |
| TV360 (`com.viettel.tv360.tv`, 6.2) | about 180, renewed weekly | opens the channel's screen. "Needs a plan" is TV360's own mark |

An account or a plan that the app asks for is still needed.

**Open the channel at once** (in the settings) skips the choice: say "VTV1" and it starts in the app you picked. Add "trên TV360" or "on FPT Play" to use another one for once. Only a name that is surely a channel does this: one with a number (VTV3, HTV7), a call sign (HBO, ANTV), or any channel after "kênh", "mở", "channel" or "open". Otherwise, and when several channels fit, you get the results as usual.

*Tiếng Việt:* Nói tên kênh như "VTV1", "VTV ba", "kênh Discovery": TiviMate, FPT Play và TV360 có trên Cube được thêm một hàng kênh. Trong cài đặt, mục **Mở luôn kênh** cho chọn một app; từ đó nói "VTV1" là kênh mở ngay, không phải chọn. Muốn mở ở app khác thì nói thêm "trên TV360", "trên FPT Play"... TiviMate không cho app khác mở kênh nên module phải khởi động lại nó rồi bấm số kênh, mất khoảng 6 giây. Tài khoản và gói cước của từng app vẫn cần như bình thường.

## How it works

- **Permission.** At every boot Fire OS takes the microphone permission away from apps that are not system apps. The module adds the app as a system app and grants the permission.
- **Button.** `jni/voicekey.cpp` watches the button and opens Google Voice Search as it goes down, ending the screensaver first. It sets `debug.ignore.search_intent`, which makes Fire OS skip Alexa for that button. When it is not running, the button belongs to Alexa again.
- **Microphone.** Fire OS connects the app to the remote, which only sends sound while the button is held. `jni/google_voice.cpp` is a Zygisk library, loaded into Google Voice Search only. It adds silence once the remote stops sending, so Google knows you have finished, and switches to the Cube's microphones when the button is not held.
- **Opening sound.** When it is off, the same library hands the app `silence.wav` in place of its own `voice_open.wav`. The APK is not changed, and the app's other sounds stay.
- **Rows for apps.** Google Voice Search asks everything that has registered with Android's search, and none of these apps has. `app/` is the Voice Search app: it registers one search per row, answers with films or channels and passes the chosen one on to its app. Netflix numbers come from Wikidata; `app/assets/netflix.csv` is the first copy.
- **One version for every country.** What you see goes by the apps on the Cube, not by the country: a row whose app is missing answers nothing, asks no server and is not in the settings.
- **Lists.** The APK brings a first copy of each. FPT Play's channels and TV360's films are renewed once a week from `app/assets/` on this repository's `main` branch, TV360's channels from tv360.vn. A list that is broken or suddenly less than half as long is refused; then, or without a connection, the old one stays and the next try is a day later.
- **Channels.** `tivimate.sh` copies TiviMate's database to memory, reads names, logos and numbers from it (never the playlist's address) and deletes the copy. To open one it sets TiviMate to "All channels", starts it, types the number and checks in Android's media session that the right channel plays. `open.sh` starts TV360's screens, which only root may do. FPT Play opens links of its web site by itself.
- **Settings.** Turning a row off disables its search in Android, so Google stops asking it. What needs root (the opening sound, TiviMate and TV360) the app writes as a wish to a file in its own folder; `settings.sh`, started by root, checks it and acts on it.

## Build

`./build.sh` makes the zip in `dist/`. It needs the Android NDK, the Android SDK, a JDK and python3. The app is signed with the key in `APP_KEYSTORE` (password in `APP_KEYSTORE_PASS`), or with a throwaway key when that is not set. Run `app/netflix-ids.sh` and `app/tv360-lists.py` (an hour) before a release to renew the tables of Netflix and TV360. `app/assets/fptplay-channels.tsv` was made by hand from FPT Play's web site.

Installed modules (v0.7.0 and newer) read `app/assets/fptplay-channels.tsv` and `app/assets/tv360-films.tsv` from `main`, so a push there reaches everyone within a week, without a release. Keep their place and format (`number TAB name TAB picture TAB 1 when free`); a new format needs a new file name. `app/build.sh` runs the same check as the app.

To add a row for another app: a class like `NetflixRow.java`, or `FptPlayRow.java` for channels, in `Row.ALL`, an alias in `AndroidManifest.xml`, a `res/xml/row_*.xml`, an icon and a label. Its switch then shows up by itself on devices that have the app.

## License

MIT, see [LICENSE](LICENSE). `jni/zygisk.hpp` is John Wu's Zygisk API header under its own license. Google Voice Search belongs to Google and is not part of this repository. This project is not affiliated with Google, Amazon, Netflix, Nuvio, Stremio, TiviMate, FPT, Viettel or Wikidata. The Netflix table is [CC0](https://creativecommons.org/publicdomain/zero/1.0/) data from Wikidata.
