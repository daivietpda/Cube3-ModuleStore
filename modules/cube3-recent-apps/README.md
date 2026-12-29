# Fire TV Cube 3 - Recent Apps

A Magisk module that gives the Fire TV Cube 3rd gen (`gazelle`, Fire OS 7) a window with the apps
you used, like the one of the Ugoos AM6. Fire OS has no such window. All code and pictures here are
our own; nothing is taken from Ugoos or Amazon.

## Use

Press the **Recents** button of the remote. Without that button, open **Recent apps** from your apps,
or run this module's action in Magisk or the Cube3 Module Store.

| Key | Does |
| --- | --- |
| Left / Right | choose an app |
| OK | go back to it |
| Up | close it |
| Down, then OK | close all |
| Menu | settings |
| Back or Recents | leave |

With vertical tiles it is Up / Down to choose, Left to close and Right for the button that closes all.

Settings: tiles (vertical, horizontal, horizontal with perspective), the size of the tiles and of those
that are not chosen, the space between them, going round at the ends, three backgrounds with their
opacity and tint, and whether the Recents button opens this window or Amazon's page.

## Install

Install the zip in Magisk and restart. Remove it in Magisk and restart to go back; the Recents button
then opens Amazon's page again.

Update it with a newer zip, never with `adb install`: an app in `/data` loses the priority that gives it
the Recents button. `pm uninstall io.github.daivietpda.recentapps` takes such an update away.

## Tested

On one Cube 3 with Fire OS 7.7.1.8 and Magisk 30.7: the Recents button of its own remote, going back to
an app, closing one, the one in front and all, the settings, giving the button back to Amazon, the
module's action, and that settings and pictures are kept after a restart.

Not tested: removing the module, the pictures while a protected film plays, other remotes and other
versions of Fire OS 7.

## How it works

- `app/src/.../RecentsActivity.java` and the views around it are a normal app without any permission.
  It is in `/system/priv-app` only because Android then lets it win over Amazon's home screen, when
  Fire OS asks who opens `com.amazon.tv.action.NAVIGATE_TO_RECENTS` for the Recents button.
- `Daemon.java` is in the same APK, but `service.sh` starts it as root with `app_process`. It lists,
  opens and closes tasks, and hands the app a binder that only the app's own user may use.
- Android takes no pictures of apps on a TV, so `Camera.java` does: when a key that leaves an app
  goes down (`Keys.java` only looks at the keys), and 3 and 15 seconds after an app was opened. They
  are 640x360 JPEG files in `/data/adb/cube3_recent_apps`, which only root can read, and go when the
  app is closed. Protected films are black in such pictures, and then the picture before that stays,
  or the app's banner is shown.
- Closing an app removes its task, as on other Android devices. An app may keep a service running.

## Build

`bash build.sh` needs python3, a JDK and the Android SDK. Set `APP_KEYSTORE` and `APP_KEYSTORE_PASS`
to sign with a lasting key; otherwise the APK gets a throwaway key, and cannot replace another build.

To look for faults on the Cube, as root:

    export CLASSPATH=/data/adb/modules/cube3_recent_apps/system/priv-app/Cube3RecentApps/Cube3RecentApps.apk
    app_process /system/bin io.github.daivietpda.recentapps.Daemon list
    logcat -s Cube3RecentApps
