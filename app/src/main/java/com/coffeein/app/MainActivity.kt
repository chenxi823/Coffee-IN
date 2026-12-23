package com.coffeein.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeein.app.ui.MainViewModel
import com.coffeein.app.ui.components.AddIntakeSheet
import com.coffeein.app.ui.dashboard.DashboardScreen
import com.coffeein.app.ui.history.HistoryScreen
import com.coffeein.app.ui.settings.SettingsScreen
import com.coffeein.app.ui.theme.CoffeeInTheme

private enum class AppTab(val label: String, val icon: ImageVector) {
    DASHBOARD("总览", Icons.Rounded.Insights),
    HISTORY("记录", Icons.Rounded.History),
    SETTINGS("我的", Icons.Rounded.Tune)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as CoffeeInApp

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app.repository)
            )
            CoffeeInRoot(viewModel = viewModel)
        }
    }
}

@Composable
private fun CoffeeInRoot(viewModel: MainViewModel) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    // null 表示已关闭，0 与 Room 的新增记录 ID 一致。
    var sheetId by rememberSaveable { mutableStateOf<Long?>(null) }
    if (state == null) {
        CoffeeInTheme {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    CoffeeInTheme(themePreference = state.profile.themePreference) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (currentTab != AppTab.SETTINGS) {
                    ExtendedFloatingActionButton(
                        onClick = { sheetId = 0L },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("记录摄入") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_intake")
                    )
                }
            }
        ) { innerPadding ->
            when (currentTab) {
                AppTab.DASHBOARD -> DashboardScreen(
                    state = state,
                    onSelectRange = viewModel::setChartRange,
                    onSelectUnit = viewModel::setChartUnit,
                    onOpenAddSheet = { sheetId = 0L },
                    onEditIntake = { sheetId = it.id },
                    onNavigateToHistory = { currentTab = AppTab.HISTORY },
                    onNavigateToSettings = { currentTab = AppTab.SETTINGS },
                    modifier = Modifier.padding(innerPadding)
                )

                AppTab.HISTORY -> HistoryScreen(
                    state = state,
                    onEditIntake = { sheetId = it.id },
                    onDeleteIntake = viewModel::deleteIntake,
                    onClearAll = viewModel::clearAllIntakes,
                    modifier = Modifier.padding(innerPadding)
                )

                AppTab.SETTINGS -> SettingsScreen(
                    profile = state.profile,
                    onSaveProfile = viewModel::saveProfile,
                    onResetDefaults = viewModel::resetProfile,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }

        sheetId?.let { id ->
            val editingIntake = if (id == 0L) null else state.allIntakes.firstOrNull { it.id == id } ?: return@let
            AddIntakeSheet(
                nowMillis = state.nowMillis,
                profile = state.profile,
                intakes = state.allIntakes,
                editingIntake = editingIntake,
                onDismiss = { sheetId = null },
                onConfirm = { intake ->
                    viewModel.saveIntake(intake)
                    sheetId = null
                }
            )
        }
    }
}
