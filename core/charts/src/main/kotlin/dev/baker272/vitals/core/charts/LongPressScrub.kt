package dev.baker272.vitals.core.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerController
import com.patrykandpatrick.vico.compose.cartesian.marker.Interaction

/** The touch events [LongPressScrub] cares about. Everything else is [OTHER]. */
internal enum class ScrubEvent { LONG_PRESS, MOVE, RELEASE, OTHER }

/**
 * Scrubbing starts only after a long press and then follows the finger until it lifts. A quick horizontal swipe never starts
 * it and is never consumed, so a parent can use it to page between periods.
 */
internal class LongPressScrub {
    /** True from the long press until the finger lifts. While true, moves are consumed so the parent does not page. */
    var scrubbing: Boolean = false
        private set

    /** Whether the chart should look at this event at all. */
    fun accepts(event: ScrubEvent): Boolean = when (event) {
        ScrubEvent.LONG_PRESS -> true
        ScrubEvent.MOVE, ScrubEvent.RELEASE -> scrubbing
        ScrubEvent.OTHER -> false
    }

    /** Updates the state for [event] and says whether the marker shows afterwards. */
    fun markerVisible(event: ScrubEvent): Boolean {
        when (event) {
            ScrubEvent.LONG_PRESS -> scrubbing = true
            ScrubEvent.RELEASE -> scrubbing = false
            ScrubEvent.MOVE, ScrubEvent.OTHER -> Unit
        }
        return scrubbing
    }
}

private class LongPressMarkerController(private val scrub: LongPressScrub) : CartesianMarkerController {
    override val acceptsLongPress: Boolean = true
    override val lock: CartesianMarkerController.Lock = CartesianMarkerController.Lock.Position
    override val consumeMoveEvents: Boolean get() = scrub.scrubbing

    override fun shouldAcceptInteraction(interaction: Interaction, targets: List<CartesianMarker.Target>): Boolean =
        scrub.accepts(interaction.toScrubEvent())

    override fun shouldShowMarker(interaction: Interaction, targets: List<CartesianMarker.Target>): Boolean =
        scrub.markerVisible(interaction.toScrubEvent())
}

private fun Interaction.toScrubEvent(): ScrubEvent = when (this) {
    is Interaction.LongPress -> ScrubEvent.LONG_PRESS
    is Interaction.Move -> ScrubEvent.MOVE
    is Interaction.Release, is Interaction.Exit -> ScrubEvent.RELEASE
    else -> ScrubEvent.OTHER
}

/** A marker controller that shows the scrub marker only after a long press. */
@Composable
internal fun rememberLongPressMarkerController(): CartesianMarkerController = remember { LongPressMarkerController(LongPressScrub()) }
