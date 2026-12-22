package app.singasong.speaker

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat
import app.singasong.SingApp

/** Wakes the app when a saved speaker connects. */
class SpeakerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        val address = intent.bluetoothDevice?.address ?: return
        val app = context.applicationContext as SingApp
        if (app.store.data.value.speakers.any { it.address == address }) {
            TuningService.start(context, address)
        }
    }
}

internal val Intent.bluetoothDevice: BluetoothDevice?
    get() = IntentCompat.getParcelableExtra(this, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
