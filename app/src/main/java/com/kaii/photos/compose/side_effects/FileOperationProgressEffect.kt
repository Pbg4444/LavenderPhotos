package com.kaii.photos.compose.side_effects

import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import com.kaii.photos.PhotosApplication
import com.kaii.photos.R
import com.kaii.photos.domain.Result
import com.kaii.photos.domain.files.FileOperationAction
import com.kaii.photos.domain.files.FileOperationProgress
import com.kaii.photos.domain.files.FileOperationUIEvent
import com.kaii.photos.helpers.LeavingMedia
import com.kaii.photos.permissions.files.DynamicActivityResultLauncher
import com.kaii.photos.permissions.files.hasAllFilesAccess
import com.kaii.photos.presentation.effects.rememberFileOperationProgressState
import io.github.kaii_lb.lavender.snackbars.LavenderSnackbarController
import io.github.kaii_lb.lavender.snackbars.LavenderSnackbarEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun FileOperationProgressEffect(
    operationFlow: Flow<FileOperationProgress<Unit>>,
    dynamicActivityResultLauncher: DynamicActivityResultLauncher,
    runAction: (action: FileOperationAction) -> Unit
) {
    val resources = LocalResources.current
    val state = rememberFileOperationProgressState()

    LaunchedEffect(operationFlow, state) {
        state.observe(operationFlow)
    }

    LaunchedEffect(state.events) {
        state.events.collect { event ->
            when (event) {
                is FileOperationUIEvent.ShowProgressSnackbar -> {
                    LavenderSnackbarController.pushEvent(
                        event = LavenderSnackbarEvent.ProgressEvent(
                            message = event.message,
                            icon = event.icon,
                            body = event.body,
                            percentage = event.progress
                        )
                    )
                }

                is FileOperationUIEvent.ShowFailureSnackbar -> {
                    LavenderSnackbarController.pushEvent(
                        event = LavenderSnackbarEvent.MessageEvent(
                            message = resources.getString(R.string.media_snackbar_operation_failed),
                            icon = R.drawable.error_2,
                            duration = SnackbarDuration.Short
                        )
                    )
                }

                is FileOperationUIEvent.LaunchDynamicResultIntent -> {
                    // android would only ask for what's allowed already
                    if (event is FileOperationUIEvent.LaunchDynamicResultIntent.IntentWithFollowUpAction && hasAllFilesAccess()) {
                        runAction(event.followUpAction)
                        return@collect
                    }

                    dynamicActivityResultLauncher.launch(
                        intentSender = event.intentSender,
                        action = event.action
                    )

                    val launcherResult = dynamicActivityResultLauncher.result.first { launcherResult ->
                        val successCase = launcherResult is Result.Success && launcherResult.data::class == event.action::class
                        val errorCase = launcherResult is Result.Error && launcherResult.error.action::class == event.action::class

                        successCase || errorCase
                    }

                    if (launcherResult is Result.Error) {
                        state.resetAction()
                        LavenderSnackbarController.pushEvent(
                            event = LavenderSnackbarEvent.MessageEvent(
                                message = resources.getString(R.string.media_snackbar_operation_failed),
                                icon = R.drawable.error_2,
                                duration = SnackbarDuration.Short
                            )
                        )
                    } else if (launcherResult is Result.Success) {
                        when (event) {
                            is FileOperationUIEvent.LaunchDynamicResultIntent.IntentOnly -> {
                                state.markSucceeded()
                                shrinkOutDeleted(event.action)
                            }

                            is FileOperationUIEvent.LaunchDynamicResultIntent.IntentWithFollowUpAction -> {
                                runAction(event.followUpAction)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** android already deleted the files after asking the user */
private fun shrinkOutDeleted(action: FileOperationAction) {
    val (files, fromLibrary) = when (action) {
        is FileOperationAction.Trash -> action.files to action.isTrashed
        is FileOperationAction.Delete -> action.files to true
        else -> return
    }

    val appModule = PhotosApplication.appModule

    appModule.scope.launch {
        LeavingMedia.shrinkOut(
            files = files,
            scope = appModule.scope,
            shrinkFirst = false,
            dropFromLists = { if (fromLibrary) appModule.db.mediaDao().deleteFiles(files) },
            operation = { Result.Success(Unit) }
        )
    }
}
