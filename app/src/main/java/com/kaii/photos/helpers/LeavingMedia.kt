package com.kaii.photos.helpers

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.AndroidUiDispatcher
import com.kaii.photos.database.entities.MediaStoreData
import com.kaii.photos.domain.Result
import com.kaii.photos.domain.files.FileOperationError
import com.kaii.photos.domain.files.FileOperationItemMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Media that is being deleted right now, so that the lists can shrink it out immediately
 * instead of waiting for the next sync to notice that it's gone. */
object LeavingMedia {
    const val SHRINK_DURATION = 250

    /** the lists need a moment to update, so this is already almost invisible by the time they do */
    private const val DROP_AFTER = 150

    /** long enough for every list to have dropped the items */
    val FORGET_AFTER = 3.seconds

    // paths instead of ids, an item keeps its id when it goes to the trash bin and should show up there
    private val paths = mutableStateMapOf<String, Unit>()

    operator fun contains(item: MediaStoreData) = paths.containsKey(item.absolutePath)

    fun add(files: List<FileOperationItemMetadata>) = files.forEach { paths[it.absolutePath] = Unit }
    fun remove(files: List<FileOperationItemMetadata>) = files.forEach { paths.remove(it.absolutePath) }

    /** shrinks out [files] while [operation] deletes them, they come back if that fails
     * @param shrinkFirst for lists that drop the files as soon as they are gone, like the trash bin
     * @param dropFromLists runs once the files are gone and barely visible anymore */
    suspend fun shrinkOut(
        files: List<FileOperationItemMetadata>,
        scope: CoroutineScope,
        shrinkFirst: Boolean,
        dropFromLists: suspend () -> Unit,
        operation: () -> Result<Unit, FileOperationError>
    ): Result<Unit, FileOperationError> = coroutineScope {
        add(files)
        val shrinking = launch {
            awaitShrinkStart()
            delay(DROP_AFTER.milliseconds)
        }

        if (shrinkFirst) shrinking.join()

        val result = operation()

        if (result is Result.Error) {
            shrinking.cancel()
            remove(files)
        } else {
            shrinking.join()
            dropFromLists()

            scope.launch {
                delay(FORGET_AFTER)
                remove(files)
            }
        }

        result
    }

    /** the lists only start shrinking after their next update, which can take a while if the screen is busy.
     * One frame for that update and one for the start of the animation */
    private suspend fun awaitShrinkStart() = withTimeoutOrNull(500.milliseconds) {
        withContext(AndroidUiDispatcher.Main) {
            repeat(2) { withFrameNanos { } }
        }
    }
}

/** 1 normally, goes to 0 while [item] is being deleted */
@Composable
fun animateLeavingScale(item: MediaStoreData?): State<Float> {
    val isLeaving by remember(item?.absolutePath) {
        derivedStateOf { item != null && item in LeavingMedia }
    }

    return animateFloatAsState(
        targetValue = if (isLeaving) 0f else 1f,
        animationSpec = tween(
            durationMillis = LeavingMedia.SHRINK_DURATION,
            easing = FastOutSlowInEasing
        )
    )
}
