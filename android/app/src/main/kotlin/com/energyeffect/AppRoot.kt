package com.energyeffect

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.energyeffect.ui.navigation.Routes
import com.energyeffect.ui.theme.EcoColors
import com.energyeffect.ui.screens.admin.AdminScreen
import com.energyeffect.ui.screens.auth.AuthScreen
import com.energyeffect.ui.screens.help.HelpScreen
import com.energyeffect.ui.screens.menu.MenuScreen
import com.energyeffect.ui.screens.notifications.NotificationsScreen
import com.energyeffect.ui.screens.profile.ProfileScreen
import com.energyeffect.ui.screens.quiz.QuizScreen
import com.energyeffect.ui.screens.quiz.QuizSetupScreen
import com.energyeffect.ui.screens.reference.ReferenceScreen
import com.energyeffect.ui.screens.review.ReviewScreen
import com.energyeffect.ui.screens.search.SearchScreen
import com.energyeffect.ui.screens.simulator.SimulatorScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    // У маршрута с параметром («simulator/ROOM_KITCHEN») берём только раздел,
    // иначе не найти заголовок и нижнюю панель.
    val route = backStackEntry?.destination?.route?.substringBefore('/')
    val showBottomBar = route in Routes.bottomBar

    Scaffold(
        containerColor = EcoColors.Canvas,
        topBar = {
            if (route != null && route != Routes.AUTH) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = EcoColors.Canvas,
                        titleContentColor = EcoColors.TextPrimary,
                    ),
                    title = {
                        Text(
                            Routes.title(route),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        // На вторичных экранах нужна видимая кнопка «назад»:
                        // системный жест понятен не всем.
                        if (route !in Routes.bottomBar) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Назад",
                                    tint = EcoColors.TextPrimary,
                                )
                            }
                        }
                    },
                    actions = {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clickable { navController.navigate(Routes.HELP) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.HelpOutline,
                                contentDescription = "Помощь",
                                tint = EcoColors.TextSecondary,
                            )
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                BottomBar(navController, route)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.AUTH,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.AUTH) {
                AuthScreen(
                    onLoggedIn = {
                        navController.navigate(Routes.MENU) {
                            popUpTo(Routes.AUTH) { inclusive = true }
                        }
                    },
                )
            }
            composable(Routes.MENU) {
                MenuScreen(
                    onOpenQuiz = { navController.navigate(Routes.QUIZ_SETUP) },
                    onOpenDaily = { navController.navigate(Routes.QUIZ) },
                    onOpenReview = { navController.navigate(Routes.REVIEW) },
                    onOpenSimulator = { navController.navigate(Routes.SIMULATOR) },
                    onOpenRoom = { code -> navController.navigate(Routes.simulatorRoom(code)) },
                    onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                    onOpenReference = { navController.navigate(Routes.REFERENCE) },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE) },
                    onLoggedOut = {
                        navController.navigate(Routes.AUTH) {
                            popUpTo(Routes.MENU) { inclusive = true }
                        }
                    },
                )
            }
            composable(Routes.QUIZ_SETUP) {
                QuizSetupScreen(
                    onStart = { navController.navigate(Routes.QUIZ) },
                )
            }
            composable(Routes.QUIZ) {
                QuizScreen(
                    onFinished = { navController.popBackStack() },
                )
            }
            composable(Routes.REVIEW) {
                ReviewScreen(
                    onStartReview = { navController.navigate(Routes.QUIZ) },
                )
            }
            composable(Routes.SIMULATOR) {
                SimulatorScreen()
            }
            composable(
                route = Routes.SIMULATOR_ROOM,
                arguments = listOf(navArgument("roomCode") { type = NavType.StringType }),
            ) { entry ->
                SimulatorScreen(initialRoomCode = entry.arguments?.getString("roomCode"))
            }
            composable(Routes.PROFILE) {
                ProfileScreen()
            }
            composable(Routes.REFERENCE) {
                ReferenceScreen()
            }
            composable(Routes.SEARCH) {
                SearchScreen()
            }
            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen()
            }
            composable(Routes.ADMIN) {
                AdminScreen()
            }
            composable(Routes.HELP) {
                HelpScreen(
                    onOpenMenu = { navController.navigate(Routes.MENU) },
                    onOpenSimulator = { navController.navigate(Routes.SIMULATOR) },
                    onOpenQuiz = { navController.navigate(Routes.QUIZ_SETUP) },
                    onOpenReview = { navController.navigate(Routes.REVIEW) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE) },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenReference = { navController.navigate(Routes.REFERENCE) },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onLogin = { navController.navigate(Routes.AUTH) },
                )
            }
        }
    }
}

/** Нижняя панель: четыре раздела — пятая подпись не влезает на узкий экран. */
@Composable
private fun BottomBar(navController: NavHostController, currentRoute: String?) {
    val items = listOf(
        Triple(Routes.MENU, Icons.Default.Home, "Дом"),
        Triple(Routes.QUIZ_SETUP, Icons.Default.Quiz, "Играть"),
        Triple(Routes.SEARCH, Icons.Default.Search, "Поиск"),
        Triple(Routes.PROFILE, Icons.Default.Person, "Профиль"),
    )

    NavigationBar(
        containerColor = EcoColors.Surface,
        tonalElevation = 0.dp,
    ) {
        items.forEach { (route, icon, label) ->
            NavigationBarItem(
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = EcoColors.EmeraldBright,
                    selectedTextColor = EcoColors.EmeraldBright,
                    indicatorColor = EcoColors.Emerald.copy(alpha = 0.16f),
                    unselectedIconColor = EcoColors.TextMuted,
                    unselectedTextColor = EcoColors.TextMuted,
                ),
                selected = currentRoute == route,
                onClick = {
                    if (currentRoute != route) {
                        val isHome = route == Routes.MENU
                        navController.navigate(route) {
                            // Для «Главной» очищаем стек: открываем меню заново.
                            popUpTo(Routes.MENU) {
                                inclusive = isHome
                                saveState = !isHome
                            }
                            launchSingleTop = true
                            restoreState = !isHome
                        }
                    }
                },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}
