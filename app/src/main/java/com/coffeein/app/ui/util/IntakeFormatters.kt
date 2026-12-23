package com.coffeein.app.ui.util

import com.coffeein.app.domain.engine.PharmacokineticsEngine
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.UserProfile
import kotlin.math.round
import kotlin.math.roundToInt

object IntakeFormatters {
    fun formatDose(doseMg: Double): String = doseMg.toString().removeSuffix(".0")

    // 合计去除浮点加减误差，编辑时仍使用未经舍入的原始记录。
    fun formatTotal(mg: Double): String = formatDose(round(mg * 100.0) / 100.0)

    data class Status(val text: String, val isActive: Boolean = false)

    fun status(
        intake: CaffeineIntake,
        nowMillis: Long,
        profile: UserProfile,
        showConcentration: Boolean = false
    ): Status {
        if (intake.timestampEpochMillis > nowMillis) return Status("未来计划摄入")

        val active = PharmacokineticsEngine.singleIntakeActiveMg(intake, nowMillis, profile)
        // 摄入瞬间活性量为零，此时还需区分尚待吸收和已代谢。
        if (active < 1.0) {
            val pending = PharmacokineticsEngine.singleIntakeUnabsorbedGiMg(intake, nowMillis)
            if ((active + pending).roundToInt() == 0) return Status("已基本代谢")
            if (pending >= active) return Status("待吸收")
        }
        val amount = if (active < 1.0) "不足 1" else active.roundToInt().toString()
        val text = if (showConcentration) {
            "当前仍残留 $amount mg（%.2f mg/L）".format(active / profile.volumeOfDistributionL)
        } else {
            "剩余 $amount mg"
        }
        return Status(text, isActive = true)
    }
}
