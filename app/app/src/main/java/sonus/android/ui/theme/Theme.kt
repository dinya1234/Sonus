package sonus.android.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val SonusColorScheme = darkColorScheme(
    primary = SonusYellow,
    onPrimary = SonusBlack,
    secondary = SonusYellow,
    onSecondary = SonusBlack,
    tertiary = SonusYellow,
    onTertiary = SonusBlack,
    background = SonusBlack,
    onBackground = SonusYellow,
    surface = SonusBlack,
    onSurface = SonusYellow,
    surfaceVariant = SonusBlack,
    onSurfaceVariant = SonusYellow,
    surfaceTint = SonusYellow,
    primaryContainer = SonusBlack,
    onPrimaryContainer = SonusYellow,
    secondaryContainer = SonusBlack,
    onSecondaryContainer = SonusYellow,
    tertiaryContainer = SonusBlack,
    onTertiaryContainer = SonusYellow,
    error = SonusYellow,
    onError = SonusBlack,
    errorContainer = SonusBlack,
    onErrorContainer = SonusYellow,
    outline = SonusYellow,
    outlineVariant = SonusYellow,
    scrim = SonusBlack,
    inverseSurface = SonusYellow,
    inverseOnSurface = SonusBlack,
    inversePrimary = SonusYellow,
)

@Composable
fun SonusAppTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = SonusBlack.toArgb()
            window.navigationBarColor = SonusBlack.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = SonusColorScheme,
        typography = Typography,
        content = content,
    )
}
