package com.kaii.photos.helpers

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.kaii.photos.R
import com.kaii.photos.compose.dialogs.user_action.FolderPickerDialog
import com.kaii.photos.permissions.files.hasAllFilesAccess
import io.github.kaii_lb.lavender.snackbars.LavenderSnackbarController
import io.github.kaii_lb.lavender.snackbars.LavenderSnackbarEvent
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "com.kaii.photos.helpers.MediaPermissions"

/** notifies user via a snackbar if adding the directory fails */
@Composable
fun createPersistablePermissionLauncher(
    onGranted: (uri: Uri) -> Unit,
    onFailure: () -> Unit
): ManagedActivityResultLauncher<Uri?, Uri?> {
    val context = LocalContext.current

    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        try {
            if (uri != null && uri.path != null) {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )

                Log.d(
                    TAG,
                    "Got persistent permission to access parent and child directory with uri $uri and path ${uri.path}"
                )

                onGranted(uri)
            } else {
                throw Exception("Requested permission has a null URI, cannot proceed.")
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed granting persistable permission")
            Log.e(TAG, e.toString())
            e.printStackTrace()

            onFailure()
        }
    }
}

/** notifies user via a snackbar if adding the directory fails
 *
 * @return opens the picker, which is the app's own one if it's allowed to see every folder, otherwise it's android's */
@Composable
fun createDirectoryPicker(
    onGetDir: (albumPath: String?, basePath: String?) -> Unit
): () -> Unit {
    val coroutineScope = rememberCoroutineScope()
    val resources = LocalResources.current

    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    if (showFolderPicker) {
        FolderPickerDialog(
            onPick = { path ->
                onGetDir(path.toRelativePath(), path.toBasePath().removeSuffix("/") + "/")
            },
            onDismiss = {
                showFolderPicker = false
            }
        )
    }

    val launcher = createPersistablePermissionLauncher(
        onGranted = { uri ->
            uri.path?.let { uriPath ->
                val dir = File(uriPath)

                val basePath = dir.absolutePath.split(":").first().toBasePath() + "/"
                val path = dir.absolutePath.split(":").last()

                Log.d(TAG, "Chosen directory is $uri $uriPath ${dir.absolutePath} $basePath $path")

                onGetDir(path, basePath)
            } ?: run {
                Log.e(TAG, "Path for $uri does not exist, cannot add!")
                onGetDir(null, null)
            }
        },
        onFailure = {
            Log.e(TAG, "Path for album does not exist, cannot add!")
            onGetDir(null, null)

            coroutineScope.launch {
                LavenderSnackbarController.pushEvent(
                    LavenderSnackbarEvent.MessageEvent(
                        message = resources.getString(R.string.albums_add_failed),
                        icon = R.drawable.error_2,
                        duration = SnackbarDuration.Short
                    )
                )
            }
        }
    )

    return {
        if (hasAllFilesAccess()) showFolderPicker = true
        else launcher.launch(null)
    }
}
