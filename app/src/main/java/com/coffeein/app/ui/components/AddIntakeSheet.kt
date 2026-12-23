package com.coffeein.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.coffeein.app.domain.engine.IntakeAdvisor
import com.coffeein.app.domain.engine.PharmacokineticsEngine
import com.coffeein.app.domain.model.AbsorptionProfile
import com.coffeein.app.domain.model.AdviceStatus
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.DefaultDrinkPresets
import com.coffeein.app.domain.model.SimulatedIntakeImpact
import com.coffeein.app.domain.model.UserProfile
import com.coffeein.app.ui.theme.CautionAmberContainerDark
import com.coffeein.app.ui.theme.CautionAmberContainerLight
import com.coffeein.app.ui.theme.CautionAmberDark
import com.coffeein.app.ui.theme.CautionAmberLight
import com.coffeein.app.ui.theme.DangerRedContainerDark
import com.coffeein.app.ui.theme.DangerRedContainerLight
import com.coffeein.app.ui.theme.DangerRedDark
import com.coffeein.app.ui.theme.DangerRedLight
import com.coffeein.app.ui.theme.SafeGreenContainerDark
import com.coffeein.app.ui.theme.SafeGreenContainerLight
import com.coffeein.app.ui.theme.SafeGreenDark
import com.coffeein.app.ui.theme.SafeGreenLight
import com.coffeein.app.ui.util.IntakeFormatters
import com.coffeein.app.ui.util.TimeFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddIntakeSheet(
    nowMillis: Long,
    profile: UserProfile,
    intakes: List<CaffeineIntake>,
    editingIntake: CaffeineIntake?,
    onDismiss: () -> Unit,
    onConfirm: (CaffeineIntake) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var doseText by rememberSaveable(editingIntake?.id) {
        mutableStateOf(editingIntake?.let { IntakeFormatters.formatDose(it.doseMg) } ?: "80")
    }
    var labelText by rememberSaveable(editingIntake?.id) { mutableStateOf(editingIntake?.label ?: "手动输入") }
    var selectedTimestamp by rememberSaveable(editingIntake?.id) {
        mutableLongStateOf(editingIntake?.timestampEpochMillis ?: nowMillis)
    }
    var absorption by rememberSaveable(editingIntake?.id) {
        mutableStateOf(editingIntake?.absorptionProfile ?: AbsorptionProfile.NORMAL)
    }
    var showCustomTimeDialog by rememberSaveable { mutableStateOf(false) }

    val parsedDose = doseText.toDoubleOrNull()?.takeIf { it in CaffeineIntake.doseRangeMg }
    // 备注不参与计算，确认时再写入，避免打字时反复预测。
    val candidate = parsedDose?.let {
        CaffeineIntake(
            id = editingIntake?.id ?: 0L,
            doseMg = it,
            timestampEpochMillis = selectedTimestamp,
            absorptionProfile = absorption
        )
    }
    val preview by produceState<SimulatedIntakeImpact?>(null, candidate, nowMillis, profile, intakes) {
        value = null
        if (candidate != null) {
            value = withContext(Dispatchers.Default) {
                val recent = PharmacokineticsEngine.recentIntakes(intakes, candidate.timestampEpochMillis, profile)
                val existing = if (candidate.id == 0L) recent else recent.filterNot { it.id == candidate.id }
                IntakeAdvisor.simulateAdditionalIntake(existing, candidate, nowMillis, profile)
            }
        }
    }
    val simulation = preview?.takeIf { it.hypotheticalIntake == candidate }

    val isDark = MaterialTheme.colorScheme.background.red < 0.2f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingIntake == null) "记录咖啡因摄入" else "编辑摄入记录",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "单次参考 ≤ ${IntakeFormatters.formatTotal(profile.effectiveSingleLimitMg)} mg",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 手动输入毫克数
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = doseText,
                    onValueChange = { input ->
                        if (input.length <= 12 && input.all { it in '0'..'9' || it == '.' } && input.count { it == '.' } <= 1) {
                            doseText = input
                        }
                    },
                    label = { Text("咖啡因含量 (mg)") },
                    isError = parsedDose == null && doseText.isNotEmpty(),
                    supportingText = if (parsedDose == null && doseText.isNotEmpty()) {
                        { Text("请输入 1–2000 mg 范围内的数值") }
                    } else null,
                    suffix = { Text("mg", fontWeight = FontWeight.SemiBold) },
                    leadingIcon = { Icon(Icons.Rounded.LocalCafe, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dose_input")
                )

                // 快速加减按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-20, -10, +10, +25, +50).forEach { delta ->
                        OutlinedButton(
                            onClick = {
                                val next = (parsedDose ?: 0.0).toBigDecimal() + delta.toBigDecimal()
                                doseText = IntakeFormatters.formatDose(next.toDouble().coerceIn(CaffeineIntake.doseRangeMg))
                            },
                            enabled = parsedDose != null || (doseText.isEmpty() && delta > 0),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)
                        ) {
                            Text(
                                text = if (delta > 0) "+$delta" else "$delta",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // 喝下前实时模拟预览卡片（紧贴剂量输入下方，弹出键盘时也能立刻看到预测结果）
            if (simulation != null) {
                val (bg, fg) = when (simulation.verdictStatus) {
                    AdviceStatus.SAFE_TO_CONSUME ->
                        (if (isDark) SafeGreenContainerDark else SafeGreenContainerLight) to
                            (if (isDark) SafeGreenDark else SafeGreenLight)
                    AdviceStatus.CAUTION_SMALL_DOSE ->
                        (if (isDark) CautionAmberContainerDark else CautionAmberContainerLight) to
                            (if (isDark) CautionAmberDark else CautionAmberLight)
                    AdviceStatus.STOP_FOR_NOW ->
                        (if (isDark) DangerRedContainerDark else DangerRedContainerLight) to
                            (if (isDark) DangerRedDark else DangerRedLight)
                }

                Surface(
                    color = bg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "喝下前影响预测 · ${simulation.verdictStatus.badgeText}",
                            style = MaterialTheme.typography.labelLarge,
                            color = fg
                        )
                        Text(
                            text = simulation.verdictMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "峰值 %.2f mg/L".format(simulation.projectedPeakConcentrationMgPerL),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val projectionLabel = when {
                                !simulation.isPastBedtimeLateNight -> "睡前(${profile.formattedBedtime})"
                                selectedTimestamp > nowMillis -> "计划摄入时"
                                else -> "当前"
                            }
                            Text(
                                text = "$projectionLabel %.2f mg/L".format(simulation.projectedBedtimeConcentrationMgPerL),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "24h ${IntakeFormatters.formatTotal(simulation.projected24hTotalMg)} mg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 常见饮品快捷填入（单行横向滚动，节省空间不遮挡预览与保存按钮）
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "常见饮品快捷填入（左右滑动，点击后仍可微调 mg）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DefaultDrinkPresets.items) { preset ->
                        val selected = labelText == preset.name && parsedDose == preset.doseMg.toDouble()
                        FilterChip(
                            selected = selected,
                            onClick = {
                                doseText = preset.doseMg.toString()
                                labelText = preset.name
                                absorption = preset.defaultAbsorption
                            },
                            label = {
                                Text("${preset.name} ${preset.doseMg}mg", style = MaterialTheme.typography.labelMedium)
                            }
                        )
                    }
                }
            }

            // 饮品名称备注
            OutlinedTextField(
                value = labelText,
                onValueChange = { if (it.length <= 24) labelText = it },
                label = { Text("名称 / 备注（可选）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 摄入时间选择
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "摄入时间",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = TimeFormatters.formatRelativeClock(selectedTimestamp, nowMillis),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val timeOffsets = listOf(
                        "现在" to 0L,
                        "15分钟前" to -15L * 60_000L,
                        "30分钟前" to -30L * 60_000L,
                        "1小时前" to -60L * 60_000L
                    )
                    timeOffsets.forEach { (title, offset) ->
                        val targetTs = nowMillis + offset
                        val isClose = kotlin.math.abs(selectedTimestamp - targetTs) < 90_000L
                        FilterChip(
                            selected = isClose,
                            onClick = { selectedTimestamp = targetTs },
                            label = { Text(title) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showCustomTimeDialog = true },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.height(16.dp)
                            )
                        },
                        label = { Text("自定义时间") }
                    )
                }
            }

            // 吸收速度
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "吸收速度（影响达峰时间）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AbsorptionProfile.entries.forEach { option ->
                        FilterChip(
                            selected = absorption == option,
                            onClick = { absorption = option },
                            label = {
                                Text(
                                    text = "${option.shortLabel} ~${option.approxPeakMinutes}m",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }

            // 提交按钮
            Button(
                onClick = {
                    if (candidate != null) onConfirm(candidate.copy(label = labelText))
                },
                enabled = candidate != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = (if (editingIntake == null) "保存摄入" else "保存修改") +
                        (parsedDose?.let { "（${IntakeFormatters.formatDose(it)} mg）" } ?: ""),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }

    if (showCustomTimeDialog) {
        IntakeTimePickerDialog(
            initialMillis = selectedTimestamp,
            referenceMillis = nowMillis,
            onDismiss = { showCustomTimeDialog = false },
            onConfirm = { newMillis ->
                selectedTimestamp = newMillis
                showCustomTimeDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun IntakeTimePickerDialog(
    initialMillis: Long,
    referenceMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initZdt = Instant.ofEpochMilli(initialMillis).atZone(zone)
    val today = Instant.ofEpochMilli(referenceMillis).atZone(zone).toLocalDate()
    val initialDate = initZdt.toLocalDate()
    var selectedDay by rememberSaveable { mutableLongStateOf(initialDate.toEpochDay()) }
    val pickerState = rememberTimePickerState(
        initialHour = initZdt.hour,
        initialMinute = initZdt.minute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择摄入日期与时间") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val dates = listOf(today.minusDays(1), today, today.plusDays(1), initialDate).distinct()
                    dates.forEach { date ->
                        FilterChip(
                            selected = selectedDay == date.toEpochDay(),
                            onClick = { selectedDay = date.toEpochDay() },
                            label = { Text(TimeFormatters.formatDayHeader(date, today, compact = true)) }
                        )
                    }
                }
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val date = LocalDate.ofEpochDay(selectedDay)
                val time = LocalTime.of(pickerState.hour, pickerState.minute)
                val unchanged = date == initialDate && time.hour == initZdt.hour && time.minute == initZdt.minute
                onConfirm(if (unchanged) initialMillis else date.atTime(time).atZone(zone).toInstant().toEpochMilli())
            }) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
