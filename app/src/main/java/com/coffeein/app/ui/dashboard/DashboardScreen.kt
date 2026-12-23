package com.coffeein.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeein.app.domain.model.AdviceStatus
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.IntakeAdvice
import com.coffeein.app.domain.model.UserProfile
import com.coffeein.app.ui.ChartRange
import com.coffeein.app.ui.ChartUnit
import com.coffeein.app.ui.CoffeeInUiState
import com.coffeein.app.ui.components.ConcentrationChart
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
import com.coffeein.app.ui.theme.SleepIndigoDark
import com.coffeein.app.ui.theme.SleepIndigoLight
import com.coffeein.app.ui.util.IntakeFormatters
import com.coffeein.app.ui.util.TimeFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: CoffeeInUiState,
    onSelectRange: (ChartRange) -> Unit,
    onSelectUnit: (ChartUnit) -> Unit,
    onOpenAddSheet: () -> Unit,
    onEditIntake: (CaffeineIntake) -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val advice = state.advice
    val profile = state.profile

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 顶部品牌与个人参数胶囊
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "Coffee IN",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "个体化咖啡因浓度监测与摄入决策",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onNavigateToSettings,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = "${profile.weightKg.roundToInt()}kg · Vd %.1fL".format(profile.volumeOfDistributionL),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 核心状态与三大决策卡片
        item {
            HeroDecisionCard(
                advice = advice,
                profile = profile,
                nowMillis = state.nowMillis,
                isDark = isDark
            )
        }

        // 交互式浓度变化曲线卡片
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "体内浓度预测曲线",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (advice.belowSleepThresholdTimeMillis != null) {
                            val clearStr = TimeFormatters.formatRelativeClock(
                                advice.belowSleepThresholdTimeMillis,
                                state.nowMillis
                            )
                            Text(
                                text = "$clearStr 降至睡前线",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) SleepIndigoDark else SleepIndigoLight
                            )
                        }
                    }

                    // 范围与单位切换（紧凑分段胶囊 + FlowRow 自动换行，小屏与大字号下绝不挤压截断）
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SegmentedPillGroup(
                            options = ChartRange.entries.map { range ->
                                val shortText = when (range) {
                                    ChartRange.NEXT_18H -> "近2h→后18h"
                                    ChartRange.FULL_36H -> "前12h→后24h"
                                }
                                range to shortText
                            },
                            selected = state.chartRange,
                            onSelect = onSelectRange
                        )
                        SegmentedPillGroup(
                            options = listOf(
                                ChartUnit.CONCENTRATION_MG_PER_L to "浓度 mg/L",
                                ChartUnit.ACTIVE_BODY_MG to "活性 mg"
                            ),
                            selected = state.chartUnit,
                            onSelect = onSelectUnit
                        )
                    }

                    ConcentrationChart(
                        points = state.curvePoints,
                        intakes = state.allIntakes,
                        nowMillis = state.nowMillis,
                        startMillis = state.chartStartMillis,
                        endMillis = state.chartEndMillis,
                        bedtimeMillis = advice.targetBedtimeMillis,
                        cutoffMillis = advice.todayCutoffTimeForRefDoseMillis,
                        profile = profile,
                        unit = state.chartUnit
                    )
                }
            }
        }

        // 24小时配额 & 睡前代谢监控卡片
        item {
            QuotaAndSleepCard(
                advice = advice,
                profile = profile,
                isDark = isDark
            )
        }

        // 近期摄入速览
        item {
            RecentIntakesCard(
                intakes = state.allIntakes.take(3),
                nowMillis = state.nowMillis,
                profile = profile,
                onOpenAddSheet = onOpenAddSheet,
                onEditIntake = onEditIntake,
                onNavigateToHistory = onNavigateToHistory
            )
        }
    }
}

@Composable
private fun <T> SegmentedPillGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                Surface(
                    onClick = { onSelect(value) },
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroDecisionCard(
    advice: IntakeAdvice,
    profile: UserProfile,
    nowMillis: Long,
    isDark: Boolean
) {
    val (accentColor, containerColor, statusIcon) = when (advice.status) {
        AdviceStatus.SAFE_TO_CONSUME -> Triple(
            if (isDark) SafeGreenDark else SafeGreenLight,
            if (isDark) SafeGreenContainerDark else SafeGreenContainerLight,
            Icons.Rounded.CheckCircle
        )
        AdviceStatus.CAUTION_SMALL_DOSE -> Triple(
            if (isDark) CautionAmberDark else CautionAmberLight,
            if (isDark) CautionAmberContainerDark else CautionAmberContainerLight,
            Icons.Rounded.WarningAmber
        )
        AdviceStatus.STOP_FOR_NOW -> Triple(
            if (isDark) DangerRedDark else DangerRedLight,
            if (isDark) DangerRedContainerDark else DangerRedContainerLight,
            Icons.Rounded.DoNotDisturbOn
        )
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 顶部状态胶囊 + 分区标签
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = containerColor,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = advice.status.badgeText,
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = advice.currentZone.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // 当前血浆浓度 + 活性咖啡因总量
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "当前体内估算血浆浓度",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "%.2f".format(advice.currentConcentrationMgPerL),
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "mg/L",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "体内活性残留",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${advice.currentActiveBodyMg.roundToInt()} mg",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (advice.currentUnabsorbedMg >= 2.0) {
                        Text(
                            text = "胃肠道待吸收 ${advice.currentUnabsorbedMg.roundToInt()} mg",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // 趋势行
            if (advice.isRising && advice.upcomingPeakTimeMillis != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "吸收上升中 · 预计 ${TimeFormatters.formatClock(advice.upcomingPeakTimeMillis)} 达峰（%.2f mg/L / %.0f mg）".format(
                            advice.upcomingPeakConcentrationMgPerL,
                            advice.upcomingPeakActiveMg
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            } else if (advice.currentActiveBodyMg >= 1.0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "代谢下降中（按 %.1f 小时半衰期消除）".format(profile.halfLifeHours),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 决策结论文字
            Surface(
                color = containerColor.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = advice.statusHeadline,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = advice.statusSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 三项关键决策（2 + 1 宽幅卡片布局，窄屏与大字号下完整展示不截断）
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DecisionMiniTile(
                        title = "现在最多可吃",
                        value = "${advice.maxAdditionalDoseNowMg.roundToInt()} mg",
                        subtitle = "受限：${advice.limitingFactor.displayName}",
                        valueColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )

                    val cutoffText = when {
                        advice.isPastBedtimeLateNight -> "已过睡点"
                        advice.todayCutoffTimeForRefDoseMillis != null ->
                            "${TimeFormatters.formatClock(advice.todayCutoffTimeForRefDoseMillis)} 前"
                        else -> "今日已截止"
                    }
                    val cutoffColor = if (advice.isPastTodayCutoff) {
                        if (isDark) DangerRedDark else DangerRedLight
                    } else {
                        if (isDark) SleepIndigoDark else SleepIndigoLight
                    }
                    DecisionMiniTile(
                        title = "今晚最晚可吃",
                        value = cutoffText,
                        subtitle = "睡前 ${profile.formattedBedtime} 达标",
                        valueColor = cutoffColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                val nextSafeText = when {
                    advice.canTakeRefDoseNow -> "现在即可"
                    advice.nextSafeTimeForRefDoseMillis != null ->
                        TimeFormatters.formatRelativeClock(advice.nextSafeTimeForRefDoseMillis, nowMillis)
                    else -> "暂不建议"
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "何时可再吃",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "按参考量 ${profile.referenceDoseMg.roundToInt()} mg 计算",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = nextSafeText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (advice.canTakeRefDoseNow) accentColor else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionMiniTile(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuotaAndSleepCard(
    advice: IntakeAdvice,
    profile: UserProfile,
    isDark: Boolean
) {
    val safeColor = if (isDark) SafeGreenDark else SafeGreenLight
    val cautionColor = if (isDark) CautionAmberDark else CautionAmberLight
    val dangerColor = if (isDark) DangerRedDark else DangerRedLight

    val quotaProgress = (advice.consumedLast24hMg / profile.effectiveDailyLimitMg).toFloat().coerceIn(0f, 1f)
    val quotaBarColor = when {
        quotaProgress >= 0.95f -> dangerColor
        quotaProgress >= 0.75f -> cautionColor
        else -> MaterialTheme.colorScheme.primary
    }

    val sleepProgress = (advice.projectedBedtimeConcentrationMgPerL / profile.bedtimeTargetMgPerL)
        .toFloat()
        .coerceIn(0f, 1.5f)
    val sleepBarColor = when {
        advice.projectedBedtimeConcentrationMgPerL > profile.bedtimeTargetMgPerL + 0.05 -> dangerColor
        advice.projectedBedtimeConcentrationMgPerL > profile.bedtimeTargetMgPerL * 0.8 -> cautionColor
        else -> safeColor
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 24h 配额
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("24 小时摄入量", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "${IntakeFormatters.formatTotal(advice.consumedLast24hMg)} / ${IntakeFormatters.formatTotal(profile.effectiveDailyLimitMg)} mg",
                        style = MaterialTheme.typography.labelLarge,
                        color = quotaBarColor
                    )
                }
                LinearProgressIndicator(
                    progress = { quotaProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = quotaBarColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "剩余 ${IntakeFormatters.formatTotal(advice.remaining24hQuotaMg)} mg · 单次参考上限 ${IntakeFormatters.formatTotal(profile.effectiveSingleLimitMg)} mg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 睡前残留预计
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = if (isDark) SleepIndigoDark else SleepIndigoLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            if (advice.isPastBedtimeLateNight) "当前残留估算" else "睡前残留预测（${profile.formattedBedtime}）",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = "%.2f / %.1f mg/L".format(
                            advice.projectedBedtimeConcentrationMgPerL,
                            profile.bedtimeTargetMgPerL
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = sleepBarColor
                    )
                }
                LinearProgressIndicator(
                    progress = { sleepProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = sleepBarColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                val sleepHint = if (advice.projectedBedtimeConcentrationMgPerL <= profile.bedtimeTargetMgPerL) {
                    "预计活性残留约 ${advice.projectedBedtimeActiveMg.roundToInt()} mg，未超过设定的睡前目标。"
                } else {
                    "预计活性残留约 ${advice.projectedBedtimeActiveMg.roundToInt()} mg，已高于睡眠阈值（%.0f mg），建议今日停止继续摄入。".format(
                        profile.bedtimeTargetActiveMg
                    )
                }
                Text(
                    text = sleepHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RecentIntakesCard(
    intakes: List<CaffeineIntake>,
    nowMillis: Long,
    profile: UserProfile,
    onOpenAddSheet: () -> Unit,
    onEditIntake: (CaffeineIntake) -> Unit,
    onNavigateToHistory: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("近期摄入记录", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onNavigateToHistory) {
                    Text("全部记录")
                }
            }

            if (intakes.isEmpty()) {
                Surface(
                    onClick = onOpenAddSheet,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "暂无记录，点击录入第一杯咖啡因",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                intakes.forEach { intake ->
                    val status = IntakeFormatters.status(intake, nowMillis, profile)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEditIntake(intake) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.LocalCafe,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = intake.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${TimeFormatters.formatRelativeClock(intake.timestampEpochMillis, nowMillis)} · ${intake.absorptionProfile.shortLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${IntakeFormatters.formatDose(intake.doseMg)} mg",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = status.text,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (status.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
