package com.shahmat.chess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shahmat.chess.screens.AnalysisScreen
import com.shahmat.chess.screens.GameAndCoachScreen
import com.shahmat.chess.screens.GameArchiveScreen
import com.shahmat.chess.screens.GameReviewScreen
import com.shahmat.chess.screens.HomeDashboardScreen
import com.shahmat.chess.screens.OnboardingScreen
import com.shahmat.chess.screens.OpenSourceLicensesScreen
import com.shahmat.chess.screens.OpeningsScreen
import com.shahmat.chess.screens.PlayMenuScreen
import com.shahmat.chess.screens.PrivacyOfflineScreen
import com.shahmat.chess.screens.ProfileScreen
import com.shahmat.chess.screens.PuzzlesScreen
import com.shahmat.chess.screens.SettingsScreen
import com.shahmat.chess.screens.SplashScreen
import com.shahmat.chess.screens.ThemesScreen
import com.shahmat.chess.screens.TrainingScreen
import com.shahmat.chess.ui.ShahmatTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as ShahmatApplication).container

        setContent {
            val vm: ShahmatMainViewModel = viewModel(factory = ShahmatMainViewModel.factory(appContainer))

            val settings by vm.settings.collectAsState()
            val route by vm.currentRoute.collectAsState()
            val matchState by vm.matchState.collectAsState()
            val puzzleState by vm.puzzleState.collectAsState()
            val analysisState by vm.analysisState.collectAsState()
            val reviewReport by vm.reviewReport.collectAsState()
            val isReviewLoading by vm.isReviewLoading.collectAsState()
            val editorState by vm.editorState.collectAsState()
            val checkpoint by vm.activeCheckpoint.collectAsState()
            val archivedGames by vm.archivedGames.collectAsState()
            val mistakeMemory by vm.mistakeMemory.collectAsState()
            val favoriteOpenings by vm.favoriteOpenings.collectAsState()
            val dailyActivities by vm.dailyActivities.collectAsState()
            val openingsList by vm.openingsList.collectAsState()
            val openingTraps by vm.openingTraps.collectAsState()
            val openingContinuations by vm.openingContinuations.collectAsState()

            val isArabic = settings.languageCode == "ar"

            // Offline Storage Access Framework file pickers for optional local .gguf & .nnue models
            val ggufPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) vm.importLocalModelFile(this@MainActivity, uri, isGgufModel = true)
            }
            val nnuePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) vm.importLocalModelFile(this@MainActivity, uri, isGgufModel = false)
            }

            // Persist atomic match checkpoint whenever Activity pauses/stops (interruption recovery!)
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        lifecycleScope.launch { vm.persistCheckpoint() }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            BackHandler(enabled = route != AppScreenRoute.HOME && route != AppScreenRoute.SPLASH && route != AppScreenRoute.ONBOARDING) {
                if (!vm.navigateBack()) {
                    vm.navigateTo(AppScreenRoute.HOME, clearHistory = true)
                }
            }

            ShahmatTheme(
                darkTheme = settings.darkTheme,
                highContrast = settings.highContrast,
                isArabicRtl = isArabic,
                fontScale = settings.fontScale
            ) {
                when (route) {
                    AppScreenRoute.SPLASH -> SplashScreen(isArabic = isArabic)

                    AppScreenRoute.ONBOARDING -> OnboardingScreen(
                        settings = settings,
                        onComplete = { name, lang, startingElo ->
                            vm.updateSettings {
                                it.copy(
                                    onboardingDone = true,
                                    playerName = name,
                                    languageCode = lang,
                                    playerRatedElo = startingElo
                                )
                            }
                            vm.navigateTo(AppScreenRoute.HOME, clearHistory = true)
                        }
                    )

                    AppScreenRoute.HOME -> HomeDashboardScreen(
                        vm = vm,
                        settings = settings,
                        checkpoint = checkpoint,
                        recentGames = archivedGames
                    )

                    AppScreenRoute.PLAY_MENU -> PlayMenuScreen(vm = vm, settings = settings)

                    AppScreenRoute.GAME -> GameAndCoachScreen(
                        vm = vm,
                        matchState = matchState,
                        editorState = editorState,
                        settings = settings,
                        showDedicatedCoachPanel = false
                    )

                    AppScreenRoute.AI_COACH -> GameAndCoachScreen(
                        vm = vm,
                        matchState = matchState,
                        editorState = editorState,
                        settings = settings,
                        showDedicatedCoachPanel = true
                    )

                    AppScreenRoute.ANALYSIS -> AnalysisScreen(
                        vm = vm,
                        analysisState = analysisState,
                        settings = settings
                    )

                    AppScreenRoute.GAME_REVIEW -> GameReviewScreen(
                        vm = vm,
                        report = reviewReport,
                        isLoading = isReviewLoading,
                        settings = settings
                    )

                    AppScreenRoute.PUZZLES -> PuzzlesScreen(
                        vm = vm,
                        puzzleState = puzzleState,
                        settings = settings
                    )

                    AppScreenRoute.OPENINGS -> OpeningsScreen(
                        vm = vm,
                        openings = openingsList,
                        traps = openingTraps,
                        continuations = openingContinuations,
                        favorites = favoriteOpenings,
                        archivedGames = archivedGames,
                        settings = settings
                    )

                    AppScreenRoute.TRAINING -> TrainingScreen(
                        vm = vm,
                        mistakes = mistakeMemory,
                        settings = settings
                    )

                    AppScreenRoute.PROFILE -> ProfileScreen(
                        vm = vm,
                        settings = settings,
                        games = archivedGames,
                        mistakes = mistakeMemory,
                        favorites = favoriteOpenings,
                        dailyActivity = dailyActivities
                    )

                    AppScreenRoute.ARCHIVE -> GameArchiveScreen(
                        vm = vm,
                        games = archivedGames,
                        settings = settings
                    )

                    AppScreenRoute.THEMES -> ThemesScreen(vm = vm, settings = settings)

                    AppScreenRoute.SETTINGS -> SettingsScreen(
                        vm = vm,
                        settings = settings,
                        onPickGgufModel = { ggufPicker.launch(arrayOf("*/*")) },
                        onPickBigNnue = { nnuePicker.launch(arrayOf("*/*")) }
                    )

                    AppScreenRoute.PRIVACY_OFFLINE -> PrivacyOfflineScreen(vm = vm, isArabic = isArabic)

                    AppScreenRoute.LICENSES -> OpenSourceLicensesScreen(vm = vm, isArabic = isArabic)
                }
            }
        }
    }
}
