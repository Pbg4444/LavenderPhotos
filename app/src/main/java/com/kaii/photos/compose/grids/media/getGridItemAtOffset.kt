package com.kaii.photos.compose.grids.media

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntRect

/** Items are positioned relative to the end of the top content padding, while pointers are relative to the grid itself. */
fun LazyGridState.toItemPosition(pointer: Offset): Offset =
    pointer.copy(y = pointer.y + layoutInfo.viewportStartOffset)

/** Distance of a pointer from the top of the grid, where the top content padding counts as being at the top. */
fun LazyGridState.distanceFromTop(pointer: Offset): Float =
    toItemPosition(pointer).y.coerceAtLeast(pointer.y.coerceAtMost(0f))

@Suppress("UNCHECKED_CAST")
fun <T> LazyGridState.getGridItemAtOffset(
    offset: Offset,
    keys: List<T>,
    numberOfHorizontalItems: Int
): Int? {
    var key: T? = null
    val position = toItemPosition(offset).round()

    // scan the entire row for this item
    // if there's only one or two items on a row and user drag selects to the empty space they get selected
    for (i in 1..numberOfHorizontalItems) {
        val possibleItem = layoutInfo.visibleItemsInfo.find { item ->
            val stretched = item.size.toIntRect().let {
                IntRect(
                    top = it.top,
                    bottom = it.bottom,
                    left = it.left,
                    right = it.right * i
                )
            }

            stretched.contains(position - item.offset)
        }

        if (possibleItem != null) {
            key = possibleItem.key as T
            break
        }
    }

    val found = keys.find {
        it == key
    } ?: return null

    return keys.indexOf(found)
}