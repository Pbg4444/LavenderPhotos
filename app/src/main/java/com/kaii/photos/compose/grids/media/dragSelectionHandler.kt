package com.kaii.photos.compose.grids.media

import android.os.Vibrator
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import com.kaii.photos.helpers.grid_management.SelectionManager
import com.kaii.photos.helpers.paging.PhotoLibraryUIModel
import com.kaii.photos.helpers.vibrateLong
import com.kaii.photos.helpers.vibrateShort
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.milliseconds

fun Modifier.dragSelectionHandler(
    state: LazyGridState,
    selectionManager: SelectionManager,
    vibratorManager: Vibrator?,
    pagingItems: LazyPagingItems<PhotoLibraryUIModel>,
    gridState: LazyGridState,
    isDragSelecting: MutableState<Boolean>,
    enabled: Boolean
) = composed {
    if (!enabled) return@composed Modifier

    val localDensity = LocalDensity.current
    val scrollSpeed = remember { mutableFloatStateOf(0f) }
    val selectedCount by selectionManager.count.collectAsStateWithLifecycle(initialValue = 0)

    LaunchedEffect(scrollSpeed.floatValue) {
        if (scrollSpeed.floatValue != 0f) {
            while (isActive) {
                gridState.scrollBy(scrollSpeed.floatValue)
                delay(10.milliseconds)
            }
        }
    }

    // the selection is replaced when switching tabs, holding on to the old one would select photos without showing it
    pointerInput(pagingItems, selectionManager) {
        var initialKey: Int? = null
        var currentKey: Int? = null

        val scrollThreshold = with(localDensity) {
            60.dp.toPx()
        }

        if (pagingItems.itemCount == 0) return@pointerInput

        val itemWidth = state.layoutInfo.visibleItemsInfo.firstOrNull {
            if (it.index in 0..<pagingItems.itemCount) {
                pagingItems[it.index] is PhotoLibraryUIModel.MediaImpl
            } else false
        }?.size?.width

        val numberOfHorizontalItems = itemWidth?.let { state.layoutInfo.viewportSize.width / it } ?: 1

        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                isDragSelecting.value = true

                state.getGridItemAtOffset(
                    offset = offset,
                    keys = (0..<pagingItems.itemCount).map { pagingItems[it]?.itemKey() },
                    numberOfHorizontalItems = numberOfHorizontalItems
                )?.let { index ->
                    val item = pagingItems[index]

                    if (item is PhotoLibraryUIModel.MediaImpl) {
                        vibratorManager?.apply {
                            if (selectedCount == 0) vibrateLong()
                            else vibrateShort()
                        }

                        initialKey = index
                        currentKey = index

                        selectionManager.addMedia(item.item)
                    }
                }
            },

            onDragCancel = {
                initialKey = null
                scrollSpeed.floatValue = 0f
                isDragSelecting.value = false
            },

            onDragEnd = {
                initialKey = null
                scrollSpeed.floatValue = 0f
                isDragSelecting.value = false
            },

            onDrag = { change, _ ->
                isDragSelecting.value = true

                if (initialKey != null) {
                    val distanceFromBottom = state.layoutInfo.viewportSize.height - change.position.y
                    val distanceFromTop = state.distanceFromTop(change.position)

                    scrollSpeed.floatValue = when {
                        distanceFromBottom < scrollThreshold -> scrollThreshold - distanceFromBottom
                        distanceFromTop < scrollThreshold -> -scrollThreshold + distanceFromTop
                        else -> 0f
                    }

                    state.getGridItemAtOffset(
                        offset = change.position,
                        keys = (0..<pagingItems.itemCount).map { pagingItems[it]?.itemKey() },
                        numberOfHorizontalItems = numberOfHorizontalItems
                    )?.let { index ->
                        if (currentKey != index) {
                            val toBeRemoved =
                                if (initialKey!! <= currentKey!!) {
                                    (initialKey!!..currentKey!!).mapNotNull {
                                        (pagingItems[it] as? PhotoLibraryUIModel.MediaImpl)?.item
                                    }
                                } else {
                                    (currentKey!!..initialKey!!).mapNotNull {
                                        (pagingItems[it] as? PhotoLibraryUIModel.MediaImpl)?.item
                                    }
                                }

                            val toBeAdded =
                                if (initialKey!! <= index) {
                                    (initialKey!!..index).mapNotNull {
                                        (pagingItems[it] as? PhotoLibraryUIModel.MediaImpl)?.item
                                    }
                                } else {
                                    (index..initialKey!!).mapNotNull {
                                        (pagingItems[it] as? PhotoLibraryUIModel.MediaImpl)?.item
                                    }
                                }

                            selectionManager.updateSelection(added = toBeAdded, removed = toBeRemoved)

                            currentKey = index
                        }
                    }
                }
            }
        )
    }
}