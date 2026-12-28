package com.kaii.photos.compose.dialogs.user_action

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kaii.photos.R
import com.kaii.photos.compose.dialogs.LavenderDialogBase
import com.kaii.photos.compose.pages.FullWidthDialogButton
import com.kaii.photos.helpers.RowPosition
import com.kaii.photos.helpers.filename
import com.kaii.photos.helpers.isValidFolderName
import com.kaii.photos.helpers.parent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class FolderItem(
    val name: String,
    val path: String
)

private data class FolderListing(
    val path: String?,
    val folders: List<FolderItem>
)

/** lets the user choose a folder without android's own picker, which always asks for permission.
 * needs all files access to see the folders
 *
 * @param onPick called with the absolute path of the folder, which doesn't end with a "/" */
@Composable
fun FolderPickerDialog(
    onPick: (path: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val volumes = remember { getStorageVolumes(context) }

    // null shows the list of volumes, there's no need for it if there's just one
    var currentPath by rememberSaveable { mutableStateOf(volumes.singleOrNull()?.path) }
    val currentVolume = volumes.find { it.path == currentPath }

    val canGoUp = currentPath != null && (currentVolume == null || volumes.size > 1)
    val goUp = {
        currentPath = if (currentVolume != null) null else currentPath?.parent()
    }

    val listing by produceState<FolderListing?>(initialValue = null, currentPath) {
        val path = currentPath

        value = FolderListing(
            path = path,
            folders = if (path == null) volumes else withContext(Dispatchers.IO) { getSubFolders(path) }
        )
    }

    var showNewFolderDialog by rememberSaveable { mutableStateOf(false) }
    if (showNewFolderDialog) {
        TextEntryDialog(
            title = stringResource(id = R.string.folder_picker_new),
            placeholder = stringResource(id = R.string.folder_picker_new_name),
            errorMessage = stringResource(id = R.string.folder_picker_new_error),
            onValueChange = { it.isValidFolderName() },
            onConfirm = { name ->
                val folder = File(currentPath, name)
                val exists = folder.isDirectory || folder.mkdir()

                if (exists) currentPath = folder.absolutePath
                exists
            },
            onDismiss = {
                showNewFolderDialog = false
            }
        )
    }

    LavenderDialogBase(
        onDismiss = onDismiss
    ) {
        BackHandler(enabled = canGoUp) { goUp() }

        Row(
            modifier = Modifier
                .fillMaxWidth(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canGoUp) {
                IconButton(
                    onClick = goUp
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.back_arrow),
                        contentDescription = stringResource(id = R.string.return_to_previous_page),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Text(
                text = currentVolume?.name
                    ?: currentPath?.filename()
                    ?: stringResource(id = R.string.settings_storage),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (canGoUp) 4.dp else 16.dp, end = 4.dp)
            )

            IconButton(
                onClick = onDismiss
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.close),
                    contentDescription = "Close this dialog",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // same height for every folder, so the buttons stay in place
        Box(
            modifier = Modifier
                .fillMaxWidth(1f)
                .height(320.dp),
            contentAlignment = Alignment.Center
        ) {
            val folders = listing?.folders

            LazyColumn(
                state = remember(listing?.path) { LazyListState() },
                modifier = Modifier.matchParentSize()
            ) {
                items(
                    items = folders.orEmpty(),
                    key = { it.path }
                ) { folder ->
                    FolderRow(
                        name = folder.name,
                        icon = if (listing?.path == null) R.drawable.storage else R.drawable.folder
                    ) {
                        currentPath = folder.path
                    }
                }
            }

            if (folders?.isEmpty() == true) {
                Text(
                    text = stringResource(id = R.string.folder_picker_empty),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        FullWidthDialogButton(
            text = stringResource(id = R.string.folder_picker_new),
            color = MaterialTheme.colorScheme.secondaryContainer,
            textColor = MaterialTheme.colorScheme.onSecondaryContainer,
            position = RowPosition.Top,
            enabled = currentPath != null
        ) {
            showNewFolderDialog = true
        }

        FullWidthDialogButton(
            text = stringResource(id = R.string.folder_picker_use),
            color = MaterialTheme.colorScheme.primary,
            textColor = MaterialTheme.colorScheme.onPrimary,
            position = RowPosition.Bottom,
            enabled = currentPath != null && currentVolume == null // a whole volume can't be an album
        ) {
            currentPath?.let(onPick)
            onDismiss()
        }
    }
}

@Composable
private fun FolderRow(
    name: String,
    icon: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )

        Text(
            text = name,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis
        )
    }
}

private fun getStorageVolumes(context: Context): List<FolderItem> =
    context.getSystemService(StorageManager::class.java).storageVolumes
        .filter { it.state == Environment.MEDIA_MOUNTED }
        .mapNotNull { volume ->
            volume.directory?.let { FolderItem(name = volume.getDescription(context), path = it.absolutePath) }
        }

/** without hidden folders, since android doesn't look for media in those */
private fun getSubFolders(path: String): List<FolderItem> =
    File(path).listFiles { file -> file.isDirectory && !file.isHidden }
        .orEmpty()
        .map { FolderItem(name = it.name, path = it.absolutePath) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
