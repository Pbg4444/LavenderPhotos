package com.kaii.photos.compose.grids.media

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

/** Calls [onScrolledToTop] when the grid reaches its top by any means, including programmatic scrolling. */
@Composable
fun ScrolledToTopEffect(
    gridState: LazyGridState,
    onScrolledToTop: () -> Unit
) {
    val currentOnScrolledToTop by rememberUpdatedState(onScrolledToTop)

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.canScrollBackward }
            .drop(1) // grids can load in the background, starting at the top isn't scrolling there
            .collect { canScrollBackward ->
                if (!canScrollBackward) currentOnScrolledToTop()
            }
    }
}
