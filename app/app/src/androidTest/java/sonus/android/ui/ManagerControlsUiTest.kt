package sonus.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import sonus.android.feature.manager.components.ChoiceRow
import org.junit.Rule
import org.junit.Test

class ManagerControlsUiTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun choiceRow_marksSelectedAndReportsNewSelection() {
        var selected: String? = null
        composeTestRule.setContent {
            MaterialTheme {
                ChoiceRow(
                    label = "Роль",
                    options = listOf("SCAN" to "Сканирование", "MERCH" to "Мерч"),
                    selectedValue = "SCAN",
                    onSelect = { selected = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Роль").assertIsDisplayed()
        composeTestRule.onNodeWithText("Сканирование").assertIsSelected()
        composeTestRule.onNodeWithText("Мерч").performClick()
        assert(selected == "MERCH")
    }
}
