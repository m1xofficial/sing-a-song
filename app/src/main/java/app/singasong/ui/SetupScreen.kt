package app.singasong.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.singasong.R
import app.singasong.data.Product

data class PairedDevice(val name: String, val address: String)

@Composable
fun SetupScreen(
    bluetoothAllowed: Boolean,
    devices: List<PairedDevice>,
    onAllowBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onLink: (Product, String) -> Unit,
) {
    var product by rememberSaveable { mutableStateOf(Product.XTREME_3) }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineLarge)
            Column(Modifier.selectableGroup()) {
                Product.entries.forEach { option ->
                    ProductRow(option, selected = option == product) { product = option }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.link_title), style = MaterialTheme.typography.headlineSmall)
            when {
                !bluetoothAllowed -> {
                    Text(stringResource(R.string.bluetooth_reason), style = MaterialTheme.typography.bodyLarge)
                    Button(onAllowBluetooth) { Text(stringResource(R.string.allow_bluetooth)) }
                }
                devices.isEmpty() -> {
                    Text(stringResource(R.string.pair_first), style = MaterialTheme.typography.bodyLarge)
                    Button(onOpenBluetoothSettings) { Text(stringResource(R.string.open_bluetooth_settings)) }
                }
                else -> DeviceList(devices, product) { onLink(product, it) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.unofficial),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProductRow(product: Product, selected: Boolean, onSelect: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected, role = Role.RadioButton, onClick = onSelect),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    RadioButton(selected, onClick = null)
    Text(product.label, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun DeviceList(devices: List<PairedDevice>, product: Product, onLink: (String) -> Unit) {
    fun matches(device: PairedDevice) =
        product == Product.XTREME_3 && device.name.contains("Xtreme 3", ignoreCase = true)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        devices.sortedByDescending(::matches).forEach { device ->
            val label = @Composable { Text(stringResource(R.string.link_device, device.name)) }
            val modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            if (matches(device)) {
                Button({ onLink(device.address) }, modifier) { label() }
            } else {
                OutlinedButton({ onLink(device.address) }, modifier) { label() }
            }
        }
    }
}
