package app.singasong.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.singasong.R
import app.singasong.audio.TuningStatus
import app.singasong.data.Speaker
import app.singasong.tuning.MAX_GAIN_DB
import app.singasong.tuning.Tuning

@Composable
fun TuneScreen(
    speaker: Speaker,
    status: TuningStatus,
    onTuning: ((Tuning) -> Tuning) -> Unit,
    onActivate: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDelete: (String) -> Unit,
    onChangeSpeaker: () -> Unit,
    onRemoveSpeaker: () -> Unit,
) {
    val profile = speaker.activeProfile
    val tuning = profile.tuning
    val tone = tuning.tone
    var naming by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(vertical = 24.dp)) {
            val side = Modifier.padding(horizontal = 24.dp)
            Text(speaker.product.label, side, style = MaterialTheme.typography.headlineLarge)
            Text(
                statusCopy(status),
                side.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                speaker.profiles.forEach {
                    FilterChip(
                        selected = it.id == profile.id,
                        onClick = { onActivate(it.id) },
                        label = { Text(it.name, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
            Equalizer(
                tuning,
                onBand = { band, gain ->
                    onTuning { now -> now.copy(bands = now.bands.mapIndexed { i, old -> if (i == band) gain else old }) }
                },
            )
            Column(side.padding(top = 20.dp)) {
                ToneSlider(R.string.bass, tone.bass) { db ->
                    onTuning { it.copy(tone = it.tone.copy(bass = db)) }
                }
                ToneSlider(R.string.vocals, tone.vocals) { db ->
                    onTuning { it.copy(tone = it.tone.copy(vocals = db)) }
                }
                ToneSlider(R.string.treble, tone.treble) { db ->
                    onTuning { it.copy(tone = it.tone.copy(treble = db)) }
                }
            }
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                TextButton({ naming = true }) { Text(stringResource(R.string.new_profile)) }
                TextButton({ onTuning { Tuning() } }, enabled = tuning != Tuning()) {
                    Text(stringResource(R.string.reset))
                }
                if (speaker.profiles.size > 1) {
                    TextButton({ deleting = true }) { Text(stringResource(R.string.delete_profile)) }
                }
                TextButton(onChangeSpeaker) { Text(stringResource(R.string.change_speaker)) }
                TextButton({ removing = true }) { Text(stringResource(R.string.remove_speaker)) }
            }
        }
    }
    if (naming) {
        NameDialog(onDismiss = { naming = false }) {
            naming = false
            onAdd(it)
        }
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.delete_title, profile.name),
            body = stringResource(R.string.delete_body),
            confirm = stringResource(R.string.delete_named, profile.name),
            onDismiss = { deleting = false },
        ) {
            deleting = false
            onDelete(profile.id)
        }
    }
    if (removing) {
        ConfirmDialog(
            title = stringResource(R.string.remove_title, speaker.product.label),
            body = stringResource(R.string.remove_body),
            confirm = stringResource(R.string.remove_named, speaker.product.label),
            onDismiss = { removing = false },
        ) {
            removing = false
            onRemoveSpeaker()
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = { TextButton(onConfirm) { Text(confirm) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.keep)) } },
)

@Composable
private fun statusCopy(status: TuningStatus): String = when (status) {
    TuningStatus.SpeakerNotConnected -> stringResource(R.string.status_not_connected)
    TuningStatus.WaitingForPlayer -> stringResource(R.string.status_waiting)
    TuningStatus.SoundElsewhere -> stringResource(R.string.status_elsewhere)
    is TuningStatus.Active -> stringResource(R.string.status_active, status.players.joinToString())
    is TuningStatus.Blocked -> stringResource(R.string.status_blocked, status.player)
}

@Composable
private fun ToneSlider(label: Int, value: Float, onValue: (Float) -> Unit) {
    val name = stringResource(label)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, style = MaterialTheme.typography.titleMedium)
        Text(formatDb(value), style = MaterialTheme.typography.bodyMedium)
    }
    Slider(
        value,
        onValueChange = { onValue(snapDb(it)) },
        Modifier.semantics {
            contentDescription = name
            stateDescription = formatDb(value)
        },
        colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        valueRange = -MAX_GAIN_DB..MAX_GAIN_DB,
    )
}

@Composable
private fun NameDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_profile_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.new_profile_body))
                OutlinedTextField(
                    name,
                    { name = it.take(40) },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton({ onCreate(name.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.create)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
