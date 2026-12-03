package com.gymdays.app.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gymdays.app.R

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
fun GymDaysNavHost() {
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = entry?.destination?.route == tab.route,
                        onClick = {
                            controller.navigate(tab.route) {
                                popUpTo(controller.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(controller, startDestination = Routes.TODAY, modifier = Modifier.padding(padding)) {
            tabs.forEach { tab ->
                composable(tab.route) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.placeholder, stringResource(tab.label)))
                    }
                }
            }
        }
    }
}
