package app.singasong.speaker

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.AudioEffect
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.singasong.MainActivity
import app.singasong.R
import app.singasong.SingApp
import app.singasong.data.Speaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Runs while a saved speaker is connected, keeping its active profile applied to music players. */
class TuningService : LifecycleService() {
    private val app get() = application as SingApp
    private var connectedAddress: String?
        get() = app.connectedSpeaker.value
        set(value) {
            app.connectedSpeaker.value = value
        }
    private var requestedAddress: String? = null
    private var lastStartId = 0
    private var a2dp: BluetoothProfile? = null
    private var proxyRequested = false
    private var destroyed = false
    private var outputCheck: Job? = null
    private var timeout: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val address = intent.bluetoothDevice?.address ?: return
                    when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)) {
                        BluetoothProfile.STATE_CONNECTED -> onAudioConnected(address)
                        BluetoothProfile.STATE_DISCONNECTED -> onAudioDisconnected(address)
                    }
                }
                // Some Android versions don't report the speaker disconnecting in this case.
                BluetoothAdapter.ACTION_STATE_CHANGED -> when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                    BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> onBluetoothLost()
                }
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    app.sessions.open(
                        intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0),
                        playerName(intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)),
                    )
                    checkOutput()
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION ->
                    app.sessions.close(intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0))
            }
        }
    }

    private val proxyListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (destroyed) {
                closeProxy(proxy)
                return
            }
            a2dp = proxy
            checkConnectedDevices()
        }

        override fun onServiceDisconnected(profile: Int) = onBluetoothLost()
    }

    private val outputDevices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = checkOutput()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = checkOutput()
    }

    private val playback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) = checkOutput()
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        // Exported because music players are other apps.
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        val audio = getSystemService(AudioManager::class.java)
        audio.registerAudioDeviceCallback(outputDevices, null)
        audio.registerAudioPlaybackCallback(playback, null)
        lifecycleScope.launch {
            app.store.data.collect {
                val address = connectedAddress ?: return@collect
                val speaker = savedSpeaker(address)
                if (speaker == null) onAudioDisconnected(address) else app.sessions.update(speaker.activeProfile.tuning)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        lastStartId = startId
        requestedAddress = intent?.getStringExtra(EXTRA_ADDRESS)
        if (savedSpeaker(requestedAddress) == null || !hasBluetoothPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        showNotification(savedSpeaker(connectedAddress))
        if (!proxyRequested) {
            proxyRequested = getSystemService(BluetoothManager::class.java).adapter
                ?.getProfileProxy(this, proxyListener, BluetoothProfile.A2DP) == true
        } else {
            checkConnectedDevices()
        }
        timeout?.cancel()
        timeout = lifecycleScope.launch {
            delay(AUDIO_TIMEOUT_MS)
            if (connectedAddress == null) finish()
        }
        return START_REDELIVER_INTENT
    }

    override fun onDestroy() {
        destroyed = true
        unregisterReceiver(receiver)
        val audio = getSystemService(AudioManager::class.java)
        audio.unregisterAudioDeviceCallback(outputDevices)
        audio.unregisterAudioPlaybackCallback(playback)
        a2dp?.let(::closeProxy)
        connectedAddress = null
        app.sessions.stop()
        super.onDestroy()
    }

    /** Stops, unless another start is already on its way: Android crashes apps that skip one. */
    private fun finish() = stopSelf(lastStartId)

    private fun closeProxy(proxy: BluetoothProfile) {
        getSystemService(BluetoothManager::class.java).adapter?.closeProfileProxy(BluetoothProfile.A2DP, proxy)
    }

    /** Checks now and again shortly after, because Android moves the sound a moment after it says so. */
    private fun checkOutput() {
        outputCheck?.cancel()
        outputCheck = lifecycleScope.launch {
            updateOutput()
            delay(OUTPUT_SETTLE_MS)
            updateOutput()
        }
    }

    private fun updateOutput() {
        val address = connectedAddress ?: return
        app.sessions.setSoundElsewhere(
            isElsewhere(getSystemService(AudioManager::class.java).musicOutputs(), address),
        )
    }

    private fun checkConnectedDevices(except: String? = null) {
        try {
            val connected = a2dp?.connectedDevices.orEmpty().map { it.address }
                .filter { it != except && savedSpeaker(it) != null }
            // The speaker just asked for wins; otherwise keep the one already in use.
            val address = connected.find { it == requestedAddress } ?: connectedAddress ?: connected.firstOrNull()
            if (address != null && address != connectedAddress) onAudioConnected(address)
        } catch (e: SecurityException) {
            Log.w("TuningService", "Bluetooth permission was taken away", e)
            finish()
        }
    }

    private fun onAudioConnected(address: String) {
        val speaker = savedSpeaker(address) ?: return
        connectedAddress = address
        app.store.selectSpeaker(address) // so the app opens on the speaker in use
        showNotification(speaker)
        app.sessions.start(speaker.activeProfile.tuning)
        checkOutput()
    }

    private fun onAudioDisconnected(address: String) {
        if (address != connectedAddress) return
        connectedAddress = null
        checkConnectedDevices(except = address) // another saved speaker may still be playing
        if (connectedAddress == null) stopTuning()
    }

    private fun onBluetoothLost() {
        if (connectedAddress != null) stopTuning()
    }

    private fun stopTuning() {
        connectedAddress = null
        app.sessions.stop()
        finish()
    }

    private fun savedSpeaker(address: String?): Speaker? =
        app.store.data.value.speakers.find { it.address == address }

    private fun playerName(packageName: String?): String {
        if (packageName == null) return getString(R.string.unknown_player)
        return try {
            packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            packageName
        }
    }

    private fun showNotification(speaker: Speaker?) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(
                if (speaker == null) {
                    getString(R.string.looking_for_speaker)
                } else {
                    getString(R.string.on_for_speaker, speaker.product.label)
                },
            )
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    companion object {
        const val EXTRA_ADDRESS = "address"
        private const val CHANNEL = "tuning"
        private const val NOTIFICATION_ID = 1
        private const val AUDIO_TIMEOUT_MS = 30_000L
        private const val OUTPUT_SETTLE_MS = 1_000L

        /** Does nothing without Bluetooth permission; the setup screen explains that case. */
        fun start(context: Context, address: String) {
            if (!hasBluetoothPermission(context)) return
            val intent = Intent(context, TuningService::class.java).putExtra(EXTRA_ADDRESS, address)
            try {
                context.startForegroundService(intent)
            } catch (e: IllegalStateException) {
                Log.w("TuningService", "Android did not allow a background start", e)
            }
        }
    }
}

fun hasBluetoothPermission(context: Context): Boolean = Build.VERSION.SDK_INT < 31 ||
    ContextCompat.checkSelfPermission(context, BLUETOOTH_CONNECT) == PERMISSION_GRANTED
