package ir.jaroo.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.jaroo.ui.dashboard.DashboardScreen
import ir.jaroo.ui.category.CategoryScreen
import ir.jaroo.ui.trash.TrashScreen
import ir.jaroo.ui.chat.ChatScreen
import ir.jaroo.ui.settings.SettingsScreen

@Composable
fun JarooNavHost() {
    val navController = rememberNavController()
    NavHost(navController, startDestination = "dashboard") {
        composable("dashboard") {
            DashboardScreen(onNavigateToCategory = { tag ->
                navController.navigate("category/$tag")
            })
        }
        composable(
            route = "category/{tag}",
            arguments = listOf(navArgument("tag") { type = NavType.StringType })
        ) { backStackEntry ->
            val tag = backStackEntry.arguments?.getString("tag") ?: ""
            CategoryScreen(tag = tag)
        }
        composable("trash") {
            TrashScreen()
        }
        composable("chat") {
            ChatScreen()
        }
        composable("settings") {
            SettingsScreen()
        }
    }
}