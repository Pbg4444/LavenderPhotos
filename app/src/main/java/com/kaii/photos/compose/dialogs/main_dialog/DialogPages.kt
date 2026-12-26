package com.kaii.photos.compose.dialogs.main_dialog

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.fastForEach
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import androidx.navigation.toRoute
import com.kaii.photos.compose.immich.ImmichAccountPage
import com.kaii.photos.compose.immich.ImmichLoginPage
import com.kaii.photos.compose.immich.backup_options_page.ImmichBackupOptionsPage
import com.kaii.photos.compose.immich.dashboard.ImmichDashboardPage
import com.kaii.photos.compose.pages.AboutPage
import com.kaii.photos.compose.pages.ScreenLock
import com.kaii.photos.compose.settings.BehaviourSettingsPage
import com.kaii.photos.compose.settings.DataAndBackupPage
import com.kaii.photos.compose.settings.DebuggingSettingsPage
import com.kaii.photos.compose.settings.ExtendedLicensePage
import com.kaii.photos.compose.settings.GeneralSettingsPage
import com.kaii.photos.compose.settings.LicensePage
import com.kaii.photos.compose.settings.LookAndFeelSettingsPage
import com.kaii.photos.compose.settings.MemoryAndStorageSettingsPage
import com.kaii.photos.compose.settings.PrivacyAndSecurityPage
import com.kaii.photos.compose.settings.ThemePage
import com.kaii.photos.compose.settings.UpdatesPage
import com.kaii.photos.di.sharedViewModel
import com.kaii.photos.helpers.NullableByteArrayNavType
import com.kaii.photos.helpers.Screens
import com.kaii.photos.models.ImmichInfoViewModel
import com.kaii.photos.models.behaviour.BehaviourViewModel
import com.kaii.photos.models.behaviour.BehaviourViewModelFactory
import com.kaii.photos.models.contributors.ContributorViewModel
import com.kaii.photos.models.contributors.ContributorViewModelFactory
import com.kaii.photos.models.data_and_backup.DataAndBackupViewModel
import com.kaii.photos.models.data_and_backup.DataAndBackupViewModelFactory
import com.kaii.photos.models.theme.ThemeViewModel
import com.kaii.photos.models.theme.ThemeViewModelFactory
import com.kaii.photos.permissions.StartupManager
import com.kaii.photos.screens.rememberImmichBackupOptionsState
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/** A page inside the dialog. It ignores touches while it's animating out,
 * so double tapping its back button doesn't also close the page before it. */
inline fun <reified T : Any> NavGraphBuilder.page(
    navController: NavController,
    typeMap: Map<KType, @JvmSuppressWildcards NavType<*>> = emptyMap(),
    crossinline content: @Composable (entry: NavBackStackEntry) -> Unit
) {
    composable<T>(typeMap = typeMap) { entry ->
        Box(
            modifier = Modifier
                .pointerInput(entry) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (navController.currentBackStackEntry != entry) {
                                event.changes.fastForEach { it.consume() }
                            }
                        }
                    }
                }
        ) {
            content(entry)
        }
    }
}

fun NavGraphBuilder.settingsPages(
    navController: NavController,
    startupManager: StartupManager
) {
    page<Screens.Settings.MainPage.General>(navController) {
        GeneralSettingsPage()
    }

    page<Screens.Settings.MainPage.PrivacyAndSecurity>(navController) {
        PrivacyAndSecurityPage(startupManager = startupManager)
    }

    page<Screens.Settings.MainPage.PrivacyAndSecurity.ScreenLock>(
        navController = navController,
        typeMap = mapOf(
            typeOf<ByteArray?>() to NullableByteArrayNavType()
        )
    ) {
        val screen = it.toRoute<Screens.Settings.MainPage.PrivacyAndSecurity.ScreenLock>()

        ScreenLock(
            action = screen.action,
            containerColor = MaterialTheme.colorScheme.background,
            password = screen.password,
            salt = screen.salt
        )
    }

    page<Screens.Settings.MainPage.LookAndFeel>(navController) {
        LookAndFeelSettingsPage()
    }

    page<Screens.Settings.MainPage.LookAndFeel.ColorAndStyle>(navController) {
        val viewModel = viewModel<ThemeViewModel>(
            factory = ThemeViewModelFactory()
        )

        ThemePage(viewModel = viewModel)
    }

    page<Screens.Settings.MainPage.Behaviour>(navController) {
        val viewModel = viewModel<BehaviourViewModel>(
            factory = BehaviourViewModelFactory()
        )

        BehaviourSettingsPage(viewModel)
    }

    page<Screens.Settings.MainPage.MemoryAndStorage>(navController) {
        MemoryAndStorageSettingsPage()
    }

    page<Screens.Settings.MainPage.Debugging>(navController) {
        DebuggingSettingsPage()
    }

    page<Screens.Settings.Misc.DataAndBackup>(navController) {
        val viewModel = viewModel<DataAndBackupViewModel>(
            factory = DataAndBackupViewModelFactory(LocalContext.current)
        )

        DataAndBackupPage(viewModel)
    }

    page<Screens.Settings.Misc.UpdatePage>(navController) {
        UpdatesPage(viewModel = hiltViewModel())
    }

    page<Screens.Settings.Misc.LicensesPage>(navController) {
        LicensePage()
    }

    page<Screens.Settings.Misc.ExtendedLicensePage>(navController) {
        ExtendedLicensePage()
    }

    page<Screens.Settings.Misc.AboutPage>(navController) {
        val viewModel = viewModel<ContributorViewModel>(
            factory = ContributorViewModelFactory(LocalContext.current)
        )

        val contributors by viewModel.contributors.collectAsStateWithLifecycle()

        AboutPage(
            contributors = contributors,
            appVersion = viewModel.appVersion,
            navController = navController
        )
    }
}

fun NavGraphBuilder.immichPages(
    navController: NavController
) {
    navigation<Screens.Immich>(
        startDestination = Screens.Immich.Dashboard
    ) {
        page<Screens.Immich.Dashboard>(navController) {
            val viewModel = it.sharedViewModel<ImmichInfoViewModel>(
                screenScope = Screens.Immich
            )

            ImmichDashboardPage(viewModel = viewModel)
        }

        page<Screens.Immich.Account>(navController) {
            val viewModel = it.sharedViewModel<ImmichInfoViewModel>(
                screenScope = Screens.Immich
            )

            ImmichAccountPage(viewModel = viewModel)
        }

        page<Screens.Immich.Login>(navController) {
            val viewModel = it.sharedViewModel<ImmichInfoViewModel>(
                screenScope = Screens.Immich
            )

            ImmichLoginPage(viewModel = viewModel)
        }

        page<Screens.Immich.BackupOptions>(navController) {
            ImmichBackupOptionsPage(
                state = rememberImmichBackupOptionsState(),
                navController = navController
            )
        }
    }
}
