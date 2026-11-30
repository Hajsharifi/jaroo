package ir.jaroo.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.jaroo.ui.category.CategoryScreen
import ir.jaroo.ui.chat.ChatScreen
import ir.jaroo.ui.dashboard.DashboardScreen
import ir.jaroo.ui.models.ModelsScreen
import ir.jaroo.ui.settings.SettingsScreen
import ir.jaroo.ui.trash.TrashScreen

private data class Tab(val route: String, val label: String, val emoji: String)

private val tabs = listOf(
    Tab("dashboard", "حافظه", "💾"),
    Tab("models", "مدل‌ها", "🧠"),
    Tab("trash", "سبد", "🗑"),
    Tab("chat", "چت", "💬"),
    Tab("settings", "تنظیمات", "⚙")
)

@Composable
fun JarooNavHost() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = currentRoute == null || !currentRoute.startsWith("category")

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Text(tab.emoji) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(padding)
        ) {
            composable("dashboard") {
                DashboardScreen(onNavigateToCategory = { tag ->
                    navController.navigate("category/$tag")
                })
            }
            composable(
                route = "category/{tag}",
                arguments = listOf(navArgument("tag") { type = NavType.StringType })
            ) { entry ->
                val tag = entry.arguments?.getString("tag") ?: ""
                CategoryScreen(tag = tag, onBack = { navController.popBackStack() })
            }
            composable("trash") { TrashScreen() }
            composable("chat") { ChatScreen() }
            composable("models") { ModelsScreen() }
            composable("settings") { SettingsScreen() }
        }
    }
}