# Fire TV Cube 3 - Internal Speaker (test build)

**Test build, heard on one Cube 3** (Fire OS 7.7.1.8, Magisk 30.7). It is in the store catalog, marked experimental.

Reported on that Cube with the speaker on:

- YouTube plays from the Cube and the TV goes silent. Off brings the sound back to the TV.
- A Dolby film in Nuvio plays from the Cube.
- Spotify pauses when the TV is turned off; pressing play on the phone wakes the Cube and continues there. It also plays with the HDMI cable unplugged.

A Magisk module for the Fire TV Cube 3rd gen (`gazelle`) that sends media sound to the Cube's own speaker, and back to the TV, with the module's **Action** button. It changes nothing in `/system` or `/vendor`. It is off after install.

## How it works

`src/cube3/Speaker.java` runs as root through `app_process` and calls `AudioSystem.setForceUse(FOR_MEDIA, FORCE_SPEAKER)`. While the speaker is on, it checks once a second and asks again if Fire OS changes the route. When you switch it off, or turn off or remove the module, it puts back the value Fire OS had. The setting lives in memory only, so a restart without the module is stock.

## Test it, in this order

Run the lines in this folder. The first two install nothing.

```sh
adb push tools/probe.sh tools/try.sh dist/speaker.dex /data/local/tmp/
adb shell su -c "sh /data/local/tmp/probe.sh" > probe.txt   # read-only
adb shell su -c "sh /data/local/tmp/try.sh 20"              # play a video first; 20 seconds, then it switches back
```

Then install the zip in `dist/`, restart, and:

```sh
adb shell su -c "sh /data/adb/modules/cube3_speaker/action.sh on"      # or off, status
```

Still to check: disable, remove, and Dolby in other players (a bitstream cannot play on the speaker, so a player may need PCM).

## Build and test

`./build.sh` makes `dist/`. `tests/run.sh` runs the switching logic on a desktop JVM with stand-ins for Android's audio classes.

## Credits

larecrue701's [firetv-cube-speaker-persistence](https://github.com/larecrue701/firetv-cube-speaker-persistence) (MIT) first documented that this call moves sound to the Cube 3 speaker. No code or file from it is used here.
