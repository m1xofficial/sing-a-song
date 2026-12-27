# Releasing an update

Notes for whoever maintains the app.

## Build and sign it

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

## Check it on a real device

Automated tests can't hear the result, so check these on a phone with a Bluetooth speaker or
headphones before sharing a new version:

1. Connect the device and open the app. It should open on that device, or offer to tune it if it is new.
2. Start a song. The app should say it is tuning that player.
3. Move Bass to one end, then the other. The sound should change. Do the same with
   the 31 and 62 faders. Then watch a video and check that lips and sound match.
4. Make a second profile and switch between the two while music plays.
5. Turn the device off and on, play a song, and check that tuning returns.

## Publish it

On GitHub, open **Releases**, draft a new release with a tag such as `v0.9`, attach the signed `.apk`
and publish it. The README links to the latest release.
