package com.coffeein.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.coffeein.app.domain.model.AbsorptionProfile
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.ThemePreference
import com.coffeein.app.ui.theme.RoastBackgroundDark
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoffeeInEndToEndTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetState() {
        // 使用错误的测试运行器时立即失败，禁止清空正式存储。
        val app = composeRule.activity.application as CoffeeInTestApp
        runBlocking {
            app.repository.clearAllIntakes()
            app.repository.resetProfileToDefaults()
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("60kg · Vd 38.0L").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun saveScreenshot(name: String, includeKeyboard: Boolean = false) {
        composeRule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = if (includeKeyboard) {
            checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        } else {
            composeRule.onRoot().captureToImage().asAndroidBitmap()
        }
        val dir = instrumentation.targetContext.getExternalFilesDir("qa_screenshots") ?: return
        dir.mkdirs()
        val file = File(dir, "$name.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }

    @Test
    fun dashboard_displaysDefaultProfileAndKeySections() {
        composeRule.onNodeWithText("Coffee IN").assertIsDisplayed()
        composeRule.onNodeWithText("60kg · Vd 38.0L").assertIsDisplayed()
        composeRule.onNodeWithText("现在最多可吃").assertIsDisplayed()
        composeRule.onNodeWithText("何时可再吃").assertIsDisplayed()
        composeRule.onNodeWithText("今晚最晚可吃").assertIsDisplayed()
        saveScreenshot("01_dashboard_empty")

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("体内浓度预测曲线"))
        composeRule.onNodeWithText("体内浓度预测曲线").assertIsDisplayed()
    }

    @Test
    fun manualIntakeFlow_addsRecord_updatesHistoryAndSettings_thenDeletes() {
        // 1. 打开手动录入弹窗
        composeRule.onNodeWithTag("fab_add_intake").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("记录咖啡因摄入").assertIsDisplayed()

        // 2. 手动修改毫克数为 120 mg 并确认模拟预览更新
        composeRule.onNodeWithTag("dose_input").performTextClearance()
        composeRule.onNodeWithTag("dose_input").performTextInput("120")
        composeRule.waitForIdle()
        saveScreenshot("02_add_sheet_preview", includeKeyboard = true)

        composeRule.onNodeWithText("保存摄入（120 mg）").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 3. 验证仪表盘显示新记录和每日配额
        composeRule.waitUntil(5_000) {
            composeRule.onNodeWithTag("dashboard_list")
                .performScrollToNode(hasText("120 / 342 mg"))
            composeRule.onAllNodesWithText("120 / 342 mg").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("120 / 342 mg").assertIsDisplayed()

        // 4. 切换到「记录」标签，确认记录已落库且当日合计为 120 mg
        composeRule.onNodeWithText("记录").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("当日合计 120 mg").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("当日合计 120 mg").assertIsDisplayed()
        composeRule.onNodeWithText("手动输入").assertIsDisplayed()

        // 5. 切换到「我的」标签，验证示例档案的派生参数
        composeRule.onNodeWithText("我的").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("我的生理档案与算法").assertIsDisplayed()
        composeRule.onNodeWithText("20.8").assertIsDisplayed()
        composeRule.onNodeWithText("38.02 L").assertIsDisplayed()
        composeRule.onNodeWithText("342 mg").assertIsDisplayed()
        composeRule.onNodeWithText("180 mg").assertIsDisplayed()
        saveScreenshot("06_settings_screen")

        // 6. 返回「记录」并删除该记录
        composeRule.onNodeWithText("记录").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("删除").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("删除").onFirst().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("还没有咖啡因摄入记录").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("还没有咖啡因摄入记录").assertIsDisplayed()
    }

    @Test
    fun profile_rejectsInvalidWeightAndAppliesValidWeight() {
        composeRule.onNodeWithText("我的").performClick()
        composeRule.onNodeWithText("体重 (kg)").performTextReplacement("250")
        composeRule.onNodeWithText("应用").assertIsNotEnabled()
        composeRule.onNodeWithText("体重 (kg)").performTextReplacement("80")
        composeRule.onNodeWithText("应用").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("400 mg").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("200 mg").assertExists()
        val repository = (composeRule.activity.application as CoffeeInTestApp).repository
        assertEquals(80.0, runBlocking { repository.userProfileFlow.first().weightKg }, 0.0)
    }

    @Test
    fun outOfRangeDose_cannotBeSavedAndSteppingPreservesDecimals() {
        composeRule.onNodeWithTag("fab_add_intake").performClick()
        composeRule.onNodeWithTag("dose_input").performTextReplacement("2500")
        composeRule.onNodeWithText("保存摄入").assertIsNotEnabled()
        composeRule.onNodeWithTag("dose_input").performTextReplacement("1500.5")
        composeRule.onNodeWithText("+10").performClick()
        composeRule.onNodeWithText("保存摄入（1510.5 mg）").assertExists()
    }

    @Test
    fun editingOlderIntake_preservesDayAndDraftAfterRecreation() {
        val repository = (composeRule.activity.application as CoffeeInTestApp).repository
        val original = CaffeineIntake(
            doseMg = 80.5,
            timestampEpochMillis = System.currentTimeMillis() - 72L * 3_600_000L,
            label = "早晨拿铁"
        )
        val id = runBlocking { repository.addIntake(original) }
        composeRule.onNodeWithText("记录").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(original.label).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("编辑").performClick()
        composeRule.onNodeWithText("保存修改（80.5 mg）").assertExists()
        composeRule.onNodeWithText("+10").performClick()
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("自定义时间").performScrollTo().performClick()
        composeRule.onNodeWithText("确定").performClick()
        composeRule.onNodeWithText("保存修改（90.5 mg）").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("90.5 mg", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        val saved = runBlocking { repository.allIntakesFlow.first().single() }
        assertEquals(original.copy(id = id, doseMg = 90.5), saved)
    }

    @Test
    fun realisticMultiDoseScenario_rendersCurveHistoryAndDarkTheme() {
        val app = composeRule.activity.application as CoffeeInTestApp
        val now = System.currentTimeMillis()
        runBlocking {
            app.repository.addIntake(
                CaffeineIntake(
                    doseMg = 120.0,
                    timestampEpochMillis = now - 3L * 3_600_000L,
                    label = "中杯美式",
                    absorptionProfile = AbsorptionProfile.NORMAL
                )
            )
            app.repository.addIntake(
                CaffeineIntake(
                    doseMg = 80.0,
                    timestampEpochMillis = now - 20L * 60_000L,
                    label = "拿铁 / 卡布",
                    absorptionProfile = AbsorptionProfile.WITH_FOOD
                )
            )
        }
        // 等待 StateFlow 反映两笔记录
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("吸收上升中", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        saveScreenshot("03_dashboard_with_curve")

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("200 / 342 mg"))
        composeRule.onNodeWithText("200 / 342 mg").assertIsDisplayed()
        saveScreenshot("04_dashboard_quota_sleep")

        // 查看历史页
        composeRule.onNodeWithText("记录").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("中杯美式").fetchSemanticsNodes().isNotEmpty()
        }
        saveScreenshot("05_history_screen")

        // 切换深色深焙主题并回到总览截图
        runBlocking {
            val current = com.coffeein.app.domain.model.UserProfile(themePreference = ThemePreference.DARK)
            app.repository.saveProfile(current)
        }
        composeRule.onNodeWithText("总览").performClick()
        composeRule.onNodeWithText("Coffee IN").assertIsDisplayed()
        // 等待主题写入后真正绘制到总览页，检查列表左侧留白的背景。
        composeRule.waitUntil(5_000) {
            val frame = composeRule.onNodeWithTag("dashboard_list").captureToImage().asAndroidBitmap()
            val dark = frame.getPixel(1, frame.height / 2) == RoastBackgroundDark.toArgb()
            frame.recycle()
            dark
        }
        saveScreenshot("07_dashboard_dark_mode")
    }
}
