package app.singasong

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.POST_NOTIFICATIONS
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.singasong.audio.TuningStatus
import app.singasong.speaker.TuningService
import app.singasong.speaker.hasBluetoothPermission
import app.singasong.ui.PairedDevice
import app.singasong.ui.SetupScreen
import app.singasong.ui.SingTheme
import app.singasong.ui.TuneScreen

class MainActivity : ComponentActivity() {
    private val app get() = application as SingApp
    private var bluetoothAllowed by mutableStateOf(false)
    private var devices by mutableStateOf(emptyList<PairedDevice>())

    private val askPermissions = registerForActivityResult(RequestMultiplePermissions()) { results ->
        refresh()
        // After a second refusal Android stops showing its question, so settings is the only way.
        if (results[BLUETOOTH_CONNECT] == false && !shouldShowRequestPermissionRationale(BLUETOOTH_CONNECT)) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SingTheme { Content() } }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    @Composable
    private fun Content() {
        val data by app.store.data.collectAsStateWithLifecycle()
        val status by app.sessions.status.collectAsStateWithLifecycle()
        val connected by app.connectedSpeaker.collectAsStateWithLifecycle()
        var changing by rememberSaveable { mutableStateOf(false) }
        val speaker = data.speakers.find { it.address == data.selected }

        if (speaker == null || changing || !bluetoothAllowed) {
            BackHandler(enabled = speaker != null && changing) { changing = false }
            SetupScreen(
                bluetoothAllowed = bluetoothAllowed,
                devices = devices,
                onAllowBluetooth = ::requestPermissions,
                onOpenBluetoothSettings = { open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                onLink = { product, address ->
                    app.store.addSpeaker(product, address)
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
        bluetoothAllowed = hasBluetoothPermission(this)
        devices = if (bluetoothAllowed) pairedDevices() else emptyList()
        if (bluetoothAllowed) startIfConnected()
        app.sessions.retry()
    }

    private fun pairedDevices(): List<PairedDevice> = try {
        getSystemService(BluetoothManager::class.java).adapter?.bondedDevices.orEmpty()
            .map { PairedDevice(it.name ?: it.address, it.address) }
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

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Some phones have no such settings page; the text on screen still says what to do.
        }
    }
}
