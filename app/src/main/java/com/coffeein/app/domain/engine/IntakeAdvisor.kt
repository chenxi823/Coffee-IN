package com.coffeein.app.domain.engine

import com.coffeein.app.domain.model.AbsorptionProfile
import com.coffeein.app.domain.model.AdviceStatus
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.ConcentrationPoint
import com.coffeein.app.domain.model.IntakeAdvice
import com.coffeein.app.domain.model.LimitingFactor
import com.coffeein.app.domain.model.SimulatedIntakeImpact
import com.coffeein.app.domain.model.UserProfile
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 咖啡因摄入时机与安全剂量决策求解器。
 * 同时综合：
 * 1) 单次摄入参考上限
 * 2) 滚动 24 小时摄入参考上限
 * 3) 体内峰值浓度舒适上限（4.5 mg/L）与过量红线（6.5 mg/L）
 * 4) 睡前残留目标（检查入睡后 2 小时内的吸收峰值）
 */
object IntakeAdvisor {

    private const val DAY_RESET_HOUR = 5
    private const val SLEEP_WINDOW_CHECK_HOURS = 2.0
    private const val DEFAULT_SLEEP_DURATION_HOURS = 7L
    private const val MILLIS_24H = 24L * PharmacokineticsEngine.MILLIS_PER_HOUR

    data class BedtimeSchedule(
        val targetBedtimeMillis: Long,
        val nextWakingMorningMillis: Long,
        val isPastBedtimeLateNight: Boolean
    )

    /**
     * 解析当前时刻对应的目标入睡时间，兼容午夜前和跨午夜两类作息。
     * 以每日 05:00 作为生理昼夜分界点。
     */
    fun resolveBedtimeSchedule(
        nowMillis: Long,
        profile: UserProfile,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BedtimeSchedule {
        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val bedLocalTime = LocalTime.of(
            profile.bedtimeHour.coerceIn(0, 23),
            profile.bedtimeMinute.coerceIn(0, 59)
        )
        val resetTime = LocalTime.of(DAY_RESET_HOUR, 0)
        val nowLocalTime = nowZdt.toLocalTime()
        val isPostMidnightBedtime = bedLocalTime.isBefore(resetTime)

        val tonightBedtimeZdt: ZonedDateTime
        val isPastBedtimeLateNight: Boolean

        if (isPostMidnightBedtime) {
            if (!nowLocalTime.isBefore(resetTime)) {
                // 白天至午夜前，目标入睡时间在次日凌晨。
                tonightBedtimeZdt = nowZdt.toLocalDate().plusDays(1).atTime(bedLocalTime).atZone(zoneId)
                isPastBedtimeLateNight = false
            } else if (nowLocalTime.isBefore(bedLocalTime)) {
                // 午夜后但尚未到目标入睡点。
                tonightBedtimeZdt = nowZdt.toLocalDate().atTime(bedLocalTime).atZone(zoneId)
                isPastBedtimeLateNight = false
            } else {
                // 凌晨已到或已过目标入睡点。
                tonightBedtimeZdt = nowZdt.toLocalDate().atTime(bedLocalTime).atZone(zoneId)
                isPastBedtimeLateNight = true
            }
        } else {
            // 午夜前入睡（如 23:30）
            if (!nowLocalTime.isBefore(resetTime) && nowLocalTime.isBefore(bedLocalTime)) {
                tonightBedtimeZdt = nowZdt.toLocalDate().atTime(bedLocalTime).atZone(zoneId)
                isPastBedtimeLateNight = false
            } else if (!nowLocalTime.isBefore(bedLocalTime)) {
                // 当晚已过入睡时间（如 23:45 >= 23:30）
                tonightBedtimeZdt = nowZdt.toLocalDate().atTime(bedLocalTime).atZone(zoneId)
                isPastBedtimeLateNight = true
            } else {
                // 次日凌晨 00:00 - 04:59，已过昨晚入睡时间
                tonightBedtimeZdt = nowZdt.toLocalDate().minusDays(1).atTime(bedLocalTime).atZone(zoneId)
                isPastBedtimeLateNight = true
            }
        }

        val wakeCandidate = tonightBedtimeZdt.plusHours(DEFAULT_SLEEP_DURATION_HOURS)
        val nextMorningMillis = maxOf(
            wakeCandidate.toInstant().toEpochMilli(),
            nowZdt.toLocalDate()
                .let { if (nowLocalTime.isBefore(resetTime)) it else it.plusDays(1) }
                .atTime(LocalTime.of(7, 0))
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
        )

        return BedtimeSchedule(
            targetBedtimeMillis = tonightBedtimeZdt.toInstant().toEpochMilli(),
            nextWakingMorningMillis = nextMorningMillis,
            isPastBedtimeLateNight = isPastBedtimeLateNight
        )
    }

    /**
     * 在给定时刻 intakeTimeMillis 摄入 1 mg 咖啡因，对入睡窗口 [bedtime, bedtime + 2h] 造成的最大浓度增量。
     * 该函数随 intakeTimeMillis 逼近 bedtime 单调递增，避免“睡前 5 分钟喝咖啡看似当时没吸收”的漏洞。
     */
    fun unitSleepWindowPeakMgPerL(
        intakeTimeMillis: Long,
        bedtimeMillis: Long,
        profile: UserProfile,
        absorption: AbsorptionProfile = AbsorptionProfile.NORMAL
    ): Double {
        val tmaxHours = PharmacokineticsEngine.timeToPeakHours(
            kaPerHour = absorption.kaPerHour,
            kePerHour = profile.eliminationRateKePerHour
        )
        val deltaAtBedHours = (bedtimeMillis - intakeTimeMillis).toDouble() /
            PharmacokineticsEngine.MILLIS_PER_HOUR

        return when {
            deltaAtBedHours >= tmaxHours -> {
                // 入睡时已过达峰点，整个睡眠期单调衰减，最大值在 bedtime
                PharmacokineticsEngine.unitConcentrationMgPerL(deltaAtBedHours, profile, absorption)
            }
            deltaAtBedHours + SLEEP_WINDOW_CHECK_HOURS >= tmaxHours -> {
                // 达峰点恰好落在入睡后 2 小时内，最大影响即完整峰值
                PharmacokineticsEngine.unitConcentrationMgPerL(tmaxHours, profile, absorption)
            }
            else -> {
                // 摄入时间已晚于入睡窗口
                PharmacokineticsEngine.unitConcentrationMgPerL(tmaxHours, profile, absorption)
            }
        }
    }

    /**
     * 已有摄入在睡眠窗口 [bedtime, bedtime + 2h] 内的最高残留浓度。
     */
    fun existingSleepWindowPeak(
        intakes: List<CaffeineIntake>,
        bedtimeMillis: Long,
        profile: UserProfile
    ): ConcentrationPoint {
        val windowEnd = bedtimeMillis +
            (SLEEP_WINDOW_CHECK_HOURS * PharmacokineticsEngine.MILLIS_PER_HOUR).toLong()
        return PharmacokineticsEngine.findPeakInWindow(
            intakes = intakes,
            startMillis = bedtimeMillis,
            endMillis = windowEnd,
            stepMinutes = 5,
            profile = profile
        )
    }

    /**
     * 统计 rolling 24h 窗口 (atTimeMillis - 24h, atTimeMillis] 内累计摄入毫克数。
     */
    fun consumedIn24hWindow(
        intakes: List<CaffeineIntake>,
        atTimeMillis: Long
    ): Double {
        val windowStart = atTimeMillis - MILLIS_24H
        return intakes
            .asSequence()
            .filter { it.timestampEpochMillis > windowStart && it.timestampEpochMillis <= atTimeMillis }
            .sumOf { it.doseMg.coerceAtLeast(0.0) }
    }

    /**
     * 计算在 atTimeMillis 时刻最多可额外摄入多少 mg，才能保证未来峰值不超过 ceilingMgPerL。
     */
    fun maxDoseByPeakCeiling(
        intakes: List<CaffeineIntake>,
        atTimeMillis: Long,
        ceilingMgPerL: Double,
        profile: UserProfile,
        absorption: AbsorptionProfile = AbsorptionProfile.NORMAL
    ): Double {
        val nowConc = PharmacokineticsEngine.evaluateAt(intakes, atTimeMillis, profile).concentrationMgPerL
        if (nowConc >= ceilingMgPerL) return 0.0

        var minAllowedDose = Double.POSITIVE_INFINITY
        val stepMinutes = 2
        val horizonMinutes = 360 // 6 小时足以覆盖单次及已有剂量的吸收峰
        for (m in stepMinutes..horizonMinutes step stepMinutes) {
            val tau = atTimeMillis + m * PharmacokineticsEngine.MILLIS_PER_MINUTE
            val deltaHours = m / 60.0
            val unitC = PharmacokineticsEngine.unitConcentrationMgPerL(deltaHours, profile, absorption)
            if (unitC > 1e-6) {
                val existingC = PharmacokineticsEngine.evaluateAt(intakes, tau, profile).concentrationMgPerL
                val headroom = (ceilingMgPerL - existingC).coerceAtLeast(0.0)
                val allowedHere = headroom / unitC
                if (allowedHere < minAllowedDose) {
                    minAllowedDose = allowedHere
                }
                if (minAllowedDose <= 0.0) return 0.0
            }
        }
        return if (minAllowedDose.isFinite()) minAllowedDose else profile.effectiveSingleLimitMg
    }

    // 一次评估中摄入记录与档案固定，二分和向前扫描可以共享同一晚的 25 个采样结果。
    private class SleepWindows(val intakes: List<CaffeineIntake>, val profile: UserProfile) {
        private val peaks = mutableMapOf<Long, ConcentrationPoint>()

        fun peak(bedtimeMillis: Long): ConcentrationPoint = peaks.getOrPut(bedtimeMillis) {
            existingSleepWindowPeak(intakes, bedtimeMillis, profile)
        }

        fun maxDose(atTimeMillis: Long, bedtimeMillis: Long, absorption: AbsorptionProfile): Double {
            if (atTimeMillis >= bedtimeMillis) return 0.0
            val budget = profile.bedtimeTargetMgPerL - peak(bedtimeMillis).concentrationMgPerL
            if (budget <= 1e-6) return 0.0
            val unitImpact = unitSleepWindowPeakMgPerL(atTimeMillis, bedtimeMillis, profile, absorption)
            if (unitImpact <= 1e-6) return Double.POSITIVE_INFINITY
            return budget / unitImpact
        }
    }

    /**
     * 计算在 atTimeMillis 时刻最多可额外摄入多少 mg，才能保证不超出 bedtimeMillis 的睡前目标浓度。
     */
    fun maxDoseBySleepTarget(
        intakes: List<CaffeineIntake>,
        atTimeMillis: Long,
        bedtimeMillis: Long,
        isPastBedtimeLateNight: Boolean,
        profile: UserProfile,
        absorption: AbsorptionProfile = AbsorptionProfile.NORMAL
    ): Double {
        if (isPastBedtimeLateNight) return 0.0
        return SleepWindows(intakes, profile).maxDose(atTimeMillis, bedtimeMillis, absorption)
    }

    /**
     * 求解今晚最晚可摄入参考剂量 referenceDoseMg 的截止时间（精确到分钟）。
     * 若当前已超过截止时间（或睡前预算已耗尽），返回 null。
     */
    fun solveTodayCutoffMillis(
        intakes: List<CaffeineIntake>,
        nowMillis: Long,
        schedule: BedtimeSchedule,
        profile: UserProfile,
        doseMg: Double = profile.referenceDoseMg,
        absorption: AbsorptionProfile = AbsorptionProfile.NORMAL
    ): Long? = SleepWindows(intakes, profile).todayCutoff(nowMillis, schedule, doseMg, absorption)

    private fun SleepWindows.todayCutoff(
        nowMillis: Long,
        schedule: BedtimeSchedule,
        doseMg: Double,
        absorption: AbsorptionProfile
    ): Long? {
        if (schedule.isPastBedtimeLateNight || nowMillis >= schedule.targetBedtimeMillis) return null
        fun allowedAt(time: Long) = maxDose(time, schedule.targetBedtimeMillis, absorption) >= doseMg
        if (!allowedAt(nowMillis)) return null

        // 若直到入睡前 1 分钟依然可行（例如极小参考剂量或极宽松阈值）
        val oneMinBeforeBed = (schedule.targetBedtimeMillis - PharmacokineticsEngine.MILLIS_PER_MINUTE)
            .coerceAtLeast(nowMillis)
        if (allowedAt(oneMinBeforeBed)) return oneMinBeforeBed

        // 二分查找最晚可行时刻
        var lo = nowMillis
        var hi = oneMinBeforeBed
        while (hi - lo > PharmacokineticsEngine.MILLIS_PER_MINUTE) {
            val mid = lo + (hi - lo) / 2
            if (allowedAt(mid)) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return lo
    }

    /**
     * 计算“何时还可以再吃一份参考剂量 referenceDoseMg”。
     * 如果当前即可摄入，返回 nowMillis；否则向未来扫描（最多 48 小时）找到最早同时满足
     * 峰值约束、24h 配额约束与对应夜晚睡眠目标的时刻。
     */
    fun solveNextSafeTimeMillis(
        intakes: List<CaffeineIntake>,
        nowMillis: Long,
        profile: UserProfile,
        zoneId: ZoneId = ZoneId.systemDefault(),
        doseMg: Double = profile.referenceDoseMg,
        absorption: AbsorptionProfile = AbsorptionProfile.NORMAL
    ): Long? = SleepWindows(intakes, profile).nextSafeTime(nowMillis, zoneId, doseMg, absorption)

    private fun SleepWindows.nextSafeTime(
        nowMillis: Long,
        zoneId: ZoneId,
        doseMg: Double,
        absorption: AbsorptionProfile
    ): Long? {
        if (doseMg > profile.effectiveSingleLimitMg || doseMg > profile.effectiveDailyLimitMg) {
            return null
        }

        fun canConsumeAt(candidateMillis: Long, schedule: BedtimeSchedule): Boolean {
            if (schedule.isPastBedtimeLateNight) return false
            if (maxDose(candidateMillis, schedule.targetBedtimeMillis, absorption) < doseMg) return false

            val used24h = consumedIn24hWindow(intakes, candidateMillis)
            if (profile.effectiveDailyLimitMg - used24h < doseMg) return false

            return maxDoseByPeakCeiling(
                intakes = intakes,
                atTimeMillis = candidateMillis,
                ceilingMgPerL = profile.comfortCeilingMgPerL,
                profile = profile,
                absorption = absorption
            ) >= doseMg
        }

        val initialSchedule = resolveBedtimeSchedule(nowMillis, profile, zoneId)
        if (canConsumeAt(nowMillis, initialSchedule)) return nowMillis
        val stepMinutes = 10
        val stepMillis = stepMinutes * PharmacokineticsEngine.MILLIS_PER_MINUTE
        val endSearchMillis = nowMillis + 48L * PharmacokineticsEngine.MILLIS_PER_HOUR

        var lowerBound = nowMillis
        var t = nowMillis + stepMillis
        while (t <= endSearchMillis) {
            // 如果已经超过今晚截止时间且还在睡前/深夜，直接跳到次日早晨起床窗口，避免推荐凌晨 05:00 喝咖啡
            val sched = resolveBedtimeSchedule(t, profile, zoneId)
            if (sched.isPastBedtimeLateNight) {
                t = maxOf(t + stepMillis, sched.nextWakingMorningMillis)
                lowerBound = t
                continue
            }
            if (t < initialSchedule.nextWakingMorningMillis &&
                t > initialSchedule.targetBedtimeMillis
            ) {
                t = initialSchedule.nextWakingMorningMillis
                lowerBound = t
                continue
            }

            if (canConsumeAt(t, sched)) {
                // 跳过睡眠时段后，二分下界不得早于起床时刻。
                var lo = lowerBound
                var hi = t
                while (hi - lo > PharmacokineticsEngine.MILLIS_PER_MINUTE) {
                    val mid = lo + (hi - lo) / 2
                    if (canConsumeAt(mid, resolveBedtimeSchedule(mid, profile, zoneId))) hi = mid else lo = mid
                }
                return hi
            }
            lowerBound = t
            t += stepMillis
        }
        return null
    }

    /**
     * 计算已有摄入何时代谢降至睡前安全浓度阈值以下（若当前及未来峰值均已低于阈值，则返回 null）。
     */
    fun solveBelowSleepThresholdTimeMillis(
        intakes: List<CaffeineIntake>,
        nowMillis: Long,
        profile: UserProfile
    ): Long? {
        if (intakes.isEmpty()) return null
        val horizonEnd = nowMillis + 48L * PharmacokineticsEngine.MILLIS_PER_HOUR
        val peak = PharmacokineticsEngine.findPeakInWindow(
            intakes = intakes,
            startMillis = nowMillis,
            endMillis = nowMillis + 6L * PharmacokineticsEngine.MILLIS_PER_HOUR,
            stepMinutes = 5,
            profile = profile
        )
        if (peak.concentrationMgPerL <= profile.bedtimeTargetMgPerL) return null

        val searchStart = peak.timestampEpochMillis
        val stepMillis = 15L * PharmacokineticsEngine.MILLIS_PER_MINUTE
        var t = searchStart + stepMillis
        while (t <= horizonEnd) {
            val c = PharmacokineticsEngine.evaluateAt(intakes, t, profile).concentrationMgPerL
            if (c <= profile.bedtimeTargetMgPerL) {
                var lo = t - stepMillis
                var hi = t
                while (hi - lo > PharmacokineticsEngine.MILLIS_PER_MINUTE) {
                    val mid = lo + (hi - lo) / 2
                    val midC = PharmacokineticsEngine.evaluateAt(intakes, mid, profile).concentrationMgPerL
                    if (midC <= profile.bedtimeTargetMgPerL) hi = mid else lo = mid
                }
                return hi
            }
            t += stepMillis
        }
        return null
    }

    /**
     * 生成完整实时状态与决策建议。
     */
    fun evaluateAdvice(
        intakes: List<CaffeineIntake>,
        nowMillis: Long,
        profile: UserProfile,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): IntakeAdvice {
        val currentPoint = PharmacokineticsEngine.evaluateAt(intakes, nowMillis, profile)
        val future5Min = PharmacokineticsEngine.evaluateAt(
            intakes,
            nowMillis + 5L * PharmacokineticsEngine.MILLIS_PER_MINUTE,
            profile
        )
        val isRising = future5Min.concentrationMgPerL > currentPoint.concentrationMgPerL + 0.01

        val upcomingPeak = PharmacokineticsEngine.findPeakInWindow(
            intakes = intakes,
            startMillis = nowMillis,
            endMillis = nowMillis + 4L * PharmacokineticsEngine.MILLIS_PER_HOUR,
            stepMinutes = 2,
            profile = profile
        )
        val upcomingPeakTime = if (upcomingPeak.concentrationMgPerL > currentPoint.concentrationMgPerL + 0.02) {
            upcomingPeak.timestampEpochMillis
        } else {
            null
        }

        val schedule = resolveBedtimeSchedule(nowMillis, profile, zoneId)
        val consumed24h = consumedIn24hWindow(intakes, nowMillis)
        val remaining24h = (profile.effectiveDailyLimitMg - consumed24h).coerceAtLeast(0.0)
        val maxSingle = profile.effectiveSingleLimitMg
        val maxPeak = maxDoseByPeakCeiling(
            intakes = intakes,
            atTimeMillis = nowMillis,
            ceilingMgPerL = profile.comfortCeilingMgPerL,
            profile = profile
        )
        val windows = SleepWindows(intakes, profile)
        val maxSleep = if (schedule.isPastBedtimeLateNight) 0.0 else
            windows.maxDose(nowMillis, schedule.targetBedtimeMillis, AbsorptionProfile.NORMAL)

        val candidates = listOf(
            LimitingFactor.SINGLE_DOSE_CAP to maxSingle,
            LimitingFactor.DAILY_24H_QUOTA to remaining24h,
            LimitingFactor.PEAK_CONCENTRATION to maxPeak,
            (if (schedule.isPastBedtimeLateNight) LimitingFactor.PAST_BEDTIME else LimitingFactor.BEDTIME_SLEEP_TARGET) to maxSleep
        )
        val bottleneck = candidates.minBy { it.second }
        val maxAdditionalNow = floor(bottleneck.second.coerceAtLeast(0.0))

        val projectedBedPoint = if (schedule.isPastBedtimeLateNight) {
            currentPoint
        } else {
            windows.peak(schedule.targetBedtimeMillis)
        }

        val refDose = profile.referenceDoseMg
        val todayCutoff = windows.todayCutoff(nowMillis, schedule, refDose, AbsorptionProfile.NORMAL)
        val isPastCutoff = todayCutoff == null

        val canTakeRefNow = maxAdditionalNow >= refDose
        val nextSafeTime = if (canTakeRefNow) {
            nowMillis
        } else {
            windows.nextSafeTime(nowMillis, zoneId, refDose, AbsorptionProfile.NORMAL)
        }

        val belowSleepTime = solveBelowSleepThresholdTimeMillis(intakes, nowMillis, profile)
        val currentZone = PharmacokineticsEngine.classifyZone(currentPoint.concentrationMgPerL, profile)

        val (status, headline, summary) = buildStatusMessaging(
            maxAdditionalNow = maxAdditionalNow,
            refDose = refDose,
            currentConc = currentPoint.concentrationMgPerL,
            bottleneck = bottleneck.first,
            isPastBedtimeLateNight = schedule.isPastBedtimeLateNight,
            profile = profile
        )

        return IntakeAdvice(
            evaluatedAtMillis = nowMillis,
            status = status,
            statusHeadline = headline,
            statusSummary = summary,
            currentConcentrationMgPerL = currentPoint.concentrationMgPerL,
            currentActiveBodyMg = currentPoint.activeBodyMg,
            currentUnabsorbedMg = currentPoint.unabsorbedGiMg,
            currentZone = currentZone,
            isRising = isRising,
            upcomingPeakTimeMillis = upcomingPeakTime,
            upcomingPeakConcentrationMgPerL = upcomingPeak.concentrationMgPerL,
            upcomingPeakActiveMg = upcomingPeak.activeBodyMg,
            maxAdditionalDoseNowMg = maxAdditionalNow,
            limitingFactor = bottleneck.first,
            maxBySingleCapMg = maxSingle,
            maxByDailyQuotaMg = remaining24h,
            maxByPeakCeilingMg = maxPeak,
            maxBySleepTargetMg = if (maxSleep.isFinite()) maxSleep else maxSingle,
            consumedLast24hMg = consumed24h,
            remaining24hQuotaMg = remaining24h,
            targetBedtimeMillis = schedule.targetBedtimeMillis,
            projectedBedtimeConcentrationMgPerL = projectedBedPoint.concentrationMgPerL,
            projectedBedtimeActiveMg = projectedBedPoint.activeBodyMg,
            canTakeRefDoseNow = canTakeRefNow,
            nextSafeTimeForRefDoseMillis = nextSafeTime,
            todayCutoffTimeForRefDoseMillis = todayCutoff,
            isPastTodayCutoff = isPastCutoff,
            isPastBedtimeLateNight = schedule.isPastBedtimeLateNight,
            belowSleepThresholdTimeMillis = belowSleepTime
        )
    }

    private fun buildStatusMessaging(
        maxAdditionalNow: Double,
        refDose: Double,
        currentConc: Double,
        bottleneck: LimitingFactor,
        isPastBedtimeLateNight: Boolean,
        profile: UserProfile
    ): Triple<AdviceStatus, String, String> {
        val roundedMax = maxAdditionalNow.roundToInt()
        val roundedRef = refDose.roundToInt()
        return when {
            currentConc >= profile.hardStopMgPerL -> Triple(
                AdviceStatus.STOP_FOR_NOW,
                "体内浓度偏高，请立即暂停摄入",
                "当前估算浓度已达到 %.1f mg/L 警戒线。".format(profile.hardStopMgPerL)
            )
            isPastBedtimeLateNight -> Triple(
                AdviceStatus.STOP_FOR_NOW,
                "已过目标入睡时间（${profile.formattedBedtime}）",
                "夜间不再建议摄入任何咖啡因，避免严重干扰今晚睡眠。"
            )
            maxAdditionalNow < 15.0 -> {
                val reason = when (bottleneck) {
                    LimitingFactor.BEDTIME_SLEEP_TARGET ->
                        "现在摄入将导致 ${profile.formattedBedtime} 睡前残留高于 %.1f mg/L，今天不宜再喝了。".format(
                            profile.bedtimeTargetMgPerL
                        )
                    LimitingFactor.DAILY_24H_QUOTA ->
                        "近 24 小时摄入已接近或达到 %.0f mg 参考量，早先的记录满 24 小时后将移出统计。".format(
                            profile.effectiveDailyLimitMg
                        )
                    LimitingFactor.PEAK_CONCENTRATION ->
                        "体内浓度已接近 %.1f mg/L 高效上限，继续叠加易引起心悸不适。".format(
                            profile.comfortCeilingMgPerL
                        )
                    else -> "当前不建议继续摄入咖啡因。"
                }
                Triple(AdviceStatus.STOP_FOR_NOW, "暂不建议再摄入", reason)
            }
            maxAdditionalNow < refDose -> Triple(
                AdviceStatus.CAUTION_SMALL_DOSE,
                "最多仅建议再吃 $roundedMax mg",
                "受限于「${bottleneck.displayName}」，不足一份标准参考量（$roundedRef mg），建议减量或改喝低因茶饮。"
            )
            else -> Triple(
                AdviceStatus.SAFE_TO_CONSUME,
                "当前估算余量为 $roundedMax mg",
                "按峰值、24 小时摄入量和 ${profile.formattedBedtime} 睡前目标估算，仅供参考。"
            )
        }
    }

    /**
     * “喝下前模拟预览”：在提交摄入记录前，预测这笔摄入对峰值、24h 配额和睡眠的影响。
     */
    fun simulateAdditionalIntake(
        existingIntakes: List<CaffeineIntake>,
        candidate: CaffeineIntake,
        nowMillis: Long,
        profile: UserProfile,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SimulatedIntakeImpact {
        val combined = existingIntakes + candidate
        val peak = PharmacokineticsEngine.findPeakInWindow(
            intakes = combined,
            startMillis = candidate.timestampEpochMillis,
            endMillis = candidate.timestampEpochMillis + 4L * PharmacokineticsEngine.MILLIS_PER_HOUR,
            stepMinutes = 2,
            profile = profile
        )
        // 补录以当前时刻统计，计划摄入以计划时刻统计。
        val evaluationTime = maxOf(nowMillis, candidate.timestampEpochMillis)
        val schedule = resolveBedtimeSchedule(evaluationTime, profile, zoneId)
        val bedtimePeak = if (schedule.isPastBedtimeLateNight) {
            PharmacokineticsEngine.evaluateAt(combined, evaluationTime, profile)
        } else {
            existingSleepWindowPeak(combined, schedule.targetBedtimeMillis, profile)
        }
        val total24h = consumedIn24hWindow(combined, evaluationTime)

        val exceedsSingle = candidate.doseMg > profile.effectiveSingleLimitMg + 1e-9
        val exceedsDaily = total24h > profile.effectiveDailyLimitMg + 1e-9
        val exceedsComfort = peak.concentrationMgPerL > profile.comfortCeilingMgPerL + 0.01
        val exceedsHard = peak.concentrationMgPerL >= profile.hardStopMgPerL
        val exceedsBedtime = schedule.isPastBedtimeLateNight ||
            bedtimePeak.concentrationMgPerL > profile.bedtimeTargetMgPerL + 0.01

        val (status, msg) = when {
            exceedsHard -> AdviceStatus.STOP_FOR_NOW to
                "警告：峰值将达 %.2f mg/L，超过 %.1f mg/L 过量红线！".format(
                    peak.concentrationMgPerL, profile.hardStopMgPerL
                )
            exceedsDaily && exceedsBedtime -> AdviceStatus.STOP_FOR_NOW to
                "已超过 24 小时参考量，也不符合 ${profile.formattedBedtime} 睡前目标。"
            exceedsDaily -> AdviceStatus.STOP_FOR_NOW to
                "24 小时累计摄入量已超过档案中的参考上限。"
            schedule.isPastBedtimeLateNight -> AdviceStatus.STOP_FOR_NOW to
                "已过目标入睡时间（${profile.formattedBedtime}），建议暂停摄入。"
            exceedsSingle -> AdviceStatus.CAUTION_SMALL_DOSE to
                "超过档案中的单次参考上限 %.0f mg。".format(profile.effectiveSingleLimitMg)
            exceedsComfort -> AdviceStatus.CAUTION_SMALL_DOSE to
                "峰值将升至 %.2f mg/L，进入高刺激警戒区（> %.1f mg/L）。".format(
                    peak.concentrationMgPerL, profile.comfortCeilingMgPerL
                )
            exceedsBedtime -> AdviceStatus.CAUTION_SMALL_DOSE to
                "提醒：${profile.formattedBedtime} 睡前残留将达 %.2f mg/L（目标 ≤ %.1f），可能影响入睡。".format(
                    bedtimePeak.concentrationMgPerL, profile.bedtimeTargetMgPerL
                )
            else -> AdviceStatus.SAFE_TO_CONSUME to
                "预计峰值 %.2f mg/L，睡前时段最高约 %.2f mg/L。".format(
                    peak.concentrationMgPerL, bedtimePeak.concentrationMgPerL
                )
        }

        return SimulatedIntakeImpact(
            hypotheticalIntake = candidate,
            projectedPeakConcentrationMgPerL = peak.concentrationMgPerL,
            projectedPeakActiveMg = peak.activeBodyMg,
            projectedPeakTimeMillis = peak.timestampEpochMillis,
            isPastBedtimeLateNight = schedule.isPastBedtimeLateNight,
            projectedBedtimeConcentrationMgPerL = bedtimePeak.concentrationMgPerL,
            projectedBedtimeActiveMg = bedtimePeak.activeBodyMg,
            projected24hTotalMg = total24h,
            exceedsSingleLimit = exceedsSingle,
            exceedsDailyLimit = exceedsDaily,
            exceedsComfortCeiling = exceedsComfort,
            exceedsHardStop = exceedsHard,
            exceedsBedtimeTarget = exceedsBedtime,
            verdictStatus = status,
            verdictMessage = msg
        )
    }
}
