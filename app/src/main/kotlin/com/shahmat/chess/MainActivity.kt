package com.shahmat.chess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.shahmat.chess.screens.AnalysisScreen
import com.shahmat.chess.screens.GameAndCoachScreen
import com.shahmat.chess.screens.GameArchiveScreen
import com.shahmat.chess.screens.GameReviewScreen
import com.shahmat.chess.screens.HomeDashboardScreen
import com.shahmat.chess.screens.OfflineInfoScreen
import com.shahmat.chess.screens.OnboardingScreen
import com.shahmat.chess.screens.OpeningsScreen
import com.shahmat.chess.screens.PlayMenuScreen
import com.shahmat.chess.screens.ProfileScreen
import com.shahmat.chess.screens.PuzzlesScreen
import com.shahmat.chess.screens.SettingsScreen
import com.shahmat.chess.screens.SplashScreen
import com.shahmat.chess.screens.StandaloneClockScreen
import com.shahmat.chess.screens.ThemesScreen
import com.shahmat.chess.screens.TournamentsScreen
import com.shahmat.chess.screens.TrainingScreen
import com.shahmat.chess.ui.ShahmatTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ShahmatMainViewModel by viewModels {
        ShahmatMainViewModel.factory((application as ShahmatApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShahmatRootApp(viewModel = viewModel)
        }
    }
}

@Composable
fun ShahmatRootApp(viewModel: ShahmatMainViewModel) {
    val settings by viewModel.settings.collectAsState()
    val currentRoute by viewModel.currentRoute.collectAsState()
    val matchState by viewModel.matchState.collectAsState()
    val analysisState by viewModel.analysisState.collectAsState()
    val reviewReport by viewModel.reviewReport.collectAsState()
    val isReviewLoading by viewModel.isReviewLoading.collectAsState()
    val puzzleState by viewModel.puzzleState.collectAsState()
    val editorState by viewModel.editorState.collectAsState()
    val archivedGames by viewModel.archivedGames.collectAsState()
    val checkpoint by viewModel.activeCheckpoint.collectAsState()
    val openingsList by viewModel.openingsList.collectAsState()
    val openingTraps by viewModel.openingTraps.collectAsState()
    val openingContinuations by viewModel.openingContinuations.collectAsState()
    val favoriteOpenings by viewModel.favoriteOpenings.collectAsState()
    val mistakeMemory by viewModel.mistakeMemory.collectAsState()
    val localProfiles by viewModel.localProfiles.collectAsState()
    val tournaments by viewModel.tournaments.collectAsState()
    val standaloneClockState by viewModel.standaloneClock.collectAsState()

    BackHandler(enabled = currentRoute != AppScreenRoute.HOME && currentRoute != AppScreenRoute.SPLASH) {
        viewModel.navigateBack()
    }

    ShahmatTheme(
        darkTheme = settings.darkTheme,
        highContrast = settings.highContrast,
        isArabicRtl = settings.languageCode == "ar",
        fontScale = settings.fontScale
    ) {
        Crossfade(targetState = currentRoute, label = "shahmat_route_crossfade") { route ->
            when (route) {
                AppScreenRoute.SPLASH -> SplashScreen(
                    isArabic = settings.languageCode == "ar"
                )

                AppScreenRoute.ONBOARDING -> OnboardingScreen(
                    settings = settings,
                    onComplete = { name, lang, startingElo ->
                        viewModel.updateSettings {
                            it.copy(
                                onboardingDone = true,
                                playerName = name,
                                languageCode = lang,
                                playerRatedElo = startingElo
                            )
                        }
                        viewModel.saveLocalProfile(id = settings.activeProfileId, name = name)
                        viewModel.navigateTo(AppScreenRoute.HOME, clearHistory = true)
                    }
                )

                AppScreenRoute.HOME -> HomeDashboardScreen(
                    vm = viewModel,
                    settings = settings,
                    checkpoint = checkpoint,
                    recentGames = archivedGames
                )

                AppScreenRoute.PLAY_MENU -> PlayMenuScreen(
                    vm = viewModel,
                    settings = settings
                )

                AppScreenRoute.GAME -> GameAndCoachScreen(
                    vm = viewModel,
                    matchState = matchState,
                    editorState = editorState,
                    settings = settings,
                    showDedicatedCoachPanel = false
                )

                AppScreenRoute.AI_COACH -> GameAndCoachScreen(
                    vm = viewModel,
                    matchState = matchState,
                    editorState = editorState,
                    settings = settings,
                    showDedicatedCoachPanel = true
                )

                AppScreenRoute.ANALYSIS -> AnalysisScreen(
                    vm = viewModel,
                    analysisState = analysisState,
                    settings = settings
                )

                AppScreenRoute.GAME_REVIEW -> GameReviewScreen(
                    vm = viewModel,
                    report = reviewReport,
                    isLoading = isReviewLoading,
                    settings = settings
                )

                AppScreenRoute.PUZZLES -> PuzzlesScreen(
                    vm = viewModel,
                    puzzleState = puzzleState,
                    settings = settings
                )

                AppScreenRoute.OPENINGS -> OpeningsScreen(
                    vm = viewModel,
                    allOpenings = openingsList,
                    traps = openingTraps,
                    continuations = openingContinuations,
                    favoriteOpenings = favoriteOpenings,
                    settings = settings
                )

                AppScreenRoute.TRAINING -> TrainingScreen(
                    vm = viewModel,
                    mistakeMemory = mistakeMemory,
                    settings = settings
                )

                AppScreenRoute.PROFILE -> ProfileScreen(
                    vm = viewModel,
                    settings = settings,
                    savedGames = archivedGames
                )

                AppScreenRoute.ARCHIVE -> GameArchiveScreen(
                    vm = viewModel,
                    games = archivedGames,
                    settings = settings
                )

                AppScreenRoute.THEMES -> ThemesScreen(
                    vm = viewModel,
                    settings = settings
                )

                AppScreenRoute.SETTINGS -> SettingsScreen(
                    vm = viewModel,
                    settings = settings
                )

                AppScreenRoute.TOURNAMENTS -> TournamentsScreen(
                    vm = viewModel,
                    tournaments = tournaments,
                    profiles = localProfiles,
                    settings = settings
                )

                AppScreenRoute.STANDALONE_CLOCK -> StandaloneClockScreen(
                    vm = viewModel,
                    clockState = standaloneClockState,
                    settings = settings
                )

                AppScreenRoute.PRIVACY_OFFLINE -> OfflineInfoScreen(
                    vm = viewModel,
                    isLicenses = false,
                    settings = settings
                )

                AppScreenRoute.LICENSES -> OfflineInfoScreen(
                    vm = viewModel,
                    isLicenses = true,
                    settings = settings
                )
            }
        }
    }
}
