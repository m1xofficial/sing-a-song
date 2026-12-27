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
import android.media.AudioDeviceCallback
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
import app.singasong.data.PairedDevice
import app.singasong.speaker.TuningService
import app.singasong.speaker.connectedDevices
import app.singasong.speaker.hasBluetoothPermission
import app.singasong.speaker.mayPlayAudio
import app.singasong.speaker.shownName
import app.singasong.ui.Bluetooth
import app.singasong.ui.SetupScreen
import app.singasong.ui.SingTheme
import app.singasong.ui.TuneScreen

class MainActivity : ComponentActivity() {
    private val app get() = application as SingApp
    private var bluetooth by mutableStateOf(Bluetooth.NOT_ALLOWED)
    private var refused = false
    private var devices by mutableStateOf(emptyList<PairedDevice>())
    private var connected by mutableStateOf(emptyList<PairedDevice>())

    /** True from when the owner opens the app until the first look at what is connected. */
    private var opening = false

    private val askPermissions = registerForActivityResult(RequestMultiplePermissions()) { results ->
        // After a second refusal Android stops showing its question, so the button now opens settings.
        refused = results[BLUETOOTH_CONNECT] == false && !shouldShowRequestPermissionRationale(BLUETOOTH_CONNECT)
        refresh()
    }

    private val bluetoothSwitched = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    private val audioDevices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = checkDevices()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = checkDevices()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        opening = savedInstanceState == null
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
        getSystemService(AudioManager::class.java).registerAudioDeviceCallback(audioDevices, null)
    }

    override fun onPause() {
        unregisterReceiver(bluetoothSwitched)
        getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(audioDevices)
        super.onPause()
    }

    override fun onStop() {
        opening = true
        super.onStop()
    }

    @Composable
    private fun Content() {
        val data by app.store.data.collectAsStateWithLifecycle()
        val status by app.sessions.status.collectAsStateWithLifecycle()
        val inUse by app.connectedSpeaker.collectAsStateWithLifecycle()
        var changing by rememberSaveable { mutableStateOf(false) }
        val speaker = data.speakers.find { it.address == data.selected }

        if (speaker == null || changing || bluetooth == Bluetooth.NOT_ALLOWED || bluetooth == Bluetooth.REFUSED) {
            BackHandler(enabled = speaker != null && changing) { changing = false }
            SetupScreen(
                bluetooth = bluetooth,
                devices = devices,
                onAllowBluetooth = { if (bluetooth == Bluetooth.REFUSED) openAppSettings() else requestPermissions() },
                onOpenBluetoothSettings = { open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                onAdd = {
                    add(it)
                    changing = false
                },
                connected = connected,
            )
        } else {
            TuneScreen(
                speaker = speaker,
                status = if (inUse == speaker.address) status else TuningStatus.SpeakerNotConnected,
                onTuning = { app.store.updateTuning(speaker.address, speaker.activeId, it) },
                onActivate = { app.store.activate(speaker.address, it) },
                onAdd = { app.store.addProfile(speaker.address, it, speaker.activeProfile.tuning) },
                onDelete = { app.store.deleteProfile(speaker.address, it) },
                onChangeSpeaker = { changing = true },
                onRemoveSpeaker = { app.store.removeSpeaker(speaker.address) },
                // Not offered while the device on screen is itself in use.
                newDevice = connected.firstOrNull { new -> data.speakers.none { it.address == new.address } }
                    .takeIf { connected.none { it.address == speaker.address } },
                onAddDevice = ::add,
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
        checkDevices()
        app.sessions.retry()
    }

    private fun checkDevices() {
        val ready = bluetooth == Bluetooth.READY
        devices = if (ready) pairedDevices() else emptyList()
        connected = connectedDevices(devices, app.bluetoothOutputs())
        if (!ready) return
        if (opening) connectedSpeaker()?.let(app.store::selectSpeaker)
        opening = false
        startIfConnected()
    }

    private fun add(device: PairedDevice) {
        app.store.addSpeaker(device.name, device.address)
        startIfConnected()
    }

    /** A saved device that is connected now: the one on screen if possible. */
    private fun connectedSpeaker(): String? {
        val data = app.store.data.value
        val saved = connected.map { it.address }.filter { address -> data.speakers.any { it.address == address } }
        return saved.find { it == data.selected } ?: saved.firstOrNull()
    }

    private fun pairedDevices(): List<PairedDevice> = try {
        getSystemService(BluetoothManager::class.java).adapter?.bondedDevices.orEmpty()
            .filter { it.mayPlayAudio() }
            .map { PairedDevice(it.shownName(), it.address) }
            .sortedBy { it.name.lowercase() }
    } catch (_: SecurityException) {
        emptyList()
    }

    /** The service itself checks that the device is connected. */
    private fun startIfConnected() {
        // When Android won't say which device is connected, let the service find out.
        val unknown = connected.isEmpty() && app.bluetoothOutputs().isNotEmpty()
        val address = connectedSpeaker() ?: app.store.data.value.selected.takeIf { unknown } ?: return
        TuningService.start(this, address)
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
