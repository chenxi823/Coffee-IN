package com.coffeein.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.coffeein.app.data.repository.CaffeineRepository
import com.coffeein.app.domain.engine.IntakeAdvisor
import com.coffeein.app.domain.engine.PharmacokineticsEngine
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.ConcentrationPoint
import com.coffeein.app.domain.model.IntakeAdvice
import com.coffeein.app.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChartRange(val label: String, val pastHours: Long, val futureHours: Long, val stepMinutes: Int) {
    NEXT_18H("近2h→后18h", pastHours = 2L, futureHours = 18L, stepMinutes = 10),
    FULL_36H("前12h→后24h", pastHours = 12L, futureHours = 24L, stepMinutes = 15)
}

enum class ChartUnit(val label: String, val unitSuffix: String) {
    CONCENTRATION_MG_PER_L("浓度 mg/L", "mg/L"),
    ACTIVE_BODY_MG("活性量 mg", "mg")
}

data class CoffeeInUiState(
    val nowMillis: Long,
    val profile: UserProfile,
    val allIntakes: List<CaffeineIntake>,
    val advice: IntakeAdvice,
    val chartRange: ChartRange = ChartRange.NEXT_18H,
    val chartUnit: ChartUnit = ChartUnit.CONCENTRATION_MG_PER_L,
    val curvePoints: List<ConcentrationPoint> = emptyList()
) {
    val chartStartMillis get() = nowMillis - chartRange.pastHours * PharmacokineticsEngine.MILLIS_PER_HOUR
    val chartEndMillis get() = nowMillis + chartRange.futureHours * PharmacokineticsEngine.MILLIS_PER_HOUR
}

class MainViewModel(
    private val repository: CaffeineRepository
) : ViewModel() {

    private val chartRangeFlow = MutableStateFlow(ChartRange.NEXT_18H)
    private val chartUnitFlow = MutableStateFlow(ChartUnit.CONCENTRATION_MG_PER_L)

    // 每 30 秒自动刷新时间轴，确保浓度与倒计时实时更新
    private val clockFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    // 等待真实档案和记录到齐，避免首次加载时短暂显示空档案的建议。
    val uiState: StateFlow<CoffeeInUiState?> = combine(
        clockFlow,
        repository.userProfileFlow,
        repository.allIntakesFlow
    ) { nowMillis, profile, intakes ->
        val recent = PharmacokineticsEngine.recentIntakes(intakes, nowMillis, profile)
        CoffeeInUiState(
            nowMillis = nowMillis,
            profile = profile,
            allIntakes = intakes,
            advice = IntakeAdvisor.evaluateAdvice(recent, nowMillis, profile)
        )
    }.combine(chartRangeFlow) { state, range ->
        val chart = state.copy(chartRange = range)
        val recent = PharmacokineticsEngine.recentIntakes(chart.allIntakes, chart.chartStartMillis, chart.profile)
        chart.copy(
            curvePoints = PharmacokineticsEngine.generateCurve(
                intakes = recent,
                startMillis = chart.chartStartMillis,
                endMillis = chart.chartEndMillis,
                stepMinutes = range.stepMinutes,
                profile = chart.profile
            )
        )
    }.combine(chartUnitFlow) { state, unit ->
        // 采样点同时包含 mg/L 和 mg，切换单位只需更新显示。
        state.copy(chartUnit = unit)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null
    )

    fun setChartRange(range: ChartRange) {
        chartRangeFlow.value = range
    }

    fun setChartUnit(unit: ChartUnit) {
        chartUnitFlow.value = unit
    }

    fun saveIntake(intake: CaffeineIntake) {
        require(intake.doseMg in CaffeineIntake.doseRangeMg)
        val record = intake.copy(label = intake.label.trim().ifEmpty { "手动输入" })
        viewModelScope.launch {
            if (record.id == 0L) repository.addIntake(record) else repository.updateIntake(record)
        }
    }

    fun deleteIntake(id: Long) {
        viewModelScope.launch {
            repository.deleteIntake(id)
        }
    }

    fun clearAllIntakes() {
        viewModelScope.launch {
            repository.clearAllIntakes()
        }
    }

    fun saveProfile(transform: (UserProfile) -> UserProfile) {
        viewModelScope.launch {
            repository.updateProfile(transform)
        }
    }

    fun resetProfile() {
        viewModelScope.launch {
            repository.resetProfileToDefaults()
        }
    }

    class Factory(private val repository: CaffeineRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
