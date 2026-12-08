package com.adishura.octavia.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Pull-to-refresh state that both Compose lists (through nested scrolling) and the
 * README WebView (through [drag] and [release]) can drive, so one spinner serves the whole page.
 */
class PullState(private val threshold: Float, private val max: Float) {
    var distance by mutableFloatStateOf(0f)
        private set
    var dragging by mutableStateOf(false)
        private set
    internal var onRefresh: () -> Unit = {}
    internal var refreshing = false

    /** Finger moved by [dy] px (positive = down). Returns how much of it the pull used. */
    fun drag(dy: Float): Float {
        if (refreshing) return 0f
        val before = distance
        // Resistance: the spinner moves half as far as the finger.
        distance = (distance + if (dy > 0) dy * 0.5f else dy).coerceIn(0f, max)
        dragging = distance > 0f
        return if (dy > 0) (distance - before) * 2f else distance - before
    }

    fun release() {
        if (distance >= threshold && !refreshing) onRefresh()
        distance = 0f
        dragging = false
    }
}

@Composable
fun rememberPullState(): PullState {
    val d = LocalDensity.current
    return remember { with(d) { PullState(threshold = 72.dp.toPx(), max = 128.dp.toPx()) } }
}

/** Wraps content with pull-to-refresh and a circular Material 3 spinner. */
@Composable
fun PullRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullState = rememberPullState(),
    content: @Composable BoxScope.() -> Unit,
) {
    val latestRefresh by rememberUpdatedState(onRefresh)
    state.onRefresh = { latestRefresh() }
    state.refreshing = refreshing

    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Pushing back up while the spinner is out shrinks it first.
                if (source == NestedScrollSource.UserInput && available.y < 0 && state.distance > 0f) {
                    return Offset(0f, state.drag(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // List is already at the top and the finger keeps pulling down.
                if (source == NestedScrollSource.UserInput && available.y > 0) {
                    return Offset(0f, state.drag(available.y))
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val wasPulling = state.distance > 0f
                state.release()
                return if (wasPulling) available else Velocity.Zero
            }
        }
    }

    val d = LocalDensity.current
    val restingPx = with(d) { 72.dp.toPx() }
    val target = when {
        refreshing -> restingPx
        else -> state.distance
    }
    val shown by animateFloatAsState(
        targetValue = target,
        animationSpec = if (state.dragging) spring(stiffness = 10_000f) else spring(),
        label = "pull",
    )

    Box(modifier.nestedScroll(connection)) {
        content()
        if (shown > 1f || refreshing) {
            val progress = (state.distance / restingPx).coerceIn(0f, 1f)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = shown - 48.dp.toPx()
                        alpha = if (refreshing) 1f else (shown / restingPx).coerceIn(0f, 1f)
                        rotationZ = if (refreshing) 0f else progress * 270f
                    }
                    .size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (refreshing) {
                        CircularProgressIndicator(Modifier.padding(9.dp).size(22.dp), strokeWidth = 2.5.dp)
                    } else {
                        CircularProgressIndicator(
                            progress = { progress * 0.85f },
                            modifier = Modifier.padding(9.dp).size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shows the last loaded value while a reload is in progress, instead of blanking the screen.
 * Returns the state to display and whether a refresh is running.
 */
@Composable
fun <T> Load<T>.keepingLast(): Pair<Load<T>, Boolean> {
    val last = remember { arrayOfNulls<Load.Done<T>>(1) }
    if (this is Load.Done) last[0] = this
    val kept = last[0]
    return if (this is Load.Loading && kept != null) kept to true else this to false
}
