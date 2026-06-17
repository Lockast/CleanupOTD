package com.jcmouren.cleanuponthisday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jcmouren.cleanuponthisday.data.prefs.AppPreferences
import com.jcmouren.cleanuponthisday.ui.screens.MediaViewerScreen
import com.jcmouren.cleanuponthisday.ui.screens.SettingsScreen
import com.jcmouren.cleanuponthisday.ui.screens.TodayScreen
import com.jcmouren.cleanuponthisday.ui.theme.CleanupTheme
import com.jcmouren.cleanuponthisday.viewmodel.SettingsViewModel
import com.jcmouren.cleanuponthisday.viewmodel.SettingsViewModelFactory
import com.jcmouren.cleanuponthisday.viewmodel.TodayViewModel
import com.jcmouren.cleanuponthisday.viewmodel.TodayViewModelFactory
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object Today : Screen("today", "Today", Icons.Default.PhotoLibrary)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CleanupTheme {
                CleanupNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val prefs = AppPreferences(this)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        lifecycleScope.launch { prefs.setLastOpenDate(today) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupNavHost() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val bottomNavItems = listOf(Screen.Today, Screen.Settings)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isBottomNavVisible = bottomNavItems.any { screen ->
        currentDestination?.hierarchy?.any { it.route == screen.route } == true
    }

    val todayViewModel: TodayViewModel = viewModel(factory = TodayViewModelFactory(context))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModelFactory(context))

    Scaffold(
        bottomBar = {
            if (isBottomNavVisible) {
                NavigationBar {
                    bottomNavItems.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.label) },
                            label = { Text(screen.label) },
                            selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Today.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(Screen.Today.route) {
                TodayScreen(
                    viewModel = todayViewModel,
                    onOpenMedia = { id, isVideo ->
                        navController.navigate("media_viewer/$id?isVideo=$isVideo")
                    }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(viewModel = settingsViewModel)
            }
            composable(
                route = "media_viewer/{mediaId}?isVideo={isVideo}",
                arguments = listOf(
                    navArgument("mediaId") { type = NavType.LongType },
                    navArgument("isVideo") { type = NavType.BoolType; defaultValue = false }
                )
            ) { backStackEntry ->
                val mediaId = backStackEntry.arguments?.getLong("mediaId") ?: return@composable
                val isVideo = backStackEntry.arguments?.getBoolean("isVideo") ?: false
                MediaViewerScreen(
                    mediaId = mediaId,
                    isVideo = isVideo,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
