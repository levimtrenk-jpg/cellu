package app.cellu

import app.cellu.data.AppUsage
import app.cellu.data.IssueId
import app.cellu.score.Inputs
import app.cellu.score.ScoreEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreEngineTest {
    private val clean = Inputs(30f, true, 30_000, 40, true, false, false, false, emptyList())

    @Test fun cleanPhoneScores100() {
        val i = ScoreEngine.issues(clean)
        assertTrue(i.isEmpty()); assertEquals(100, ScoreEngine.score(i))
    }

    @Test fun hotBatteryCostsByTier() {
        assertEquals(88, ScoreEngine.score(ScoreEngine.issues(clean.copy(tempC = 41f))))
        assertEquals(80, ScoreEngine.score(ScoreEngine.issues(clean.copy(tempC = 46f))))
    }

    @Test fun screenGroupIsCapped() {
        val i = ScoreEngine.issues(clean.copy(timeoutMs = 600_000, autoBrightness = false, brightnessPct = 90))
        assertEquals(25, i.sumOf { it.penalty })
    }

    @Test fun heavyAppsOnlyCountOverTwoHoursAndAreCapped() {
        val apps = (1..5).map { AppUsage("p$it", "App$it", 0, 3 * 3600_000L) } + AppUsage("light", "Light", 0, 3600_000L)
        val i = ScoreEngine.issues(clean.copy(heavyApps = apps))
        assertEquals(3, i.count { it.id == IssueId.BACKGROUND_APP })
        assertEquals(30, i.sumOf { it.penalty })
    }

    @Test fun nullUsageMeansNoAppIssues() {
        assertTrue(ScoreEngine.issues(clean.copy(heavyApps = null)).none { it.id == IssueId.BACKGROUND_APP })
    }

    @Test fun scoreNeverBelowZero() {
        val worst = clean.copy(tempC = 50f, healthOk = false, timeoutMs = 900_000, autoBrightness = false, brightnessPct = 100,
            nfc = true, bluetooth = true, location = true, heavyApps = (1..3).map { AppUsage("p$it", "A", 0, 9 * 3600_000L) })
        val s = ScoreEngine.score(ScoreEngine.issues(worst))
        assertTrue(s in 0..100)
    }

    @Test fun batterySaverIssueOnlyWhenLowAndOff() {
        assertEquals(96, ScoreEngine.score(ScoreEngine.issues(clean.copy(lowNoSaver = true))))
        assertEquals(100, ScoreEngine.score(ScoreEngine.issues(clean)))
    }
}
