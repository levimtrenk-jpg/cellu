package app.cellu

import app.cellu.data.DayScore
import app.cellu.data.Estimate
import app.cellu.data.Sample
import org.junit.Assert.*
import org.junit.Test

class HealthTest {
    private fun d(c: Int?) = DayScore(0, 90, c)
    @Test fun healthIsMedianOverDesign() = assertEquals(90, Estimate.health(4000, listOf(d(3600), d(3500), d(3700), d(3600))))
    @Test fun healthNeedsThreeReadings() = assertNull(Estimate.health(4000, listOf(d(3600), d(3600))))
    @Test fun healthRejectsNonsense() = assertNull(Estimate.health(4000, listOf(d(9000), d(9000), d(9000))))
    @Test fun healthNeedsDesign() = assertNull(Estimate.health(null, listOf(d(3600), d(3600), d(3600))))
    @Test fun taperAddsSlowTail() = assertEquals(((30 / 30.0 + 20 / 15.0) * 3_600_000L).toLong(), Estimate.taperToFullMs(50, 30.0))
    @Test fun taperAbove80IsAllSlow() = assertEquals((10 / 15.0 * 3_600_000L).toLong(), Estimate.taperToFullMs(90, 30.0))
}
