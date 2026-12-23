package com.coffeein.app.domain

import com.coffeein.app.domain.engine.IntakeAdvisor
import com.coffeein.app.domain.model.AdviceStatus
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.LimitingFactor
import com.coffeein.app.domain.model.UserProfile
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntakeAdvisorTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val profile = UserProfile()
    private val lateBedtime = profile.copy(bedtimeHour = 0, bedtimeMinute = 30)

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun defaultLimits_boundWeightScalingAndAccountForAge() {
        val adult = profile.copy(weightKg = 100.0)
        assertEquals(400.0, adult.effectiveDailyLimitMg, 0.0)
        assertEquals(200.0, adult.effectiveSingleLimitMg, 0.0)
        assertEquals(180.0, profile.copy(ageYears = 17).effectiveDailyLimitMg, 0.0)
        assertEquals(342.0, profile.copy(ageYears = 18).effectiveDailyLimitMg, 0.0)
        val custom = adult.copy(customDailyLimitMg = 180.0, customSingleLimitMg = 70.0)
        assertEquals(180.0, custom.effectiveDailyLimitMg, 0.0)
        assertEquals(70.0, custom.effectiveSingleLimitMg, 0.0)
    }

    @Test
    fun preview_respectsFractionalDoseAndRollingWindowBoundaries() {
        val now = epoch(2026, 11, 24, 9, 0)
        val records = listOf(
            CaffeineIntake(1, 90.0, now - 86_400_000L),
            CaffeineIntake(2, 162.0, now - 86_400_000L + 1),
            CaffeineIntake(3, 50.0, now + 1)
        )
        val candidate = CaffeineIntake(0, 180.1, now)
        val impact = IntakeAdvisor.simulateAdditionalIntake(records, candidate, now, profile, zone)
        assertEquals(342.1, impact.projected24hTotalMg, 1e-8)
        assertTrue(impact.exceedsSingleLimit)
        assertTrue(impact.exceedsDailyLimit)
        assertEquals(AdviceStatus.STOP_FOR_NOW, impact.verdictStatus)
    }

    @Test
    fun lateNightPreviewAndDashboard_agreeAfterBedtime() {
        val now = epoch(2026, 11, 25, 1, 30)
        val intake = CaffeineIntake(1, 60.0, now - 600_000L)
        val preview = IntakeAdvisor.simulateAdditionalIntake(emptyList(), intake, now, profile, zone)
        val saved = IntakeAdvisor.evaluateAdvice(listOf(intake), now, profile, zone)
        assertEquals(AdviceStatus.STOP_FOR_NOW, preview.verdictStatus)
        assertEquals(saved.status, preview.verdictStatus)
        assertEquals(saved.projectedBedtimeConcentrationMgPerL, preview.projectedBedtimeConcentrationMgPerL, 1e-9)
    }

    @Test
    fun postMidnightBedtime_resolvedToNextDayDuringDaytime_andSameDayJustAfterMidnight() {
        val afternoon = epoch(2026, 11, 24, 14, 0)
        val schedDay = IntakeAdvisor.resolveBedtimeSchedule(afternoon, lateBedtime, zone)
        assertEquals(epoch(2026, 11, 25, 0, 30), schedDay.targetBedtimeMillis)
        assertFalse(schedDay.isPastBedtimeLateNight)

        val justAfterMidnight = epoch(2026, 11, 25, 0, 5)
        val schedBeforeBed = IntakeAdvisor.resolveBedtimeSchedule(justAfterMidnight, lateBedtime, zone)
        assertEquals(epoch(2026, 11, 25, 0, 30), schedBeforeBed.targetBedtimeMillis)
        assertFalse(schedBeforeBed.isPastBedtimeLateNight)

        val lateNight = epoch(2026, 11, 25, 1, 30)
        val schedLate = IntakeAdvisor.resolveBedtimeSchedule(lateNight, lateBedtime, zone)
        assertTrue(schedLate.isPastBedtimeLateNight)
    }

    @Test
    fun emptyMorning_allowsReferenceDoseAndCalculatesCutoff() {
        val now = epoch(2026, 11, 24, 9, 0)
        val advice = IntakeAdvisor.evaluateAdvice(emptyList(), now, profile, zone)

        assertEquals(AdviceStatus.SAFE_TO_CONSUME, advice.status)
        assertTrue(advice.canTakeRefDoseNow)
        assertEquals(180.0, advice.maxAdditionalDoseNowMg, 1.0)
        assertNotNull(advice.todayCutoffTimeForRefDoseMillis)

        // 80 mg 达到 1.2 mg/L 的衰减时间约为 4 小时 11 分钟，二分查找精度为一分钟。
        val cutoff = advice.todayCutoffTimeForRefDoseMillis!!
        assertTrue(cutoff in epoch(2026, 11, 24, 18, 47)..epoch(2026, 11, 24, 18, 49))
    }

    @Test
    fun eveningPastCutoff_blocksMoreIntakeAndSchedulesTomorrowMorning() {
        val now = epoch(2026, 11, 24, 21, 0)
        val advice = IntakeAdvisor.evaluateAdvice(emptyList(), now, lateBedtime, zone)

        assertTrue(advice.isPastTodayCutoff)
        assertNull(advice.todayCutoffTimeForRefDoseMillis)
        assertFalse(advice.canTakeRefDoseNow)
        assertTrue(advice.maxAdditionalDoseNowMg < 80.0)
        assertEquals(LimitingFactor.BEDTIME_SLEEP_TARGET, advice.limitingFactor)

        // 跨午夜作息下，二分精修不可退回起床前。
        assertEquals(epoch(2026, 11, 25, 7, 30), advice.nextSafeTimeForRefDoseMillis)
    }

    @Test
    fun beforeMidnightBedtime_respectsWakeTimeEvenAcrossDayReset() {
        val earlyBedtime = profile.copy(bedtimeHour = 23, bedtimeMinute = 30)
        val morning = epoch(2026, 11, 25, 7, 0)
        for (now in listOf(epoch(2026, 11, 24, 19, 30), epoch(2026, 11, 25, 4, 55))) {
            val schedule = IntakeAdvisor.resolveBedtimeSchedule(now, earlyBedtime, zone)
            assertEquals(epoch(2026, 11, 24, 23, 30), schedule.targetBedtimeMillis)
            assertEquals(morning, IntakeAdvisor.solveNextSafeTimeMillis(emptyList(), now, earlyBedtime, zone))
        }
    }

    @Test
    fun fiveMinutesBeforeBedtime_doesNotAllowSleepLoophole() {
        val fiveMinBeforeBed = epoch(2026, 11, 25, 0, 25)
        val advice = IntakeAdvisor.evaluateAdvice(emptyList(), fiveMinBeforeBed, lateBedtime, zone)

        assertFalse(advice.canTakeRefDoseNow)
        assertTrue(advice.isPastTodayCutoff)
        // 睡眠窗口应捕获吸收峰值，1.2 mg/L × 38.02 L ÷ 0.892 ≈ 51 mg。
        assertEquals(51.0, advice.maxAdditionalDoseNowMg, 1.0)
    }

    @Test
    fun heavyConsumption_hits24hQuotaLimitAndBlocks() {
        val morning = epoch(2026, 11, 24, 9, 0)
        val noon = epoch(2026, 11, 24, 12, 0)
        val intakes = listOf(
            CaffeineIntake(1, 180.0, morning),
            CaffeineIntake(2, 162.0, noon)
        )
        val checkTime = epoch(2026, 11, 24, 12, 30)
        val advice = IntakeAdvisor.evaluateAdvice(intakes, checkTime, profile, zone)

        assertEquals(342.0, advice.consumedLast24hMg, 0.01)
        assertEquals(0.0, advice.remaining24hQuotaMg, 0.01)
        assertEquals(AdviceStatus.STOP_FOR_NOW, advice.status)
        assertEquals(0.0, advice.maxAdditionalDoseNowMg, 0.01)
        assertFalse(advice.canTakeRefDoseNow)
    }

    @Test
    fun simulationPreview_warnsWhenEveningCoffeeWillDisturbSleep() {
        val now = epoch(2026, 11, 24, 18, 0)
        val candidate = CaffeineIntake(0, 120.0, now, "中杯美式")
        val impact = IntakeAdvisor.simulateAdditionalIntake(emptyList(), candidate, now, profile, zone)

        assertTrue(impact.exceedsBedtimeTarget)
        assertFalse(impact.exceedsSingleLimit)
        assertFalse(impact.exceedsDailyLimit)
        assertTrue(impact.projectedBedtimeConcentrationMgPerL > profile.bedtimeTargetMgPerL)
        assertEquals(AdviceStatus.CAUTION_SMALL_DOSE, impact.verdictStatus)
    }

    @Test
    fun backdatedPreview_matchesCurrentRollingTotalIncludingLaterRecords() {
        val now = epoch(2026, 11, 24, 9, 0)
        val intakes = listOf(
            CaffeineIntake(1, 60.0, epoch(2026, 11, 23, 9, 0)), // 正好 24 小时，排除
            CaffeineIntake(2, 170.0, epoch(2026, 11, 23, 11, 0)),
            CaffeineIntake(3, 120.0, epoch(2026, 11, 24, 8, 30))
        )
        val candidate = CaffeineIntake(0, 70.0, epoch(2026, 11, 24, 8, 0))
        val impact = IntakeAdvisor.simulateAdditionalIntake(intakes, candidate, now, profile, zone)
        val advice = IntakeAdvisor.evaluateAdvice(intakes + candidate, now, profile, zone)

        assertEquals(360.0, impact.projected24hTotalMg, 0.01)
        assertEquals(advice.consumedLast24hMg, impact.projected24hTotalMg, 0.01)
        assertEquals(AdviceStatus.STOP_FOR_NOW, impact.verdictStatus)
    }

    @Test
    fun plannedPreview_usesRollingWindowAtScheduledTime() {
        val now = epoch(2026, 11, 24, 9, 0)
        val previous = CaffeineIntake(1, 140.0, epoch(2026, 11, 23, 10, 0))
        val planned = CaffeineIntake(0, 65.0, epoch(2026, 11, 24, 11, 0))
        val impact = IntakeAdvisor.simulateAdditionalIntake(listOf(previous), planned, now, profile, zone)

        assertEquals(65.0, impact.projected24hTotalMg, 0.01)
    }

    @Test
    fun dailyLimitTakesPriorityWhenSingleLimitIsAlsoExceeded() {
        val now = epoch(2026, 11, 24, 9, 0)
        val previous = CaffeineIntake(1, 170.0, epoch(2026, 11, 23, 10, 0))
        val candidate = CaffeineIntake(0, 190.0, now)
        val impact = IntakeAdvisor.simulateAdditionalIntake(listOf(previous), candidate, now, profile, zone)

        assertTrue(impact.exceedsSingleLimit)
        assertTrue(impact.exceedsDailyLimit)
        assertFalse(impact.exceedsBedtimeTarget)
        assertFalse(impact.exceedsHardStop)
        assertEquals(AdviceStatus.STOP_FOR_NOW, impact.verdictStatus)
    }

    @Test
    fun singleLimitMessage_usesProfileLimitWithoutAssumingDefaultWeight() {
        val now = epoch(2026, 11, 24, 9, 0)
        val custom = profile.copy(weightKg = 72.0, customSingleLimitMg = 110.0)
        val candidate = CaffeineIntake(0, 120.0, now)
        val impact = IntakeAdvisor.simulateAdditionalIntake(emptyList(), candidate, now, custom, zone)

        assertEquals(AdviceStatus.CAUTION_SMALL_DOSE, impact.verdictStatus)
        assertTrue(impact.verdictMessage.contains("110 mg"))
        assertFalse(impact.verdictMessage.contains("kg"))
    }
}
