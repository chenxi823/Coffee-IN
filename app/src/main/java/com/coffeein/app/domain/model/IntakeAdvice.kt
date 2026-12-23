package com.coffeein.app.domain.model

enum class ConcentrationZone(val displayName: String, val description: String) {
    SLEEP_READY("睡前目标内", "估算浓度未超过设置的睡前目标"),
    LOW_BASELINE("轻度残留区", "轻度提神残留，接近或略高于睡前目标线"),
    OPTIMAL_FOCUS("清醒高效区", "提神与专注最佳区间，体感较平稳"),
    CAUTION_HIGH("高刺激警戒区", "体内浓度偏高，易出现心悸、手抖或焦虑"),
    OVERLOAD("过量红线", "已超过建议负荷，请暂停一切咖啡因摄入")
}

data class ConcentrationPoint(
    val timestampEpochMillis: Long,
    val concentrationMgPerL: Double,
    val activeBodyMg: Double,
    val unabsorbedGiMg: Double
)

enum class AdviceStatus(val badgeText: String) {
    SAFE_TO_CONSUME("在参考范围内"),
    CAUTION_SMALL_DOSE("谨慎少量摄入"),
    STOP_FOR_NOW("建议暂停摄入")
}

enum class LimitingFactor(val displayName: String) {
    SINGLE_DOSE_CAP("单次推荐上限"),
    DAILY_24H_QUOTA("24 小时参考量"),
    PEAK_CONCENTRATION("体内峰值浓度上限"),
    BEDTIME_SLEEP_TARGET("睡前代谢目标"),
    PAST_BEDTIME("已过目标入睡时间"),
    NONE("无限制")
}

data class IntakeAdvice(
    val evaluatedAtMillis: Long,
    val status: AdviceStatus,
    val statusHeadline: String,
    val statusSummary: String,
    val currentConcentrationMgPerL: Double,
    val currentActiveBodyMg: Double,
    val currentUnabsorbedMg: Double,
    val currentZone: ConcentrationZone,
    val isRising: Boolean,
    val upcomingPeakTimeMillis: Long?,
    val upcomingPeakConcentrationMgPerL: Double,
    val upcomingPeakActiveMg: Double,
    val maxAdditionalDoseNowMg: Double,
    val limitingFactor: LimitingFactor,
    val maxBySingleCapMg: Double,
    val maxByDailyQuotaMg: Double,
    val maxByPeakCeilingMg: Double,
    val maxBySleepTargetMg: Double,
    val consumedLast24hMg: Double,
    val remaining24hQuotaMg: Double,
    val targetBedtimeMillis: Long,
    val projectedBedtimeConcentrationMgPerL: Double,
    val projectedBedtimeActiveMg: Double,
    val canTakeRefDoseNow: Boolean,
    val nextSafeTimeForRefDoseMillis: Long?,
    val todayCutoffTimeForRefDoseMillis: Long?,
    val isPastTodayCutoff: Boolean,
    val isPastBedtimeLateNight: Boolean,
    val belowSleepThresholdTimeMillis: Long?
)

data class SimulatedIntakeImpact(
    val hypotheticalIntake: CaffeineIntake,
    val projectedPeakConcentrationMgPerL: Double,
    val projectedPeakActiveMg: Double,
    val projectedPeakTimeMillis: Long,
    val isPastBedtimeLateNight: Boolean,
    val projectedBedtimeConcentrationMgPerL: Double,
    val projectedBedtimeActiveMg: Double,
    val projected24hTotalMg: Double,
    val exceedsSingleLimit: Boolean,
    val exceedsDailyLimit: Boolean,
    val exceedsComfortCeiling: Boolean,
    val exceedsHardStop: Boolean,
    val exceedsBedtimeTarget: Boolean,
    val verdictStatus: AdviceStatus,
    val verdictMessage: String
)
