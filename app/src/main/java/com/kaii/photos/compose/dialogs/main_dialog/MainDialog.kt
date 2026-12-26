package com.kaii.photos.compose.dialogs.main_dialog

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.kaii.photos.LocalNavController
import com.kaii.photos.PhotosApplication
import com.kaii.photos.R
import com.kaii.photos.compose.widgets.ExpressiveDialogRow
import com.kaii.photos.compose.widgets.MainDialogUserInfo
import com.kaii.photos.compose.widgets.OverlayBottomSheet
import com.kaii.photos.compose.widgets.PreferencesSeparatorText
import com.kaii.photos.compose.widgets.rememberDeviceOrientation
import com.kaii.photos.datastore.ImmichBasicInfo
import com.kaii.photos.file_management.sync.ProgressManager
import com.kaii.photos.helpers.RowPosition
import com.kaii.photos.helpers.Screens
import com.kaii.photos.helpers.TextStylingConstants
import com.kaii.photos.permissions.StartupManager
import com.kaii.photos.permissions.auth.rememberSecureFolderAuthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** @param dialogNavController navigates between the pages inside the dialog
 * @param navController navigates to screens outside of it, call [dismiss] first so it doesn't stay open underneath
 * @param dismiss hides and closes the dialog */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainDialog(
    sheetState: SheetState,
    dialogNavController: NavHostController,
    startupManager: StartupManager,
    coroutineScope: CoroutineScope,
    extraSecureFolderEntry: () -> Boolean,
    immichInfo: () -> ImmichBasicInfo,
    modifier: Modifier = Modifier,
    progressManager: ProgressManager = PhotosApplication.appModule.cloudProgressManager,
    navController: NavController = LocalNavController.current,
    dismiss: suspend () -> Unit
) {
    // remove (weird) drag handle ripple
    CompositionLocalProvider(
        LocalRippleConfiguration provides null
    ) {
        val isLandscape by rememberDeviceOrientation()

        OverlayBottomSheet(
            sheetState = sheetState,
            tonalElevation = 0.dp, // would tint the pages
            shape = RoundedCornerShape(24.dp, 24.dp, 0.dp, 0.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            onDismissRequest = {
                coroutineScope.launch {
                    dismiss()
                }
            },
            contentWindowInsets = {
                if (!isLandscape) WindowInsets.systemBars
                else WindowInsets()
            },
            modifier = modifier
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // reset ripple for normal buttons
            CompositionLocalProvider(
                LocalRippleConfiguration provides RippleConfiguration()
            ) {
                // the pages use the background color, make them match the sheet
                val colorScheme = MaterialTheme.colorScheme
                MaterialTheme(
                    colorScheme = colorScheme.copy(
                        background = colorScheme.surfaceContainerLow,
                        surface = colorScheme.surfaceContainerLow
                    )
                ) {
                    CompositionLocalProvider(
                        LocalNavController provides dialogNavController
                    ) {
                        NavHost(
                            navController = dialogNavController,
                            startDestination = Screens.Settings.Menu,
                            enterTransition = {
                                slideInHorizontally { width -> width } + fadeIn()
                            },
                            exitTransition = {
                                slideOutHorizontally { width -> -width } + fadeOut()
                            },
                            popExitTransition = {
                                slideOutHorizontally { width -> width } + fadeOut()
                            },
                            popEnterTransition = {
                                slideInHorizontally { width -> -width } + fadeIn()
                            }
                        ) {
                            page<Screens.Settings.Menu>(navController = dialogNavController) {
                                Menu(
                                    coroutineScope = coroutineScope,
                                    extraSecureFolderEntry = extraSecureFolderEntry,
                                    immichInfo = immichInfo,
                                    progressManager = progressManager,
                                    navController = navController,
                                    dialogNavController = dialogNavController,
                                    dismiss = dismiss
                                )
                            }

                            settingsPages(
                                navController = dialogNavController,
                                startupManager = startupManager
                            )

                            immichPages(navController = dialogNavController)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Menu(
    coroutineScope: CoroutineScope,
    extraSecureFolderEntry: () -> Boolean,
    immichInfo: () -> ImmichBasicInfo,
    progressManager: ProgressManager,
    navController: NavController,
    dialogNavController: NavController,
    dismiss: suspend () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .padding(start = 24.dp, end = 24.dp)
            .clip(RoundedCornerShape(size = 32.dp)),
        verticalArrangement = Arrangement.spacedBy(
            space = 4.dp,
            alignment = Alignment.Top
        ),
        horizontalAlignment = Alignment.Start
    ) {
        item {
            if (immichInfo().username.isNotBlank()) {
                MainDialogUserInfo(immichInfo = immichInfo)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(space = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.lavender_no_padding),
                        contentDescription = stringResource(id = R.string.app_name_full),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(color = MaterialTheme.colorScheme.primary)
                            .padding(all = 12.dp)
                    )

                    Text(
                        text = stringResource(id = R.string.app_name_full),
                        fontSize = TextStylingConstants.LARGE_TEXT_SIZE.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                    )
                }
            }
        }

        if (extraSecureFolderEntry()) {
            item {
                PreferencesSeparatorText(
                    text = stringResource(id = R.string.management)
                )
            }
        }

        if (extraSecureFolderEntry()) {
            item {
                val authManager = rememberSecureFolderAuthManager(
                    coroutineScope = coroutineScope,
                    navController = navController,
                    extraAction = dismiss
                )

                ExpressiveDialogRow(
                    title = stringResource(id = R.string.secure_folder),
                    icon = painterResource(id = R.drawable.secure_folder),
                    position = RowPosition.Single,
                    onClick = {
                        authManager.authenticate()
                    }
                )
            }
        }

        settingsColumnItems(
            progressManager = progressManager,
            navController = dialogNavController,
            coroutineScope = coroutineScope,
            dismiss = dismiss
        )
    }
}
