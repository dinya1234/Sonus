package sonus.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.ui.UiText
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.FieldError
import org.junit.Rule
import org.junit.Test

class FieldErrorUiTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun fieldError_showsTextAndAnnouncesLiveRegion() {
        composeTestRule.setContent {
            MaterialTheme { FieldError(UiText.Raw("Некорректный email")) }
        }

        composeTestRule.onNodeWithText("Некорректный email").assertIsDisplayed()
        composeTestRule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite,
                ),
            )
            .assertIsDisplayed()
    }

    @Test
    fun errorBanner_showsMessage() {
        composeTestRule.setContent {
            MaterialTheme {
                ErrorBanner(UiError(ErrorKind.VALIDATION, UiText.Raw("Проверьте поля")))
            }
        }

        composeTestRule.onNodeWithText("Проверьте поля").assertIsDisplayed()
    }
}
