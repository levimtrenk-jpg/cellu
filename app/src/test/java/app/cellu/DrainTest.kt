package app.cellu

import app.cellu.data.Drain
import app.cellu.data.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrainTest {
    private val H = Drain.HOUR
    @Test fun skipsChargingAndGaps() {
        val s = listOf(Sample(0, 90, false), Sample(H, 85, false), Sample(2 * H, 86, true), Sample(3 * H, 90, false), Sample(4 * H, 88, false), Sample(9 * H, 70, false))
        val d = Drain.discharge(s, 0, 10 * H)
        assertEquals(7, d.percent); assertEquals(2.0, d.hours, 0.001)
    }
    @Test fun beforeAfterNeedsThreeDaysEach() {
        val s = (0..200).map { Sample(it * H, 100 - (it % 20), false) }
        assertNull(Drain.beforeAfter(s, 2 * Drain.DAY, 200 * H))
        assertNull(Drain.beforeAfter(s, null, 200 * H))
    }
    @Test fun roundTrip() {
        val s = listOf(Sample(5, 50, true), Sample(9, 49, false))
        assertEquals(s, Drain.decode(Drain.encode(s)))
    }
}
