package app.airpodsandroid.manager

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class PrototypeInteractionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun playbackModeAndDestinationSurviveExpandedPreview() {
        composeRule.onNodeWithText("原型演示 · 待真机验证").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("暂停演示播放").performClick()
        composeRule.onNode(hasText("实验") and hasClickAction()).performClick()
        composeRule.onNode(hasText("自适应") and hasClickAction()).performClick()
        composeRule.onNodeWithText("当前：自适应 · 仅模拟选择").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("切换形态预览，当前自动布局").performClick()
        composeRule.onNodeWithText("展开内屏预览").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("展开内屏预览 · 手动").assertIsDisplayed()
        composeRule.onNodeWithText("当前：自适应 · 仅模拟选择").assertIsDisplayed()
        composeRule.onNode(hasText("设备") and hasClickAction()).performClick()
        composeRule.onNodeWithContentDescription("播放演示音频").assertIsDisplayed()
    }

    @Test
    fun simulatedEarRemovalTriggersTheDemonstratedAutoPause() {
        composeRule.onNode(hasText("实验") and hasClickAction()).performClick()
        composeRule.onNode(hasText("模拟摘下耳塞") and hasClickAction()).performClick()
        composeRule.onNodeWithText("模拟摘下已触发自动暂停；演示曲目现在暂停。").assertIsDisplayed()
        composeRule.onNode(hasText("设备") and hasClickAction()).performClick()
        composeRule.onNodeWithContentDescription("播放演示音频").assertIsDisplayed()
    }
}
