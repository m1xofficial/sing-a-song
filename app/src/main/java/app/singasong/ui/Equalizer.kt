package app.singasong.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.singasong.R
import app.singasong.tuning.BAND_HZ
import app.singasong.tuning.MAX_GAIN_DB
import app.singasong.tuning.Tuning
import app.singasong.tuning.curve
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val FADER_HEIGHT = 232.dp
private val GRAB_DISTANCE = 28.dp
private const val THREADS = 40 // one woven thread for every half decibel from -10 to +10

fun snapDb(value: Float): Float = ((value * 2).roundToInt() / 2f).coerceIn(-MAX_GAIN_DB, MAX_GAIN_DB)

fun formatDb(value: Float): String =
    if (value == 0f) "0 dB" else String.format(Locale.getDefault(), "%+.1f dB", value)

/** Ten strips of speaker cloth. Lit threads show what is heard; the bar shows the band's own setting. */
@Composable
fun Equalizer(tuning: Tuning, onBand: (Int, Float) -> Unit, modifier: Modifier = Modifier) {
    var touched by remember { mutableIntStateOf(-1) }
    val heard = tuning.curve()
    Column(modifier.fillMaxWidth().background(Cloth.Petrol).padding(vertical = 20.dp)) {
        Text(
            if (touched < 0) {
                stringResource(R.string.equalizer_hint)
            } else {
                stringResource(R.string.band_reading, BAND_HZ[touched], formatDb(tuning.bands[touched]))
            },
            Modifier.padding(horizontal = 24.dp),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        BoxWithConstraints(Modifier.padding(top = 16.dp)) {
            // Large text widens the strips, and the row then scrolls sideways.
            val stripWidth = max((maxWidth - 24.dp) / BAND_HZ.size, 28.dp * LocalDensity.current.fontScale)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                BAND_HZ.forEachIndexed { i, hz ->
                    Column(Modifier.width(stripWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        Fader(hz, tuning.bands[i], heard[i]) {
                            touched = i
                            onBand(i, it)
                        }
                        Text(
                            if (hz < 1000) "$hz" else "${hz / 1000}k",
                            Modifier.padding(top = 8.dp),
                            color = Cloth.Label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Fader(hz: Int, gain: Float, heard: Float, onGain: (Float) -> Unit) {
    val label = stringResource(R.string.band_label, hz)
    val currentGain by rememberUpdatedState(gain)
    val currentOnGain by rememberUpdatedState(onGain)
    val dbPerPixel = 2 * MAX_GAIN_DB / with(LocalDensity.current) { FADER_HEIGHT.toPx() }
    fun set(value: Float) {
        val snapped = snapDb(value)
        if (snapped != currentGain) currentOnGain(snapped)
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(FADER_HEIGHT)
            .pointerInput(dbPerPixel) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val barY = (MAX_GAIN_DB - currentGain) / dbPerPixel
                    // Only the bar can be dragged, so swiping elsewhere scrolls the page.
                    if (abs(down.position.y - barY) > GRAB_DISTANCE.toPx()) return@awaitEachGesture
                    var dragged = currentGain
                    fun move(pixels: Float) {
                        dragged = (dragged - pixels * dbPerPixel).coerceIn(-MAX_GAIN_DB, MAX_GAIN_DB)
                        set(dragged)
                    }
                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                        change.consume()
                        move(over)
                    } ?: return@awaitEachGesture
                    verticalDrag(start.id) {
                        move(it.positionChange().y)
                        it.consume()
                    }
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = formatDb(gain)
                progressBarRangeInfo = ProgressBarRangeInfo(gain, -MAX_GAIN_DB..MAX_GAIN_DB, THREADS - 1)
                setProgress { set(it); true }
            },
    ) {
        val inset = 5.dp.toPx()
        val pitch = size.height / THREADS
        repeat(THREADS) { row ->
            val db = MAX_GAIN_DB - (row + .5f) * 2 * MAX_GAIN_DB / THREADS
            val lit = if (db > 0) db < heard else db > heard
            // Alternate rows lean the other way, like a woven grille.
            val lean = if (row % 2 == 0) pitch * .3f else -pitch * .3f
            val y = (row + .5f) * pitch
            drawLine(
                if (lit) Cloth.Thread else Cloth.Slack,
                Offset(inset, y + lean),
                Offset(size.width - inset, y - lean),
                strokeWidth = if (lit) pitch * .55f else pitch * .3f,
                cap = StrokeCap.Round,
            )
        }
        val bar = Size(size.width - 4.dp.toPx(), 10.dp.toPx())
        val center = (1 - (gain + MAX_GAIN_DB) / (2 * MAX_GAIN_DB)) * size.height
        val top = (center - bar.height / 2).coerceIn(0f, size.height - bar.height)
        drawRoundRect(Cloth.Petrol, Offset(0f, top - 2.dp.toPx()), Size(size.width, bar.height + 4.dp.toPx()))
        drawRoundRect(Color.White, Offset(2.dp.toPx(), top), bar, CornerRadius(3.dp.toPx()))
    }
}
