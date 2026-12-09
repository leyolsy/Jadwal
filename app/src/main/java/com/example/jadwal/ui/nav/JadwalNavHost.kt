package com.example.jadwal.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jadwal.deeplink.Inbound
import com.example.jadwal.ui.setup.ProfileImportDialog
import com.example.jadwal.ui.setup.TimetableFileImportSheet
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.rememberAppFeedback
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.ui.edit.EditTimetableRoute
import com.example.jadwal.ui.home.HomeRoute
import com.example.jadwal.ui.library.SavedTimetablesRoute
import com.example.jadwal.ui.misc.MiscRoute
import com.example.jadwal.ui.misc.ThemeBottomSheet
import com.example.jadwal.ui.setup.SetupRoute
import com.example.jadwal.ui.theme.jadwalColors
import com.example.jadwal.ui.timings.PeriodTimingsRoute

/**
 * The full six-destination graph. Home is the hub: Edit, Misc, Timings and
 * Library push on top, and Edit reports `edit_saved` to the waiting Home entry.
 */
@Composable
fun JadwalNavHost(
    container: AppContainer,
    startOnHome: Boolean,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val colors = MaterialTheme.jadwalColors
    var showTheme by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.surface,
        contentWindowInsets = WindowInsets(0),
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = if (startOnHome) Routes.HOME else Routes.SETUP,
            ) {
                composable(Routes.HOME) { entry ->
                    val editSaved =
                        entry.savedStateHandle.get<Boolean>(NavResults.EDIT_SAVED) == true
                    LaunchedEffect(editSaved) {
                        if (editSaved) {
                            entry.savedStateHandle.remove<Boolean>(NavResults.EDIT_SAVED)
                        }
                    }
                    SafeDrawingBox {
                        HomeRoute(
                            container = container,
                            onOpenSetup = {
                                navController.navigate(Routes.SETUP) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                }
                            },
                            onOpenEdit = {
                                navController.navigate(Routes.EDIT) { launchSingleTop = true }
                            },
                            onOpenMisc = {
                                navController.navigate(Routes.MISC) { launchSingleTop = true }
                            },
                            onOpenTheme = { showTheme = true },
                            editSaved = editSaved,
                        )
                    }
                }
                composable(Routes.SETUP) {
                    SetupRoute(
                        container = container,
                        onOpenHome = {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.SETUP) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(Routes.EDIT) {
                    SafeDrawingBox {
                        EditTimetableRoute(
                            container = container,
                            onBack = { navController.popBackStack() },
                            onSaved = {
                                navController.previousBackStackEntry
                                    ?.savedStateHandle
                                    ?.set(NavResults.EDIT_SAVED, true)
                                navController.popBackStack()
                            },
                        )
                    }
                }
                composable(Routes.MISC) {
                    SafeDrawingBox {
                        MiscRoute(
                            container = container,
                            onBack = { navController.popBackStack() },
                            onOpenLibrary = {
                                navController.navigate(Routes.LIBRARY) { launchSingleTop = true }
                            },
                            onOpenTimings = {
                                navController.navigate(Routes.TIMINGS) { launchSingleTop = true }
                            },
                        )
                    }
                }
                composable(Routes.TIMINGS) {
                    SafeDrawingBox {
                        PeriodTimingsRoute(
                            container = container,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
                composable(Routes.LIBRARY) {
                    SafeDrawingBox {
                        SavedTimetablesRoute(
                            container = container,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }

            val offered by container.deeplinkBus.current.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val feedback = rememberAppFeedback()
            offered?.let { offer ->
                var saving by remember(offer) { mutableStateOf(false) }
                fun save(action: suspend () -> String) {
                    if (saving) return
                    saving = true
                    scope.launch {
                        try {
                            val message = action()
                            container.deeplinkBus.complete(offer)
                            feedback.showSuccess(message)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            feedback.showError("Could not save this import. Please try again.")
                        } finally {
                            saving = false
                        }
                    }
                }
                val dismiss = { if (!saving) container.deeplinkBus.complete(offer) }
                when (val inbound = offer.inbound) {
                    is Inbound.Profile -> ProfileImportDialog(inbound.profile, {
                        save { "Added " + container.profileRepository.import(inbound.profile).name }
                    }, dismiss)
                    is Inbound.Timetable -> {
                        val name = inbound.name ?: "${inbound.timetable.teacher}'s Timetable"
                        TimetableFileImportSheet(inbound.timetable.teacher, inbound.timetable, {
                            save {
                                container.libraryRepository.activate(name, inbound.timetable)
                                if (navController.currentDestination?.route == Routes.SETUP) {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.SETUP) { inclusive = true }
                                    }
                                }
                                "Activated $name"
                            }
                        }, { save { container.libraryRepository.saveOnly(name, inbound.timetable); "Saved $name" } }, dismiss)
                    }
                }
            }
            AppFeedbackHost(
                feedback,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )

            if (showTheme) {
                ThemeBottomSheet(
                    container = container,
                    onDismiss = { showTheme = false },
                )
            }
        }
    }
}

@Composable
private fun SafeDrawingBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        content()
    }
}
