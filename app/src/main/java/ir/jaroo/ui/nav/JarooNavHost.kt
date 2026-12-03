package ir.jaroo.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.jaroo.ui.apps.AppStorageScreen
import ir.jaroo.ui.category.CategoryScreen
import ir.jaroo.ui.chat.ChatScreen
import ir.jaroo.ui.dashboard.DashboardScreen
import ir.jaroo.ui.files.FilesScreen
import ir.jaroo.ui.guide.GuideScreen
import ir.jaroo.ui.lab.LabScreen
import ir.jaroo.ui.models.ModelsScreen
import ir.jaroo.ui.search.IndexBrowserScreen
import ir.jaroo.ui.search.SearchScreen
import ir.jaroo.ui.settings.SettingsScreen
import ir.jaroo.ui.tools.AutoTagScreen
import ir.jaroo.ui.tools.ColorSearchScreen
import ir.jaroo.ui.tools.DocumentsScreen
import ir.jaroo.ui.tools.FaceClustersScreen
import ir.jaroo.ui.tools.LocationSearchScreen
import ir.jaroo.ui.tools.OcrScreen
import ir.jaroo.ui.tools.PhotoInsightsScreen
import ir.jaroo.ui.tools.StorageMapScreen
import ir.jaroo.ui.tools.ToolsScreen
import ir.jaroo.ui.trash.TrashScreen

private data class Tab(val route: String, val label: String, val emoji: String)

private val tabs = listOf(
    Tab("dashboard", "حافظه", "💾"),
    Tab("models", "مدل‌ها", "🧠"),
    Tab("chat", "دستیار", "💬"),
    Tab("search", "جست‌وجو", "🔎"),
    Tab("trash", "سبد", "🗑"),
    Tab("settings", "تنظیمات", "⚙")
)

@Composable
fun JarooNavHost(
    initialRoute: String? = null,
    onInitialRouteConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = currentRoute == null ||
        !(currentRoute.startsWith("category") || currentRoute == "files" ||
            currentRoute == "guide" || currentRoute == "appstorage" ||
            currentRoute == "tools" || currentRoute == "storage-map" ||
            currentRoute == "photo-insights" || currentRoute == "color-search" ||
            currentRoute == "location-search" || currentRoute == "auto-tags" ||
            currentRoute == "faces" || currentRoute == "ocr" || currentRoute == "documents")

    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank()) {
            navController.navigate(initialRoute) { launchSingleTop = true }
            onInitialRouteConsumed()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 12.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        if (!selected) {
                                            navController.navigate(tab.route) {
                                                popUpTo("dashboard") { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(tab.emoji, fontSize = 17.sp)
                                Text(
                                    tab.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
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
                DashboardScreen(
                    onNavigateToCategory = { tag -> navController.navigate("category/$tag") },
                    onNavigateToFiles = { navController.navigate("files") },
                    onNavigateToAppStorage = { navController.navigate("appstorage") },
                    onNavigateToTools = { navController.navigate("tools") }
                )
            }
            composable("files") {
                FilesScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "category/{tag}",
                arguments = listOf(navArgument("tag") { type = NavType.StringType })
            ) { entry ->
                val tag = entry.arguments?.getString("tag") ?: ""
                CategoryScreen(tag = tag, onBack = { navController.popBackStack() })
            }
            composable("trash") { TrashScreen() }
            composable("chat") { ChatScreen(onOpenLab = { navController.navigate("lab") }) }
            composable("lab") { LabScreen(onBack = { navController.popBackStack() }) }
            composable("models") { ModelsScreen() }
            composable("search") {
                SearchScreen(
                    onNavigateToModels = { navController.navigate("models") },
                    onOpenIndex = { navController.navigate("index") }
                )
            }
            composable("index") {
                IndexBrowserScreen(onBack = { navController.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(onOpenGuide = { navController.navigate("guide") })
            }
            composable("guide") {
                GuideScreen(onBack = { navController.popBackStack() })
            }
            composable("appstorage") {
                AppStorageScreen(onBack = { navController.popBackStack() })
            }
            composable("tools") {
                ToolsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenStorageMap = { navController.navigate("storage-map") },
                    onOpenPhotoInsights = { navController.navigate("photo-insights") },
                    onOpenColorSearch = { navController.navigate("color-search") },
                    onOpenLocationSearch = { navController.navigate("location-search") },
                    onOpenAutoTags = { navController.navigate("auto-tags") },
                    onOpenFaces = { navController.navigate("faces") },
                    onOpenOcr = { navController.navigate("ocr") },
                    onOpenDocuments = { navController.navigate("documents") }
                )
            }
            composable("storage-map") {
                StorageMapScreen(onBack = { navController.popBackStack() })
            }
            composable("photo-insights") {
                PhotoInsightsScreen(onBack = { navController.popBackStack() })
            }
            composable("color-search") {
                ColorSearchScreen(onBack = { navController.popBackStack() })
            }
            composable("location-search") {
                LocationSearchScreen(onBack = { navController.popBackStack() })
            }
            composable("auto-tags") {
                AutoTagScreen(onBack = { navController.popBackStack() })
            }
            composable("faces") {
                FaceClustersScreen(onBack = { navController.popBackStack() })
            }
            composable("ocr") {
                OcrScreen(onBack = { navController.popBackStack() })
            }
            composable("documents") {
                DocumentsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
