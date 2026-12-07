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
    @Test fun uahRateFromChargeCounter() {
        val h = 3_600_000L
        val s = listOf(Sample(0, 50, false, 1_000_000), Sample(h, 48, false, 950_000))
        assertEquals(50_000.0, Estimate.uahRate(s, h)!!, 0.1)
    }
    @Test fun uahRateIgnoresSamplesWithoutReading() = assertNull(Estimate.uahRate(listOf(Sample(0, 50, false), Sample(3_600_000L, 40, false)), 3_600_000L))
    @Test fun uahLeftLeavesLastPercent() = assertEquals(((1_000_000 - 20_000) / 100_000.0 * 3_600_000L).toLong(), Estimate.uahLeftMs(1_000_000, 50, 100_000.0))
    @Test fun logRoundTripKeepsUahAndOldFormat() {
        val d = app.cellu.data.Drain.decode("1,50,0;2,49,1,900000")
        assertEquals(0L, d[0].uah); assertEquals(900_000L, d[1].uah)
    }
}
