package app.singasong.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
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

private val FADER_HEIGHT = 300.dp
private val TRACK_INSET = 10.dp // room for the handle at either end
private val GRAB_DISTANCE = 28.dp
private val SCALE = listOf(10, 5, 0, -5, -10)

fun snapDb(value: Float): Float = ((value * 10).roundToInt() / 10f).coerceIn(-MAX_GAIN_DB, MAX_GAIN_DB)

fun formatDb(value: Float): String =
    if (abs(value) < .05f) "0 dB" else String.format(Locale.getDefault(), "%+.1f dB", value)

/** The value to draw: exactly [value] while the finger is on it, otherwise gliding towards it. */
@Composable
fun gliding(value: Float, held: Boolean): () -> Float {
    val glide by animateFloatAsState(
        value,
        if (held) snap() else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "glide",
    )
    return { if (held) value else glide }
}

/** Ten faders. Each shows what is heard: the band together with the tone sliders. */
@Composable
fun Equalizer(tuning: Tuning, onBand: (Int, Float) -> Unit, modifier: Modifier = Modifier) {
    var touched by remember { mutableIntStateOf(-1) }
    val heard = tuning.curve()
    val scaleStyle = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    val scale = remember(measurer, scaleStyle) {
        SCALE.map { it to measurer.measure(if (it > 0) "+$it" else "$it", scaleStyle.copy(color = Desk.Quiet)) }
    }
    val gutter = with(LocalDensity.current) { scale.maxOf { it.second.size.width }.toDp() } + 6.dp

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (touched < 0) {
                Text(stringResource(R.string.equalizer_hint), color = Desk.Quiet)
            } else {
                Text(stringResource(R.string.band_name, BAND_HZ[touched]))
                Text(formatDb(heard[touched]), color = Desk.Quiet)
            }
        }
        BoxWithConstraints(
            Modifier.padding(top = 14.dp).fillMaxWidth().drawBehind {
                scale.forEach { (db, text) ->
                    val y = dbToY(db.toFloat(), FADER_HEIGHT.toPx(), TRACK_INSET.toPx())
                    drawText(text, topLeft = Offset(0f, y - text.size.height / 2f))
                    drawLine(
                        if (db == 0) Desk.Zero else Desk.Grid,
                        Offset(gutter.toPx(), y), Offset(size.width, y), 1.dp.toPx(),
                    )
                }
            }.padding(start = gutter),
        ) {
            // Large text widens the strips, and the row then scrolls sideways.
            val stripWidth = max(maxWidth / BAND_HZ.size, 28.dp * LocalDensity.current.fontScale)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                BAND_HZ.forEachIndexed { i, hz ->
                    Column(Modifier.width(stripWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        Fader(hz, heard[i], bright = i == touched) {
                            touched = i
                            onBand(i, it)
                        }
                        Text(
                            if (hz < 1000) "$hz" else "${hz / 1000}k",
                            Modifier.padding(top = 6.dp),
                            color = if (i == touched) Desk.White else Desk.Quiet,
                            style = scaleStyle,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun dbToY(db: Float, height: Float, inset: Float): Float =
    inset + (MAX_GAIN_DB - db) / (2 * MAX_GAIN_DB) * (height - 2 * inset)

@Composable
private fun Fader(hz: Int, gain: Float, bright: Boolean, onGain: (Float) -> Unit) {
    val label = stringResource(R.string.band_label, hz)
    val currentGain by rememberUpdatedState(gain)
    val currentOnGain by rememberUpdatedState(onGain)
    var held by remember { mutableStateOf(false) }
    val shown = gliding(gain, held)
    fun set(value: Float) = currentOnGain(snapDb(value))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(FADER_HEIGHT)
            .pointerInput(Unit) {
                val inset = TRACK_INSET.toPx()
                val dbPerPixel = 2 * MAX_GAIN_DB / (size.height - 2 * inset)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val handleY = dbToY(currentGain, size.height.toFloat(), inset)
                    // Only the handle can be dragged, so swiping elsewhere scrolls the page.
                    if (abs(down.position.y - handleY) > GRAB_DISTANCE.toPx()) return@awaitEachGesture
                    var dragged = currentGain
                    fun move(pixels: Float) {
                        dragged = (dragged - pixels * dbPerPixel).coerceIn(-MAX_GAIN_DB, MAX_GAIN_DB)
                        set(dragged)
                    }
                    try {
                        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                            change.consume()
                            held = true
                            move(over)
                        } ?: return@awaitEachGesture
                        verticalDrag(start.id) {
                            move(it.positionChange().y)
                            it.consume()
                        }
                    } finally {
                        held = false
                    }
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = formatDb(gain)
                progressBarRangeInfo = ProgressBarRangeInfo(gain, -MAX_GAIN_DB..MAX_GAIN_DB)
                setProgress { set(it); true }
            },
    ) {
        val inset = TRACK_INSET.toPx()
        val x = size.width / 2
        fun y(db: Float) = dbToY(db, size.height, inset)
        val handleY = y(shown())
        val line = 2.dp.toPx()
        drawLine(Desk.Track, Offset(x, y(MAX_GAIN_DB)), Offset(x, y(-MAX_GAIN_DB)), line, StrokeCap.Round)
        drawLine(Desk.White, Offset(x, y(0f)), Offset(x, handleY), line)

        val handle = Size(20.dp.toPx(), 12.dp.toPx())
        val gap = 1.dp.toPx() // keeps the handle clear of the lines behind it
        val corner = Offset(x - handle.width / 2, handleY - handle.height / 2)
        drawRoundRect(
            Desk.Black, corner - Offset(gap, gap), Size(handle.width + 2 * gap, handle.height + 2 * gap),
            CornerRadius(4.dp.toPx()),
        )
        drawRoundRect(if (bright) Desk.White else Desk.Handle, corner, handle, CornerRadius(3.dp.toPx()))
        val mark = 6.dp.toPx()
        drawLine(Desk.Black, Offset(x - mark, handleY), Offset(x + mark, handleY), 1.5.dp.toPx())
    }
}
