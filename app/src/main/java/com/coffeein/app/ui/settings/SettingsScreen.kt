package com.coffeein.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.coffeein.app.domain.model.BiologicalSex
import com.coffeein.app.domain.model.ThemePreference
import com.coffeein.app.domain.model.UserProfile
import com.coffeein.app.ui.util.IntakeFormatters
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    onSaveProfile: ((UserProfile) -> UserProfile) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    var weightText by rememberSaveable(profile.weightKg) { mutableStateOf(profile.weightKg.toString().removeSuffix(".0")) }
    var heightText by rememberSaveable(profile.heightCm) { mutableStateOf(profile.heightCm.toString().removeSuffix(".0")) }
    var ageText by rememberSaveable(profile.ageYears) { mutableStateOf(profile.ageYears.toString()) }
    var showBedtimeDialog by remember { mutableStateOf(false) }
    var showAlgorithmInfo by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val weight = weightText.toDoubleOrNull()?.takeIf { it in UserProfile.weightRangeKg }
    val height = heightText.toDoubleOrNull()?.takeIf { it in UserProfile.heightRangeCm }
    val age = ageText.toIntOrNull()?.takeIf { it in UserProfile.ageRangeYears }
    val valid = weight != null && height != null && age != null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("我的生理档案与算法", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "初始档案为示例。请按实际情况设置身体数据和作息。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 派生生理参数总览卡
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "当前个体化算法参数（实时计算）",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DerivedMetric("BMI", "%.1f".format(profile.bmi), Modifier.weight(1f))
                            DerivedMetric("分布容积 Vd", "%.2f L".format(profile.volumeOfDistributionL), Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DerivedMetric("24h 参考上限", "${IntakeFormatters.formatTotal(profile.effectiveDailyLimitMg)} mg", Modifier.weight(1f))
                            DerivedMetric("单次参考上限", "${IntakeFormatters.formatTotal(profile.effectiveSingleLimitMg)} mg", Modifier.weight(1f))
                        }
                    }
                    Text(
                        text = "睡前目标 %.1f mg/L ≈ %.0f mg 活性残留 · 警戒线 %.1f mg/L ≈ %.0f mg".format(
                            profile.bedtimeTargetMgPerL,
                            profile.bedtimeTargetActiveMg,
                            profile.comfortCeilingMgPerL,
                            profile.comfortCeilingActiveMg
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                    )
                }
            }
        }

        // 基本身体数据
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("身体基础数据", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            isError = weight == null,
                            label = { Text("体重 (kg)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            isError = height == null,
                            label = { Text("身高 (cm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it },
                            isError = age == null,
                            label = { Text("年龄") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    if (!valid) {
                        Text(
                            "请输入体重 30–200 kg、身高 120–230 cm 和年龄 14–100 岁。",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "性别",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BiologicalSex.entries.forEach { sexOption ->
                            FilterChip(
                                selected = profile.sex == sexOption,
                                onClick = { onSaveProfile { it.copy(sex = sexOption) } },
                                label = { Text(sexOption.displayName) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            enabled = valid,
                            onClick = {
                                if (weight != null && height != null && age != null) {
                                    onSaveProfile { it.copy(weightKg = weight, heightCm = height, ageYears = age) }
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("应用")
                        }
                    }
                }
            }
        }

        // 代谢速度与睡眠作息
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("代谢速度与睡眠保护", style = MaterialTheme.typography.titleMedium)

                    // 目标入睡时间
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("目标入睡时间", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "支持跨午夜作息，用于反推最晚可喝时间",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showBedtimeDialog = true },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Bedtime, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                            Text(profile.formattedBedtime)
                        }
                    }

                    // 睡眠敏感度 / 睡前目标阈值
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        var target by remember(profile.bedtimeTargetMgPerL) {
                            mutableDoubleStateOf(profile.bedtimeTargetMgPerL)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("睡前允许残留阈值", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "%.1f mg/L（约 %.0f mg）".format(
                                    target,
                                    target * profile.volumeOfDistributionL
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "易失眠 0.8" to 0.8,
                                "标准 1.2" to 1.2,
                                "较耐受 1.8" to 1.8
                            ).forEach { (label, value) ->
                                FilterChip(
                                    selected = abs(target - value) < 0.06,
                                    onClick = { onSaveProfile { it.copy(bedtimeTargetMgPerL = value) } },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Slider(
                            value = target.toFloat(),
                            onValueChange = { target = (it * 10f).roundToInt() / 10.0 },
                            onValueChangeFinished = {
                                val value = target
                                onSaveProfile { it.copy(bedtimeTargetMgPerL = value) }
                            },
                            valueRange = 0.3f..2.5f
                        )
                    }

                    // 半衰期设置
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        var halfLife by remember(profile.halfLifeHours) { mutableDoubleStateOf(profile.halfLifeHours) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("咖啡因消除半衰期", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "%.1f 小时".format(halfLife),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "快代谢 3.5h" to 3.5,
                                "标准不抽烟 5.0h" to 5.0,
                                "慢代谢 6.5h" to 6.5
                            ).forEach { (label, value) ->
                                FilterChip(
                                    selected = abs(halfLife - value) < 0.15,
                                    onClick = { onSaveProfile { it.copy(halfLifeHours = value) } },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Slider(
                            value = halfLife.toFloat(),
                            onValueChange = { halfLife = (it * 2f).roundToInt() / 2.0 },
                            onValueChangeFinished = {
                                val value = halfLife
                                onSaveProfile { it.copy(halfLifeHours = value) }
                            },
                            valueRange = 2.5f..9.0f
                        )
                        Text(
                            text = "健康非吸烟成人平均半衰期约 5.0 小时；若感觉下午喝茶也会失眠，可适当调高至 5.5–6.5 小时。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // 参考单次剂量
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("“何时可再吃 / 最晚截止”参考剂量", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${profile.referenceDoseMg.roundToInt()} mg",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(50.0, 65.0, 80.0, 100.0, 120.0).forEach { ref ->
                                FilterChip(
                                    selected = abs(profile.referenceDoseMg - ref) < 1.0,
                                    onClick = { onSaveProfile { it.copy(referenceDoseMg = ref) } },
                                    label = { Text("${ref.roundToInt()} mg") }
                                )
                            }
                        }
                    }

                    // 峰值警戒上限
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        var ceiling by remember(profile.comfortCeilingMgPerL) {
                            mutableDoubleStateOf(profile.comfortCeilingMgPerL)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("高效舒适峰值上限", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "%.1f mg/L（约 %.0f mg）".format(
                                    ceiling,
                                    ceiling * profile.volumeOfDistributionL
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = ceiling.toFloat(),
                            onValueChange = { ceiling = (it * 10f).roundToInt() / 10.0 },
                            onValueChangeFinished = {
                                val value = ceiling
                                onSaveProfile {
                                    it.copy(
                                        comfortCeilingMgPerL = value,
                                        hardStopMgPerL = maxOf(it.hardStopMgPerL, value + 1.5)
                                    )
                                }
                            },
                            valueRange = 3.0f..6.0f
                        )
                    }
                }
            }
        }

        // 外观主题与重置
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("外观主题", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = profile.themePreference == pref,
                                onClick = { onSaveProfile { it.copy(themePreference = pref) } },
                                label = { Text(pref.displayName) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("恢复示例档案和默认设置")
                    }
                }
            }
        }

        // 算法说明与免责声明
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAlgorithmInfo = !showAlgorithmInfo },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("算法原理与健康免责声明", style = MaterialTheme.typography.titleMedium)
                        Icon(
                            imageVector = if (showAlgorithmInfo) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }

                    AnimatedVisibility(visible = showAlgorithmInfo) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "1. 分布容积 Vd：咖啡因主要分布于人体总体水，男性按 Watson 公式 TBW = 2.447 - 0.09516×年龄 + 0.1074×身高(cm) + 0.3362×体重(kg) 估算。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "2. 体内浓度曲线：采用 Bateman 一室一级吸收-一级消除模型 A(t) = F·D·[ka/(ka-ke)]·(e^(-ke·t) - e^(-ka·t))，其中生物利用度 F = 0.99，常规吸收约 45 分钟达峰，多笔摄入线性叠加。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "3. 默认参考量依据 EFSA 2015 的一般人群数据估算。成人按 5.7 mg/kg 计算 24 小时总量，最高 400 mg。未满 18 岁按 3 mg/kg 计算。单次按 3 mg/kg 计算，最高 200 mg。孕期、哺乳期、患病或用药时，请向专业人士咨询。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "4. 免责声明：由于 CYP1A2 基因多态性、饮食及药物相互作用存在个体差异，本应用结果仅供日常健康管理参考，不替代专业医疗诊断或建议。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBedtimeDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = profile.bedtimeHour,
            initialMinute = profile.bedtimeMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showBedtimeDialog = false },
            title = { Text("设置目标入睡时间") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val hour = pickerState.hour
                    val minute = pickerState.minute
                    onSaveProfile { it.copy(bedtimeHour = hour, bedtimeMinute = minute) }
                    showBedtimeDialog = false
                }) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBedtimeDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("恢复默认设置？") },
            text = { Text("身体数据和作息将恢复为示例值，摄入上限和主题等设置也会重置。已保存的摄入记录会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    onResetDefaults()
                    showResetDialog = false
                }) {
                    Text("确定恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun DerivedMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
