package com.coffeein.app.ui.util

import com.coffeein.app.domain.engine.PharmacokineticsEngine.MILLIS_PER_HOUR
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntakeFormattersTest {
    private val profile = UserProfile()
    private val intake = CaffeineIntake(doseMg = 80.5, timestampEpochMillis = 0L)

    @Test
    fun doseTextKeepsFractionalValuesWithoutTrailingZero() {
        assertEquals("80", IntakeFormatters.formatDose(80.0))
        assertEquals("80.5", IntakeFormatters.formatDose(80.5))
        assertEquals("1.05", IntakeFormatters.formatDose(1.05))
        assertEquals("3.3", IntakeFormatters.formatTotal(1.1 + 2.2))
    }

    @Test
    fun bothViewsDistinguishPlannedPendingActiveAndClearedIntakes() {
        for (detailed in listOf(false, true)) {
            fun status(time: Long) = IntakeFormatters.status(intake, time, profile, detailed)

            assertEquals("未来计划摄入", status(-1L).text)
            assertEquals("待吸收", status(0L).text)
            assertEquals("待吸收", status(1L).text)
            val active = status(MILLIS_PER_HOUR)
            assertTrue(active.isActive)
            assertEquals(detailed, active.text.contains("mg/L"))
            assertEquals("已基本代谢", status(72L * MILLIS_PER_HOUR).text)
        }
    }

    @Test
    fun minimumDoseIsNotMarkedClearedOnEntryOrAtPeak() {
        val minimum = intake.copy(doseMg = 1.0)
        assertEquals("待吸收", IntakeFormatters.status(minimum, 0L, profile).text)
        assertTrue(IntakeFormatters.status(minimum, 500_000L, profile).text != "已基本代谢")
        assertTrue(IntakeFormatters.status(minimum, MILLIS_PER_HOUR, profile).isActive)
    }
}
