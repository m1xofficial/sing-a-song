# Any Bluetooth audio device

**Why:** the owner wants the app to work with most audio devices, not only JBL products.

**Design**
- Any paired Bluetooth speaker, headphones, earbuds or car stereo can be added. There is no product list:
  the setup screen lists paired audio devices, and one tap adds a device under its Bluetooth name.
- Phones, computers, watches, keyboards and other devices that say they are not for audio are left out.
  Devices that don't say what they are stay in the list.
- Each device keeps its own profiles, as before. Saved JBL profiles carry over with their names.
- Texts say "device" instead of "speaker", and no longer mention JBL.

**Not included:** wired and USB headphones and the phone's own speaker. Android doesn't wake an app when those
are used, so the app would have to run, with its notification, all the time. That is the owner's call.
Devices connected with Bluetooth LE Audio instead of regular Bluetooth audio aren't noticed either.
