package com.coffeein.app.domain.engine

import com.coffeein.app.domain.model.AbsorptionProfile
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.ConcentrationPoint
import com.coffeein.app.domain.model.ConcentrationZone
import com.coffeein.app.domain.model.UserProfile
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/**
 * 咖啡因药代动力学引擎（Bateman 一室一级吸收-一级消除模型 + 多剂量线性叠加）。
 */
object PharmacokineticsEngine {

    /** 口服生物利用度 F ≈ 99% (Blanchard & Sawers) */
    const val BIOAVAILABILITY: Double = 0.99

    const val MILLIS_PER_MINUTE: Long = 60_000L
    const val MILLIS_PER_HOUR: Long = 3_600_000L
    private const val ACTIVE_HALF_LIVES = 14

    /** 与单笔残留截断一致，且至少覆盖滚动 24 小时统计。输入按摄入时间降序排列。 */
    fun recentIntakes(
        intakesDescending: List<CaffeineIntake>,
        startMillis: Long,
        profile: UserProfile
    ): List<CaffeineIntake> {
        val hours = maxOf(24.0, profile.halfLifeHours * ACTIVE_HALF_LIVES)
        val cutoff = startMillis - (hours * MILLIS_PER_HOUR).toLong()
        return intakesDescending.takeWhile { it.timestampEpochMillis >= cutoff }
    }

    /**
     * 单次 1 mg 剂量在摄入后 deltaHours 小时产生的体内活性量 (mg / mg_dose)。
     */
    fun unitActiveFraction(
        deltaHours: Double,
        kaPerHour: Double,
        kePerHour: Double
    ): Double {
        if (deltaHours <= 0.0) return 0.0
        val diff = kaPerHour - kePerHour
        val raw = if (abs(diff) < 1e-6) {
            BIOAVAILABILITY * kePerHour * deltaHours * exp(-kePerHour * deltaHours)
        } else {
            BIOAVAILABILITY * (kaPerHour / diff) *
                (exp(-kePerHour * deltaHours) - exp(-kaPerHour * deltaHours))
        }
        return raw.coerceAtLeast(0.0)
    }

    /**
     * 单次 1 mg 剂量在摄入后 deltaHours 小时产生的血浆浓度 (mg/L per mg_dose)。
     */
    fun unitConcentrationMgPerL(
        deltaHours: Double,
        profile: UserProfile,
        absorption: AbsorptionProfile = AbsorptionProfile.NORMAL
    ): Double {
        val activeFraction = unitActiveFraction(
            deltaHours = deltaHours,
            kaPerHour = absorption.kaPerHour,
            kePerHour = profile.eliminationRateKePerHour
        )
        return activeFraction / profile.volumeOfDistributionL
    }

    /**
     * 理论达峰时间 Tmax（小时）。
     */
    fun timeToPeakHours(
        kaPerHour: Double,
        kePerHour: Double
    ): Double {
        val diff = kaPerHour - kePerHour
        return if (abs(diff) < 1e-6) {
            1.0 / kePerHour
        } else {
            ln(kaPerHour / kePerHour) / diff
        }
    }

    /**
     * 单笔摄入在 targetTimeMillis 时的系统循环活性咖啡因量 (mg)。
     */
    fun singleIntakeActiveMg(
        intake: CaffeineIntake,
        targetTimeMillis: Long,
        profile: UserProfile
    ): Double {
        if (intake.doseMg <= 0.0 || targetTimeMillis <= intake.timestampEpochMillis) return 0.0
        val deltaHours = (targetTimeMillis - intake.timestampEpochMillis).toDouble() / MILLIS_PER_HOUR
        if (deltaHours > profile.halfLifeHours * ACTIVE_HALF_LIVES) return 0.0
        return intake.doseMg * unitActiveFraction(
            deltaHours = deltaHours,
            kaPerHour = intake.absorptionProfile.kaPerHour,
            kePerHour = profile.eliminationRateKePerHour
        )
    }

    /**
     * 单笔摄入在 targetTimeMillis 时仍滞留在胃肠道尚未吸收的咖啡因量 (mg)。
     */
    fun singleIntakeUnabsorbedGiMg(
        intake: CaffeineIntake,
        targetTimeMillis: Long
    ): Double {
        if (intake.doseMg <= 0.0 || targetTimeMillis < intake.timestampEpochMillis) return 0.0
        val deltaHours = (targetTimeMillis - intake.timestampEpochMillis).toDouble() / MILLIS_PER_HOUR
        if (deltaHours > 12.0) return 0.0
        return (BIOAVAILABILITY * intake.doseMg * exp(-intake.absorptionProfile.kaPerHour * deltaHours))
            .coerceAtLeast(0.0)
    }

    /**
     * 任意时刻汇总状态（活性总量、血浆浓度、胃肠道未吸收量）。
     */
    fun evaluateAt(
        intakes: List<CaffeineIntake>,
        targetTimeMillis: Long,
        profile: UserProfile
    ): ConcentrationPoint {
        var totalActiveMg = 0.0
        var totalUnabsorbedMg = 0.0
        for (intake in intakes) {
            if (intake.timestampEpochMillis <= targetTimeMillis && intake.doseMg > 0.0) {
                totalActiveMg += singleIntakeActiveMg(intake, targetTimeMillis, profile)
                totalUnabsorbedMg += singleIntakeUnabsorbedGiMg(intake, targetTimeMillis)
            }
        }
        val concentration = totalActiveMg / profile.volumeOfDistributionL
        return ConcentrationPoint(
            timestampEpochMillis = targetTimeMillis,
            concentrationMgPerL = concentration,
            activeBodyMg = totalActiveMg,
            unabsorbedGiMg = totalUnabsorbedMg
        )
    }

    /**
     * 生成从 startMillis 到 endMillis 的浓度变化曲线采样点。
     */
    fun generateCurve(
        intakes: List<CaffeineIntake>,
        startMillis: Long,
        endMillis: Long,
        stepMinutes: Int,
        profile: UserProfile
    ): List<ConcentrationPoint> {
        if (endMillis <= startMillis || stepMinutes <= 0) return emptyList()
        val stepMillis = stepMinutes * MILLIS_PER_MINUTE
        val count = ((endMillis - startMillis) / stepMillis).toInt() + 1
        val points = ArrayList<ConcentrationPoint>(count + 1)
        var t = startMillis
        while (t <= endMillis) {
            points.add(evaluateAt(intakes, t, profile))
            t += stepMillis
        }
        if (points.lastOrNull()?.timestampEpochMillis != endMillis) {
            points.add(evaluateAt(intakes, endMillis, profile))
        }
        return points
    }

    /**
     * 判定指定血浆浓度对应的生理分区。
     */
    fun classifyZone(concentrationMgPerL: Double, profile: UserProfile): ConcentrationZone {
        val lowFocusFloor = maxOf(1.5, profile.bedtimeTargetMgPerL)
        return when {
            concentrationMgPerL <= profile.bedtimeTargetMgPerL -> ConcentrationZone.SLEEP_READY
            concentrationMgPerL < lowFocusFloor -> ConcentrationZone.LOW_BASELINE
            concentrationMgPerL <= profile.comfortCeilingMgPerL -> ConcentrationZone.OPTIMAL_FOCUS
            concentrationMgPerL < profile.hardStopMgPerL -> ConcentrationZone.CAUTION_HIGH
            else -> ConcentrationZone.OVERLOAD
        }
    }

    /**
     * 查找从 startMillis 起向后 lookAheadHours 小时内的曲线峰值点。
     */
    fun findPeakInWindow(
        intakes: List<CaffeineIntake>,
        startMillis: Long,
        endMillis: Long,
        stepMinutes: Int = 2,
        profile: UserProfile
    ): ConcentrationPoint {
        var best = evaluateAt(intakes, startMillis, profile)
        if (endMillis <= startMillis) return best
        val stepMillis = stepMinutes.coerceAtLeast(1) * MILLIS_PER_MINUTE
        var t = startMillis + stepMillis
        while (t < endMillis) {
            val point = evaluateAt(intakes, t, profile)
            if (point.concentrationMgPerL > best.concentrationMgPerL) {
                best = point
            }
            t += stepMillis
        }
        val endPoint = evaluateAt(intakes, endMillis, profile)
        if (endPoint.concentrationMgPerL > best.concentrationMgPerL) {
            best = endPoint
        }
        return best
    }
}
