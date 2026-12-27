package app.singasong.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.singasong.tuning.MAX_GAIN_DB

private val THUMB = 20.dp

/** A thin slider that fills from the middle, so a boost and a cut look different. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToneSlider(label: Int, value: Float, onValue: (Float) -> Unit) {
    val name = stringResource(label)
    val interactions = remember { MutableInteractionSource() }
    val held by interactions.collectIsDraggedAsState()
    val shown = gliding(value, held)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name)
        Text(formatDb(value), color = Desk.Quiet)
    }
    Slider(
        shown(),
        onValueChange = { onValue(snapDb(it)) },
        Modifier.semantics {
            contentDescription = name
            stateDescription = formatDb(value)
        },
        interactionSource = interactions,
        thumb = { Box(Modifier.size(THUMB).background(Desk.White, CircleShape)) },
        track = {
            Canvas(Modifier.fillMaxWidth().height(THUMB)) {
                val line = 2.dp.toPx()
                val middle = center.y
                val end = (shown() + MAX_GAIN_DB) / (2 * MAX_GAIN_DB) * size.width
                // The slider keeps half a thumb free at each end; the line runs through it to the edges.
                val edge = THUMB.toPx() / 2
                drawLine(Desk.Track, Offset(-edge, middle), Offset(size.width + edge, middle), line, StrokeCap.Round)
                val tick = 6.dp.toPx()
                drawLine(Desk.Tick, center - Offset(0f, tick), center + Offset(0f, tick), 1.dp.toPx())
                drawLine(Desk.White, center, Offset(end, middle), line)
            }
        },
        valueRange = -MAX_GAIN_DB..MAX_GAIN_DB,
    )
}
