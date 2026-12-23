package com.coffeein.app.domain

import com.coffeein.app.domain.engine.PharmacokineticsEngine
import com.coffeein.app.domain.model.AbsorptionProfile
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.ConcentrationZone
import com.coffeein.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PharmacokineticsEngineTest {

    private val defaultProfile = UserProfile()

    @Test
    fun defaultProfile_matchesExampleMetricsAndLimits() {
        assertEquals(20.76, defaultProfile.bmi, 0.05)
        assertEquals(38.02, defaultProfile.volumeOfDistributionL, 0.05)
        assertEquals(342.0, defaultProfile.effectiveDailyLimitMg, 0.01)
        assertEquals(180.0, defaultProfile.effectiveSingleLimitMg, 0.01)
        assertEquals("23:00", defaultProfile.formattedBedtime)
        assertEquals(1.2, defaultProfile.bedtimeTargetMgPerL, 0.0)
    }

    @Test
    fun batemanCurve_zeroAtOrigin_peaksNear45Min_andDecaysWith5hHalfLife() {
        val t0 = 1_700_000_000_000L
        val intake = CaffeineIntake(
            id = 1,
            doseMg = 100.0,
            timestampEpochMillis = t0,
            absorptionProfile = AbsorptionProfile.NORMAL
        )

        val atZero = PharmacokineticsEngine.evaluateAt(listOf(intake), t0, defaultProfile)
        assertEquals(0.0, atZero.activeBodyMg, 1e-6)
        assertEquals(99.0, atZero.unabsorbedGiMg, 1e-3)

        val peak = PharmacokineticsEngine.findPeakInWindow(
            intakes = listOf(intake),
            startMillis = t0,
            endMillis = t0 + 3 * PharmacokineticsEngine.MILLIS_PER_HOUR,
            stepMinutes = 1,
            profile = defaultProfile
        )
        val peakMinutes = (peak.timestampEpochMillis - t0) / PharmacokineticsEngine.MILLIS_PER_MINUTE
        assertTrue("Peak should occur around 45 min, got $peakMinutes", peakMinutes in 43..47)
        assertEquals(89.2, peak.activeBodyMg, 1.5)
        assertEquals(2.35, peak.concentrationMgPerL, 0.08)

        // Compare 5h and 10h post-dose: in elimination tail, ratio should be ~0.50 (one half-life)
        val at5h = PharmacokineticsEngine.evaluateAt(
            listOf(intake),
            t0 + 5 * PharmacokineticsEngine.MILLIS_PER_HOUR,
            defaultProfile
        )
        val at10h = PharmacokineticsEngine.evaluateAt(
            listOf(intake),
            t0 + 10 * PharmacokineticsEngine.MILLIS_PER_HOUR,
            defaultProfile
        )
        assertEquals(0.5, at10h.concentrationMgPerL / at5h.concentrationMgPerL, 0.005)
    }

    @Test
    fun linearSuperposition_multipleDosesSumAccurately() {
        val t0 = 1_700_000_000_000L
        val first = CaffeineIntake(1, 80.0, t0)
        val second = CaffeineIntake(2, 60.0, t0 + 2 * PharmacokineticsEngine.MILLIS_PER_HOUR)
        val evalTime = t0 + 4 * PharmacokineticsEngine.MILLIS_PER_HOUR

        val c1 = PharmacokineticsEngine.evaluateAt(listOf(first), evalTime, defaultProfile).concentrationMgPerL
        val c2 = PharmacokineticsEngine.evaluateAt(listOf(second), evalTime, defaultProfile).concentrationMgPerL
        val combined = PharmacokineticsEngine.evaluateAt(listOf(first, second), evalTime, defaultProfile).concentrationMgPerL

        assertEquals(c1 + c2, combined, 1e-9)
    }

    @Test
    fun recentIntakes_keepsSlowMetabolismAndChartStartContributions() {
        val hour = PharmacokineticsEngine.MILLIS_PER_HOUR
        val now = 1_700_000_000_000L
        val profile = defaultProfile.copy(halfLifeHours = 9.0)
        val start = now - 12 * hour
        val history = listOf(-1L, 1L, 73L, 138L, 139L).mapIndexed { index, hoursAgo ->
            CaffeineIntake(index + 1L, 100.0, now - hoursAgo * hour)
        }
        val recent = PharmacokineticsEngine.recentIntakes(history, start, profile)
        assertEquals(history.take(4), recent)
        assertEquals(
            PharmacokineticsEngine.generateCurve(history, start, now + 24 * hour, 15, profile),
            PharmacokineticsEngine.generateCurve(recent, start, now + 24 * hour, 15, profile)
        )
        val forAdvice = PharmacokineticsEngine.recentIntakes(history, now, profile)
        assertEquals(history.take(3), forAdvice)
        assertEquals(
            PharmacokineticsEngine.evaluateAt(history, now, profile),
            PharmacokineticsEngine.evaluateAt(forAdvice, now, profile)
        )
    }

    @Test
    fun recentIntakes_keepsTheFullQuotaWindowForFastElimination() {
        val now = 1_700_000_000_000L
        val intake = CaffeineIntake(1, 60.0, now - 23 * PharmacokineticsEngine.MILLIS_PER_HOUR)
        val recent = PharmacokineticsEngine.recentIntakes(listOf(intake), now, defaultProfile.copy(halfLifeHours = 1.5))
        assertEquals(listOf(intake), recent)
    }

    @Test
    fun degenerateKaEqualsKe_doesNotProduceNaN() {
        val ke = defaultProfile.eliminationRateKePerHour
        val fraction = PharmacokineticsEngine.unitActiveFraction(deltaHours = 2.0, kaPerHour = ke, kePerHour = ke)
        assertTrue(fraction.isFinite() && fraction > 0.0)
    }

    @Test
    fun zoneClassification_matchesDefaultThresholds() {
        assertEquals(ConcentrationZone.SLEEP_READY, PharmacokineticsEngine.classifyZone(0.6, defaultProfile))
        assertEquals(ConcentrationZone.LOW_BASELINE, PharmacokineticsEngine.classifyZone(1.3, defaultProfile))
        assertEquals(ConcentrationZone.OPTIMAL_FOCUS, PharmacokineticsEngine.classifyZone(2.8, defaultProfile))
        assertEquals(ConcentrationZone.CAUTION_HIGH, PharmacokineticsEngine.classifyZone(5.2, defaultProfile))
        assertEquals(ConcentrationZone.OVERLOAD, PharmacokineticsEngine.classifyZone(6.8, defaultProfile))
    }
}
