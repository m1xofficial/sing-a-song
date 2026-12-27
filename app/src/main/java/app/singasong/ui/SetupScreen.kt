package app.singasong.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.singasong.R
import app.singasong.data.PairedDevice

/** What stands between the app and the list of paired devices. */
enum class Bluetooth { NOT_ALLOWED, REFUSED, OFF, READY }

@Composable
fun SetupScreen(
    bluetooth: Bluetooth,
    devices: List<PairedDevice>,
    onAllowBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onAdd: (PairedDevice) -> Unit,
    connected: List<PairedDevice> = emptyList(),
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineLarge)
            when {
                bluetooth == Bluetooth.NOT_ALLOWED ->
                    Step(R.string.bluetooth_reason, R.string.allow_bluetooth, onAllowBluetooth)
                bluetooth == Bluetooth.REFUSED ->
                    Step(R.string.bluetooth_refused, R.string.open_app_settings, onAllowBluetooth)
                bluetooth == Bluetooth.OFF ->
                    Step(R.string.bluetooth_off, R.string.open_bluetooth_settings, onOpenBluetoothSettings)
                devices.isEmpty() ->
                    Step(R.string.pair_first, R.string.open_bluetooth_settings, onOpenBluetoothSettings)
                else -> DeviceList(devices, connected, onAdd, onOpenBluetoothSettings)
            }
        }
    }
}

@Composable
private fun Explanation(text: Int) = Text(
    stringResource(text),
    Modifier.padding(top = 8.dp, bottom = 20.dp),
    color = Desk.Quiet,
    style = MaterialTheme.typography.bodyLarge,
)

@Composable
private fun Step(text: Int, button: Int, onClick: () -> Unit) {
    Explanation(text)
    Button(onClick) { Text(stringResource(button)) }
}

@Composable
private fun DeviceList(
    devices: List<PairedDevice>,
    connected: List<PairedDevice>,
    onAdd: (PairedDevice) -> Unit,
    onPairAnother: () -> Unit,
) {
    Explanation(R.string.setup_hint)
    devices.sortedByDescending { it in connected }.forEach { device ->
        Box(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button) { onAdd(device) },
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Text(device.name, style = MaterialTheme.typography.titleMedium)
                if (device in connected) {
                    Text(
                        stringResource(R.string.connected_now),
                        color = Desk.Quiet,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        HorizontalDivider(color = Desk.Track)
    }
    Explanation(R.string.missing_device)
    OutlinedButton(onPairAnother) { Text(stringResource(R.string.open_bluetooth_settings)) }
}
