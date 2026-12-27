package app.singasong

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.POST_NOTIFICATIONS
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.singasong.audio.TuningStatus
import app.singasong.speaker.TuningService
import app.singasong.speaker.hasBluetoothPermission
import app.singasong.speaker.mayPlayAudio
import app.singasong.speaker.shownName
import app.singasong.ui.Bluetooth
import app.singasong.ui.PairedDevice
import app.singasong.ui.SetupScreen
import app.singasong.ui.SingTheme
import app.singasong.ui.TuneScreen

class MainActivity : ComponentActivity() {
    private val app get() = application as SingApp
    private var bluetooth by mutableStateOf(Bluetooth.NOT_ALLOWED)
    private var refused = false
    private var devices by mutableStateOf(emptyList<PairedDevice>())

    private val askPermissions = registerForActivityResult(RequestMultiplePermissions()) { results ->
        // After a second refusal Android stops showing its question, so the button now opens settings.
        refused = results[BLUETOOTH_CONNECT] == false && !shouldShowRequestPermissionRationale(BLUETOOTH_CONNECT)
        refresh()
    }

    private val bluetoothSwitched = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bar = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bar, bar)
        setContent { SingTheme { Content() } }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        ContextCompat.registerReceiver(
            this, bluetoothSwitched, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun onPause() {
        unregisterReceiver(bluetoothSwitched)
        super.onPause()
    }

    @Composable
    private fun Content() {
        val data by app.store.data.collectAsStateWithLifecycle()
        val status by app.sessions.status.collectAsStateWithLifecycle()
        val connected by app.connectedSpeaker.collectAsStateWithLifecycle()
        var changing by rememberSaveable { mutableStateOf(false) }
        val speaker = data.speakers.find { it.address == data.selected }

        if (speaker == null || changing || bluetooth == Bluetooth.NOT_ALLOWED || bluetooth == Bluetooth.REFUSED) {
            BackHandler(enabled = speaker != null && changing) { changing = false }
            SetupScreen(
                bluetooth = bluetooth,
                devices = devices,
                onAllowBluetooth = { if (bluetooth == Bluetooth.REFUSED) openAppSettings() else requestPermissions() },
                onOpenBluetoothSettings = { open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                onAdd = { device ->
                    app.store.addSpeaker(device.name, device.address)
                    changing = false
                    startIfConnected()
                },
            )
        } else {
            TuneScreen(
                speaker = speaker,
                status = if (connected == speaker.address) status else TuningStatus.SpeakerNotConnected,
                onTuning = { app.store.updateTuning(speaker.address, speaker.activeId, it) },
                onActivate = { app.store.activate(speaker.address, it) },
                onAdd = { app.store.addProfile(speaker.address, it, speaker.activeProfile.tuning) },
                onDelete = { app.store.deleteProfile(speaker.address, it) },
                onChangeSpeaker = { changing = true },
                onRemoveSpeaker = { app.store.removeSpeaker(speaker.address) },
            )
        }
    }

    private fun requestPermissions() = askPermissions.launch(
        buildList {
            if (Build.VERSION.SDK_INT >= 31) add(BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= 33) add(POST_NOTIFICATIONS)
        }.toTypedArray(),
    )

    private fun refresh() {
        bluetooth = when {
            !hasBluetoothPermission(this) -> if (refused) Bluetooth.REFUSED else Bluetooth.NOT_ALLOWED
            getSystemService(BluetoothManager::class.java).adapter?.isEnabled != true -> Bluetooth.OFF
            else -> Bluetooth.READY
        }
        devices = if (bluetooth == Bluetooth.READY) pairedDevices() else emptyList()
        if (bluetooth == Bluetooth.READY) startIfConnected()
        app.sessions.retry()
    }

    private fun pairedDevices(): List<PairedDevice> = try {
        getSystemService(BluetoothManager::class.java).adapter?.bondedDevices.orEmpty()
            .filter { it.mayPlayAudio() }
            .map { PairedDevice(it.shownName(), it.address) }
            .sortedBy { it.name.lowercase() }
    } catch (_: SecurityException) {
        emptyList()
    }

    /** The service itself checks that the connected device is the linked one. */
    private fun startIfConnected() {
        val address = app.store.data.value.selected ?: return
        val bluetoothAudio = getSystemService(AudioManager::class.java)
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        if (bluetoothAudio) TuningService.start(this, address)
    }

    private fun openAppSettings() =
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Some phones have no such settings page; the text on screen still says what to do.
        }
    }
}
