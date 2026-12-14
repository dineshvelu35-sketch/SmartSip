package com.smartsip.dailygk.ui.navigation

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.ui.components.rememberLanguage
import com.smartsip.dailygk.ui.components.textFor
import com.smartsip.dailygk.ui.screens.about.AboutScreen
import com.smartsip.dailygk.ui.screens.analytics.AnalyticsScreen
import com.smartsip.dailygk.ui.screens.calendar.CalendarScreen
import com.smartsip.dailygk.ui.screens.categorydetail.CategoryDetailScreen
import com.smartsip.dailygk.ui.screens.explore.ExploreScreen
import com.smartsip.dailygk.ui.screens.flashcards.FlashcardsScreen
import com.smartsip.dailygk.ui.screens.home.HomeScreen
import com.smartsip.dailygk.ui.screens.languageselect.LanguageSelectScreen
import com.smartsip.dailygk.ui.screens.mistakes.MistakesScreen
import com.smartsip.dailygk.ui.screens.onboarding.OnboardingScreen
import com.smartsip.dailygk.ui.screens.profile.ProfileScreen
import com.smartsip.dailygk.ui.screens.quiz.AnswerReviewScreen
import com.smartsip.dailygk.ui.screens.quiz.DifficultySelectScreen
import com.smartsip.dailygk.ui.screens.quiz.QuizCategoryPickerScreen
import com.smartsip.dailygk.ui.screens.quiz.QuizMockTestPickerScreen
import com.smartsip.dailygk.ui.screens.quiz.QuizModeSelectScreen
import com.smartsip.dailygk.ui.screens.quiz.QuizPlayScreen
import com.smartsip.dailygk.ui.screens.quiz.QuizResultScreen
import com.smartsip.dailygk.ui.screens.saved.SavedScreen
import com.smartsip.dailygk.ui.screens.search.SearchScreen
import com.smartsip.dailygk.ui.screens.settings.SettingsScreen
import com.smartsip.dailygk.ui.screens.wordofday.WordOfDayScreen
import kotlinx.coroutines.launch

private data class BottomTab(val route: String, val labelRes: Int, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    BottomTab(Routes.QUIZ_MODE_SELECT, R.string.nav_quiz, Icons.Filled.Quiz),
    BottomTab(Routes.EXPLORE, R.string.nav_explore, Icons.Filled.Explore),
    BottomTab(Routes.SAVED, R.string.nav_saved, Icons.Filled.Bookmark),
    BottomTab(Routes.PROFILE, R.string.nav_profile, Icons.Filled.Person),
)

@Composable
fun SmartSipNavGraph(container: AppContainer, startAtOnboarding: Boolean) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }
    val language = rememberLanguage(container)
    val scope = rememberCoroutineScope()
    var surpriseFactText by remember { mutableStateOf<String?>(null) }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navController.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontSize = 11.sp) },
                            alwaysShowLabel = true,
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (startAtOnboarding) Routes.ONBOARDING else Routes.HOME,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding), // nested Scaffolds must not re-apply system-bar insets
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onFinished = { navController.navigate(Routes.LANGUAGE_SELECT) })
            }
            composable(Routes.LANGUAGE_SELECT) {
                LanguageSelectScreen(container, onLanguageChosen = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                })
            }
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    onStartDailyQuiz = { navController.navigate(Routes.quizPlay("DAILY")) },
                    onCategoryClick = { navController.navigate(Routes.categoryDetail(it)) },
                    onExplore = { navController.navigateToTab(Routes.EXPLORE) },
                    onBrainWorkout = { navController.navigate(Routes.quizPlay("BRAIN_WORKOUT")) },
                    onWordOfDay = { navController.navigate(Routes.WORD_OF_DAY) },
                    onOnThisDay = { navController.navigate(Routes.CALENDAR) },
                    onSurpriseMe = {
                        scope.launch {
                            surpriseFactText = container.contentRepository.getRandomFact(language)?.textFor(language)
                        }
                    },
                    onSearch = { navController.navigate(Routes.SEARCH) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.QUIZ_MODE_SELECT) {
                QuizModeSelectScreen(onModeSelected = { mode ->
                    when (mode) {
                        "TOPIC" -> navController.navigate(Routes.QUIZ_CATEGORY_PICKER)
                        "MOCK_TEST" -> navController.navigate(Routes.QUIZ_MOCK_TEST_PICKER)
                        "QUICK", "RAPID_FIRE", "SURVIVAL", "MIXED", "PRACTICE" -> navController.navigate(Routes.difficultySelect(mode))
                        else -> navController.navigate(Routes.quizPlay(mode))
                    }
                })
            }
            composable(Routes.QUIZ_CATEGORY_PICKER) {
                QuizCategoryPickerScreen(container, onBack = { navController.popBackStack() }, onCategoryChosen = {
                    navController.navigate(Routes.difficultySelect("TOPIC", it))
                })
            }
            composable(
                Routes.DIFFICULTY_SELECT,
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType },
                    navArgument("categoryId") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val mode = entry.arguments?.getString("mode").orEmpty()
                val cat = entry.arguments?.getString("categoryId")?.takeIf { it.isNotBlank() }
                DifficultySelectScreen(onBack = { navController.popBackStack() }, onChosen = { d ->
                    navController.navigate(Routes.quizPlay(mode, categoryId = cat, difficulty = d)) {
                        popUpTo(Routes.DIFFICULTY_SELECT) { inclusive = true }
                    }
                })
            }
            composable(Routes.QUIZ_MOCK_TEST_PICKER) {
                QuizMockTestPickerScreen(container, onBack = { navController.popBackStack() }, onTestChosen = {
                    navController.navigate(Routes.quizPlay("MOCK_TEST", mockTestId = it))
                })
            }
            composable(
                Routes.QUIZ_PLAY,
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType },
                    navArgument("categoryId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("difficulty") { type = NavType.StringType; defaultValue = "" },
                    navArgument("mockTestId") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val args = entry.arguments
                QuizPlayScreen(
                    container = container,
                    mode = args?.getString("mode").orEmpty(),
                    categoryId = args?.getString("categoryId")?.takeIf { it.isNotBlank() },
                    difficulty = args?.getString("difficulty")?.takeIf { it.isNotBlank() },
                    mockTestId = args?.getString("mockTestId")?.takeIf { it.isNotBlank() },
                    onBack = { navController.popBackStack() },
                    onFinished = { attemptId ->
                        navController.navigate(Routes.quizResult(attemptId)) {
                            popUpTo(Routes.QUIZ_MODE_SELECT)
                        }
                    },
                )
            }
            composable(Routes.QUIZ_RESULT, arguments = listOf(navArgument("attemptId") { type = NavType.LongType })) { entry ->
                QuizResultScreen(
                    container = container,
                    attemptId = entry.arguments?.getLong("attemptId") ?: 0L,
                    onDone = { navController.popBackStack(Routes.QUIZ_MODE_SELECT, inclusive = false) },
                    onReview = { navController.navigate(Routes.quizReview(entry.arguments?.getLong("attemptId") ?: 0L)) },
                    onRetryIncorrect = {
                        navController.navigate(Routes.quizPlay("RETRY_INCORRECT", mockTestId = (entry.arguments?.getLong("attemptId") ?: 0L).toString()))
                    },
                )
            }
            composable(Routes.QUIZ_REVIEW, arguments = listOf(navArgument("attemptId") { type = NavType.LongType })) { entry ->
                AnswerReviewScreen(container, entry.arguments?.getLong("attemptId") ?: 0L, onBack = { navController.popBackStack() })
            }
            composable(Routes.EXPLORE) {
                ExploreScreen(container, onCategoryClick = { navController.navigate(Routes.categoryDetail(it)) })
            }
            composable(Routes.CATEGORY_DETAIL, arguments = listOf(navArgument("categoryId") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("categoryId").orEmpty()
                CategoryDetailScreen(
                    container = container, categoryId = id,
                    onBack = { navController.popBackStack() },
                    onStartCategoryQuiz = { navController.navigate(Routes.difficultySelect("TOPIC", it)) },
                    onOpenFlashcards = { navController.navigate(Routes.flashcards(it)) },
                )
            }
            composable(Routes.FLASHCARDS, arguments = listOf(navArgument("categoryId") { type = NavType.StringType })) { entry ->
                FlashcardsScreen(container, entry.arguments?.getString("categoryId").orEmpty(), onBack = { navController.popBackStack() })
            }
            composable(Routes.SAVED) { SavedScreen(container) }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    container,
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onMistakes = { navController.navigate(Routes.MISTAKES) },
                    onAnalytics = { navController.navigate(Routes.ANALYTICS) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(container, onBack = { navController.popBackStack() }, onAbout = { navController.navigate(Routes.ABOUT) })
            }
            composable(Routes.SEARCH) { SearchScreen(container, onBack = { navController.popBackStack() }) }
            composable(Routes.ANALYTICS) { AnalyticsScreen(container, onBack = { navController.popBackStack() }) }
            composable(Routes.CALENDAR) { CalendarScreen(container, onBack = { navController.popBackStack() }) }
            composable(Routes.WORD_OF_DAY) { WordOfDayScreen(container, onBack = { navController.popBackStack() }) }
            composable(Routes.MISTAKES) { MistakesScreen(container, onBack = { navController.popBackStack() }) }
            composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }
        }
    }

    surpriseFactText?.let { text ->
        AlertDialog(
            onDismissRequest = { surpriseFactText = null },
            title = { Text(stringResource(R.string.home_surprise_me)) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { surpriseFactText = null }) { Text(stringResource(R.string.common_done)) } },
        )
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
