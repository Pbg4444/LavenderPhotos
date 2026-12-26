package com.kaii.photos.compose.app_bars

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kaii.photos.PhotosApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val STATUS_BAR_SCRIM_ALPHA = 0.6f

/** Moves a top bar off-screen, status bar area included, along with the content scrolling beneath it.
 *
 * The space the bar reserves never changes, so grids should fill the whole screen and use [gridPadding]
 * as their content padding, instead of being placed below the bar. */
@Stable
class HidingTopBarState(
    private val coroutineScope: CoroutineScope
) {
    private var animation: Job? = null
    private var height = 0f

    var enabled by mutableStateOf(false)
        internal set

    /** keeps the bar visible regardless of scrolling, for example while selecting items */
    internal var locked = false

    /** vertical translation of the bar in pixels, from `-height` (hidden) to `0` (visible) */
    var offset by mutableFloatStateOf(0f)
        private set

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            // only follow what the content actually scrolled, so the bar stays put if there's nothing to scroll
            if (enabled && !locked && consumed.y != 0f) {
                animation?.cancel()
                offset = (offset + consumed.y).coerceIn(-height, 0f)
            }

            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            // don't leave the bar half visible
            if (enabled && !locked && offset != 0f && offset != -height) {
                animateTo(if (offset < -height / 2) -height else 0f)
            }

            return Velocity.Zero
        }
    }

    fun show() {
        if (offset != 0f) animateTo(0f)
    }

    /** padding for the container of the content */
    fun containerTopPadding(scaffoldPadding: PaddingValues): Dp =
        if (enabled) 0.dp else scaffoldPadding.calculateTopPadding()

    /** padding for the content itself, which is allowed to scroll through it */
    fun gridPadding(scaffoldPadding: PaddingValues): PaddingValues =
        PaddingValues(top = if (enabled) scaffoldPadding.calculateTopPadding() else 0.dp)

    internal fun onHeightChanged(newHeight: Int) {
        val wasHidden = height != 0f && offset == -height

        height = newHeight.toFloat()
        offset = if (wasHidden) -height else offset.coerceIn(-height, 0f)
    }

    private fun animateTo(target: Float) {
        animation?.cancel()
        animation = coroutineScope.launch {
            animate(initialValue = offset, targetValue = target) { value, _ ->
                offset = value.coerceIn(-height, 0f)
            }
        }
    }
}

@Composable
fun rememberHidingTopBarState(locked: Boolean = false): HidingTopBarState {
    val coroutineScope = rememberCoroutineScope()
    val state = remember { HidingTopBarState(coroutineScope) }

    val enabled by PhotosApplication.appModule.settings.lookAndFeel
        .getHideTopBarOnScroll()
        .collectAsStateWithLifecycle(initialValue = false)

    SideEffect {
        state.enabled = enabled
        state.locked = locked
    }

    LaunchedEffect(enabled, locked) {
        if (!enabled || locked) state.show()
    }

    return state
}

/** Wraps a top bar so it follows [state], leaving a translucent scrim behind the status bar when it is hidden. */
@Composable
fun HidingTopBar(
    state: HidingTopBarState,
    content: @Composable () -> Unit
) {
    Box {
        if (state.enabled) {
            // below the bar, so only visible once the bar moves out of the way
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.background.copy(alpha = STATUS_BAR_SCRIM_ALPHA))
            )
        }

        Box(
            modifier = Modifier
                .onSizeChanged { state.onHeightChanged(it.height) }
                .offset { IntOffset(x = 0, y = state.offset.roundToInt()) }
        ) {
            content()
        }
    }
}
