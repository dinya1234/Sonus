package gng.android.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import gng.android.core.error.UiError

@Composable
fun UiError.asText(): String =
    message?.asString() ?: stringResource(kind.defaultMessageRes())
