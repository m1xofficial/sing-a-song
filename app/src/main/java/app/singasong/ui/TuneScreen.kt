package app.singasong.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.singasong.R
import app.singasong.audio.TuningStatus
import app.singasong.data.PairedDevice
import app.singasong.data.Speaker
import app.singasong.tuning.Preset
import app.singasong.tuning.Tuning
import app.singasong.tuning.withBandAt

@Composable
fun TuneScreen(
    speaker: Speaker,
    status: TuningStatus,
    onTuning: ((Tuning) -> Tuning) -> Unit,
    onActivate: (String) -> Unit,
    onAdd: (String, Tuning) -> Unit,
    onDelete: (String) -> Unit,
    onChangeSpeaker: () -> Unit,
    onRemoveSpeaker: () -> Unit,
    newDevice: PairedDevice? = null,
    onAddDevice: (PairedDevice) -> Unit = {},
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
            Row(side.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(speaker.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                MoreMenu(
                    canDelete = speaker.profiles.size > 1,
                    onReset = { onTuning { Tuning() } },
                    onDelete = { deleting = true },
                    onChangeSpeaker = onChangeSpeaker,
                    onRemoveSpeaker = { removing = true },
                )
            }
            Text(
                statusCopy(status),
                side.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = Desk.Quiet,
            )
            if (newDevice != null) {
                Row(side.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.new_device, newDevice.name), Modifier.weight(1f))
                    TextButton({ onAddDevice(newDevice) }) { Text(stringResource(R.string.tune_it)) }
                }
            }
            Row(
                Modifier.padding(top = 12.dp, bottom = 20.dp).horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                speaker.profiles.forEach { ProfileTab(it.name, selected = it.id == profile.id) { onActivate(it.id) } }
                TabText(stringResource(R.string.new_short), Desk.Quiet, Modifier.clickable(role = Role.Button) { naming = true })
            }
            Equalizer(
                tuning,
                onBand = { band, gain ->
                    onTuning { it.withBandAt(band, gain) }
                },
                side,
            )
            Column(side.padding(top = 28.dp)) {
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
        }
    }
    if (naming) {
        NewProfileDialog(onDismiss = { naming = false }) { name, preset ->
            naming = false
            onAdd(name, preset?.tuning ?: tuning)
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
            title = stringResource(R.string.remove_title, speaker.name),
            body = stringResource(R.string.remove_body),
            confirm = stringResource(R.string.remove_named, speaker.name),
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
private fun ProfileTab(name: String, selected: Boolean, onSelect: () -> Unit) = TabText(
    name,
    if (selected) Desk.White else Desk.Quiet,
    Modifier.selectable(selected, role = Role.Tab, onClick = onSelect),
    underlined = selected,
)

@Composable
private fun TabText(text: String, color: Color, modifier: Modifier, underlined: Boolean = false) = Box(
    modifier.heightIn(min = 48.dp).widthIn(min = 32.dp),
    contentAlignment = Alignment.Center,
) {
    Text(
        text,
        Modifier.drawBehind {
            val y = size.height + 6.dp.toPx()
            if (underlined) drawLine(Desk.White, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        },
        color = color,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun MoreMenu(
    canDelete: Boolean,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onChangeSpeaker: () -> Unit,
    onRemoveSpeaker: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.more)
    Box(Modifier.offset(x = 14.dp)) { // lines the dots up with the edge of the page
        IconButton({ open = true }, Modifier.semantics { contentDescription = label }) {
            Canvas(Modifier.size(20.dp, 4.dp)) {
                repeat(3) { drawCircle(Desk.White, 2.dp.toPx(), Offset((2 + it * 8).dp.toPx(), center.y)) }
            }
        }
        DropdownMenu(open, { open = false }) {
            @Composable
            fun item(text: Int, action: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge) },
                onClick = {
                    open = false
                    action()
                },
            )
            item(R.string.reset, onReset)
            if (canDelete) item(R.string.delete_profile, onDelete)
            item(R.string.change_speaker, onChangeSpeaker)
            item(R.string.remove_speaker, onRemoveSpeaker)
        }
    }
}

/** Asks for a name and what to start from; no preset means the sound in use now. */
@Composable
private fun NewProfileDialog(onDismiss: () -> Unit, onCreate: (String, Preset?) -> Unit) {
    var preset by rememberSaveable { mutableStateOf<Preset?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_profile_title)) },
        text = {
            NewProfileForm(name, preset) { newName, newPreset ->
                name = newName
                preset = newPreset
            }
        },
        confirmButton = {
            TextButton({ onCreate(name.trim(), preset) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun NewProfileForm(name: String, preset: Preset?, onChange: (String, Preset?) -> Unit) {
    val presetNames = Preset.entries.associateWith { stringResource(it.label) }
    fun choose(next: Preset?) {
        val untouched = name.isBlank() || name == presetNames[preset]
        onChange(if (untouched) presetNames[next].orEmpty() else name, next)
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.start_from))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(stringResource(R.string.current_sound), selected = preset == null) { choose(null) }
            presetNames.forEach { (option, label) -> Choice(label, selected = preset == option) { choose(option) } }
        }
        Text(stringResource(preset?.about ?: R.string.current_sound_about), Modifier.padding(vertical = 8.dp))
        OutlinedTextField(
            name,
            { onChange(it.take(40), preset) },
            label = { Text(stringResource(R.string.name)) },
            singleLine = true,
        )
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onSelect: () -> Unit) = FilterChip(
    selected,
    onSelect,
    label = { Text(label) },
    colors = FilterChipDefaults.filterChipColors(
        labelColor = Desk.White,
        selectedContainerColor = Desk.White,
        selectedLabelColor = Desk.Black,
    ),
)
