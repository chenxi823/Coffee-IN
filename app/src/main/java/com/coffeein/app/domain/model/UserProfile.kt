package com.coffeein.app.domain.model

import kotlin.math.ln

enum class BiologicalSex(val displayName: String) {
    MALE("男性"),
    FEMALE("女性")
}

enum class AbsorptionProfile(
    val displayName: String,
    val shortLabel: String,
    val kaPerHour: Double,
    val approxPeakMinutes: Int
) {
    FASTING("空腹（快吸收）", "空腹", 8.0, 30),
    NORMAL("常规吸收", "常规", 4.9, 45),
    WITH_FOOD("随餐（慢吸收）", "随餐", 2.5, 75);

    companion object {
        fun fromNameOrDefault(name: String?): AbsorptionProfile =
            entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

enum class ThemePreference(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色暖咖"),
    DARK("深色深焙");

    companion object {
        fun fromNameOrDefault(name: String?): ThemePreference =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * 用户生理与代谢档案。
 * 初始值为示例，用户可在“我的”中调整。
 */
data class UserProfile(
    val weightKg: Double = 60.0,
    val heightCm: Double = 170.0,
    val ageYears: Int = 30,
    val sex: BiologicalSex = BiologicalSex.MALE,
    val halfLifeHours: Double = 5.0,
    val bedtimeHour: Int = 23,
    val bedtimeMinute: Int = 0,
    val bedtimeTargetMgPerL: Double = 1.2,
    val comfortCeilingMgPerL: Double = 4.5,
    val hardStopMgPerL: Double = 6.5,
    val referenceDoseMg: Double = 80.0,
    val customDailyLimitMg: Double? = null,
    val customSingleLimitMg: Double? = null,
    val themePreference: ThemePreference = ThemePreference.SYSTEM
) {
    companion object {
        val weightRangeKg = 30.0..200.0
        val heightRangeCm = 120.0..230.0
        val ageRangeYears = 14..100
    }

    val bmi: Double
        get() {
            val hMeters = (heightCm / 100.0).coerceAtLeast(0.5)
            return weightKg / (hMeters * hMeters)
        }

    /**
     * 表观分布容积 Vd (L)。
     * 咖啡因亲水，主要分布于总体水 (TBW)，使用 Watson 总体水公式估算。
     */
    val volumeOfDistributionL: Double
        get() {
            val tbw = when (sex) {
                BiologicalSex.MALE ->
                    2.447 - 0.09516 * ageYears + 0.1074 * heightCm + 0.3362 * weightKg
                BiologicalSex.FEMALE ->
                    -2.097 + 0.1069 * heightCm + 0.2466 * weightKg
            }
            return tbw.coerceIn(15.0, 90.0)
        }

    val eliminationRateKePerHour: Double
        get() = ln(2.0) / halfLifeHours.coerceIn(1.5, 16.0)

    // 保留应用原有按体重折算的规则，以 EFSA 给出的一般人群参考量为上界。
    // https://www.efsa.europa.eu/en/topics/topic/caffeine
    val recommendedDailyLimitMg: Double
        get() = (weightKg * if (ageYears < 18) 3.0 else 5.7).coerceIn(50.0, 400.0)

    val recommendedSingleLimitMg: Double
        get() = (weightKg * 3.0).coerceIn(30.0, 200.0)

    val effectiveDailyLimitMg: Double
        get() = (customDailyLimitMg ?: recommendedDailyLimitMg).coerceAtLeast(50.0)

    val effectiveSingleLimitMg: Double
        get() = (customSingleLimitMg ?: recommendedSingleLimitMg).coerceAtLeast(30.0)

    val bedtimeTargetActiveMg: Double
        get() = bedtimeTargetMgPerL * volumeOfDistributionL

    val comfortCeilingActiveMg: Double
        get() = comfortCeilingMgPerL * volumeOfDistributionL

    val hardStopActiveMg: Double
        get() = hardStopMgPerL * volumeOfDistributionL

    val formattedBedtime: String
        get() = "%02d:%02d".format(bedtimeHour, bedtimeMinute)
}
