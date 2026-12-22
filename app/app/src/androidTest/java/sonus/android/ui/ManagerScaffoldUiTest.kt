package sonus.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import sonus.android.feature.manager.components.ManagerScaffold
import org.junit.Rule
import org.junit.Test

class ManagerScaffoldUiTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun scaffold_showsTitleAndBackButton() {
        var backClicked = false
        composeTestRule.setContent {
            MaterialTheme {
                ManagerScaffold(
                    title = "Управление",
                    onBack = { backClicked = true },
                ) {
                    Text("Содержимое")
                }
            }
        }

        composeTestRule.onNodeWithText("Управление").assertIsDisplayed()
        composeTestRule.onNodeWithText("Содержимое").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Назад").performClick()
        assert(backClicked)
    }
}
