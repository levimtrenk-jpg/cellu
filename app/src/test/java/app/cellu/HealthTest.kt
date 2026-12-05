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

    private fun session(day: Int, from: Int, to: Int): List<Sample> {
        val t0 = 1_700_000_000_000L + day * 86_400_000L
        return (from..to step 10).mapIndexed { i, lv -> Sample(t0 + i * 15 * 60_000L, lv, true) } + Sample(t0 + 20 * 3_600_000L, to - 5, false)
    }
    @Test fun habitsCountsStopsBelow90() {
        val s = session(0, 20, 80) + session(1, 20, 100) + session(2, 30, 70) + session(3, 10, 60)
        val now = 1_700_000_000_000L + 3 * 86_400_000L + 22 * 3_600_000L
        assertEquals(3 to 4, Estimate.habits(s, now))
    }
    @Test fun habitsNeedsThree() = assertNull(Estimate.habits(session(0, 20, 80), 1_700_000_000_000L + 3_600_000L))
}
