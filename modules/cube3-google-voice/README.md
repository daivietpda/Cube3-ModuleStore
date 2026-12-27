# Fire TV Cube 3 - Google Voice Search

A Magisk module for the Fire TV Cube 3rd gen (`gazelle`) that makes the remote's Alexa button open Google Voice Search 2.2 instead of Alexa. Used on one Cube 3 (Fire OS PS7718.5826N, Magisk 30.7); marked experimental in the store catalog.

- **Hold the button and talk into the remote**, as with Alexa. This also works with the Cube's own microphones muted, from the screensaver and while the Cube is asleep.
- **Tap the button (under half a second)** and Google listens through the Cube's own microphones instead. With those switched off, a line on the TV tells you to hold the button.
- **Say "OK Google"**, once you have switched it on in the settings. It is off after install. See [OK Google](#ok-google).
- Saying "Alexa" to the Cube still calls Alexa.
- **Films open in Nuvio and Netflix:** next to the YouTube row, the results have a row of films for each of these apps that is on the Cube. See [Rows for apps](#rows-for-apps).
- **TV channels open in TiviMate, FPT Play, TV360 and MyTV:** say "VTV1" and choose where to watch it, or have the channel open at once. See [TV channels](#tv-channels).
- **Apps open by voice:** say "mở Netflix" or "open Spotify", or make a command of your own. See [Opening apps](#opening-apps).
- **Songs and videos play on YouTube:** say "mở bài diễm xưa", "mở video ..." or "play the song ...". See [YouTube](#youtube).
- **Speak instead of typing:** while the Fire TV keyboard is open, the button takes dictation. See [Dictation](#dictation).
- **Voice buttons inside other apps work,** as in Nuvio and FPT Play, once you allow the app the microphone. See [Voice buttons in apps](#voice-buttons-in-apps).
- **Settings on the TV:** the module's Action opens a screen that turns each row, opening channels and videos at once, "OK Google" and the opening sound on or off.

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

- **Apps:** opening apps by voice on or off (on after install), and your own commands, see [Opening apps](#opening-apps).
- **Show results from:** one switch for each app that is on the Cube, see below. An app you install later shows up by itself, and one that is not there is not listed. *Other apps* opens Google's own list for apps that bring a search of their own, such as Spotify. The YouTube row comes from Google's servers and cannot be turned off.
- **Open the channel at once:** off after install. Each press moves on to the next of TiviMate, FPT Play, TV360 and MyTV that is on the Cube and has its row on, then back to off. See [TV channels](#tv-channels).
- **Songs and videos:** play at once (after install), search in YouTube, or off; and in which YouTube app, when both are on the Cube. Only listed with a YouTube app. See [YouTube](#youtube).
- **Dictate into the keyboard:** on after install. When it is off, the button opens Google even while the keyboard is open. See [Dictation](#dictation).
- **Voice button inside other apps:** one switch for each app you installed that asks for the microphone, all off after install. See [Voice buttons in apps](#voice-buttons-in-apps).
- **Say "OK Google":** off after install. When it is on, two more lines set the sensitivity and teach it your voice. See [OK Google](#ok-google).
- **Sound when Google opens:** on after install. From a shell: `sh /data/adb/modules/cube3_google_voice/action.sh on` (or `off`, `status`).
- **Microphone:** not in the app. `mic.conf` in the module folder (`/data/adb/modules/cube3_google_voice`) holds `remote` (default, as described above) or `cube`, which always listens through the Cube and has not been tested. It is read when Google Voice Search starts.

*Tiếng Việt:* Chạy **Action** của module (trong Cube3 Module Store hoặc Magisk) để mở trang cài đặt trên TV: bật tắt hàng kết quả của từng app đã cài (app chưa cài thì không hiện ra, cài xong tự có), chọn app để mở luôn kênh TV, bật tắt gọi "OK Google", chỉnh độ nhạy và dạy giọng cho nó, bật tắt nói thay vì gõ bàn phím, cho phép app khác dùng micro, và bật tắt tiếng "bing" khi mở Google. Có tác dụng ngay, không cần khởi động lại. Hàng YouTube do Google đưa ra nên không tắt được.

An update keeps all settings.

Removing the module and restarting gives the button back to Alexa and takes the microphone away from the apps you allowed it.

## OK Google

Switch on **Say "OK Google"** in the settings. Then say "OK Google", wait until Google has opened, and talk to the Cube.

- **It keeps the Cube's microphones open** all the time while the Cube is awake, also during the screensaver. The sound is looked at on the Cube only, and neither kept nor sent. Google gets sound only after it has opened, as after a press of the button.
- **Do not pause for longer than a second** within what you ask for: Google gets it 1.2 seconds after you fall quiet. In five real searches the results were asked for 1.2 to 1.3 seconds after the last word. The same goes for a tap on the button; with the button held you can take your time.
- It does not listen while the Cube sleeps or while its microphones are switched off.
- Say "OK Google", not "Hey Google": the model knows that one less well. Phones and speakers in the room may answer as well.
- **Say it on its own:** a short pause, "OK Google" in one go, and a pause again. Then a much lower score is enough than in the middle of talk. It opens up to half a second after the words when the score was low.
- **Sensitivity,** set on each Cube: *Normal* opens by mistake the least, *High* needs less than half the score. **Teach it your voice** has you say "OK Google" five times and then sets the listening by it (*Your voice*); it only ever makes it easier to be heard than *Normal*. The Cube remembers a few numbers and keeps no sound.
- **Tested:** one Vietnamese speaker's ten calls from the seat on a second Cube scored enough for *Normal*, and seven of them for version 0.9.0; that is worked out from the scores they got. After teaching it the voice, that Cube heard all three calls that followed. Other voices may do worse. Read Vietnamese without a break (the FLEURS speech set, 74 minutes, each both clean and as in a room) opened Google by mistake 11 times at *Normal* and 25 times at *High*; version 0.9.0 did 27 times. 43 minutes of computer-made English did not.
- When it does not answer, `adb logcat -s VoiceSearch` shows how close it was (it opens from 1) and how loud the sound was. The sound itself is not logged.

*Tiếng Việt:* Bật mục **Gọi "OK Google"** trong cài đặt (mặc định tắt), rồi nói "OK Google", chờ Google mở ra mới nói tiếp. Đừng ngừng quá 1 giây giữa câu, vì im 1,2 giây là Google tìm luôn. Khi bật, micro trên Cube nghe liên tục lúc Cube đang thức, nhưng tiếng chỉ được xử lý ngay trên Cube, không lưu và không gửi đi; chỉ sau khi Google mở ra thì Google mới nhận tiếng. Không nghe khi Cube ngủ hoặc khi micro trên Cube đang tắt. "Hey Google" nhận kém. Câu gọi cần đứng riêng: ngừng một chút, nói "OK Google" liền một hơi, rồi ngừng. Nếu gọi hay không được, vào cài đặt chọn **Dạy giọng** (nói 5 lần, làm trên từng Cube) hoặc đổi **Độ nhạy** sang Cao; mức Cao dễ tự mở nhầm hơn khi trong phòng có người nói chuyện. Điện thoại hay loa trong phòng cũng có thể đáp lại câu này.

## Rows for apps

Say a title, in English or Vietnamese, also as "tìm phim ..." or "watch the movie ...". An app that is not on the Cube gets no row, and when none is there nothing is sent.

- **Nuvio** ([Nuvio Arc](https://github.com/ysosrs123/NuvioTV-Fork) or [the original](https://github.com/NuvioMedia/NuvioTV)): the first card, *Search in Arc*, opens Arc's own search with your words, so it also covers your addons; the original cannot be opened this way. After it come up to nine films and series, which open in Arc, or in the original when Arc is not installed. Obscure ones without a poster are left out, because Nuvio cannot open most of them. A film in the row may still have no source in your addons.
- **TiviMate, FPT Play, TV360 and MyTV:** TV channels, see [below](#tv-channels). FPT Play's row ends with *Search in FPT Play*, which opens its own search with your words. TV360's row also has the films of its public pages, from a list that the app renews once a week.
- **Netflix:** films and series that Netflix has in your country; choosing one opens its page in Netflix. A film that Wikidata has no Netflix number for is missing, which is most likely for new and local ones.

Where the rows come from:

| Server | Gets | For |
| --- | --- | --- |
| [Cinemeta](https://v3-cinemeta.strem.io/manifest.json), Stremio's public film catalogue | **the words you say**, without an account or a device name | the list of films |
| metahub.space | the films in the list | posters |
| netflix.com | the Netflix numbers of films in the list, only with the Netflix row on | whether your country has them |
| tv360.vn | the numbers of films in the list, only with the TV360 row on; its list of channels is read once a week | whether TV360 still has them |
| youtube.com | **the song or video you ask for**, without an account or a device name, only with *Play* on | the number of the first video |
| [This repository](https://github.com/daivietpda/Cube3-ModuleStore/tree/main/modules/cube3-google-voice/app/assets) (raw.githubusercontent.com) | nothing about you; once a week, only the lists of FPT Play, TV360 and MyTV that are on the Cube with their row on | FPT Play's and MyTV's channels, TV360's films |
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
| MyTV (`vn.mytvnet.b2cott`, 4.67.0) | 151, renewed weekly | sends the channel's number: 1 to 5 seconds, 5 to 10 when MyTV was closed, and longer right after a restart. This version of MyTV only plays on VNPT's network. An older one, as 3.17.1, cannot open channels this way: the module then says at once that MyTV needs an update. If you changed the channel numbers in MyTV's settings, other channels open. The module closes an advertisement that MyTV shows first, but that is untested: none came up during the tests |

An account or a plan that the app asks for is still needed.

**Open the channel at once** (in the settings) skips the choice: say "VTV1" and it starts in the app you picked. Add "trên TV360" or "on FPT Play" to use another one for once. Only a name that is surely a channel does this: one with a number (VTV3, HTV7), a call sign (HBO, ANTV), or any channel after "kênh", "mở", "channel" or "open". Otherwise, and when several channels fit, you get the results as usual.

*Tiếng Việt:* Nói tên kênh như "VTV1", "VTV ba", "kênh Discovery": TiviMate, FPT Play, TV360 và MyTV có trên Cube được thêm một hàng kênh. Trong cài đặt, mục **Mở luôn kênh** cho chọn một app; từ đó nói "VTV1" là kênh mở ngay, không phải chọn. Muốn mở ở app khác thì nói thêm "trên TV360", "trên FPT Play"... TiviMate không cho app khác mở kênh nên module phải khởi động lại nó rồi bấm số kênh, mất khoảng 6 giây. MyTV (bản `vn.mytvnet.b2cott`) chỉ phát trên mạng VNPT. Bản cũ như 3.17.1 không mở kênh theo cách này được, module sẽ báo ngay để bạn cập nhật MyTV. Nếu bạn đã đổi số kênh trong cài đặt MyTV thì sẽ mở nhầm kênh. Tài khoản và gói cước của từng app vẫn cần như bình thường.

## Opening apps

Say "mở" or "open" and the name of an app, and it opens without choosing from the results: "mở Netflix", "vào FPT Play", "open Spotify". This works for every app that has an icon, also for those you installed yourself. A name alone ("Netflix") shows the app as a card, and so does a name that fits several apps.

**Your own commands** open an app with words you choose, such as "xem đá bóng" for FPT Play. In the settings, choose *Your own commands*, *Add a command* and the app. Then hold the voice button and say the command, or type it, and choose *Save*. Said that way, the command is stored just as Google writes it. Accents, capitals and a "mở" in front make no difference, but the other words must be the same.

A command can also open **a part of Fire OS** that has no icon on the home screen, or **one screen of an app**, such as a page of the settings. For the first, choose *System apps without an icon* at the top of the list of apps, then the app and its screen. For the second, choose the app and then *Screen to open*. Many screens only work when their own app opens them, so *Try it out* before you save. Screens that Android lets no other app open are opened by the module as root, and only for a command, for the app's name said after "open", or for *Try it out*.

When the same words could mean several things, a command of your own comes first, then a TV channel (with opening channels at once on), then the name of an app. The commands stay on the Cube.

*Tiếng Việt:* Nói "mở" và tên app, như "mở Netflix", là app mở ngay. Muốn tự đặt câu nói: vào **Lệnh riêng** → **Thêm lệnh**, chọn app, giữ nút giọng nói và nói lệnh (hoặc gõ), rồi chọn **Lưu**. Từ đó nói đúng câu này là app mở. Muốn mở phần hệ thống không có biểu tượng thì chọn **App hệ thống không có biểu tượng** ở đầu danh sách app; muốn mở thẳng một màn hình của app thì chọn **Màn hình sẽ mở**. Không phải màn hình nào cũng mở riêng được, nên hãy bấm **Mở thử** trước khi lưu.

## Dictation

While the Fire TV keyboard is open, hold the voice button, say the text and let go: Google writes it into the field. A tap works too and listens through the Cube. Fire OS has this with Alexa, but only in some of Alexa's languages; here it works in every language that Google Voice Search knows, and in the one it is set to.

- What you say replaces the text in the field, as with Alexa. It does not add to it.
- Fields for passwords, e-mail addresses and numbers take no dictation. There, the button opens Google as usual.
- It works wherever Amazon's own keyboard appears. YouTube, Netflix and some other apps draw a keyboard of their own, and there the button opens Google.

*Tiếng Việt:* Khi bàn phím Fire TV đang mở, giữ nút giọng nói, nói chữ cần nhập rồi thả ra, Google sẽ điền vào ô. Lời nói thay cho chữ đang có trong ô. Ô mật khẩu, e-mail và số thì không dùng được. YouTube, Netflix và vài app khác có bàn phím riêng, ở đó nút vẫn mở Google.

## Voice buttons in apps

Nuvio, FPT Play and other apps have a voice button on their search screen. On Fire OS it only shows an error, because Fire OS refuses the microphone to every app you installed yourself, without asking you. In the settings, open **Voice button inside other apps** and switch the app on. Then choose the voice button in the app with OK and talk to the Cube: Google turns your words into text for the app. To talk into the remote, choose the voice button in the app in the same way, then hold the voice button of the remote while the app listens, talk, and let go.

- Talking to the Cube needs its own microphones, so they must not be switched off.
- While the app is not listening, the remote's voice button opens Google, also inside these apps.
- An app that is on may use the microphone whenever it runs, as on any other Android device. So only switch on apps that you trust. Switching one off closes it.
- The switch stays through restarts and updates of the app. Installing the app anew turns it off.
- Not every app that is listed has a voice button, and some may expect another speech service than Google Voice Search.

*Tiếng Việt:* Nút micro trên trang tìm kiếm của Nuvio, FPT Play... báo lỗi vì Fire OS không cho app tự cài dùng micro. Vào cài đặt, chọn **Nút micro trong các app** rồi bật app cần dùng. Sau đó vào app, chọn nút micro bằng nút OK và nói với Cube (micro trên Cube phải đang bật). Muốn nói vào remote thì cũng chọn nút micro trong app trước, rồi giữ nút giọng nói trên remote trong lúc app đang nghe, nói xong thì thả tay. Khi app không nghe, nút giọng nói vẫn mở Google như thường. App đã bật có thể dùng micro bất cứ lúc nào nó đang chạy, nên chỉ bật app bạn tin. Khi tắt, app đó bị đóng.

## YouTube

Ask for a song or a video and YouTube plays it, without choosing from the results:

- "mở bài ...", "mở bài hát ...", "mở video ...", "mở clip ...", also with *bật, phát, nghe, xem*
- "bật nhạc vàng", "mở karaoke ...", "nghe ..."
- "... trên YouTube"
- in English "play the song ...", "play the video ...", "listen to ...", "... on YouTube"

A name alone ("diễm xưa") shows the results as before, and so does "tìm bài hát ...". When opening channels at once is on, a channel of the same name comes first, unless you said *bài*, *video* or *YouTube*.

The settings have two choices:

- **Play, Search or Off.** *Play* starts the first video that YouTube finds. YouTube's app has no link for that and only shows its search, so the module asks YouTube's search itself, as its web site does, and opens the video by its number. *Search* opens the search inside the YouTube app. Without an answer from YouTube, *Play* opens the search too.
- **Open with**, when both apps are on the Cube: YouTube for Fire TV (`com.amazon.firetv.youtube`) or for Google TV (`com.google.android.youtube.tv`).

*Tiếng Việt:* Nói "mở bài ...", "mở video ...", "nghe ...", "bật nhạc ..." hoặc thêm "trên YouTube". Trong cài đặt, mục **Bài hát và video**, chọn **Tự phát** (phát ngay video đầu tiên), **Tìm kiếm** (mở trang tìm kiếm trong YouTube) hoặc **Tắt**, và chọn mở bằng YouTube Fire TV hay YouTube Google TV. Chỉ nói tên thì vẫn hiện kết quả để chọn.

## How it works

- **Permission.** At every boot Fire OS takes the microphone permission away from apps that are not system apps. The module adds the app as a system app and grants the permission.
- **Voice buttons in apps.** Other apps get the permission from `MicPermission.java`, which `settings.sh` starts as root. It marks the permission as fixed by the device's policy. Fire OS cannot take it away then: its attempt at every boot fails and is only logged. `uninstall.sh` removes both again. Such an app listens through the recognition service of Google Voice Search. `jni/app_ear.h` knows when that is so, and when the button goes down then, `voicekey` leaves Google closed and the running recording moves from the Cube's microphones to the remote.
- **Button.** `jni/voicekey.cpp` watches the button and opens Google Voice Search as it goes down, ending the screensaver first. It sets `debug.ignore.search_intent`, which makes Fire OS skip Alexa for that button. When it is not running, the button belongs to Alexa again.
- **Microphone.** Fire OS connects the app to the remote, which only sends sound while the button is held. `jni/google_voice.cpp` is a Zygisk library, loaded into Google Voice Search and, for dictation, into the Fire TV keyboard. It adds silence once the remote stops sending, so Google knows you have finished, and switches to the Cube's microphones when the button is not held. Google often starts recording before a tap is over; the running recording then moves over as soon as the button is up.
- **End of talking.** Google shows results once it notices that you have finished. The remote falls silent when the button is released, but the Cube's microphones are quiet and a room with a TV never is silent, and Google then waited up to 16 seconds. So `jni/google_voice.cpp` does three things to the sound of the Cube's microphones: it makes it 10 times louder (`amplifier.h`), hands Google plain silence once the user has been quiet for 0.6 seconds, judged by the room and by the user's own voice (`quiet_gate.h`), and after 1.2 seconds ends the sound, which is what Google Voice Search gets when it stops a recording itself. So do not pause for longer than a second within a sentence. To try other values until the next restart, as root: `setprop debug.cube3gv.gain 10` and `setprop debug.cube3gv.end 1200`.
- **OK Google.** Google took the wake word out of version 2.2's code, but its library and model are still in the APK. The Voice Search app reads both from your copy, checks that they are the known ones and runs them in a service (`WakeWordService.java`); nothing of Google's is in this repository. The model expects the words as fast as an American says them; said slowly and clearly they score almost nothing. So `WakeWord.java` lets it hear the sound at several speeds, from as it is to 1.3 times as fast (1.4 for a taught voice), and at several levels. Vietnamese talk scores as much as a call now and then, but inside a sentence. So `Utterance.java` finds words with a pause before and after them, and only for those whose score peaks at their end, where "Google" is, a low score will do. `Hearing.java` holds the thresholds and learns a voice. It records as `UNPROCESSED`: Android 9 sends all recordings of one kind to the same microphone, so with Google's own kind the button could no longer use the remote.
- **Dictation.** The Fire TV keyboard can already listen, show that it does and write the text, but it asks Alexa, and only in some languages. `jni/keyboard.h` loads one class of the Voice Search app into the keyboard (`KeyboardVoice.java`), which gives it `DictationService.java` in Alexa's place. That service passes the work on to the recognition service of Google Voice Search. While the keyboard is open, `voicekey` tells it about the button instead of opening Google. Nothing of the keyboard is changed on the disk, and a keyboard without the expected parts is left alone. An update of the app also takes over in the keyboard at once.
- **Opening sound.** When it is off, the same library hands the app `silence.wav` in place of its own `voice_open.wav`. The APK is not changed, and the app's other sounds stay.
- **Rows for apps.** Google Voice Search asks everything that has registered with Android's search, and none of these apps has. `app/` is the Voice Search app: it registers one search per row, answers with films or channels and passes the chosen one on to its app. Netflix numbers come from Wikidata; `app/assets/netflix.csv` is the first copy.
- **One version for every country.** What you see goes by the apps on the Cube, not by the country: a row whose app is missing answers nothing, asks no server and is not in the settings.
- **Lists.** The APK brings a first copy of each. FPT Play's and MyTV's channels and TV360's films are renewed once a week from `app/assets/` on this repository's `main` branch, TV360's channels from tv360.vn. A list that is broken or suddenly less than half as long is refused; then, or without a connection, the old one stays and the next try is a day later.
- **Channels.** `tivimate.sh` copies TiviMate's database to memory, reads names, logos and numbers from it (never the playlist's address) and deletes the copy. To open one it sets TiviMate to "All channels", starts it, types the number and checks in Android's media session that the right channel plays. `open.sh` starts TV360's screens, which only root may do. FPT Play opens links of its web site by itself. `mytv.sh` sends MyTV the message that its phone remote sends after someone spoke to it, with the channel's number, until the player is open. If MyTV takes none for 15 seconds, or shows a dialog that Back does not close, it starts MyTV anew, once; if that fails too it types the number.
- **Settings.** Turning a row off disables its search in Android, so Google stops asking it. What needs root (the opening sound, TiviMate, TV360 and MyTV, the microphone permission for itself and for other apps, and opening Google for "OK Google") the app writes as a wish to a file in its own folder; `settings.sh`, started by root, checks it and acts on it.

## Build

`./build.sh` makes the zip in `dist/`. It needs the Android NDK, the Android SDK, a JDK and python3. The app is signed with the key in `APP_KEYSTORE` (password in `APP_KEYSTORE_PASS`), or with a throwaway key when that is not set. Run `app/netflix-ids.sh` and `app/tv360-lists.py` (an hour) before a release to renew the tables of Netflix and TV360. `app/assets/fptplay-channels.tsv` was made by hand from FPT Play's web site and `app/assets/mytv-channels.tsv` from the list in the app, with logos of the other two.

Installed modules (v0.7.0 and newer) read `app/assets/fptplay-channels.tsv`, `app/assets/tv360-films.tsv` and (from v0.11.0) `app/assets/mytv-channels.tsv` from `main`, so a push there reaches everyone within a week, without a release. Keep their place and format (`number TAB name TAB picture TAB 1 when free`); a new format needs a new file name. `app/build.sh` runs the same check as the app.

To add a row for another app: a class like `NetflixRow.java`, or `FptPlayRow.java` for channels, in `Row.ALL`, an alias in `AndroidManifest.xml`, a `res/xml/row_*.xml`, an icon and a label. Its switch then shows up by itself on devices that have the app.

## License

MIT, see [LICENSE](LICENSE). `jni/zygisk.hpp` is John Wu's Zygisk API header under its own license. Google Voice Search belongs to Google and is not part of this repository. This project is not affiliated with Google, Amazon, Netflix, Nuvio, Stremio, TiviMate, FPT, Viettel or Wikidata. The Netflix table is [CC0](https://creativecommons.org/publicdomain/zero/1.0/) data from Wikidata.
