# DV8535 - Recent Apps

> Ported from the SEI500VT module of the same name to Android 12: screen pictures through `SurfaceControl.captureDisplay`,
> the provider call with an `AttributionSource`, and the keys that `com.sdmc.GlobalKey` owns on this box.

A Magisk module that gives the DV8535 box (Android 12) a window with the apps you used, like the one of the
Ugoos AM6. Android TV has no such window. It is the sister of the
[module for the Fire TV Cube](../cube3-recent-apps) and of the [one for the SEI500VT](../sei500vt-recent-apps).
All code and pictures here are our own.

## Use

Press **HOME twice**. It is also an app on the home screen, and this module's action in Magisk or the DV8535
Module Store opens its settings.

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

The buttons of this box's own remotes, such as Game, Movies and GUIDE, belong to the ROM (`com.sdmc.GlobalKey` and its
`globalkey.xml`), so this module refuses them. It gives a button that does nothing yet something to open, for example one
of another remote. It still knows the five app buttons of the remote B13C of the SEI500VT:

| Button of the remote B13C | Opens at first |
| --- | --- |
| GUIDE | the settings of the box |
| REC | the window with the recent apps; again: closes it |
| T\|V | VTVgo |
| NETFLIX | FPT Play |
| YouTube | YouTube |

In the settings, under "App buttons of the remote", each can open any other app, or nothing. "Add another
button" does the same for a button of any other remote, such as F1 or a coloured one. An app that is not
installed opens its page in the Play Store. The module cannot take a button away from Android: one that
already does something keeps doing that as well, so those that Android needs are refused. A button for
recent apps (`APP_SWITCH`), which some remotes have, opens the window unless you choose something else.

## Install

Install the zip in Magisk and restart. Remove it in Magisk and restart to
go back.

## Tested

On one DV8535 with Android 12 and Magisk 27007, version 0.2.1 as the module that the ROM brings: it starts with the box,
also after a factory reset, and HOME twice opens the window.

Not tested on the DV8535: the app buttons, and the pictures while a protected film plays. The module was made and measured
on the SEI500VT, see [its README](../sei500vt-recent-apps/README.md#tested).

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
  `/data/adb/dv8535_recent_apps`, which only root can read, and go when the app is closed. Protected
  films are black in such pictures, and then the picture before that stays, or the app's banner is shown.
- On the SEI500VT the root half needs about 14 MB of memory of its own, and no processor time while no key
  is pressed.
- Closing an app removes its task, as on other Android devices. An app may keep a service running.

## Build

`bash build.sh` needs python3, a JDK and the Android SDK. Set `APP_KEYSTORE` and `APP_KEYSTORE_PASS`
to sign with a lasting key; otherwise the APK gets a throwaway key, and cannot replace another build.

To look for faults on the box, as root:

    export CLASSPATH=/data/adb/modules/dv8535_recent_apps/system/app/DV8535RecentApps/DV8535RecentApps.apk
    app_process /system/bin io.github.daivietpda.recentapps.Daemon list   # the tasks
    app_process /system/bin io.github.daivietpda.recentapps.Daemon keys   # the keys as they are pressed
    logcat -s RecentApps
