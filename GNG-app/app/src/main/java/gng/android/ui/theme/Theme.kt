package gng.android.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val GngColorScheme = darkColorScheme(
    primary = GngYellow,
    onPrimary = GngBlack,
    secondary = GngYellow,
    onSecondary = GngBlack,
    tertiary = GngYellow,
    onTertiary = GngBlack,
    background = GngBlack,
    onBackground = GngYellow,
    surface = GngBlack,
    onSurface = GngYellow,
    surfaceVariant = GngBlack,
    onSurfaceVariant = GngYellow,
    surfaceTint = GngYellow,
    primaryContainer = GngBlack,
    onPrimaryContainer = GngYellow,
    secondaryContainer = GngBlack,
    onSecondaryContainer = GngYellow,
    tertiaryContainer = GngBlack,
    onTertiaryContainer = GngYellow,
    error = GngYellow,
    onError = GngBlack,
    errorContainer = GngBlack,
    onErrorContainer = GngYellow,
    outline = GngYellow,
    outlineVariant = GngYellow,
    scrim = GngBlack,
    inverseSurface = GngYellow,
    inverseOnSurface = GngBlack,
    inversePrimary = GngYellow,
)

@Composable
fun GNGappTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = GngBlack.toArgb()
            window.navigationBarColor = GngBlack.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = GngColorScheme,
        typography = Typography,
        content = content,
    )
}
