package com.zimba.app

import android.util.Log
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.zimba.app.ui.AboutScreen
import com.zimba.app.ui.GamesScreen
import com.zimba.app.ui.SettingsScreen
import com.zimba.app.ui.TouchControlScreen
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.lab.GameLabContent
import com.zimba.shizuku.ShizukuHelper

const val ROUTE_GAMES = "games"
const val ROUTE_TOUCH = "touch"
const val ROUTE_LAB = "lab"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_ABOUT = "about"

private data class ZimbaNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun ZimbaMainShell(
    onOpenActivationGuide: () -> Unit
) {
    val errorReporter = LocalZimbaErrorReporter.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val privilegeState by ShizukuHelper.state.collectAsState()
    val strings = LocaleManager.rememberStrings()

    LaunchedEffect(Unit) {
        runCatching {
            Log.d("Zimba", "ZimbaMainShell entered (route=$currentRoute)")
        }.onFailure { t ->
            errorReporter("ZimbaMainShell.LaunchedEffect", t)
        }
    }

    val navItems = listOf(
        ZimbaNavItem(
            route = ROUTE_GAMES,
            label = strings.navGames,
            selectedIcon = Icons.Filled.SportsEsports,
            unselectedIcon = Icons.Outlined.SportsEsports,
            testTag = "nav_games"
        ),
        ZimbaNavItem(
            route = ROUTE_TOUCH,
            label = strings.navTouch,
            selectedIcon = Icons.Filled.TouchApp,
            unselectedIcon = Icons.Outlined.TouchApp,
            testTag = "nav_touch"
        ),
        ZimbaNavItem(
            route = ROUTE_LAB,
            label = strings.navLab,
            selectedIcon = Icons.Filled.Science,
            unselectedIcon = Icons.Outlined.Science,
            testTag = "nav_lab"
        ),
        ZimbaNavItem(
            route = ROUTE_SETTINGS,
            label = strings.navSettings,
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_settings"
        ),
        ZimbaNavItem(
            route = ROUTE_ABOUT,
            label = strings.navAbout,
            selectedIcon = Icons.Filled.Info,
            unselectedIcon = Icons.Outlined.Info,
            testTag = "nav_about"
        )
    )

    Scaffold(
        containerColor = ZimbaCharcoal,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0E140E),
                windowInsets = WindowInsets.navigationBars
            ) {
                navItems.forEach { item ->
                    val selected = currentRoute == item.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (currentRoute != item.route) {
                                try {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                } catch (t: Throwable) {
                                    errorReporter("ZimbaMainShell.navigate(${item.route})", t)
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label
                            )
                        },
                        label = {
                            Text(
                                text = item.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = ZimbaNeonGreen,
                            indicatorColor = ZimbaForestGreen,
                            unselectedIconColor = ZimbaLightGreen.copy(alpha = 0.65f),
                            unselectedTextColor = ZimbaLightGreen.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.testTag(item.testTag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_GAMES,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
            ) {
                composable(ROUTE_GAMES) {
                    GamesScreen(
                        privilegeState = privilegeState,
                        onOpenActivationGuide = onOpenActivationGuide
                    )
                }
                composable(ROUTE_TOUCH) {
                    TouchControlScreen()
                }
                composable(ROUTE_LAB) {
                    GameLabContent(isFullscreen = false)
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        privilegeState = privilegeState,
                        onOpenActivationGuide = onOpenActivationGuide
                    )
                }
                composable(ROUTE_ABOUT) {
                    AboutScreen()
                }
            }
        }
    }
}
