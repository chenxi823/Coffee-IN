package com.coffeein.app.domain.model

data class CaffeineIntake(
    val id: Long = 0L,
    val doseMg: Double,
    val timestampEpochMillis: Long,
    val label: String = "手动输入",
    val absorptionProfile: AbsorptionProfile = AbsorptionProfile.NORMAL
) {
    companion object {
        // 录入范围与个人档案中的建议上限相互独立。
        val doseRangeMg = 1.0..2000.0
    }
}

data class DrinkPreset(
    val name: String,
    val doseMg: Int,
    val subtitle: String,
    val defaultAbsorption: AbsorptionProfile = AbsorptionProfile.NORMAL
)

object DefaultDrinkPresets {
    val items: List<DrinkPreset> = listOf(
        DrinkPreset("单份浓缩", 65, "Espresso 1 shot"),
        DrinkPreset("拿铁 / 卡布", 80, "中杯单份偏浓"),
        DrinkPreset("中杯美式", 120, "约 355 ml"),
        DrinkPreset("大杯冷萃", 150, "高浓度萃取"),
        DrinkPreset("中杯奶茶", 75, "茶底隐形咖啡因", AbsorptionProfile.WITH_FOOD),
        DrinkPreset("功能饮料", 50, "250 ml 罐装"),
        DrinkPreset("高因能量饮", 100, "330 ml 魔爪等"),
        DrinkPreset("绿茶 / 乌龙", 35, "约 350 ml"),
        DrinkPreset("可乐", 35, "330 ml 听装"),
        DrinkPreset("咖啡因片", 100, "半片可手输 50", AbsorptionProfile.FASTING)
    )
}
