package app.singasong.speaker

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

data class Output(val isBluetooth: Boolean, val address: String)

private val BLUETOOTH_TYPES = setOf(
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
)

/** Where Android sends music now. Empty before Android 13, which can't tell. */
fun AudioManager.musicOutputs(): List<Output> {
    if (Build.VERSION.SDK_INT < 33) return emptyList()
    val music = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    return getAudioDevicesForAttributes(music).map { Output(it.type in BLUETOOTH_TYPES, it.address) }
}

/** True only when sound is known to go to something else; when unsure, tuning stays on. */
fun isElsewhere(outputs: List<Output>, speakerAddress: String): Boolean =
    outputs.isNotEmpty() && outputs.none { output ->
        // Android may hide all but the end of a Bluetooth address.
        output.isBluetooth &&
            (output.address.isEmpty() || output.address.takeLast(5).equals(speakerAddress.takeLast(5), ignoreCase = true))
    }
