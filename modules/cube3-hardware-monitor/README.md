# Fire TV Cube 3 - Hardware Monitor

A Magisk module that gives the Fire TV Cube 3rd gen (`gazelle`, Fire OS 7) a small window over all
apps with what the hardware does, like the Hardware monitor of the Ugoos AM6. It also tells what kind
of Dolby Vision film plays, such as Profile 7 FEL. All code and pictures here are our own; nothing is
taken from Ugoos, Amazon or onn.

## Use

| Menu button | Does |
| --- | --- |
| three quick presses | show or hide the window |
| two quick presses | show the display mode and the sound for some seconds |

The button still does what it does in the app that is open.

For the settings open **Hardware monitor** (Theo dõi phần cứng) from your apps, or run this module's
action in Magisk or the Cube3 Module Store.

| Line | Example | From |
| --- | --- | --- |
| Network speed, down and up | `10.3 kB/s` | `/proc/net/dev`, cable and Wi-Fi |
| Wi-Fi signal | `-41 dBm` | `/proc/net/wireless`; no line with a cable |
| IP address, MAC address | | the network in use |
| CPU temperature | `45°C` | the warmer of the two sensors of the cores |
| CPU frequency | `2208/666 MHz` | cores 0-3 / cores 4-7 |
| CPU load | `32%` | `/proc/stat`, all cores |
| RAM in use | `1.09 GB/1.93 GB` | `/proc/meminfo` |
| App in front, and its RAM | `com.nuvio.tv.test`, `312 MB` | Android; the RAM of all its processes, every 5 seconds, as the TOTAL of `dumpsys meminfo` |
| HDMI input signal | `HDMI in: 2160p 59.94Hz · Dolby Vision · RGB 8bit` | the driver of the HDMI input; see below |
| HDMI input delay | `Delay: 72 ms` | the same; see below |
| Display mode | `2160p 59.94Hz` | the HDMI driver |
| HDMI colors | `HDR10 420 8bit` | the HDMI driver |
| HDMI sound | `PCM stereo 48kHz`, `DTS:X` | see below; `No sound` when nothing plays |
| HDCP version | `HDCP 2.2` | the HDMI driver |
| Video | `HEVC 3840x2160 23.98fps` | the driver of the video decoders; no line when none is at work |
| Dropped frames | `0 dropped` | the same; since the film started |
| Dolby Vision film | `P7 FEL · display-led` | see below; no line when none plays |
| Time since start, Root | `01:02:03`, `Magisk 30.7` | |

IP, MAC, HDCP, time and root are off at first. The window's place, text size, background and headers can be
changed. The message can also come by itself when the display mode changes (on at first) or when the
sound changes (off at first); its color, place, time, size and background can be changed.

HDMI lines tell what goes to the TV; the lines for video tell what the film is. An app that decodes the
film by itself, without the decoders of the Cube, has no line for video.

### HDMI input

While a device at the HDMI input is on the screen, the window has two lines for it, right above what goes
to the TV, so any change that the Cube makes to the picture can be seen. The lines for the app in front and
its RAM are gone then: the app is always Amazon's `com.amazon.tv.inputpreference.service`. When the input is
left, the lines change back, also when the device stays plugged in and on.

- The signal is what comes in, not what the film is. A device can send a film with 24 pictures in a second at
  60 Hz, and the line then says 59.94 or 60 Hz.
- Dolby Vision for the TV to work on comes in as `RGB 8bit`; that is only how HDMI carries it.
- The delay is from when a picture has come in until the Cube shows it, as the driver counts it, in steps of
  4 ms. The Cube holds the picture back to go with the sound, so it changes. What the device before the Cube
  and the TV after it take is not in it.
- Codec, dropped frames and the kind of the Dolby Vision film are only known to the device that plays it.

### Sound

The HDMI driver tells the kind of sound, but has no name for DTS-HD MA (it writes `MAX`) and keeps the last
kind when nothing plays any more; the window has the right name, and `No sound`. DTS:X goes to the TV
inside of DTS-HD MA, and Atmos inside of Dolby Digital+ or TrueHD, so the drivers cannot tell these apart.
The player can: Nuvio writes it to the log when a film starts, and Kodi answers when it is asked. Then the
line is `DTS:X`, `Dolby Digital+ Atmos` or `Dolby TrueHD Atmos`. With other players it is `DTS-HD MA`,
`Dolby Digital+` or `Dolby TrueHD`.

Kodi and Nuvio Arc have two ways for passthrough, and the line is right with both:

| Way | Kodi | Nuvio Arc | What the driver says |
| --- | --- | --- | --- |
| the player packs the sound itself (IEC 61937) | `AudioTrack (IEC)` | `System Passthrough` off | TrueHD for DTS-HD MA and DTS:X, PCM with 192 kHz for DTS-HD HRA |
| the Cube packs it | `AudioTrack (RAW)` | `System Passthrough` on | the same for all kinds of DTS-HD |

So while Kodi is in front, the daemon asks it once a second on the port 9090 of the Cube itself. That needs
`Allow remote control from applications on this system` in Kodi (Settings, Services, Control), which is on by
default. When Kodi sends PCM, as it does for a moment when a film starts, the line is `PCM`. Nuvio writes to
the log each time that a sound begins, also after another track was chosen.

### Dolby Vision

While a Dolby Vision film plays, the window has a line with its kind, such as `P7 FEL · display-led`.

| Text | Means |
| --- | --- |
| `P7 FEL` | the full second layer is put into the picture: the driver's count of such pictures goes up |
| `P7 FEL (base layer only)` | the film has that layer, but it does not get into the picture |
| `P7 MEL`, `P5`, `P8` | from what the FEL modules for Nuvio and Kodi write to the log, or from Kodi itself |
| `P7` alone | Kodi tells the profile, but not the kind of the second layer |
| `Dolby Vision` alone | the profile is not known: other players do not tell |
| `display-led`, `player-led` | whether the TV or the Cube does the work (`player-led` is also called LLDV) |
| `HDR10`, `SDR` at the end | the TV gets this in place of Dolby Vision |

FEL needs the `dvfel` driver of the module Fire TV AV (`firetv_passthrough`) and a player that uses it,
such as Nuvio with the module `cube3_nuvio_fel`. This module only reads; it does not bring FEL itself.

## What it takes

Little: the daemon and the app together take about 0.3% of the Cube's eight cores and 35 to 38 MB of its
2 GB of RAM. With what Android takes for the window it is about 0.6% while a film plays. Measured with
v0.4.4 on one Cube, with the window shown:

| | While a 4K film plays in Nuvio | On the home screen | RAM |
| --- | --- | --- | --- |
| Daemon, reads the hardware | 1.4% of one core | 1.1% | 9 MB |
| App, draws the window | 1.2% of one core | 1.2% | 26 to 29 MB |
| Android, to put the window on the screen | about 2.5% of one core | no difference seen | |

- The decoders dropped no picture of the film, with the window shown or hidden.
- Over more than three and a half hours the daemon and the app together took 0.8% of one core on average.
  They do not keep the Cube awake, and write next to nothing to its storage.
- Most lines take 1 to 3 ms each second. The RAM of the app in front takes about 27 ms, so it is read only
  every 5 seconds.
- While the window is hidden, the app takes next to nothing. The daemon still reads the display mode and
  the sound each second if the message is to come by itself; with both of its switches off
  (`When the display mode changes`, `When the sound changes`) it only waits for the Menu button. What the
  daemon does while the window is hidden is from the code, not measured.

The RAM is the TOTAL of `dumpsys meminfo`. What Android takes for the window while a film plays comes from
one comparison of 13 seconds each, so it is only a rough figure.

## Tested

On two Cubes with Fire OS 7.7.1.8 and Magisk 30.7.

- v0.1.0, first Cube: the window after a restart, over the home screen, YouTube and Downloader; two and
  three presses on Menu, sent as the infrared remote sends them; all lines, the settings and that they
  are kept after a restart; the message when the display mode changes, with a stand-in for the driver's
  file; sleeping and waking.
- v0.2.0, second Cube: two and three presses on Menu again; a Profile 7 FEL film in Nuvio, with no
  picture dropped by the decoders in the ten seconds measured. The screen cannot be captured while such
  a film plays, so how the line looks, and "base layer only", were checked over other screens with
  stand-ins for the driver's files.
- v0.2.1 only takes out the badge that v0.2.0 showed when a Dolby Vision film started.
- v0.4.0, both Cubes: the app in front and its RAM, against `dumpsys meminfo` (within 1%); the Wi-Fi
  signal; codec, size, frame rate and dropped frames of an AV1 video in YouTube and the Profile 7 FEL film
  in Nuvio, the first against Amazon's System X-Ray, both against the driver's file; no picture dropped in
  15 seconds of the film; new lines are on after an update, also when others were chosen before.
- v0.4.1, second Cube, in Nuvio: files with DTS:X (also after a pause), DTS-HD MA and Dolby Digital+ with
  Atmos, against the kernel's own name for the sound; `No sound` after them; Dolby Vision files with
  Profile 5 and Profile 7 MEL.
- v0.4.2, second Cube: in Kodi 22 with the module `cube3_kodi_fel`, eight files with Profile 5, 7 MEL and
  8; in Nuvio, Profile 7 MEL, Profile 8 and DTS:X. A film with Profile 7 in two tracks is HDR10 in Kodi, and
  then there is no Dolby Vision line.
- v0.4.3, second Cube, in Kodi 22 with passthrough by `AudioTrack (RAW)` and by `AudioTrack (IEC)`, against
  Kodi's log and the driver: DTS:X, DTS:X IMAX, DTS-HD MA, DTS-HD HRA, DTS, Dolby TrueHD and Dolby Digital+
  with and without Atmos, Dolby Digital, PCM. In the build `org.xbmc.kodi.fel`: DTS:X, Profile 5, 7 and 8.
  In Nuvio again: DTS:X (also after a pause), DTS-HD MA, Dolby Digital+ with Atmos, Profile 5, 7 MEL, 7 FEL
  and 8. Nuvio plays a `.ts` file with Profile 8 as HDR10, and then there is no Dolby Vision line.
- v0.4.3, first Cube: removing the module. After a restart the app, its settings and the daemon are gone.
- v0.4.4, second Cube, in Nuvio Arc, against its log and the driver. With `System Passthrough` off: DTS:X (also
  after a pause), DTS-HD MA, Dolby TrueHD with and without Atmos, Dolby Digital+ with and without Atmos,
  Dolby Digital; one film after another, and other tracks within a film. With it on: DTS:X, DTS-HD MA,
  Dolby TrueHD with Atmos. A VC-1 film for which Nuvio changes to its player MPV: `PCM 5.1`, as MPV decodes
  DTS-HD MA itself.
- v0.5.0, second Cube, with an onn 4K Pro at the HDMI input: its home screen (SDR) and a Dolby Vision film,
  against the driver of the input; the two lines come with the input and go on the home screen, while the onn
  stays on, and the app and its RAM the other way round; the settings after the update. The Cube's delay was
  56 to 108 ms by its driver; it was not measured in another way.

Not tested: an HDMI input with HDR10, HDR10+, HLG, 24 Hz or 50 Hz, or without a signal, other codecs than
AV1, HEVC and H.264, other players than Nuvio and Kodi for Dolby Vision, `player-led`, HDR10+, DTS-HD HRA
in Nuvio, a change of the display mode made in the settings of the Cube, the message for a change of the
sound, the Menu button of the real remote, other versions of Fire OS 7.

## How it works

- `Daemon.java` is in the same APK as the app, but `service.sh` starts it as root with `app_process`.
  It reads the hardware once a second (`Sensors.java`), as most of it is closed to apps, and looks at
  the keys of the remote (`Keys.java`) without taking them.
- `Dolby.java` and `Sound.java` put together what is known of the film. It is read from files, as another
  process each second could cost the film pictures; only when a film or its sound starts, `logcat` runs
  once or twice.
- `Input.java` puts together the signal at the HDMI input. The driver measures its rate, which now and then
  is off for a moment, so the usual rate next to it is shown.
- `Kodi.java` asks Kodi for the kind of sound and the Dolby Vision profile, on one connection that stays
  open while Kodi is in front.
- The app only draws: `Overlay.java`, `Message.java` and the settings. It is in `/system/priv-app`
  because Android then lets it draw over other apps without asking. Only root can send it values.
- While the window is hidden, the daemon lets go of the app and Android may stop it. While the Cube
  sleeps, nothing is read.

## Build

`bash build.sh` needs python3, a JDK and the Android SDK. Set `APP_KEYSTORE` and `APP_KEYSTORE_PASS`
to sign with a lasting key; otherwise the APK gets a throwaway key, and cannot replace another build.

To look for faults on the Cube, as root:

    export CLASSPATH=/data/adb/modules/cube3_hardware_monitor/system/priv-app/Cube3HardwareMonitor/Cube3HardwareMonitor.apk
    app_process /system/bin io.github.daivietpda.hwmonitor.Daemon read
    logcat -s Cube3HwMonitor
