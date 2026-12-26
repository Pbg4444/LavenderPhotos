package com.kaii.photos.compose.grids.media

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/** Calls [onScrolledToTop] when the grid reaches its top by any means, including programmatic scrolling. */
@Composable
fun ScrolledToTopEffect(
    gridState: LazyGridState,
    onScrolledToTop: () -> Unit
) {
    val currentOnScrolledToTop by rememberUpdatedState(onScrolledToTop)

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.canScrollBackward }.collect { canScrollBackward ->
            if (!canScrollBackward) currentOnScrolledToTop()
        }
    }
}
