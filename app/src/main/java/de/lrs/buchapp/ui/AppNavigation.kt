package de.lrs.buchapp.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.lrs.buchapp.ui.achievements.AchievementsScreen
import de.lrs.buchapp.ui.library.LibraryScreen
import de.lrs.buchapp.ui.reader.ReaderScreen
import de.lrs.buchapp.ui.stats.StatsScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("bibliothek", "Bibliothek", Icons.AutoMirrored.Filled.MenuBook),
    Tab("statistik", "Statistik", Icons.Filled.Insights),
    Tab("erfolge", "Erfolge", Icons.Filled.EmojiEvents),
)

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val appVm: AppViewModel = viewModel()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "bibliothek",
            modifier = if (showBar) Modifier.padding(bottom = padding.calculateBottomPadding()) else Modifier,
        ) {
            composable("bibliothek") {
                LibraryScreen(vm = appVm, onOpenBook = { nav.navigate("lesen/$it") })
            }
            composable("statistik") { StatsScreen(vm = appVm) }
            composable("erfolge") { AchievementsScreen(vm = appVm) }
            composable(
                "lesen/{bookId}",
                arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
            ) { entry ->
                ReaderScreen(
                    bookId = entry.arguments!!.getLong("bookId"),
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
