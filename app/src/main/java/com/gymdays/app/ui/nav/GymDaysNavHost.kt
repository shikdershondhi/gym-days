package com.gymdays.app.ui.nav

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gymdays.app.R
import com.gymdays.app.ui.guide.GuideScreen
import com.gymdays.app.ui.guide.GuideViewModel
import com.gymdays.app.ui.history.ExerciseHistoryScreen
import com.gymdays.app.ui.history.ExerciseHistoryViewModel
import com.gymdays.app.ui.history.HistoryScreen
import com.gymdays.app.ui.history.HistoryViewModel
import com.gymdays.app.ui.importer.ImportPreviewScreen
import com.gymdays.app.ui.importer.ImportViewModel
import com.gymdays.app.ui.importer.ShareViewModel
import com.gymdays.app.ui.library.CustomExerciseScreen
import com.gymdays.app.ui.library.CustomExerciseViewModel
import com.gymdays.app.ui.library.LibraryPickScreen
import com.gymdays.app.ui.library.LibraryPickViewModel
import com.gymdays.app.ui.onboarding.OnboardingScreen
import com.gymdays.app.ui.onboarding.OnboardingViewModel
import com.gymdays.app.ui.profile.ProfileScreen
import com.gymdays.app.ui.profile.ProfileViewModel
import com.gymdays.app.ui.routines.RoutineEditorScreen
import com.gymdays.app.ui.routines.RoutineEditorViewModel
import com.gymdays.app.ui.routines.RoutinesScreen
import com.gymdays.app.ui.routines.RoutinesViewModel
import com.gymdays.app.ui.session.SessionScreen
import com.gymdays.app.ui.session.SessionViewModel
import com.gymdays.app.ui.settings.LicensesScreen
import com.gymdays.app.ui.settings.SettingsScreen
import com.gymdays.app.ui.settings.SettingsViewModel
import com.gymdays.app.ui.settings.UpdateViewModel
import com.gymdays.app.ui.theme.WindowClass
import com.gymdays.app.ui.theme.rememberWindowClass
import com.gymdays.app.ui.today.TodayScreen
import com.gymdays.app.ui.today.TodayViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

object Routes {
    const val TODAY = "today"
    const val ROUTINES = "routines"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val ONBOARDING = "onboarding"
    const val SETTINGS = "settings"
    const val IMPORT = "import?uri={uri}"
    const val LIBRARY_PICK = "library-pick/{dayId}"

    /** The document is URL-encoded into a query argument and never interpreted as a path. */
    fun import(uri: Uri) = "import?uri=${Uri.encode(uri.toString())}"

    fun session(
        dayId: String,
        date: String,
        existingOnly: Boolean = false,
    ) = "session/$dayId/$date?existingOnly=$existingOnly"

    fun guide(exerciseId: String) = "guide/$exerciseId"

    fun routine(id: String) = "routine/$id"

    fun exerciseHistory(id: String) = "exercise-history/$id"
}

private data class Tab(
    val route: String,
    val label: Int,
    val icon: Int,
)

private val tabs =
    listOf(
        Tab(Routes.TODAY, R.string.today, R.drawable.ic_today),
        Tab(Routes.ROUTINES, R.string.routines, R.drawable.ic_routines),
        Tab(Routes.HISTORY, R.string.history, R.drawable.ic_history),
        Tab(Routes.PROFILE, R.string.profile, R.drawable.ic_profile),
        Tab(Routes.SETTINGS, R.string.settings, R.drawable.ic_settings),
    )

@Composable
fun GymDaysNavHost(
    onboarding: OnboardingViewModel,
    incoming: Uri? = null,
    onIncomingHandled: () -> Unit = {},
) {
    val profileReady by onboarding.onboarded.collectAsState(initial = null)
    val onboarded = profileReady ?: return
    val start = rememberSaveable { if (onboarded) Routes.TODAY else Routes.ONBOARDING }
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    LaunchedEffect(onboarded, entry?.destination?.route) {
        if (onboarded && entry?.destination?.route == Routes.ONBOARDING) {
            controller.navigate(Routes.TODAY) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
        }
    }
    // A file opened from outside waits until onboarding is done, then lands on the import preview.
    LaunchedEffect(incoming, onboarded) {
        if (incoming != null && onboarded) {
            controller.navigate(Routes.import(incoming))
            onIncomingHandled()
        }
    }
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.share_chooser_title)
    val shareFailed = stringResource(R.string.share_failed)
    val shareVm: ShareViewModel =
        viewModel(factory = (checkNotNull(LocalActivity.current) as ComponentActivity).defaultViewModelProviderFactory)

    fun share(intent: suspend () -> Intent) {
        scope.launch {
            try {
                context.startActivity(intent())
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: com.gymdays.app.data.io.ExportException) {
                messages.showSnackbar(failure.message ?: shareFailed)
            } catch (_: Exception) {
                messages.showSnackbar(shareFailed)
            }
        }
    }
    val compact = rememberWindowClass() == WindowClass.Compact
    val current = entry?.destination?.route

    fun selectTab(tab: Tab) {
        // Switching tabs always opens the destination in its default state: nothing is saved or restored, and
        // arriving back on Today recreates it (inclusive pop) so its chosen date also resets.
        val resetToday = tab.route == Routes.TODAY && current != Routes.TODAY
        controller.navigate(tab.route) {
            popUpTo(Routes.TODAY) {
                inclusive = resetToday
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        bottomBar = {
            if (onboarded && compact) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = { selectTab(tab) },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                            colors =
                                NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Row(Modifier.padding(padding).consumeWindowInsets(padding)) {
            if (onboarded && !compact) {
                // Scaffold's padding already clears the system bars, so the rail adds no insets of its own.
                NavigationRail(windowInsets = WindowInsets(0)) {
                    Spacer(Modifier.weight(1f))
                    tabs.forEach { tab ->
                        NavigationRailItem(
                            selected = current == tab.route,
                            onClick = { selectTab(tab) },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                            colors =
                                NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            NavHost(controller, startDestination = start, modifier = Modifier.weight(1f).fillMaxHeight()) {
                composable(Routes.ONBOARDING) {
                    val busy by onboarding.busy.collectAsState()
                    val showError by onboarding.showError.collectAsState()
                    OnboardingScreen(busy, showError, onboarding::start)
                }
                composable(Routes.TODAY) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: TodayViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    TodayScreen(
                        vm,
                        { day, date -> controller.navigate(Routes.session(day, date)) },
                        { controller.navigate(Routes.ROUTINES) },
                    )
                }
                composable(
                    "session/{dayId}/{date}?existingOnly={existingOnly}",
                    arguments =
                        listOf(
                            navArgument("existingOnly") {
                                type = NavType.BoolType
                                defaultValue = false
                            },
                        ),
                ) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: SessionViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    SessionScreen(
                        vm,
                        guide = { controller.navigate(Routes.guide(it)) },
                        saved = {
                            controller.popBackStack(Routes.TODAY, false)
                            scope.launch { messages.showSnackbar("Workout saved") }
                        },
                        deleted = {
                            controller.popBackStack()
                            scope.launch { messages.showSnackbar("Workout deleted") }
                        },
                    )
                }
                composable("guide/{exerciseId}") {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: GuideViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    GuideScreen(vm, { controller.navigate(Routes.exerciseHistory(it)) }, { scope.launch { messages.showSnackbar(it) } })
                }
                composable("exercise-history/{exerciseId}") {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: ExerciseHistoryViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    ExerciseHistoryScreen(vm) { day, date -> controller.navigate(Routes.session(day, date, existingOnly = true)) }
                }
                composable(Routes.HISTORY) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: HistoryViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    HistoryScreen(
                        vm,
                        { day, date -> controller.navigate(Routes.session(day, date, existingOnly = true)) },
                        { controller.navigate(Routes.exerciseHistory(it)) },
                    )
                }
                composable(Routes.ROUTINES) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: RoutinesViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    RoutinesScreen(
                        vm,
                        open = { controller.navigate(Routes.routine(it)) },
                        onShare = { id -> share { shareVm.routineChooser(id, shareTitle) } },
                        onImport = { controller.navigate(Routes.import(it)) },
                    )
                }
                composable(
                    Routes.IMPORT,
                    arguments =
                        listOf(
                            navArgument("uri") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                        ),
                ) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: ImportViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    ImportPreviewScreen(
                        vm,
                        onClose = { controller.popBackStack() },
                        onImported = {
                            controller.navigate(Routes.ROUTINES) {
                                popUpTo(Routes.TODAY) { saveState = false }
                                launchSingleTop = true
                            }
                        },
                        onRestored = { controller.navigate(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } } },
                    )
                }
                composable("routine/{id}") {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: RoutineEditorViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    RoutineEditorScreen(vm) { controller.navigate("library-pick/$it") }
                }
                composable(Routes.LIBRARY_PICK) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: LibraryPickViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    LibraryPickScreen(vm, { controller.navigate("custom-exercise/${vm.dayId}") }, { controller.popBackStack() })
                }
                composable("custom-exercise/{dayId}") {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: CustomExerciseViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    CustomExerciseScreen(vm) { controller.popBackStack(Routes.LIBRARY_PICK, inclusive = true) }
                }
                composable(Routes.PROFILE) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: ProfileViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    ProfileScreen(vm)
                }
                composable(Routes.SETTINGS) {
                    val activity = checkNotNull(LocalActivity.current) as ComponentActivity
                    val vm: SettingsViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    val updateVm: UpdateViewModel = viewModel(factory = activity.defaultViewModelProviderFactory)
                    SettingsScreen(vm, updateVm, {
                        controller.navigate("licenses")
                    }, { share { shareVm.backupChooser(shareTitle) } }, { controller.navigate(Routes.import(it)) })
                }
                composable("licenses") { LicensesScreen() }
            }
        }
    }
}
