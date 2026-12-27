package app.singasong.speaker

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.os.Build

private val NOT_FOR_AUDIO = setOf(
    BluetoothClass.Device.Major.COMPUTER,
    BluetoothClass.Device.Major.PHONE,
    BluetoothClass.Device.Major.NETWORKING,
    BluetoothClass.Device.Major.PERIPHERAL,
    BluetoothClass.Device.Major.IMAGING,
    BluetoothClass.Device.Major.WEARABLE,
    BluetoothClass.Device.Major.TOY,
    BluetoothClass.Device.Major.HEALTH,
)

/** False only for devices that say they are something else; some speakers don't say what they are. */
@SuppressLint("MissingPermission") // callers handle a missing permission
fun BluetoothDevice.mayPlayAudio(): Boolean = bluetoothClass?.majorDeviceClass !in NOT_FOR_AUDIO

/** The name the owner gave it in Android's settings, or else its own. */
@SuppressLint("MissingPermission")
fun BluetoothDevice.shownName(): String =
    (if (Build.VERSION.SDK_INT >= 30) alias else null)?.ifBlank { null } ?: name?.ifBlank { null } ?: address
