package com.coffeein.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeein.app.domain.engine.PharmacokineticsEngine
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.ConcentrationPoint
import com.coffeein.app.domain.model.UserProfile
import com.coffeein.app.ui.ChartUnit
import com.coffeein.app.ui.theme.CautionAmberDark
import com.coffeein.app.ui.theme.CautionAmberLight
import com.coffeein.app.ui.theme.DangerRedDark
import com.coffeein.app.ui.theme.DangerRedLight
import com.coffeein.app.ui.theme.SafeGreenDark
import com.coffeein.app.ui.theme.SafeGreenLight
import com.coffeein.app.ui.theme.SleepIndigoDark
import com.coffeein.app.ui.theme.SleepIndigoLight
import com.coffeein.app.ui.util.TimeFormatters
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConcentrationChart(
    points: List<ConcentrationPoint>,
    intakes: List<CaffeineIntake>,
    nowMillis: Long,
    startMillis: Long,
    endMillis: Long,
    bedtimeMillis: Long,
    cutoffMillis: Long?,
    profile: UserProfile,
    unit: ChartUnit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val primaryLine = MaterialTheme.colorScheme.primary
    val safeColor = if (isDark) SafeGreenDark else SafeGreenLight
    val cautionColor = if (isDark) CautionAmberDark else CautionAmberLight
    val dangerColor = if (isDark) DangerRedDark else DangerRedLight
    val sleepColor = if (isDark) SleepIndigoDark else SleepIndigoLight
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    val textMeasurer = rememberTextMeasurer()
    var selectedFraction by remember(startMillis, endMillis) { mutableStateOf<Float?>(null) }
    // 历史记录按时间倒序，拖动读数时复用当前范围内的标记。
    val visibleIntakes = remember(intakes, startMillis, endMillis) {
        intakes.takeWhile { it.timestampEpochMillis >= startMillis }
            .filter { it.timestampEpochMillis <= endMillis }
    }

    fun valueOf(point: ConcentrationPoint): Double = when (unit) {
        ChartUnit.CONCENTRATION_MG_PER_L -> point.concentrationMgPerL
        ChartUnit.ACTIVE_BODY_MG -> point.activeBodyMg
    }

    val sleepThresholdVal = when (unit) {
        ChartUnit.CONCENTRATION_MG_PER_L -> profile.bedtimeTargetMgPerL
        ChartUnit.ACTIVE_BODY_MG -> profile.bedtimeTargetActiveMg
    }
    val comfortCeilingVal = when (unit) {
        ChartUnit.CONCENTRATION_MG_PER_L -> profile.comfortCeilingMgPerL
        ChartUnit.ACTIVE_BODY_MG -> profile.comfortCeilingActiveMg
    }
    val hardStopVal = when (unit) {
        ChartUnit.CONCENTRATION_MG_PER_L -> profile.hardStopMgPerL
        ChartUnit.ACTIVE_BODY_MG -> profile.hardStopActiveMg
    }

    val maxPointVal = points.maxOfOrNull { valueOf(it) } ?: 0.0
    val yMax = when (unit) {
        ChartUnit.CONCENTRATION_MG_PER_L -> {
            val base = maxOf(5.5, comfortCeilingVal + 1.0, maxPointVal * 1.18)
            ceil(base * 2.0) / 2.0
        }
        ChartUnit.ACTIVE_BODY_MG -> {
            val base = maxOf(180.0, comfortCeilingVal + 35.0, maxPointVal * 1.18)
            ceil(base / 40.0) * 40.0
        }
    }

    val selectedPoint: ConcentrationPoint? = remember(selectedFraction, points) {
        val frac = selectedFraction ?: return@remember null
        if (points.isEmpty()) return@remember null
        val targetMillis = startMillis + ((endMillis - startMillis) * frac.coerceIn(0f, 1f)).toLong()
        points.minByOrNull { kotlin.math.abs(it.timestampEpochMillis - targetMillis) }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 顶部交互读数条
        if (selectedPoint != null) {
            val zone = PharmacokineticsEngine.classifyZone(selectedPoint.concentrationMgPerL, profile)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${TimeFormatters.formatRelativeClock(selectedPoint.timestampEpochMillis, nowMillis)} · ${zone.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "浓度 %.2f mg/L  ·  体内活性 %.0f mg".format(
                                selectedPoint.concentrationMgPerL,
                                selectedPoint.activeBodyMg
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(onClick = { selectedFraction = null }) {
                        Text("回到现在", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else {
            Text(
                text = "轻点或左右滑动曲线，查看对应时段的估算值",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // 核心 Canvas 曲线图
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .pointerInput(startMillis, endMillis) {
                        detectTapGestures { offset ->
                            val leftPad = 42.dp.toPx()
                            val rightPad = 12.dp.toPx()
                            val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val frac = ((offset.x - leftPad) / chartWidth).coerceIn(0f, 1f)
                            selectedFraction = frac
                        }
                    }
                    .pointerInput(startMillis, endMillis) {
                        detectHorizontalDragGestures { change, _ ->
                            val leftPad = 42.dp.toPx()
                            val rightPad = 12.dp.toPx()
                            val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val frac = ((change.position.x - leftPad) / chartWidth).coerceIn(0f, 1f)
                            selectedFraction = frac
                        }
                    }
            ) {
                val leftPad = 42.dp.toPx()
                val rightPad = 12.dp.toPx()
                val topPad = 16.dp.toPx()
                val bottomPad = 28.dp.toPx()

                val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val timeSpan = (endMillis - startMillis).coerceAtLeast(1L).toDouble()

                fun xForTime(ts: Long): Float =
                    leftPad + (((ts - startMillis) / timeSpan).toFloat().coerceIn(0f, 1f)) * chartW

                fun yForVal(v: Double): Float {
                    val ratio = (v / yMax).coerceIn(0.0, 1.0).toFloat()
                    return topPad + chartH * (1f - ratio)
                }

                // 1) 风险分区背景色带
                val ySleep = yForVal(sleepThresholdVal)
                drawRect(
                    color = safeColor.copy(alpha = if (isDark) 0.11f else 0.08f),
                    topLeft = Offset(leftPad, ySleep),
                    size = Size(chartW, (topPad + chartH) - ySleep)
                )

                val yComfort = yForVal(comfortCeilingVal)
                val yHard = yForVal(minOf(hardStopVal, yMax))
                if (comfortCeilingVal < yMax) {
                    drawRect(
                        color = cautionColor.copy(alpha = if (isDark) 0.12f else 0.09f),
                        topLeft = Offset(leftPad, yHard),
                        size = Size(chartW, (yComfort - yHard).coerceAtLeast(0f))
                    )
                }
                if (hardStopVal < yMax) {
                    drawRect(
                        color = dangerColor.copy(alpha = if (isDark) 0.15f else 0.10f),
                        topLeft = Offset(leftPad, topPad),
                        size = Size(chartW, (yHard - topPad).coerceAtLeast(0f))
                    )
                }

                // 2) Y 轴刻度网格与数字
                val axisTextStyle = TextStyle(
                    color = labelColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Normal
                )
                val gridSteps = 4
                for (i in 0..gridSteps) {
                    val v = yMax * i / gridSteps
                    val y = yForVal(v)
                    drawLine(
                        color = gridColor.copy(alpha = 0.6f),
                        start = Offset(leftPad, y),
                        end = Offset(leftPad + chartW, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val labelStr = when (unit) {
                        ChartUnit.CONCENTRATION_MG_PER_L -> "%.1f".format(v)
                        ChartUnit.ACTIVE_BODY_MG -> "${v.roundToInt()}"
                    }
                    val layout = textMeasurer.measure(labelStr, axisTextStyle)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(leftPad - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2f)
                    )
                }

                // 3) 关键水平阈值虚线（睡前线 / 高效警戒线 / 过量红线）
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                drawLine(
                    color = safeColor.copy(alpha = 0.85f),
                    start = Offset(leftPad, ySleep),
                    end = Offset(leftPad + chartW, ySleep),
                    strokeWidth = 1.3.dp.toPx(),
                    pathEffect = dashEffect
                )
                val sleepTag = textMeasurer.measure(
                    "睡前线",
                    TextStyle(color = safeColor, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                )
                drawText(
                    textLayoutResult = sleepTag,
                    topLeft = Offset(leftPad + chartW - sleepTag.size.width - 4.dp.toPx(), ySleep - sleepTag.size.height - 2.dp.toPx())
                )

                if (comfortCeilingVal < yMax) {
                    drawLine(
                        color = cautionColor.copy(alpha = 0.85f),
                        start = Offset(leftPad, yComfort),
                        end = Offset(leftPad + chartW, yComfort),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    val comfortTag = textMeasurer.measure(
                        "警戒线",
                        TextStyle(color = cautionColor, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                    )
                    drawText(
                        textLayoutResult = comfortTag,
                        topLeft = Offset(leftPad + chartW - comfortTag.size.width - 4.dp.toPx(), yComfort - comfortTag.size.height - 2.dp.toPx())
                    )
                }

                if (hardStopVal < yMax) {
                    drawLine(
                        color = dangerColor.copy(alpha = 0.85f),
                        start = Offset(leftPad, yHard),
                        end = Offset(leftPad + chartW, yHard),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                // 4) 竖直时间辅助标记：最晚截止时刻 & 目标入睡时刻
                if (cutoffMillis != null && cutoffMillis in startMillis..endMillis) {
                    val xCut = xForTime(cutoffMillis)
                    drawLine(
                        color = cautionColor.copy(alpha = 0.75f),
                        start = Offset(xCut, topPad),
                        end = Offset(xCut, topPad + chartH),
                        strokeWidth = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )
                    val cutLabel = textMeasurer.measure(
                        "截止",
                        TextStyle(color = cautionColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    )
                    drawText(
                        textLayoutResult = cutLabel,
                        topLeft = Offset((xCut - cutLabel.size.width / 2f).coerceIn(leftPad, leftPad + chartW - cutLabel.size.width), 1.dp.toPx())
                    )
                }

                if (bedtimeMillis in startMillis..endMillis) {
                    val xBed = xForTime(bedtimeMillis)
                    drawLine(
                        color = sleepColor.copy(alpha = 0.85f),
                        start = Offset(xBed, topPad),
                        end = Offset(xBed, topPad + chartH),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                    val bedLabel = textMeasurer.measure(
                        "入睡",
                        TextStyle(color = sleepColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    )
                    drawText(
                        textLayoutResult = bedLabel,
                        topLeft = Offset((xBed - bedLabel.size.width / 2f).coerceIn(leftPad, leftPad + chartW - bedLabel.size.width), 1.dp.toPx())
                    )
                }

                // 5) 浓度主曲线与下方渐变填充
                if (points.size >= 2) {
                    val linePath = Path()
                    val fillPath = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = xForTime(pt.timestampEpochMillis)
                        val y = yForVal(valueOf(pt))
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, topPad + chartH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    val lastX = xForTime(points.last().timestampEpochMillis)
                    fillPath.lineTo(lastX, topPad + chartH)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryLine.copy(alpha = if (isDark) 0.34f else 0.25f),
                                primaryLine.copy(alpha = 0.02f)
                            ),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = primaryLine,
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // 6) 历史摄入时间点小圆点（贴在底部轴线上）
                visibleIntakes.forEach { intake ->
                    val center = Offset(xForTime(intake.timestampEpochMillis), topPad + chartH)
                    drawCircle(color = primaryLine, radius = 4.dp.toPx(), center = center)
                    drawCircle(color = surfaceColor, radius = 1.8.dp.toPx(), center = center)
                }

                // 7) “现在”竖线与发光当前点
                if (nowMillis in startMillis..endMillis) {
                    val xNow = xForTime(nowMillis)
                    val nowPt = points.minByOrNull { kotlin.math.abs(it.timestampEpochMillis - nowMillis) }
                    drawLine(
                        color = primaryLine.copy(alpha = 0.45f),
                        start = Offset(xNow, topPad),
                        end = Offset(xNow, topPad + chartH),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    if (nowPt != null) {
                        val yNow = yForVal(valueOf(nowPt))
                        drawCircle(
                            color = primaryLine.copy(alpha = 0.22f),
                            radius = 9.dp.toPx(),
                            center = Offset(xNow, yNow)
                        )
                        drawCircle(
                            color = primaryLine,
                            radius = 4.5.dp.toPx(),
                            center = Offset(xNow, yNow)
                        )
                        drawCircle(
                            color = surfaceColor,
                            radius = 2.dp.toPx(),
                            center = Offset(xNow, yNow)
                        )
                    }
                }

                // 8) 手指拖动选中点的定位线与高亮圆环
                if (selectedPoint != null) {
                    val xSel = xForTime(selectedPoint.timestampEpochMillis)
                    val ySel = yForVal(valueOf(selectedPoint))
                    drawLine(
                        color = labelColor.copy(alpha = 0.7f),
                        start = Offset(xSel, topPad),
                        end = Offset(xSel, topPad + chartH),
                        strokeWidth = 1.4.dp.toPx()
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 6.dp.toPx(),
                        center = Offset(xSel, ySel)
                    )
                    drawCircle(
                        color = primaryLine,
                        radius = 4.5.dp.toPx(),
                        center = Offset(xSel, ySel),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                // 9) X 轴时间刻度（5 个均匀刻度）
                val xTicks = 4
                for (i in 0..xTicks) {
                    val frac = i.toFloat() / xTicks
                    val ts = startMillis + ((endMillis - startMillis) * frac).toLong()
                    val x = leftPad + chartW * frac
                    val clockText = TimeFormatters.formatClock(ts)
                    val layout = textMeasurer.measure(clockText, axisTextStyle)
                    val drawX = (x - layout.size.width / 2f).coerceIn(leftPad, leftPad + chartW - layout.size.width)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(drawX, topPad + chartH + 8.dp.toPx())
                    )
                }
            }
        }

        // 图例行（自动换行，小屏与大字号下完整展示）
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ChartLegendDot(color = primaryLine, text = "体内曲线")
            ChartLegendDot(color = safeColor, text = "睡前目标线")
            ChartLegendDot(color = cautionColor, text = "警戒/截止")
            ChartLegendDot(color = sleepColor, text = "入睡 ${profile.formattedBedtime}")
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
