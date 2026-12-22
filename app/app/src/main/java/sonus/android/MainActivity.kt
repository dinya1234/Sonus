package sonus.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import sonus.android.navigation.SonusNavHost
import sonus.android.ui.theme.SonusAppTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var pendingChatId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingChatId = intent.extractChatId()
        requestNotificationPermission()
        setContent {
            SonusAppTheme {
                SonusNavHost(
                    pendingChatId = pendingChatId,
                    onPendingChatHandled = { pendingChatId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingChatId = intent.extractChatId()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_POST_NOTIFICATIONS,
            )
        }
    }

    private fun Intent?.extractChatId(): String? {
        val uri = this?.data ?: return null
        if (uri.scheme != "sonus" || uri.host != "chat") return null
        return uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
    }

    private companion object {
        const val REQUEST_POST_NOTIFICATIONS = 1001
    }
}
