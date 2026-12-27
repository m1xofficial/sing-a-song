package app.singasong.speaker

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import app.singasong.data.PairedDevice

data class Output(val isBluetooth: Boolean, val address: String)

private val BLUETOOTH_TYPES = setOf(
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
)

/** A connected Bluetooth audio device, as Android's sound settings describe it. */
data class BluetoothOutput(val address: String, val name: String)

fun AudioManager.bluetoothOutputs(): List<BluetoothOutput> = getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    .filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
    .map { BluetoothOutput(it.address, it.productName?.toString().orEmpty()) }

/** The paired devices that are connected now. */
fun connectedDevices(paired: List<PairedDevice>, outputs: List<BluetoothOutput>): List<PairedDevice> =
    paired.filter { device ->
        outputs.any {
            if (it.address.isEmpty()) it.name == device.name else sameAddress(it.address, device.address)
        }
    }

/** Android may hide all but the end of a Bluetooth address. */
private fun sameAddress(shown: String, full: String) = shown.takeLast(5).equals(full.takeLast(5), ignoreCase = true)

/** Where Android sends music now. Empty before Android 13, which can't tell. */
fun AudioManager.musicOutputs(): List<Output> {
    if (Build.VERSION.SDK_INT < 33) return emptyList()
    val music = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    return getAudioDevicesForAttributes(music).map { Output(it.type in BLUETOOTH_TYPES, it.address) }
}

/** True only when sound is known to go to something else; when unsure, tuning stays on. */
fun isElsewhere(outputs: List<Output>, speakerAddress: String): Boolean =
    outputs.isNotEmpty() && outputs.none { output ->
        output.isBluetooth && (output.address.isEmpty() || sameAddress(output.address, speakerAddress))
    }
