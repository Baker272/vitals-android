package dev.baker272.vitals.core.charts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongPressScrubTest {
    @Test
    fun `a swipe that never long presses is not accepted and shows no marker`() {
        val scrub = LongPressScrub()
        assertFalse(scrub.accepts(ScrubEvent.MOVE))
        assertFalse(scrub.markerVisible(ScrubEvent.MOVE))
        assertFalse(scrub.scrubbing)
    }

    @Test
    fun `a press alone starts nothing`() {
        val scrub = LongPressScrub()
        assertFalse(scrub.accepts(ScrubEvent.OTHER))
        assertFalse(scrub.markerVisible(ScrubEvent.OTHER))
    }

    @Test
    fun `long press then drag scrubs until release`() {
        val scrub = LongPressScrub()
        assertTrue(scrub.accepts(ScrubEvent.LONG_PRESS))
        assertTrue(scrub.markerVisible(ScrubEvent.LONG_PRESS))
        assertTrue(scrub.scrubbing)
        assertTrue(scrub.accepts(ScrubEvent.MOVE))
        assertTrue(scrub.markerVisible(ScrubEvent.MOVE))
        assertFalse(scrub.markerVisible(ScrubEvent.RELEASE))
        assertFalse(scrub.scrubbing)
        assertFalse(scrub.accepts(ScrubEvent.MOVE))
    }
}
