package sonus.android.core.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import sonus.android.core.error.UiError
import sonus.android.core.ui.UiText
import sonus.android.core.ui.asString
import sonus.android.core.ui.asText

@Composable
fun FieldError(
    text: UiText?,
    modifier: Modifier = Modifier,
) {
    if (text == null) return
    Text(
        text = text.asString(),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.alertSemantics(),
    )
}

@Composable
fun ErrorBanner(
    error: UiError?,
    modifier: Modifier = Modifier,
) {
    if (error == null) return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Text(
            text = error.asText(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp).alertSemantics(),
        )
    }
}

private fun Modifier.alertSemantics() = semantics {
    liveRegion = LiveRegionMode.Polite
}
