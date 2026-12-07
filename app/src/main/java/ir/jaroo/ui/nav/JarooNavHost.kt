package ir.jaroo.ui.nav

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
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
import ir.jaroo.ui.tools.FaceClustersScreen
import ir.jaroo.ui.tools.LocationSearchScreen
import ir.jaroo.ui.tools.OcrScreen
import ir.jaroo.ui.tools.PhotoInsightsScreen
import ir.jaroo.ui.tools.StorageMapScreen
import ir.jaroo.ui.tools.ToolsScreen
import ir.jaroo.ui.trash.TrashScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("dashboard", "حافظه", Icons.Filled.Home),
    Tab("models", "مدل‌ها", Icons.Filled.Star),
    Tab("chat", "دستیار", Icons.Filled.Email),
    Tab("search", "جست‌وجو", Icons.Filled.Search),
    Tab("trash", "سبد", Icons.Filled.Delete),
    Tab("settings", "تنظیمات", Icons.Filled.Settings)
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
            currentRoute == "cleanup-guide" ||
            currentRoute == "app-media" || currentRoute == "timeline" || currentRoute == "archive" ||
            currentRoute == "batch-rename" ||
            currentRoute == "tools" || currentRoute == "storage-map" ||
            currentRoute == "photo-insights" || currentRoute == "color-search" ||
            currentRoute == "location-search" || currentRoute == "auto-tags" ||
            currentRoute == "faces" || currentRoute == "ocr")

    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank()) {
            navController.navigate(initialRoute) { launchSingleTop = true }
            onInitialRouteConsumed()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                if (showBar) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        header = { Text("جارو", fontSize = 16.sp, modifier = Modifier.padding(vertical = 12.dp)) }
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                NavHostContent(navController, Modifier.weight(1f))
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (showBar) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            navController.navigate(tab.route) {
                                                popUpTo("dashboard") { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                NavHostContent(navController, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun NavHostContent(navController: NavHostController, modifier: Modifier = Modifier) {
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = modifier,
            enterTransition = {
                fadeIn(tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(220))
            },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) }
        ) {
            composable("dashboard") {
                DashboardScreen(
                    onNavigateToCategory = { tag -> navController.navigate("category/$tag") },
                    onNavigateToFiles = { navController.navigate("files") },
                    onNavigateToAppStorage = { navController.navigate("appstorage") },
                    onNavigateToCleanup = { navController.navigate("cleanup-guide") },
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
            composable("cleanup-guide") {
                ir.jaroo.ui.cleanup.CleanupGuideScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCategory = { tag -> navController.navigate("category/$tag") }
                )
            }
            composable("app-media") {
                ir.jaroo.ui.appmedia.AppMediaScreen(onBack = { navController.popBackStack() })
            }
            composable("timeline") {
                ir.jaroo.ui.timeline.TimelineScreen(onBack = { navController.popBackStack() })
            }
            composable("archive") {
                ir.jaroo.ui.archive.ArchiveScreen(onBack = { navController.popBackStack() })
            }
            composable("batch-rename") {
                ir.jaroo.ui.batchrename.BatchRenameScreen(onBack = { navController.popBackStack() })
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
                    onOpenAppMedia = { navController.navigate("app-media") },
                    onOpenTimeline = { navController.navigate("timeline") },
                    onOpenArchive = { navController.navigate("archive") },
                    onOpenBatchRename = { navController.navigate("batch-rename") }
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
        }
    }
