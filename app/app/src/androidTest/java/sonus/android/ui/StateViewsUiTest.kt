package sonus.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.ui.UiText
import sonus.android.core.ui.components.EmptyContent
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import org.junit.Rule
import org.junit.Test

class StateViewsUiTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun loadingContent_hasContentDescription() {
        composeTestRule.setContent {
            MaterialTheme { LoadingContent() }
        }

        composeTestRule.onNodeWithContentDescription("Загрузка…").assertIsDisplayed()
    }

    @Test
    fun errorContent_showsMessageAndCallsRetry() {
        var retries = 0
        composeTestRule.setContent {
            MaterialTheme {
                ErrorContent(
                    error = UiError(ErrorKind.NETWORK, UiText.Raw("Нет сети")),
                    onRetry = { retries++ },
                )
            }
        }

        composeTestRule.onNodeWithText("Нет сети").assertIsDisplayed()
        composeTestRule.onNodeWithText("Повторить").performClick()
        assert(retries == 1)
    }

    @Test
    fun emptyContent_showsText() {
        composeTestRule.setContent {
            MaterialTheme { EmptyContent("Ничего не найдено") }
        }

        composeTestRule.onNodeWithText("Ничего не найдено").assertIsDisplayed()
    }
}
