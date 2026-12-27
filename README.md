# Sing a song

An Android app for fine-tuning the sound of Bluetooth speakers, headphones, earbuds and
car stereos of any brand. It is tested on a JBL Xtreme 3. It is independent, and not made
or endorsed by any audio brand.

## What it does

- Ten-band equalizer, plus Bass, Vocals and Treble sliders
- Several sound profiles for each device
- Applies the active profile when your device connects
- Checks what is connected each time you open it, and offers to tune new devices
- Boosts up to 4 dB are really louder; beyond that the rest is turned down instead.
  A limiter holds back the loudest peaks to avoid distortion

## Limits

- Needs Android 9 or newer.
- Works over regular Bluetooth audio. Wired and USB headphones, the phone's own speaker,
  and devices connected with Bluetooth LE Audio aren't supported yet.
- It adjusts sound on the phone, before it reaches the speaker. It does not change
  settings stored on the speaker, such as PartyBoost or firmware.
- On Android 13 or newer, tuning pauses while sound goes to another device, such as
  headphones. Older versions can't tell, so those devices get the speaker's tuning too.
- Tuning adds a very short delay, which may show when watching video.
- If your music app was already open when you installed, updated or first opened Sing a
  song, close the music app completely and open it again.
- It works with music players that tell Android when they start playing. Some
  players and phones don't, and another equalizer app can take over. The app shows
  whether tuning is active.

## Build it

Needs JDK 17 or newer and the Android SDK, with `ANDROID_HOME` set.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The app is written to `app/build/outputs/apk/debug/app-debug.apk`. The tests also
draw each screen to `app/build/screens`.

## Release an update

Releases are signed with one permanent key, which is never stored in this repository.
Its owner keeps it as a folder holding `release.jks` and `password.txt`. Raise
`versionCode` and `versionName` in `app/build.gradle.kts`, then run:

```bash
scripts/release.sh path/to/sing-a-song-signing-key
```

`signing/lineage.bin` is not secret. It lets phones with version 0.3 or older, which
used a temporary key, update without losing their profiles. Always use the script:
an app from `assembleDebug` or Android Studio has a different key and won't install over
a release.

## Check it on a real speaker

Automated tests cannot hear the result, so check these on a phone:

1. Link the Xtreme 3 on the first screen.
2. With the speaker connected, start a song. The app should say it is tuning that player.
3. Move Bass to one end, then the other. The sound should change. Do the same with
   the 31 and 62 bars. Then watch a video and check that lips and sound match.
4. Make a second profile and switch between the two while music plays.
5. Turn the speaker off and on, play a song, and check that tuning returns.

## Licences

The typeface is Familjen Grotesk, under the SIL Open Font License
(`licenses/FamiljenGrotesk-OFL.txt`).
