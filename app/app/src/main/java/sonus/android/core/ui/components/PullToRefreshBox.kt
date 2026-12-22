package sonus.android.core.ui.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import sonus.android.R

@Composable
fun PullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    canPull: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var pullDistance by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val thresholdPx = with(density) { REFRESH_THRESHOLD.toPx() }
    val indicatorHeight = when {
        isRefreshing -> REFRESH_INDICATOR_HEIGHT
        pullDistance > 0f -> minOf(with(density) { pullDistance.toDp() }, MAX_INDICATOR_HEIGHT)
        else -> null
    }
    val refreshLabel = stringResource(R.string.common_refresh)
    val refreshAction = CustomAccessibilityAction(refreshLabel) {
        onRefresh()
        true
    }

    Box(
        modifier = modifier
            .semantics(mergeDescendants = false) {
                customActions = listOf(refreshAction)
            }
            .pointerInput(canPull, onRefresh) {
            detectVerticalDragGestures(
                onVerticalDrag = { change, dragAmount ->
                    if (canPull() || pullDistance > 0f) {
                        change.consume()
                        pullDistance = when {
                            dragAmount > 0f ->
                                (pullDistance + dragAmount).coerceAtMost(thresholdPx * 1.5f)
                            else -> (pullDistance + dragAmount).coerceAtLeast(0f)
                        }
                    }
                },
                onDragEnd = {
                    if (pullDistance >= thresholdPx) onRefresh()
                    pullDistance = 0f
                },
                onDragCancel = { pullDistance = 0f },
            )
        },
    ) {
        Column {
            if (indicatorHeight != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(indicatorHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
            content()
        }
    }
}

private val REFRESH_THRESHOLD = 72.dp
private val REFRESH_INDICATOR_HEIGHT = 48.dp
private val MAX_INDICATOR_HEIGHT = 72.dp
