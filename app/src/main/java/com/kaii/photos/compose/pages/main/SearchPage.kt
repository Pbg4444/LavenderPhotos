package com.kaii.photos.compose.pages.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.kaii.photos.R
import com.kaii.photos.compose.ViewProperties
import com.kaii.photos.compose.app_bars.HidingTopBarState
import com.kaii.photos.compose.dialogs.user_action.ConfirmationDialog
import com.kaii.photos.compose.grids.media.PhotoGrid
import com.kaii.photos.compose.widgets.SearchTextField
import com.kaii.photos.database.entities.Tag
import com.kaii.photos.datastore.AlbumType
import com.kaii.photos.helpers.PhotoGridConstants
import com.kaii.photos.helpers.grid_management.SelectionManager
import com.kaii.photos.models.SearchViewModel
import com.kaii.photos.repositories.SearchMode
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchPage(
    viewModel: SearchViewModel,
    selectionManager: SelectionManager,
    isMediaPicker: Boolean,
    isMultiSelectMode: Boolean,
    topBarState: HidingTopBarState,
    contentPadding: PaddingValues,
    onScrolledToTop: () -> Unit
) {
    val gridState = rememberLazyGridState()
    val topPadding = contentPadding.calculateTopPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(top = if (topBarState.enabled) 0.dp else 64.dp)
        ) {
            val items = viewModel.gridMediaFlow.collectAsLazyPagingItems()

            val columnSize by viewModel.columnSize.collectAsStateWithLifecycle()
            val openVideosExternally by viewModel.openVideosExternally.collectAsStateWithLifecycle()
            val cacheThumbnails by viewModel.cacheThumbnails.collectAsStateWithLifecycle()
            val thumbnailSize by viewModel.thumbnailSize.collectAsStateWithLifecycle()
            val useRoundedCorners by viewModel.useRoundedCorners.collectAsStateWithLifecycle()
            val vibrateOnClick by viewModel.vibrateOnClick.collectAsStateWithLifecycle()

            PhotoGrid(
                pagingItems = items,
                album = { AlbumType.PlaceHolder },
                selectionManager = selectionManager,
                viewProperties = ViewProperties.SearchNotFound,
                state = gridState,
                isMainPage = true,
                isMediaPicker = isMediaPicker,
                isMultiSelectMode = isMultiSelectMode,
                columnSize = { columnSize },
                openVideosExternally = { openVideosExternally },
                cacheThumbnails = { cacheThumbnails },
                thumbnailSize = { thumbnailSize },
                useRoundedCorners = { useRoundedCorners },
                vibrateOnClick = { vibrateOnClick },
                contentPadding = PaddingValues(top = if (topBarState.enabled) topPadding + 64.dp else 0.dp),
                onScrolledToTop = onScrolledToTop,
                modifier = Modifier
                    .align(Alignment.Center)
            )
        }

        // counter intuitively below the grid since it needs to display *above* it
        val coroutineScope = rememberCoroutineScope()
        val tags by viewModel.tags.collectAsStateWithLifecycle()

        var currentTag by remember { mutableStateOf<Tag?>(null) }
        var showDialog by remember { mutableStateOf(false) }

        if (showDialog) {
            ConfirmationDialog(
                title = stringResource(id = R.string.tags_delete, currentTag?.name ?: ""),
                confirmButtonLabel = stringResource(id = R.string.media_delete),
                action = {
                    viewModel.deleteTag(currentTag!!)
                },
                onDismiss = {
                    showDialog = false
                }
            )
        }

        val selectedTags by viewModel.selectedTags.collectAsStateWithLifecycle()
        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
        val searchMode by viewModel.searchMode.collectAsStateWithLifecycle()
        val searchingForTags by viewModel.searchingForTags.collectAsStateWithLifecycle()

        // follows the top bar, but stops below the status bar so searching is always possible
        val statusBar = WindowInsets.statusBars
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset {
                    val y =
                        if (topBarState.enabled) {
                            (topPadding.toPx() + topBarState.offset)
                                .coerceAtLeast(statusBar.getTop(this) + 8.dp.toPx())
                        } else {
                            0f
                        }

                    IntOffset(x = 0, y = y.roundToInt())
                },
            contentAlignment = Alignment.TopCenter
        ) {
            SearchTextField(
                searchQuery = { searchQuery },
                searchMode = searchMode,
                searchingForTags = { searchingForTags },
                tags = { tags },
                selectedTags = { selectedTags },
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                onQueryChange = { text ->
                    coroutineScope.launch {
                        viewModel.search(query = text)

                        if (searchMode != SearchMode.Tag) {
                            delay(PhotoGridConstants.UPDATE_TIME.milliseconds)
                            gridState.scrollToItem(0)
                        }
                    }
                },
                onSearchModeChange = { mode ->
                    viewModel.setSearchMode(mode)
                },
                onToggleTag = { tag ->
                    viewModel.toggleTagSelected(tag)
                },
                onTagRemove = {
                    currentTag = it
                    showDialog = true
                },
                setSearchingForTags = viewModel::setSearchingForTags,
                onClearTags = viewModel::clearSelectedTags
            )
        }
    }
}