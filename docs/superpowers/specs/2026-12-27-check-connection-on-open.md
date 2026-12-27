# Check the connection when the app opens

**Why:** the owner wants the app to check, when it opens, whether a Bluetooth device is connected.

**Design:** each time the app comes to the front it looks at the Bluetooth audio devices sound can go to now,
and keeps looking while it is open.
- A saved device is connected: the app opens on it and starts tuning.
- Only a new device is connected: the app offers to tune it with one tap. It is not added by itself.
- Choosing a device: connected ones come first and say so.
- Nothing is connected: the app says so, as before.
- If the device on screen is itself connected, the app stays on it. Turning the phone doesn't switch devices.
