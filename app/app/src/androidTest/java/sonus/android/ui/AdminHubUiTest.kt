package sonus.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import sonus.android.feature.admin.AdminHubScreen
import org.junit.Rule
import org.junit.Test

class AdminHubUiTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun adminHub_cardsInvokeCallbacks() {
        var opened = ""
        composeTestRule.setContent {
            MaterialTheme {
                AdminHubScreen(
                    onOpenUsers = { opened = "users" },
                    onOpenConcerts = { opened = "concerts" },
                    onOpenChats = { opened = "chats" },
                )
            }
        }

        composeTestRule.onNodeWithText("Администрирование").assertIsDisplayed()
        composeTestRule.onNodeWithText("Пользователи").performClick()
        assert(opened == "users")
        composeTestRule.onNodeWithText("Все концерты").performClick()
        assert(opened == "concerts")
        composeTestRule.onNodeWithText("Чаты").performClick()
        assert(opened == "chats")
    }
}
