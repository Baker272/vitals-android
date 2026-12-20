package dev.baker272.vitals.core.charts

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class SparklineGeometryTest {
    private val first = LocalDate.of(2030, 1, 1)

    private fun data(vararg values: Double?, usual: UsualRange? = null) =
        ChartData(values.mapIndexed { i, v -> ChartPoint(first.plusDays(i.toLong()), v) }, usual)

    @Test
    fun `consecutive days make one line from left to right`() {
        val geometry = SparklineGeometry.of(data(1.0, 2.0, 3.0))
        assertThat(geometry.lines).hasSize(1)
        assertThat(geometry.lines.single().map { it.x }).containsExactly(0f, 0.5f, 1f).inOrder()
        assertThat(geometry.dots).isEmpty()
    }

    @Test
    fun `higher values sit higher on screen`() {
        val points = SparklineGeometry.of(data(1.0, 3.0)).lines.single()
        assertThat(points[1].y).isLessThan(points[0].y)
    }

    @Test
    fun `a missing day breaks the line instead of sloping through it`() {
        val geometry = SparklineGeometry.of(data(1.0, 2.0, null, 4.0, 5.0))
        assertThat(geometry.lines).hasSize(2)
        assertThat(geometry.lines[0].map { it.x }).containsExactly(0f, 0.25f).inOrder()
        assertThat(geometry.lines[1].map { it.x }).containsExactly(0.75f, 1f).inOrder()
    }

    @Test
    fun `a lone day between gaps becomes a dot`() {
        val geometry = SparklineGeometry.of(data(1.0, null, 3.0, null, 5.0, 6.0))
        assertThat(geometry.dots.map { it.x }).containsExactly(0f, 0.4f)
        assertThat(geometry.lines).hasSize(1)
    }

    @Test
    fun `no values draws nothing`() {
        assertThat(SparklineGeometry.of(data(null, null, null)).isEmpty).isTrue()
    }

    @Test
    fun `flat values stay inside the box`() {
        val points = SparklineGeometry.of(data(5.0, 5.0, 5.0)).lines.single()
        assertThat(points.map { it.y }.distinct()).hasSize(1)
        assertThat(points.first().y).isAtLeast(0f)
        assertThat(points.first().y).isAtMost(1f)
    }

    @Test
    fun `usual range band is returned as top then bottom and holds values inside it`() {
        val geometry = SparklineGeometry.of(data(4.0, 6.0, 5.0, usual = UsualRange(4.5, 5.5)))
        val band = requireNotNull(geometry.band)
        assertThat(band.start).isLessThan(band.endInclusive)
        val inside = geometry.lines.single()[2].y
        assertThat(inside).isAtLeast(band.start)
        assertThat(inside).isAtMost(band.endInclusive)
    }

    @Test
    fun `band is widened into view when the usual range lies outside the values`() {
        val geometry = SparklineGeometry.of(data(1.0, 2.0, usual = UsualRange(8.0, 9.0)))
        val band = requireNotNull(geometry.band)
        assertThat(band.start).isAtLeast(0f)
        assertThat(band.endInclusive).isAtMost(1f)
    }

    @Test
    fun `no usual range means no band`() {
        assertThat(SparklineGeometry.of(data(1.0, 2.0)).band).isNull()
    }
}
