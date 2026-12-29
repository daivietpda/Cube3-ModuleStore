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
opacity and tint, whether pressing HOME twice opens the window, and one more button for it. That can be
any button that apps can see, such as F1 to F4 or a coloured one; pressing it again closes the window.
The button also keeps doing what it did before, so take one that does nothing. A button for recent apps
(`APP_SWITCH`), which some remotes have, always opens the window.

## Install

Install the zip in Magisk or the SEI500VT Module Store and restart. Remove it in Magisk and restart to
go back.

## Tested

On one SEI500VT with the Android 10 of the SEI500C: HOME twice at different speeds, going back to an
app, also to one whose process was gone, closing one and all, the settings, choosing and taking away a
button, the module's action, and that the settings are kept after a restart. That was with the root half
started by hand, without root, and with a virtual Bluetooth remote that has the key tables of the box's
infrared remote and of the remote B13C.

Not tested yet: the module itself in Magisk, Android 9, the pictures while a protected film plays.

## How it works

- `app/src/.../RecentsActivity.java` and the views around it are a normal app without any permission.
- `Daemon.java` is in the same APK, but `service.sh` starts it as root with `app_process`. It lists,
  opens and closes tasks, opens the window, and hands the app a binder that only the app's own user may
  use.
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
