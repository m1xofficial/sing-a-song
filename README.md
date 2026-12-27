# Sing a song

Make your Bluetooth speaker or headphones sound the way you like. Sing a song is an Android
equalizer that remembers a separate sound for each of your devices, whatever the brand.

<p>
  <img src="docs/images/tune.png" width="260" alt="The tuning screen: ten faders, with Bass, Vocals and Treble sliders below">
  <img src="docs/images/devices.png" width="260" alt="The device list, with the connected device at the top">
</p>

## Features

- **Ten-band equalizer** from 31 Hz to 16 kHz, plus simple Bass, Vocals and Treble sliders.
- **Profiles for each device.** Keep one sound for home and another for outdoors, and switch with a tap.
- **Ready-made sounds.** Start from Bass boost, Party, Clear vocals, Podcast, Bright or Night, then make it yours.
- **Automatic.** Your sound is applied when a device you've added connects.
- **Any brand.** Works with Bluetooth speakers, headphones, earbuds and car stereos.
- **Protects against distortion.** A limiter holds back the loudest peaks when you turn things up.

## What you need

- A phone with Android 9 or newer.
- A Bluetooth audio device paired with the phone.
- A music app that Android equalizers can work with, such as Spotify. Some music apps can't be
  tuned; Sing a song shows whether tuning is working.

## Install

1. On your phone, open the [releases page](https://github.com/m1xofficial/sing-a-song/releases)
   and download the `.apk` file from the newest version.
2. Open the file. If Android asks, allow your browser to install apps.
3. Tap **Install**.

To update, install the newer version over the old one. Your profiles stay.

You can also [build the app yourself](#build-it-yourself).

## Get started

1. Pair your speaker or headphones in Android's Bluetooth settings.
2. Open Sing a song, allow Bluetooth access and pick your device.
3. Close your music app completely, open it again and play a song. The app should now say, for
   example, "Tuning Spotify".
4. Drag the faders and sliders until you like what you hear. Changes are saved as you go.
5. Tap **New** to add another profile, from a ready-made sound or a copy of your current one. **•••** has reset, delete and changing device.

## If it isn't working

| What you see | What to do |
| --- | --- |
| "Connect your device to start tuning" | Connect the device over Bluetooth. If it's connected already, turn off LE Audio for it in Android's Bluetooth settings, if there is such an option. |
| "Connected. Now open your music app…" | Close the music app completely, then open it again and play a song. It may also be an app that can't be tuned. |
| "Can't tune…" | Turn off other equalizers, including the one built into your phone or music app. |
| "Sound is going to another device" | Tuning is paused until the sound goes back to your device. |
| Turning one thing up makes the rest quieter | This is expected for boosts above 4 dB. It leaves room for the boost without distortion. |

## Good to know

- Wired and USB headphones, the phone's own speaker and Bluetooth LE Audio aren't supported yet.
- The sound is changed on your phone, before it reaches the device. Nothing stored on the device is
  changed, and music from other phones isn't affected.
- Before Android 13, the app can't tell where sound is going, so if you switch to other headphones
  while your device is still connected, they get its tuning too.
- Tuning adds a very short delay, which you might notice in videos.
- The app has no internet access and collects nothing. If Android's phone backup is on, your profiles
  may be included in it.

## Build it yourself

You need JDK 17 or newer and the Android SDK, with `ANDROID_HOME` set. In the project folder:

```bash
./gradlew assembleDebug
```

If you have the downloaded version, uninstall it first: the two are signed differently, so one can't
replace the other, and uninstalling removes your profiles. Then turn on USB debugging on your phone, connect it to the computer and install the app:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

To run the tests and code checks:

```bash
./gradlew testDebugUnitTest lintDebug
```

The app is written in Kotlin with Jetpack Compose. Maintainers can find the steps for a signed
release in [docs/releasing.md](docs/releasing.md).

## Credits

The typeface is Familjen Grotesk, under the
[SIL Open Font License](licenses/FamiljenGrotesk-OFL.txt).

Sing a song is an independent project. It is not made or endorsed by JBL, Sony, Spotify or any
other company.
