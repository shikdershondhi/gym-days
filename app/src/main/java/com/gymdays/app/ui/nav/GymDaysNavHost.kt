package com.gymdays.app.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gymdays.app.R
import com.gymdays.app.ui.onboarding.OnboardingScreen
import com.gymdays.app.ui.onboarding.OnboardingViewModel

object Routes {
    const val TODAY = "today"
    const val ROUTINES = "routines"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val ONBOARDING = "onboarding"
    const val SETTINGS = "settings"
    const val IMPORT = "import"
    const val LIBRARY_PICK = "library-pick/{dayId}"

    fun session(
        dayId: String,
        date: String,
    ) = "session/$dayId/$date"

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
    )

@Composable
fun GymDaysNavHost(onboarding: OnboardingViewModel) {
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
    Scaffold(
        bottomBar = {
            if (onboarded) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = entry?.destination?.route == tab.route,
                            onClick = {
                                controller.navigate(tab.route) {
                                    popUpTo(Routes.TODAY) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(controller, startDestination = start, modifier = Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) {
                val busy by onboarding.busy.collectAsState()
                val showError by onboarding.showError.collectAsState()
                OnboardingScreen(busy, showError, onboarding::start)
            }
            composable(Routes.TODAY) {
                val active by onboarding.active.collectAsState(initial = null)
                LazyColumn(Modifier.padding(16.dp)) {
                    active?.let { routine ->
                        item { Text(routine.routine.name) }
                        items(routine.days, key = { it.day.id }) { day ->
                            Card(Modifier.padding(vertical = 6.dp)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(day.day.name)
                                    day.day.focus?.let { Text(it) }
                                }
                            }
                        }
                    }
                }
            }
            tabs.filter { it.route != Routes.TODAY }.forEach { tab ->
                composable(tab.route) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.placeholder, stringResource(tab.label)))
                    }
                }
            }
        }
    }
}
