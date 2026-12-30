# SEI500VT - Recent Apps

A Magisk module that gives the SEI500VT box a window with the apps you used, like the one of the
Ugoos AM6. Android TV has no such window. It is the sister of the
[module for the Fire TV Cube](../cube3-recent-apps), for the box with its own Android 9 and with the
Android 10 of the SEI500C (there it calls itself `tai`). All code and pictures here are our own.

## Use

Press **HOME twice**. It is also an app on the home screen, and this module's action in Magisk or the
SEI500VT Module Store opens its settings.

| Key | Does |
| --- | --- |
| Left / Right | choose an app |
| OK | go back to it |
| Up | close it, which frees its memory |
| Down, then OK | close all |
| Menu, or hold OK | settings |
| Back | leave |

With vertical tiles it is Up / Down to choose, Left to close and Right for the button that closes all.

Settings: tiles (vertical, horizontal, horizontal with perspective), the size of the tiles and of those
that are not chosen, the space between them, going round at the ends, three backgrounds with their
opacity and tint, whether pressing HOME twice opens the window, and the app buttons.

## App buttons

Android does nothing with some buttons of the box's remotes. This module gives them something to open:

| Button of the remote B13C | Opens at first |
| --- | --- |
| GUIDE | the settings of the box |
| REC | the window with the recent apps; again: closes it |
| T\|V | VTVgo |
| NETFLIX | FPT Play, because Netflix does not play on this box |
| YouTube | YouTube |

In the settings, under "App buttons of the remote", each can open any other app, or nothing. "Add another
button" does the same for a button of any other remote, such as F1 or a coloured one. An app that is not
installed opens its page in the Play Store. The module cannot take a button away from Android: one that
already does something keeps doing that as well, so those that Android needs are refused. A button for
recent apps (`APP_SWITCH`), which some remotes have, opens the window unless you choose something else.

## Install

Install the zip in Magisk or the SEI500VT Module Store and restart. Remove it in Magisk and restart to
go back.

## Tested

On one SEI500VT with the Android 10 of the SEI500C, version 0.1.0 as a module in Magisk: it starts with the
box, and HOME twice on a real remote opens the window. The rest was tried with the root half started by
hand, without root, and with a virtual Bluetooth remote: HOME twice at different speeds, going back to an
app, also to one whose process was gone, closing one and all, the settings, choosing and taking away a
button, the module's action, all five app buttons, adding a button and the buttons as at first, and that
the settings are kept after a restart. The numbers of the five buttons were read from a real B13C.

Not tested yet: version 0.2.0 itself in Magisk, Android 9, the pictures while a protected film plays.

## How it works

- `app/src/.../RecentsActivity.java` and the views around it are a normal app without any permission.
- `Daemon.java` is in the same APK, but `service.sh` starts it as root with `app_process`. It lists,
  opens and closes tasks, opens the window, and hands the app a binder that only the app's own user may
  use.
- `Buttons.java` knows what the app buttons open. Three of the B13C's have the same key number, so they are
  told apart by the code that the remote itself sends.
- `Keys.java` only looks at the keys of all remotes. `Layout.java` reads what they mean from the same
  tables as Android, because the same number is another key on each remote. Android goes home when HOME
  is let go, so the window comes 80 ms after that.
- Android takes no pictures of apps on a TV, so `Camera.java` does: when a key that may leave an app
  goes down, and 3 and 15 seconds after an app was opened. They are 640x360 JPEG files in
  `/data/adb/sei500vt_recent_apps`, which only root can read, and go when the app is closed. Protected
  films are black in such pictures, and then the picture before that stays, or the app's banner is shown.
- The root half needs about 14 MB of memory of its own in Android 10, and no processor time while no key
  is pressed.
- Closing an app removes its task, as on other Android devices. An app may keep a service running.

## Build

`bash build.sh` needs python3, a JDK and the Android SDK. Set `APP_KEYSTORE` and `APP_KEYSTORE_PASS`
to sign with a lasting key; otherwise the APK gets a throwaway key, and cannot replace another build.

To look for faults on the box, as root:

    export CLASSPATH=/data/adb/modules/sei500vt_recent_apps/system/app/SEI500VTRecentApps/SEI500VTRecentApps.apk
    app_process /system/bin io.github.daivietpda.recentapps.Daemon list   # the tasks
    app_process /system/bin io.github.daivietpda.recentapps.Daemon keys   # the keys as they are pressed
    logcat -s RecentApps
