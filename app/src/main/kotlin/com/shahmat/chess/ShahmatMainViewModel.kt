package com.shahmat.chess

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shahmat.chess.analysis.FullGameReviewReport
import com.shahmat.chess.classification.ClassifiedMove
import com.shahmat.chess.classification.MoveCategory
import com.shahmat.chess.classification.MoveClassifier
import com.shahmat.chess.coach.CoachExplanationLevel
import com.shahmat.chess.coach.CoachFeedback
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.GameTermination
import com.shahmat.chess.core.HandicapType
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.Piece
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.PieceType
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.core.Square
import com.shahmat.chess.database.ActiveGameCheckpointEntity
import com.shahmat.chess.database.CoachMistakeMemoryEntity
import com.shahmat.chess.database.DailyActivityEntity
import com.shahmat.chess.database.FavoriteOpeningEntity
import com.shahmat.chess.database.LocalPlayerProfileEntity
import com.shahmat.chess.database.OfflineTournamentEntity
import com.shahmat.chess.database.PuzzleHistoryEntity
import com.shahmat.chess.database.SavedAnalysisPositionEntity
import com.shahmat.chess.database.SavedGameEntity
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.engine.BotConfig
import com.shahmat.chess.engine.BotPersonality
import com.shahmat.chess.engine.EngineAnalysisResult
import com.shahmat.chess.engine.EvalScore
import com.shahmat.chess.localai.PerformanceProfile
import com.shahmat.chess.openings.EcoOpeningEntry
import com.shahmat.chess.openings.OpeningContinuationStat
import com.shahmat.chess.openings.OpeningTrapEntry
import com.shahmat.chess.puzzles.ChessPuzzle
import com.shahmat.chess.puzzles.PuzzleCategory
import com.shahmat.chess.puzzles.PuzzlePlaySubMode
import com.shahmat.chess.sound.ChessSoundEffect
import com.shahmat.chess.training.EndgameDrill
import com.shahmat.chess.ui.BlindfoldVisibility
import com.shahmat.chess.ui.BoardArrow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

private fun monotonicMillis(): Long = System.nanoTime() / 1_000_000L

data class ActiveMatchState(
    val matchSessionId: Long = 1L,
    val mode: GameModeType = GameModeType.PLAY_VS_COMPUTER,
    val isTwoPlayerSubMode: Boolean = false,
    val initialFen: String = ChessBoard.START_FEN,
    val boardHistory: List<ChessBoard> = listOf(ChessBoard.standardStartingBoard()),
    val moveHistory: List<Move> = emptyList(),
    val sanHistory: List<String> = emptyList(),
    val redoStack: List<Move> = emptyList(),
    val moveTimeSpentMs: List<Long> = emptyList(),
    val classifications: Map<Int, ClassifiedMove> = emptyMap(),
    val playerColor: PieceColor = PieceColor.WHITE,
    val whitePlayerName: String = "",
    val blackPlayerName: String = "",
    val whiteProfileId: Long? = null,
    val blackProfileId: Long? = null,
    val isBoardFlipped: Boolean = false,
    val autoFlipTwoPlayer: Boolean = false,
    val passAndPlayHandoff: Boolean = false,
    val awaitingPassAndPlayHandoff: Boolean = false,
    val isFullscreenBoard: Boolean = false,
    val botConfig: BotConfig = BotConfig(),
    val timeControl: TimeControlConfig = TimeControlConfig.UNLIMITED,
    val whiteRemainingMs: Long = 600_000L,
    val blackRemainingMs: Long = 600_000L,
    val currentTurnDelayRemMs: Long = 0L,
    val isPaused: Boolean = false,
    val manualTermination: GameTermination? = null,
    val liveEvalWhite: EvalScore = EvalScore(centipawns = 20),
    val isBotThinking: Boolean = false,
    val latestCoachFeedback: CoachFeedback? = null,
    val coachChatMessages: List<Pair<String, String>> = emptyList(),
    val activeArrows: List<BoardArrow> = emptyList(),
    val whatIfSandboxActive: Boolean = false,
    val preSandboxHistorySnapshot: List<ChessBoard>? = null,
    val preSandboxMovesSnapshot: List<Move>? = null,
    val blindfoldMode: BlindfoldVisibility = BlindfoldVisibility.VISIBLE,
    val survivalStage: Int = 1,
    val activeOpeningDrill: EcoOpeningEntry? = null,
    val activeEndgameDrill: EndgameDrill? = null,
    val activeTournamentId: Long? = null,
    val activeTournamentMatchId: String? = null,
    val statusBannerMessage: String? = null
) {
    val isTwoPlayerMatch: Boolean
        get() = mode == GameModeType.LOCAL_2_PLAYERS || isTwoPlayerSubMode
    val currentBoard: ChessBoard get() = boardHistory.last()
    val previousBoard: ChessBoard? get() = boardHistory.getOrNull(boardHistory.lastIndex - 1)
    val lastMove: Move? get() = moveHistory.lastOrNull()
    val effectiveTermination: GameTermination
        get() = manualTermination ?: currentBoard.gameTermination()
}

data class PuzzleSessionState(
    val subMode: PuzzlePlaySubMode = PuzzlePlaySubMode.STANDARD,
    val selectedCategory: PuzzleCategory? = null,
    val currentPuzzle: ChessPuzzle? = null,
    val board: ChessBoard = ChessBoard.standardStartingBoard(),
    val previousBoard: ChessBoard? = null,
    val lastOpponentMove: Move? = null,
    val nextExpectedMoveIdx: Int = 1,
    val solved: Boolean = false,
    val failed: Boolean = false,
    val hintStage: Int = 0,
    val hintText: String? = null,
    val streakCount: Int = 0,
    val rushSolvedCount: Int = 0,
    val rushRemainingSeconds: Int = 180,
    val survivalLives: Int = 3,
    val feedbackBanner: String? = null
)

data class AnalysisBoardState(
    val initialFen: String = ChessBoard.START_FEN,
    val boardHistory: List<ChessBoard> = listOf(ChessBoard.standardStartingBoard()),
    val moveHistory: List<Move> = emptyList(),
    val sanHistory: List<String> = emptyList(),
    val cursorIndex: Int = 0,
    val isFlipped: Boolean = false,
    val targetDepth: Int = 16,
    val multiPv: Int = 3,
    val engineResult: EngineAnalysisResult? = null,
    val isAnalyzing: Boolean = false,
    val userHighlightedSquares: Set<Square> = emptySet(),
    val userArrows: List<BoardArrow> = emptyList(),
    val moveComments: Map<Int, String> = emptyMap(),
    val savedVariations: List<Pair<String, List<String>>> = emptyList(),
    val generatedPuzzleBanner: String? = null
) {
    val viewedBoard: ChessBoard
        get() = boardHistory.getOrElse(cursorIndex.coerceIn(0, boardHistory.lastIndex)) { boardHistory.last() }
    val previousViewedBoard: ChessBoard?
        get() = if (cursorIndex > 0) boardHistory.getOrNull(cursorIndex - 1) else null
    val viewedLastMove: Move?
        get() = if (cursorIndex > 0) moveHistory.getOrNull(cursorIndex - 1) else null
}

data class BoardEditorState(
    val squares: List<Piece?> = List(64) { idx -> ChessBoard.standardStartingBoard().pieceAt(Square(idx)) },
    val selectedBrush: Piece? = Piece(PieceColor.WHITE, PieceType.QUEEN),
    val sideToMove: PieceColor = PieceColor.WHITE,
    val whiteCastleK: Boolean = true,
    val whiteCastleQ: Boolean = true,
    val blackCastleK: Boolean = true,
    val blackCastleQ: Boolean = true,
    val errorText: String? = null
)

class ShahmatMainViewModel(
    private val container: AppServiceContainer
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val sessionCounter = AtomicLong(1L)

    val settings: StateFlow<UserSettingsState> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettingsState())

    val archivedGames = container.dao.observeAllGames()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val trashedGames = container.dao.observeTrashGames()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val activeCheckpoint = container.dao.observeActiveCheckpoint()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val mistakeMemory = container.dao.observeMistakeMemory()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val favoriteOpenings = container.dao.observeFavoriteOpenings()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val dailyActivities = container.dao.observeDailyActivity()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val localProfiles = container.dao.observeLocalProfiles()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tournaments = container.dao.observeTournaments()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val savedAnalysisPositions = container.dao.observeSavedPositions()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val puzzleHistory = container.dao.observePuzzleHistory()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _currentRoute = MutableStateFlow(AppScreenRoute.SPLASH)
    val currentRoute: StateFlow<AppScreenRoute> = _currentRoute.asStateFlow()

    private val backStack = ArrayDeque<AppScreenRoute>()

    private val _matchState = MutableStateFlow(ActiveMatchState())
    val matchState: StateFlow<ActiveMatchState> = _matchState.asStateFlow()

    private val _puzzleState = MutableStateFlow(PuzzleSessionState())
    val puzzleState: StateFlow<PuzzleSessionState> = _puzzleState.asStateFlow()

    private val _analysisState = MutableStateFlow(AnalysisBoardState())
    val analysisState: StateFlow<AnalysisBoardState> = _analysisState.asStateFlow()

    private val _standaloneClock = MutableStateFlow(StandaloneClockState())
    val standaloneClock: StateFlow<StandaloneClockState> = _standaloneClock.asStateFlow()

    private val _reviewReport = MutableStateFlow<FullGameReviewReport?>(null)
    val reviewReport: StateFlow<FullGameReviewReport?> = _reviewReport.asStateFlow()

    private val _isReviewLoading = MutableStateFlow(false)
    val isReviewLoading: StateFlow<Boolean> = _isReviewLoading.asStateFlow()

    private val _editorState = MutableStateFlow(BoardEditorState())
    val editorState: StateFlow<BoardEditorState> = _editorState.asStateFlow()

    private val _openingsList = MutableStateFlow<List<EcoOpeningEntry>>(emptyList())
    val openingsList: StateFlow<List<EcoOpeningEntry>> = _openingsList.asStateFlow()

    private val _openingTraps = MutableStateFlow<List<OpeningTrapEntry>>(emptyList())
    val openingTraps: StateFlow<List<OpeningTrapEntry>> = _openingTraps.asStateFlow()

    private val _openingContinuations = MutableStateFlow<List<OpeningContinuationStat>>(emptyList())
    val openingContinuations: StateFlow<List<OpeningContinuationStat>> = _openingContinuations.asStateFlow()

    private var clockJob: Job? = null
    private var standaloneClockJob: Job? = null
    private var botMoveJob: Job? = null
    private var analysisStreamJob: Job? = null
    private var puzzleRushTimerJob: Job? = null
    private var turnStartedMonoMs: Long = monotonicMillis()
    private var lowTimeAlertFiredWhite = false
    private var lowTimeAlertFiredBlack = false

    init {
        viewModelScope.launch {
            val s = container.settingsRepository.settingsFlow.first()

            // Seed default Local Player Profiles so 1P & 2P modes always have clean profile options
            val existingProfiles = container.dao.getLocalProfiles()
            if (existingProfiles.isEmpty()) {
                val p1Id = container.dao.upsertLocalProfile(
                    LocalPlayerProfileEntity(
                        name = s.playerName,
                        avatarSymbol = "♔",
                        localEstimatedElo = s.playerRatedElo,
                        puzzleRating = s.puzzleRating,
                        totalXp = s.totalXp
                    )
                )
                container.dao.upsertLocalProfile(
                    LocalPlayerProfileEntity(
                        name = if (s.languageCode == "ar") "اللاعب الثاني" else "Player 2",
                        avatarSymbol = "♚",
                        localEstimatedElo = 1200,
                        puzzleRating = 1200,
                        totalXp = 0
                    )
                )
                container.settingsRepository.update { it.copy(activeProfileId = p1Id) }
            }

            val profile = runCatching { PerformanceProfile.valueOf(s.performanceProfile) }
                .getOrDefault(PerformanceProfile.BALANCED)
            val budget = container.resourceArbiter.computeBudget(profile)
            container.engineService.ensureInitialized(
                threads = s.engineThreads.coerceAtMost(budget.engineThreads.coerceAtLeast(1)),
                hashMb = s.engineHashMb,
                customBigNetPath = s.localBigNnuePath.takeIf { it.isNotBlank() },
                syzygyPath = s.localSyzygyPath.takeIf { it.isNotBlank() }
            )
            if (s.localGgufModelPath.isNotBlank() && File(s.localGgufModelPath).exists()) {
                container.localAiRuntime.loadLocalGgufModel(s.localGgufModelPath)
            }
            _openingsList.value = container.openingRepository.getAllOpenings()
            _openingTraps.value = container.openingRepository.getFamousTraps()
            _openingContinuations.value = container.openingRepository.getContinuations(emptyList())
            delay(750)
            _currentRoute.value = if (s.onboardingDone) AppScreenRoute.HOME else AppScreenRoute.ONBOARDING
        }
    }

    fun navigateTo(route: AppScreenRoute, clearHistory: Boolean = false) {
        if (clearHistory) {
            backStack.clear()
        } else if (_currentRoute.value != route && _currentRoute.value != AppScreenRoute.SPLASH) {
            backStack.addLast(_currentRoute.value)
        }
        if (route != AppScreenRoute.ANALYSIS) {
            analysisStreamJob?.cancel()
            container.engineService.stopCurrentSearch()
        }
        _currentRoute.value = route
    }

    fun navigateBack(): Boolean {
        val prev = backStack.removeLastOrNull() ?: return false
        if (_currentRoute.value == AppScreenRoute.ANALYSIS) {
            analysisStreamJob?.cancel()
            container.engineService.stopCurrentSearch()
        }
        _currentRoute.value = prev
        return true
    }

    fun updateSettings(transform: (UserSettingsState) -> UserSettingsState) {
        viewModelScope.launch {
            container.settingsRepository.update(transform)
            val latest = container.settingsRepository.settingsFlow.first()
            container.engineService.configureResources(
                threads = latest.engineThreads,
                hashMb = latest.engineHashMb,
                customBigNetPath = latest.localBigNnuePath.takeIf { it.isNotBlank() },
                syzygyPath = latest.localSyzygyPath.takeIf { it.isNotBlank() }
            )
        }
    }

    // ========================================================================
    // MULTIPLE LOCAL PLAYER PROFILES (Part 13.2)
    // ========================================================================

    fun saveLocalProfile(
        id: Long = 0L,
        name: String,
        avatarSymbol: String = "♔"
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val existing = if (id > 0L) container.dao.getLocalProfileById(id) else null
            val savedId = container.dao.upsertLocalProfile(
                (existing ?: LocalPlayerProfileEntity(name = name.trim())).copy(
                    name = name.trim(),
                    avatarSymbol = avatarSymbol
                )
            )
            if (settings.value.activeProfileId == savedId) {
                updateSettings { it.copy(playerName = name.trim()) }
            }
        }
    }

    fun selectActiveLocalProfile(profile: LocalPlayerProfileEntity) {
        updateSettings {
            it.copy(
                activeProfileId = profile.id,
                playerName = profile.name,
                playerRatedElo = profile.localEstimatedElo,
                puzzleRating = profile.puzzleRating,
                totalXp = profile.totalXp
            )
        }
    }

    fun deleteLocalProfile(id: Long) {
        viewModelScope.launch {
            val all = container.dao.getLocalProfiles()
            if (all.size <= 1) return@launch // Keep at least 1 local profile
            container.dao.deleteLocalProfile(id)
            val rem = container.dao.getLocalProfiles()
            if (settings.value.activeProfileId == id && rem.isNotEmpty()) {
                selectActiveLocalProfile(rem.first())
            }
        }
    }

    // ========================================================================
    // GAME START, CLASSIC CHESS, OVER-THE-BOARD 2P, REMATCH & CHECKPOINTS
    // ========================================================================

    fun startNewMatch(
        mode: GameModeType,
        playerColor: PieceColor = PieceColor.WHITE,
        botConfig: BotConfig = BotConfig(),
        timeControl: TimeControlConfig = TimeControlConfig.UNLIMITED,
        customFen: String? = null,
        handicap: HandicapType = HandicapType.NONE,
        chess960Id: Int? = null,
        blindfoldMode: BlindfoldVisibility = BlindfoldVisibility.VISIBLE,
        autoFlip2P: Boolean = true,
        passAndPlayHandoff: Boolean = settings.value.passAndPlayHandoff,
        isTwoPlayerSubMode: Boolean = false,
        whitePlayerName: String = "",
        blackPlayerName: String = "",
        whiteProfileId: Long? = null,
        blackProfileId: Long? = null,
        survivalStage: Int = 1,
        openingDrill: EcoOpeningEntry? = null,
        endgameDrill: EndgameDrill? = null,
        tournamentId: Long? = null,
        tournamentMatchId: String? = null
    ) {
        botMoveJob?.cancel()
        clockJob?.cancel()

        val newSessionId = sessionCounter.incrementAndGet()
        val s = settings.value
        val isAr = s.languageCode == "ar"
        val effectiveTwoPlayer = (mode == GameModeType.LOCAL_2_PLAYERS || isTwoPlayerSubMode)

        val startBoard = when {
            mode == GameModeType.CHESS960 -> ChessBoard.chess960Board(chess960Id ?: Random.nextInt(960))
            mode == GameModeType.HANDICAP_MODE -> ChessBoard.handicapBoard(handicap)
            openingDrill != null -> ChessBoard.standardStartingBoard()
            endgameDrill != null -> ChessBoard.fromFen(endgameDrill.fen)
            customFen != null -> runCatching { ChessBoard.fromFen(customFen) }.getOrDefault(ChessBoard.standardStartingBoard())
            else -> ChessBoard.standardStartingBoard()
        }

        val effectiveBot = if (mode == GameModeType.SURVIVAL_AGAINST_BOTS) {
            botConfig.copy(
                targetElo = (400 + (survivalStage - 1) * 250).coerceAtMost(3100),
                botNameEn = "Survival Challenger #$survivalStage",
                botNameAr = "خصم المرحلة #$survivalStage"
            )
        } else botConfig

        val profiles = localProfiles.value
        val resolvedWhiteProfile = whiteProfileId ?: if (effectiveTwoPlayer || playerColor == PieceColor.WHITE) {
            s.activeProfileId
        } else null
        val resolvedBlackProfile = blackProfileId ?: if (effectiveTwoPlayer) {
            profiles.firstOrNull { it.id != resolvedWhiteProfile }?.id
        } else if (playerColor == PieceColor.BLACK) {
            s.activeProfileId
        } else null

        val resolvedWhiteName = when {
            whitePlayerName.isNotBlank() -> whitePlayerName
            effectiveTwoPlayer -> profiles.firstOrNull { it.id == resolvedWhiteProfile }?.name
                ?: s.playerName.ifBlank { if (isAr) "اللاعب الأبيض" else "White Player" }
            playerColor == PieceColor.WHITE -> s.playerName
            else -> "${effectiveBot.botNameEn} (${effectiveBot.targetElo})"
        }

        val resolvedBlackName = when {
            blackPlayerName.isNotBlank() -> blackPlayerName
            effectiveTwoPlayer -> profiles.firstOrNull { it.id == resolvedBlackProfile }?.name
                ?: (if (isAr) "اللاعب الثاني" else "Player 2")
            playerColor == PieceColor.BLACK -> s.playerName
            else -> "${effectiveBot.botNameEn} (${effectiveBot.targetElo})"
        }

        val whiteMs = timeControl.initialSecondsWhite * 1000L
        val blackMs = timeControl.initialSecondsBlack * 1000L
        lowTimeAlertFiredWhite = false
        lowTimeAlertFiredBlack = false
        turnStartedMonoMs = monotonicMillis()

        val initialBlindfold = if (mode == GameModeType.BLINDFOLD_CHESS && blindfoldMode == BlindfoldVisibility.VISIBLE) {
            BlindfoldVisibility.SILHOUETTES_ONLY
        } else blindfoldMode

        val initialFlipped = if (effectiveTwoPlayer) {
            autoFlip2P && startBoard.sideToMove == PieceColor.BLACK
        } else {
            playerColor == PieceColor.BLACK
        }

        _matchState.value = ActiveMatchState(
            matchSessionId = newSessionId,
            mode = mode,
            isTwoPlayerSubMode = isTwoPlayerSubMode,
            initialFen = startBoard.toFen(),
            boardHistory = listOf(startBoard),
            playerColor = playerColor,
            whitePlayerName = resolvedWhiteName,
            blackPlayerName = resolvedBlackName,
            whiteProfileId = resolvedWhiteProfile,
            blackProfileId = resolvedBlackProfile,
            isBoardFlipped = initialFlipped,
            autoFlipTwoPlayer = autoFlip2P,
            passAndPlayHandoff = effectiveTwoPlayer && passAndPlayHandoff,
            botConfig = effectiveBot,
            timeControl = timeControl,
            whiteRemainingMs = whiteMs,
            blackRemainingMs = blackMs,
            currentTurnDelayRemMs = timeControl.delaySeconds * 1000L,
            blindfoldMode = initialBlindfold,
            survivalStage = survivalStage,
            activeOpeningDrill = openingDrill,
            activeEndgameDrill = endgameDrill,
            activeTournamentId = tournamentId,
            activeTournamentMatchId = tournamentMatchId
        )

        playSfx(ChessSoundEffect.GAME_START)

        viewModelScope.launch {
            container.engineService.newGame()
            persistCheckpoint()
        }

        if (timeControl.isTimed) {
            startMatchClockLoop()
        }

        navigateTo(if (mode == GameModeType.AI_COACH_MODE) AppScreenRoute.AI_COACH else AppScreenRoute.GAME)
        triggerBotMoveIfBotTurn()
    }

    /**
     * Rematch with consistent preservation of mode, time control, 2P profiles/orientation, and optional color swap (Bug K).
     */
    fun rematchCurrentGame(swapColors: Boolean = true) {
        val st = _matchState.value
        val nextColor = if (!st.isTwoPlayerMatch && swapColors) st.playerColor.opposite else st.playerColor
        val nextWhiteName = if (st.isTwoPlayerMatch && swapColors) st.blackPlayerName else st.whitePlayerName
        val nextBlackName = if (st.isTwoPlayerMatch && swapColors) st.whitePlayerName else st.blackPlayerName
        val nextWhiteProf = if (st.isTwoPlayerMatch && swapColors) st.blackProfileId else st.whiteProfileId
        val nextBlackProf = if (st.isTwoPlayerMatch && swapColors) st.whiteProfileId else st.blackProfileId

        startNewMatch(
            mode = st.mode,
            playerColor = nextColor,
            botConfig = st.botConfig,
            timeControl = st.timeControl,
            customFen = if (st.mode in setOf(GameModeType.CUSTOM_POSITION, GameModeType.CONTINUE_FROM_POSITION)) st.initialFen else null,
            blindfoldMode = st.blindfoldMode,
            autoFlip2P = st.autoFlipTwoPlayer,
            passAndPlayHandoff = st.passAndPlayHandoff,
            isTwoPlayerSubMode = st.isTwoPlayerSubMode,
            whitePlayerName = if (st.isTwoPlayerMatch) nextWhiteName else "",
            blackPlayerName = if (st.isTwoPlayerMatch) nextBlackName else "",
            whiteProfileId = nextWhiteProf,
            blackProfileId = nextBlackProf,
            survivalStage = st.survivalStage,
            openingDrill = st.activeOpeningDrill,
            endgameDrill = st.activeEndgameDrill
        )
    }

    fun resumeFromCheckpoint() {
        viewModelScope.launch {
            val cp = container.dao.getActiveCheckpoint() ?: return@launch
            val mode = runCatching { GameModeType.valueOf(cp.gameMode) }.getOrDefault(GameModeType.PLAY_VS_COMPUTER)
            val initBoard = runCatching { ChessBoard.fromFen(cp.initialFen, cp.isChess960) }
                .getOrDefault(ChessBoard.standardStartingBoard())
            val uciList = cp.uciMovesCsv.split(",").filter { it.isNotBlank() }
            val moveTimes = cp.moveTimesMsCsv.split(",").mapNotNull { it.toLongOrNull() }
            val boards = mutableListOf(initBoard)
            val moves = mutableListOf<Move>()
            val sans = mutableListOf<String>()
            var cur = initBoard
            for (u in uciList) {
                val mv = cur.findLegalMoveFromUci(u) ?: break
                sans.add(SanPgnCodec.moveToSan(cur, mv))
                cur = cur.makeMove(mv)
                moves.add(mv)
                boards.add(cur)
            }
            val classMap = runCatching {
                json.decodeFromString<List<ClassifiedMove>>(cp.classifiedMovesJson).associateBy { it.plyIndex }
            }.getOrDefault(emptyMap())
            val pColor = if (cp.playerColor == "BLACK") PieceColor.BLACK else PieceColor.WHITE
            val personality = runCatching { BotPersonality.valueOf(cp.botPersonality) }.getOrDefault(BotPersonality.HUMAN_LIKE_OPPONENT)

            val tcCat = runCatching { TimeControlCategory.valueOf(cp.timeControlCategory) }
                .getOrDefault(if (cp.useClock) TimeControlCategory.RAPID else TimeControlCategory.UNLIMITED)
            val tc = if (cp.useClock) {
                val initW = if (cp.initialSecondsWhite > 0) cp.initialSecondsWhite else (cp.whiteRemainingMs / 1000L).toInt().coerceAtLeast(60)
                val initB = if (cp.initialSecondsBlack > 0) cp.initialSecondsBlack else (cp.blackRemainingMs / 1000L).toInt().coerceAtLeast(60)
                TimeControlConfig(
                    label = cp.timeControlLabel.ifBlank { "${initW / 60}+${cp.incrementMs / 1000}" },
                    category = tcCat,
                    initialSecondsWhite = initW,
                    initialSecondsBlack = initB,
                    incrementSeconds = (cp.incrementMs / 1000L).toInt(),
                    delaySeconds = (cp.delayMs / 1000L).toInt()
                )
            } else TimeControlConfig.UNLIMITED

            val effective2P = (mode == GameModeType.LOCAL_2_PLAYERS || cp.isTwoPlayerSubMode)
            val restoredFlipped = if (effective2P && cp.autoFlipTwoPlayer) {
                boards.last().sideToMove == PieceColor.BLACK
            } else {
                cp.isBoardFlipped || (!effective2P && pColor == PieceColor.BLACK)
            }

            turnStartedMonoMs = monotonicMillis()
            _matchState.value = ActiveMatchState(
                matchSessionId = sessionCounter.incrementAndGet(),
                mode = mode,
                isTwoPlayerSubMode = cp.isTwoPlayerSubMode,
                initialFen = cp.initialFen,
                boardHistory = boards,
                moveHistory = moves,
                sanHistory = sans,
                moveTimeSpentMs = moveTimes,
                classifications = classMap,
                playerColor = pColor,
                whitePlayerName = cp.whitePlayerName,
                blackPlayerName = cp.blackPlayerName,
                whiteProfileId = cp.whiteProfileId,
                blackProfileId = cp.blackProfileId,
                isBoardFlipped = restoredFlipped,
                autoFlipTwoPlayer = cp.autoFlipTwoPlayer,
                passAndPlayHandoff = cp.passAndPlayHandoff,
                botConfig = BotConfig(cp.botElo, personality, cp.botThinkTimeMs),
                timeControl = tc,
                whiteRemainingMs = cp.whiteRemainingMs,
                blackRemainingMs = cp.blackRemainingMs,
                currentTurnDelayRemMs = tc.delaySeconds * 1000L,
                survivalStage = cp.survivalStage
            )
            if (tc.isTimed) startMatchClockLoop()
            navigateTo(if (mode == GameModeType.AI_COACH_MODE) AppScreenRoute.AI_COACH else AppScreenRoute.GAME)
            triggerBotMoveIfBotTurn()
        }
    }

    /**
     * Monotonic high-precision match clock loop (Fixes Bug H — immune to wall-clock jumps,
     * and pauses cleanly during Pass-and-Play handoff or What-If sandbox).
     */
    private fun startMatchClockLoop() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            var lastTickMono = monotonicMillis()
            while (isActive) {
                delay(100L)
                val nowMono = monotonicMillis()
                val elapsed = (nowMono - lastTickMono).coerceIn(0L, 500L)
                lastTickMono = nowMono

                val st = _matchState.value
                if (!st.timeControl.isTimed ||
                    st.isPaused ||
                    st.awaitingPassAndPlayHandoff ||
                    st.effectiveTermination.isGameOver ||
                    st.whatIfSandboxActive
                ) {
                    continue
                }
                if (st.currentTurnDelayRemMs > 0L) {
                    val remDelay = (st.currentTurnDelayRemMs - elapsed).coerceAtLeast(0L)
                    _matchState.update { it.copy(currentTurnDelayRemMs = remDelay) }
                    continue
                }

                if (st.currentBoard.sideToMove == PieceColor.WHITE) {
                    val nextW = (st.whiteRemainingMs - elapsed).coerceAtLeast(0L)
                    if (nextW in 1L..10_000L && !lowTimeAlertFiredWhite) {
                        lowTimeAlertFiredWhite = true
                        playSfx(ChessSoundEffect.CHECK)
                    }
                    if (nextW == 0L) {
                        onMatchTerminated(GameTermination.TIMEOUT_BLACK_WINS)
                    } else {
                        _matchState.update { it.copy(whiteRemainingMs = nextW) }
                    }
                } else {
                    val nextB = (st.blackRemainingMs - elapsed).coerceAtLeast(0L)
                    if (nextB in 1L..10_000L && !lowTimeAlertFiredBlack) {
                        lowTimeAlertFiredBlack = true
                        playSfx(ChessSoundEffect.CHECK)
                    }
                    if (nextB == 0L) {
                        onMatchTerminated(GameTermination.TIMEOUT_WHITE_WINS)
                    } else {
                        _matchState.update { it.copy(blackRemainingMs = nextB) }
                    }
                }
            }
        }
    }

    fun dismissPassAndPlayHandoff() {
        turnStartedMonoMs = monotonicMillis()
        _matchState.update { it.copy(awaitingPassAndPlayHandoff = false) }
    }

    fun setAutoFlipTwoPlayer(enabled: Boolean) {
        _matchState.update { st ->
            val nextFlipped = if (st.isTwoPlayerMatch && enabled) {
                st.currentBoard.sideToMove == PieceColor.BLACK
            } else st.isBoardFlipped
            st.copy(autoFlipTwoPlayer = enabled, isBoardFlipped = nextFlipped)
        }
        viewModelScope.launch { persistCheckpoint() }
    }

    fun setPassAndPlayHandoff(enabled: Boolean) {
        _matchState.update {
            it.copy(
                passAndPlayHandoff = enabled,
                awaitingPassAndPlayHandoff = if (!enabled) false else it.awaitingPassAndPlayHandoff
            )
        }
        updateSettings { it.copy(passAndPlayHandoff = enabled) }
        viewModelScope.launch { persistCheckpoint() }
    }

    fun toggleFullscreenBoard() {
        _matchState.update { it.copy(isFullscreenBoard = !it.isFullscreenBoard) }
    }

    fun onUserBoardMove(move: Move) {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver || st.isPaused || st.isBotThinking || st.awaitingPassAndPlayHandoff) return
        if (!st.whatIfSandboxActive && isBotControlledSide(st, st.currentBoard.sideToMove)) return

        val drillOp = st.activeOpeningDrill
        if (drillOp != null && !st.whatIfSandboxActive && st.moveHistory.size < drillOp.sanMoves.size) {
            val expectedSan = drillOp.sanMoves[st.moveHistory.size].trimEnd('+', '#')
            val actualSan = SanPgnCodec.moveToSan(st.currentBoard, move).trimEnd('+', '#')
            if (actualSan != expectedSan) {
                val isAr = settings.value.languageCode == "ar"
                _matchState.update {
                    it.copy(
                        statusBannerMessage = if (isAr) {
                            "في خط «${drillOp.nameAr}»، النقلة النظرية المطلوبة هي $expectedSan وليس $actualSan!"
                        } else {
                            "In ${drillOp.nameEn}, the book move here is $expectedSan (not $actualSan)!"
                        }
                    )
                }
                playSfx(ChessSoundEffect.BLUNDER)
                return
            }
        }

        executeCommittedMove(move, clearRedoStack = true, triggerBotAfter = true)
    }

    private fun executeCommittedMove(
        move: Move,
        clearRedoStack: Boolean = true,
        triggerBotAfter: Boolean = true
    ) {
        val st = _matchState.value
        val sessionId = st.matchSessionId
        val boardBefore = st.currentBoard
        val isCapture = boardBefore.pieceAt(move.to) != null || move.isEnPassant
        val san = SanPgnCodec.moveToSan(boardBefore, move)
        val boardAfter = runCatching { boardBefore.makeMove(move) }.getOrElse { return }
        val plyIndex = st.moveHistory.size

        val nowMono = monotonicMillis()
        val spentMs = (nowMono - turnStartedMonoMs).coerceAtLeast(50L)
        turnStartedMonoMs = nowMono

        val incMs = st.timeControl.incrementSeconds * 1000L
        val nextW = if (st.timeControl.isTimed && boardBefore.sideToMove == PieceColor.WHITE) st.whiteRemainingMs + incMs else st.whiteRemainingMs
        val nextB = if (st.timeControl.isTimed && boardBefore.sideToMove == PieceColor.BLACK) st.blackRemainingMs + incMs else st.blackRemainingMs

        val nextFlipped = if (st.isTwoPlayerMatch && st.autoFlipTwoPlayer) {
            boardAfter.sideToMove == PieceColor.BLACK
        } else st.isBoardFlipped

        val term = boardAfter.gameTermination()
        val showHandoff = st.isTwoPlayerMatch && st.passAndPlayHandoff && !term.isGameOver && !st.whatIfSandboxActive

        _matchState.update {
            it.copy(
                boardHistory = it.boardHistory + boardAfter,
                moveHistory = it.moveHistory + move,
                sanHistory = it.sanHistory + san,
                redoStack = if (clearRedoStack) emptyList() else it.redoStack,
                moveTimeSpentMs = it.moveTimeSpentMs + spentMs,
                whiteRemainingMs = nextW,
                blackRemainingMs = nextB,
                currentTurnDelayRemMs = it.timeControl.delaySeconds * 1000L,
                isBoardFlipped = nextFlipped,
                awaitingPassAndPlayHandoff = showHandoff,
                activeArrows = emptyList(),
                statusBannerMessage = null
            )
        }

        when {
            term == GameTermination.CHECKMATE_WHITE_WINS || term == GameTermination.CHECKMATE_BLACK_WINS -> playSfx(ChessSoundEffect.CHECKMATE)
            boardAfter.isInCheck() -> playSfx(ChessSoundEffect.CHECK)
            move.promotion != null -> playSfx(ChessSoundEffect.PROMOTION)
            move.isCastling -> playSfx(ChessSoundEffect.CASTLE)
            isCapture -> playSfx(ChessSoundEffect.CAPTURE)
            else -> playSfx(ChessSoundEffect.MOVE)
        }

        if (term.isGameOver && !st.whatIfSandboxActive) {
            onMatchTerminated(term)
        } else if (!st.whatIfSandboxActive) {
            viewModelScope.launch { persistCheckpoint() }
            if (triggerBotAfter) {
                triggerBotMoveIfBotTurn()
            }
        }

        // Session-guarded Asynchronous Live Move Classification & Coach Commentary (Fixes Bug I)
        viewModelScope.launch {
            val s = settings.value
            val sansAtMove = _matchState.value.sanHistory.take(plyIndex + 1)
            if (s.showLiveMoveClassification || st.mode == GameModeType.AI_COACH_MODE || st.whatIfSandboxActive) {
                val depthBudget = if (s.lowEffectsMode || s.performanceProfile == "LOW_POWER") 6 else 8
                val anaBefore = container.engineService.analyzeFixed(boardBefore.toFen(), depth = depthBudget, multiPv = 2, isChess960 = boardBefore.isChess960)
                val anaAfter = container.engineService.analyzeFixed(boardAfter.toFen(), depth = depthBudget, multiPv = 2, isChess960 = boardAfter.isChess960)

                // Verify session & ply are still current (not undone or replaced!)
                val checkSt = _matchState.value
                if (checkSt.matchSessionId != sessionId ||
                    checkSt.moveHistory.size <= plyIndex ||
                    checkSt.moveHistory[plyIndex] != move
                ) {
                    return@launch
                }

                val isBook = !boardBefore.isChess960 && container.openingRepository.isBookPrefix(sansAtMove)
                val prevClass = checkSt.classifications[plyIndex - 1]
                val prevBlunder = prevClass?.category in setOf(MoveCategory.BLUNDER, MoveCategory.MISTAKE)

                val classified = MoveClassifier.classifyMove(
                    plyIndex = plyIndex,
                    boardBefore = boardBefore,
                    move = move,
                    boardAfter = boardAfter,
                    analysisBefore = anaBefore,
                    analysisAfter = anaAfter,
                    isBookMove = isBook,
                    previousPlyOpponentBlundered = prevBlunder,
                    playerEstimatedElo = s.playerRatedElo
                )

                if (classified.category == MoveCategory.BRILLIANT) playSfx(ChessSoundEffect.BRILLIANT)
                else if (classified.category == MoveCategory.BLUNDER) playSfx(ChessSoundEffect.BLUNDER)

                val evalWhite = classified.evalAfterWhite
                _matchState.update { curSt ->
                    if (curSt.matchSessionId != sessionId ||
                        curSt.moveHistory.size <= plyIndex ||
                        curSt.moveHistory[plyIndex] != move
                    ) {
                        curSt
                    } else {
                        curSt.copy(
                            classifications = curSt.classifications + (plyIndex to classified),
                            liveEvalWhite = if (plyIndex == curSt.moveHistory.lastIndex) evalWhite else curSt.liveEvalWhite
                        )
                    }
                }

                val wasPlayerMove = (boardBefore.sideToMove == st.playerColor) || st.isTwoPlayerMatch || st.whatIfSandboxActive
                if (wasPlayerMove && (st.mode == GameModeType.AI_COACH_MODE || st.whatIfSandboxActive || classified.category in setOf(MoveCategory.BLUNDER, MoveCategory.BRILLIANT, MoveCategory.MISS))) {
                    val coachLevel = runCatching { CoachExplanationLevel.valueOf(s.coachLevel) }.getOrDefault(CoachExplanationLevel.INTERMEDIATE)
                    val perfProfile = runCatching { PerformanceProfile.valueOf(s.performanceProfile) }.getOrDefault(PerformanceProfile.BALANCED)
                    val isAr = s.languageCode == "ar"
                    val feedback = container.coachEngine.evaluatePlayedMove(
                        boardBefore = boardBefore,
                        move = move,
                        boardAfter = boardAfter,
                        classified = classified,
                        analysisBefore = anaBefore,
                        analysisAfter = anaAfter,
                        level = coachLevel,
                        performanceProfile = perfProfile,
                        isArabic = isAr
                    )
                    _matchState.update { curSt ->
                        if (curSt.matchSessionId == sessionId) curSt.copy(latestCoachFeedback = feedback) else curSt
                    }

                    if (s.voiceCoachEnabled && (st.mode == GameModeType.AI_COACH_MODE || _currentRoute.value == AppScreenRoute.AI_COACH)) {
                        container.voiceCoach.speak(
                            text = if (isAr) feedback.explanationAr else feedback.explanationEn,
                            isArabic = isAr,
                            enabled = true
                        )
                    }

                    if (!st.isTwoPlayerMatch && classified.category in setOf(MoveCategory.INACCURACY, MoveCategory.MISTAKE, MoveCategory.BLUNDER, MoveCategory.MISS)) {
                        val key = feedback.primaryConcept.name
                        val existing = container.dao.getMistakeByKey(key)
                        container.dao.upsertMistakeMemory(
                            CoachMistakeMemoryEntity(
                                conceptKey = key,
                                mistakeCount = (existing?.mistakeCount ?: 0) + 1,
                                lastSeenEpochMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
    }

    private fun isBotControlledSide(state: ActiveMatchState, side: PieceColor): Boolean {
        if (state.isTwoPlayerMatch || state.mode == GameModeType.CUSTOM_POSITION) return false
        return side != state.playerColor
    }

    private fun triggerBotMoveIfBotTurn() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver || st.whatIfSandboxActive) return
        if (!isBotControlledSide(st, st.currentBoard.sideToMove)) return

        val expectedSession = st.matchSessionId
        botMoveJob?.cancel()
        botMoveJob = viewModelScope.launch {
            _matchState.update { it.copy(isBotThinking = true) }
            delay(200L)

            val latestSt = _matchState.value
            if (latestSt.matchSessionId != expectedSession || latestSt.effectiveTermination.isGameOver) {
                _matchState.update { it.copy(isBotThinking = false) }
                return@launch
            }
            val board = latestSt.currentBoard

            val drillOp = latestSt.activeOpeningDrill
            if (drillOp != null && latestSt.moveHistory.size < drillOp.sanMoves.size) {
                val bookReplySan = drillOp.sanMoves[latestSt.moveHistory.size]
                val bookMv = SanPgnCodec.parseSan(board, bookReplySan)
                _matchState.update { it.copy(isBotThinking = false) }
                if (bookMv != null) {
                    executeCommittedMove(bookMv)
                    if (_matchState.value.moveHistory.size >= drillOp.sanMoves.size) {
                        val isAr = settings.value.languageCode == "ar"
                        _matchState.update {
                            it.copy(
                                statusBannerMessage = if (isAr) "أحسنت! أتممت الخط النظري لافتتاحية «${drillOp.nameAr}» — يمكنك متابعة المباراة!"
                                else "Great! Completed book line of ${drillOp.nameEn} — continue playing freely!"
                            )
                        }
                    }
                    return@launch
                }
            }

            val continuations = if (!board.isChess960 && board.fullMoveNumber <= 10) {
                container.openingRepository.getContinuations(latestSt.sanHistory).mapNotNull { stat ->
                    SanPgnCodec.parseSan(board, stat.nextSan)?.toUci(false)
                }
            } else emptyList()

            val adaptiveOffset = if (latestSt.botConfig.personality == BotPersonality.ADAPTIVE_OPPONENT) {
                settings.value.adaptiveBotOffset
            } else 0

            val chosen = container.engineService.chooseBotMove(
                board = board,
                botConfig = latestSt.botConfig,
                bookMoveCandidatesUci = continuations,
                adaptiveEloOffset = adaptiveOffset
            )
            _matchState.update { it.copy(isBotThinking = false) }
            if (chosen != null && _matchState.value.matchSessionId == expectedSession) {
                executeCommittedMove(chosen)
            }
        }
    }

    private fun onMatchTerminated(termination: GameTermination) {
        clockJob?.cancel()
        botMoveJob?.cancel()
        _matchState.update {
            it.copy(
                manualTermination = termination,
                isBotThinking = false,
                awaitingPassAndPlayHandoff = false
            )
        }

        val st = _matchState.value
        val resultPgn = termination.pgnResult()
        val isDraw = resultPgn == "1/2-1/2"
        val playerWon = !st.isTwoPlayerMatch && (
            (resultPgn == "1-0" && st.playerColor == PieceColor.WHITE) ||
                (resultPgn == "0-1" && st.playerColor == PieceColor.BLACK)
            )

        when {
            st.isTwoPlayerMatch -> playSfx(if (isDraw) ChessSoundEffect.DRAW else ChessSoundEffect.VICTORY)
            playerWon -> playSfx(ChessSoundEffect.VICTORY)
            isDraw -> playSfx(ChessSoundEffect.DRAW)
            else -> playSfx(ChessSoundEffect.DEFEAT)
        }

        viewModelScope.launch {
            container.dao.clearActiveCheckpoint()
            val archivedId = saveFinishedMatchToArchive(_matchState.value, termination)

            // If this match belongs to an active Offline Tournament, record its official result!
            if (st.activeTournamentId != null && st.activeTournamentMatchId != null) {
                applyResultToTournament(st.activeTournamentId, st.activeTournamentMatchId, resultPgn, archivedId)
            }

            // CRITICAL FIX (Bug C): Separate Local 2-Player profile stats from Single-Player Bot Elo/XP!
            if (st.isTwoPlayerMatch) {
                updateLocalTwoPlayerProfilesAfterMatch(st, resultPgn)
                recordDailyActivity(gamesDelta = 1, puzzlesDelta = 0, xpDelta = 15, ratingSnapshot = settings.value.playerRatedElo)
            } else {
                val s = settings.value
                val scoreActual = if (playerWon) 1.0 else if (isDraw) 0.5 else 0.0
                val oppElo = st.botConfig.targetElo
                val expected = 1.0 / (1.0 + 10.0.pow((oppElo - s.playerRatedElo) / 400.0))
                val kFactor = if (st.mode == GameModeType.RATED_PRACTICE) 32 else 14
                val newRatedElo = (s.playerRatedElo + kFactor * (scoreActual - expected)).roundToInt().coerceIn(100, 3100)

                val adaptiveDelta = if (st.botConfig.personality == BotPersonality.ADAPTIVE_OPPONENT) {
                    if (playerWon) 45 else if (isDraw) 5 else -35
                } else 0
                val xpGain = if (playerWon) 35 else if (isDraw) 20 else 10

                updateSettings {
                    it.copy(
                        playerRatedElo = newRatedElo,
                        adaptiveBotOffset = (it.adaptiveBotOffset + adaptiveDelta).coerceIn(-400, 600),
                        totalXp = it.totalXp + xpGain
                    )
                }
                // Sync active LocalProfile as well
                container.dao.getLocalProfileById(s.activeProfileId)?.let { prof ->
                    container.dao.upsertLocalProfile(
                        prof.copy(
                            localEstimatedElo = newRatedElo,
                            gamesPlayed = prof.gamesPlayed + 1,
                            wins = prof.wins + (if (playerWon) 1 else 0),
                            draws = prof.draws + (if (isDraw) 1 else 0),
                            losses = prof.losses + (if (!playerWon && !isDraw) 1 else 0),
                            totalXp = prof.totalXp + xpGain
                        )
                    )
                }
                recordDailyActivity(gamesDelta = 1, puzzlesDelta = 0, xpDelta = xpGain, ratingSnapshot = newRatedElo)
            }
        }
    }

    private suspend fun updateLocalTwoPlayerProfilesAfterMatch(st: ActiveMatchState, resultCode: String) {
        val wProf = st.whiteProfileId?.let { container.dao.getLocalProfileById(it) }
        val bProf = st.blackProfileId?.let { container.dao.getLocalProfileById(it) }
        val wScore = when (resultCode) {
            "1-0" -> 1.0
            "0-1" -> 0.0
            else -> 0.5
        }
        val bScore = 1.0 - wScore
        val wElo = wProf?.localEstimatedElo ?: 1200
        val bElo = bProf?.localEstimatedElo ?: 1200

        if (wProf != null) {
            val expW = 1.0 / (1.0 + 10.0.pow((bElo - wElo) / 400.0))
            val nextEloW = (wElo + 16 * (wScore - expW)).roundToInt().coerceIn(100, 3100)
            container.dao.upsertLocalProfile(
                wProf.copy(
                    localEstimatedElo = nextEloW,
                    gamesPlayed = wProf.gamesPlayed + 1,
                    wins = wProf.wins + (if (resultCode == "1-0") 1 else 0),
                    draws = wProf.draws + (if (resultCode == "1/2-1/2") 1 else 0),
                    losses = wProf.losses + (if (resultCode == "0-1") 1 else 0),
                    totalXp = wProf.totalXp + (if (resultCode == "1-0") 25 else 15)
                )
            )
        }
        if (bProf != null && bProf.id != wProf?.id) {
            val expB = 1.0 / (1.0 + 10.0.pow((wElo - bElo) / 400.0))
            val nextEloB = (bElo + 16 * (bScore - expB)).roundToInt().coerceIn(100, 3100)
            container.dao.upsertLocalProfile(
                bProf.copy(
                    localEstimatedElo = nextEloB,
                    gamesPlayed = bProf.gamesPlayed + 1,
                    wins = bProf.wins + (if (resultCode == "0-1") 1 else 0),
                    draws = bProf.draws + (if (resultCode == "1/2-1/2") 1 else 0),
                    losses = bProf.losses + (if (resultCode == "1-0") 1 else 0),
                    totalXp = bProf.totalXp + (if (resultCode == "0-1") 25 else 15)
                )
            )
        }
    }

    private suspend fun saveFinishedMatchToArchive(st: ActiveMatchState, term: GameTermination): Long? {
        if (st.moveHistory.isEmpty()) return null
        val s = settings.value
        val isAr = s.languageCode == "ar"
        val (whiteName, blackName) = MatchHistoryReducer.resolvePlayerNames(st, s.playerName, isAr)

        val today = LocalDate.now().toString().replace('-', '.')
        val pgn = SanPgnCodec.exportPgn(
            white = whiteName,
            black = blackName,
            date = today,
            event = "SHAHMAT ${st.mode.titleEn}",
            initialFen = st.initialFen,
            isChess960 = st.currentBoard.isChess960,
            moves = st.moveHistory,
            termination = term
        )

        val opening = if (!st.currentBoard.isChess960) container.openingRepository.identifyOpening(st.sanHistory) else null
        val allClassified = st.classifications.values.sortedBy { it.plyIndex }
        val wAcc = MoveClassifier.computeAccuracyScore(allClassified.filter { it.plyIndex % 2 == 0 })
        val bAcc = MoveClassifier.computeAccuracyScore(allClassified.filter { it.plyIndex % 2 == 1 })

        return container.dao.insertSavedGame(
            SavedGameEntity(
                createdAtEpochMs = System.currentTimeMillis(),
                gameMode = st.mode.name,
                whiteName = whiteName,
                blackName = blackName,
                playerColor = if (st.isTwoPlayerMatch) "BOTH" else st.playerColor.name,
                botElo = if (st.isTwoPlayerMatch) null else st.botConfig.targetElo,
                botPersonality = if (st.isTwoPlayerMatch) null else st.botConfig.personality.name,
                initialFen = st.initialFen,
                finalFen = st.currentBoard.toFen(),
                isChess960 = st.currentBoard.isChess960,
                uciMovesCsv = st.moveHistory.joinToString(",") { it.toUci(st.currentBoard.isChess960) },
                sanMovesCsv = st.sanHistory.joinToString(","),
                pgnText = pgn,
                resultCode = term.pgnResult(),
                terminationName = term.name,
                openingEco = opening?.eco ?: if (st.currentBoard.isChess960) "960" else "A00",
                openingNameEn = opening?.nameEn ?: "Open Game",
                openingNameAr = opening?.nameAr ?: "مباراة حرة",
                whiteAccuracy = wAcc,
                blackAccuracy = bAcc,
                classifiedMovesJson = json.encodeToString(allClassified),
                timeControlLabel = st.timeControl.label,
                moveTimesMsCsv = st.moveTimeSpentMs.joinToString(","),
                whiteProfileId = st.whiteProfileId,
                blackProfileId = st.blackProfileId
            )
        )
    }

    suspend fun persistCheckpoint() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver || st.moveHistory.isEmpty() || st.whatIfSandboxActive) return
        val allClassified = st.classifications.values.sortedBy { it.plyIndex }
        container.dao.saveActiveCheckpoint(
            ActiveGameCheckpointEntity(
                updatedAtEpochMs = System.currentTimeMillis(),
                gameMode = st.mode.name,
                initialFen = st.initialFen,
                currentFen = st.currentBoard.toFen(),
                isChess960 = st.currentBoard.isChess960,
                playerColor = st.playerColor.name,
                botElo = st.botConfig.targetElo,
                botPersonality = st.botConfig.personality.name,
                botThinkTimeMs = st.botConfig.thinkTimeMs,
                uciMovesCsv = st.moveHistory.joinToString(",") { it.toUci(st.currentBoard.isChess960) },
                moveTimesMsCsv = st.moveTimeSpentMs.joinToString(","),
                classifiedMovesJson = json.encodeToString(allClassified),
                whiteRemainingMs = st.whiteRemainingMs,
                blackRemainingMs = st.blackRemainingMs,
                incrementMs = st.timeControl.incrementSeconds * 1000L,
                delayMs = st.timeControl.delaySeconds * 1000L,
                useClock = st.timeControl.isTimed,
                survivalStage = st.survivalStage,
                autoFlipTwoPlayer = st.autoFlipTwoPlayer,
                isBoardFlipped = st.isBoardFlipped,
                passAndPlayHandoff = st.passAndPlayHandoff,
                whitePlayerName = st.whitePlayerName,
                blackPlayerName = st.blackPlayerName,
                whiteProfileId = st.whiteProfileId,
                blackProfileId = st.blackProfileId,
                timeControlLabel = st.timeControl.label,
                timeControlCategory = st.timeControl.category.name,
                initialSecondsWhite = st.timeControl.initialSecondsWhite,
                initialSecondsBlack = st.timeControl.initialSecondsBlack,
                isTwoPlayerSubMode = st.isTwoPlayerSubMode
            )
        )
    }

    // ========================================================================
    // GAME MANAGEMENT CONTROLS (Undo, Redo, Flip, Pause, Draw, Resign, Export)
    // ========================================================================

    fun undoMove() {
        botMoveJob?.cancel()
        val st = _matchState.value
        if (st.moveHistory.isEmpty()) return
        val nextState = MatchHistoryReducer.undo(st)
        turnStartedMonoMs = monotonicMillis()
        _matchState.value = nextState
        viewModelScope.launch {
            if (nextState.moveHistory.isEmpty()) container.dao.clearActiveCheckpoint()
            else persistCheckpoint()
        }
    }

    fun redoMove() {
        val st = _matchState.value
        val (movesToReplay, remainingRedo) = MatchHistoryReducer.extractValidRedoMoves(st)
        if (movesToReplay.isEmpty()) {
            if (st.redoStack.isNotEmpty()) _matchState.update { it.copy(redoStack = emptyList()) }
            return
        }
        _matchState.update { it.copy(redoStack = remainingRedo) }
        for ((idx, mv) in movesToReplay.withIndex()) {
            val isLast = idx == movesToReplay.lastIndex
            executeCommittedMove(mv, clearRedoStack = false, triggerBotAfter = isLast)
        }
    }

    fun flipBoard() {
        _matchState.update { it.copy(isBoardFlipped = !it.isBoardFlipped) }
        viewModelScope.launch { persistCheckpoint() }
    }

    fun togglePause() {
        turnStartedMonoMs = monotonicMillis()
        _matchState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun resignMatch() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver) return
        val loser = if (st.isTwoPlayerMatch) st.currentBoard.sideToMove else st.playerColor
        val term = if (loser == PieceColor.WHITE) GameTermination.RESIGNATION_BLACK_WINS else GameTermination.RESIGNATION_WHITE_WINS
        onMatchTerminated(term)
    }

    fun offerDraw() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver) return
        if (st.isTwoPlayerMatch) {
            onMatchTerminated(GameTermination.DRAW_AGREEMENT)
            return
        }
        val botColor = st.playerColor.opposite
        val whiteCp = st.liveEvalWhite.centipawns ?: 0
        val botCp = if (botColor == PieceColor.WHITE) whiteCp else -whiteCp
        val isAr = settings.value.languageCode == "ar"
        if (st.currentBoard.fullMoveNumber >= 10 && botCp <= 45) {
            onMatchTerminated(GameTermination.DRAW_AGREEMENT)
        } else {
            _matchState.update {
                it.copy(
                    statusBannerMessage = if (isAr) "رفض البوت عرض التعادل ويرغب في مواصلة اللعب!" else "The bot declined the draw offer!"
                )
            }
        }
    }

    fun setStatusBanner(message: String?) {
        _matchState.update { it.copy(statusBannerMessage = message) }
    }

    /**
     * Exports PGN with consistent 1P and 2P player names (Fixes Bug B).
     */
    fun exportCurrentMatchPgn(): String {
        val st = _matchState.value
        val s = settings.value
        val (whiteName, blackName) = MatchHistoryReducer.resolvePlayerNames(st, s.playerName, s.languageCode == "ar")
        return SanPgnCodec.exportPgn(
            white = whiteName,
            black = blackName,
            date = LocalDate.now().toString().replace('-', '.'),
            event = "SHAHMAT ${st.mode.titleEn}",
            initialFen = st.initialFen,
            isChess960 = st.currentBoard.isChess960,
            moves = st.moveHistory,
            termination = st.effectiveTermination
        )
    }

    fun sharePgnFile(context: Context, pgnContent: String) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "shahmat_game_${System.currentTimeMillis()}.pgn")
            file.writeText(pgnContent)
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/x-chess-pgn"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, pgnContent)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share PGN"))
        }
    }

    fun setBlindfoldVisibility(mode: BlindfoldVisibility) {
        _matchState.update { it.copy(blindfoldMode = mode) }
    }

    fun peekBlindfoldBoard3Seconds() {
        val prev = _matchState.value.blindfoldMode
        if (prev == BlindfoldVisibility.VISIBLE) return
        viewModelScope.launch {
            _matchState.update { it.copy(blindfoldMode = BlindfoldVisibility.VISIBLE) }
            delay(3000L)
            _matchState.update { it.copy(blindfoldMode = prev) }
        }
    }

    // ========================================================================
    // AI COACH TOOLS
    // ========================================================================

    fun requestCoachHint() {
        viewModelScope.launch {
            val b = _matchState.value.currentBoard
            val isAr = settings.value.languageCode == "ar"
            val (en, ar) = container.coachEngine.generateHint(b, b.isChess960)
            val msg = if (isAr) ar else en
            _matchState.update { it.copy(statusBannerMessage = msg) }
            if (settings.value.voiceCoachEnabled) {
                container.voiceCoach.speak(msg, isAr, true)
            }
        }
    }

    fun showCoachBestMoveArrow() {
        viewModelScope.launch {
            val b = _matchState.value.currentBoard
            val res = container.engineService.analyzeFixed(b.toFen(), depth = 11, multiPv = 1, isChess960 = b.isChess960)
            val uci = res.bestMoveUci ?: return@launch
            val mv = b.findLegalMoveFromUci(uci) ?: return@launch
            val san = SanPgnCodec.moveToSan(b, mv)
            val isAr = settings.value.languageCode == "ar"
            _matchState.update {
                it.copy(
                    activeArrows = listOf(BoardArrow(mv.from, mv.to, Color(0xDD10B981))),
                    statusBannerMessage = if (isAr) "أفضل نقلة مقترحة: $san (${res.primaryEval.formattedString()})"
                    else "Best Move: $san (${res.primaryEval.formattedString()})"
                )
            }
        }
    }

    fun findOpponentThreatTool() {
        viewModelScope.launch {
            val b = _matchState.value.currentBoard
            val isAr = settings.value.languageCode == "ar"
            val (en, ar) = container.coachEngine.findOpponentThreat(b)
            _matchState.update { it.copy(statusBannerMessage = if (isAr) ar else en) }
        }
    }

    fun toggleWhatIfSandbox() {
        val st = _matchState.value
        val isAr = settings.value.languageCode == "ar"
        if (!st.whatIfSandboxActive) {
            botMoveJob?.cancel()
            _matchState.update {
                it.copy(
                    whatIfSandboxActive = true,
                    preSandboxHistorySnapshot = it.boardHistory,
                    preSandboxMovesSnapshot = it.moveHistory,
                    statusBannerMessage = if (isAr) "وضع «ماذا لو؟» مفعّل: جرّب أي نقلات بحرية، ثم اضغط إنهاء للعودة للمباراة!"
                    else "What-If Sandbox Active: Try any line freely, then tap Exit Sandbox to return!"
                )
            }
        } else {
            val restoreBoards = st.preSandboxHistorySnapshot ?: st.boardHistory
            val restoreMoves = st.preSandboxMovesSnapshot ?: st.moveHistory
            var b = ChessBoard.fromFen(st.initialFen, st.currentBoard.isChess960)
            val sans = restoreMoves.map { mv -> SanPgnCodec.moveToSan(b, mv).also { b = b.makeMove(mv) } }
            _matchState.update {
                it.copy(
                    whatIfSandboxActive = false,
                    boardHistory = restoreBoards,
                    moveHistory = restoreMoves,
                    sanHistory = sans,
                    preSandboxHistorySnapshot = null,
                    preSandboxMovesSnapshot = null,
                    statusBannerMessage = if (isAr) "تمت استعادة موقف المباراة الأصلي." else "Restored original match position."
                )
            }
        }
    }

    fun continueVariationStep() {
        viewModelScope.launch {
            if (!_matchState.value.whatIfSandboxActive) {
                toggleWhatIfSandbox()
            }
            val b = _matchState.value.currentBoard
            val res = container.engineService.analyzeFixed(b.toFen(), depth = 10, multiPv = 1, isChess960 = b.isChess960)
            val bestMv = res.bestMoveUci?.let { b.findLegalMoveFromUci(it) } ?: return@launch
            executeCommittedMove(bestMv)
        }
    }

    fun askCoachQuestion(question: String) {
        if (question.isBlank()) return
        val isAr = settings.value.languageCode == "ar"
        val userLabel = if (isAr) "أنت" else "You"
        val coachLabel = if (isAr) "المدرب الذكي" else "AI Coach"
        _matchState.update {
            it.copy(coachChatMessages = it.coachChatMessages + (userLabel to question))
        }
        viewModelScope.launch {
            val answer = container.coachEngine.answerFreeQuestion(
                question = question,
                board = _matchState.value.currentBoard,
                isArabic = isAr
            )
            _matchState.update {
                it.copy(coachChatMessages = it.coachChatMessages + (coachLabel to answer))
            }
            if (settings.value.voiceCoachEnabled) {
                container.voiceCoach.speak(answer, isAr, true)
            }
        }
    }

    // ========================================================================
    // POST-GAME REVIEW & ADVANCED INTERACTIVE ANALYSIS (Part 9 & Part 13.4)
    // ========================================================================

    fun launchPostGameReview(
        initialFen: String = _matchState.value.initialFen,
        moves: List<Move> = _matchState.value.moveHistory,
        isChess960: Boolean = _matchState.value.currentBoard.isChess960,
        existingClass: List<ClassifiedMove>? = _matchState.value.classifications.values.sortedBy { it.plyIndex }
            .takeIf { it.size == _matchState.value.moveHistory.size },
        moveTimesMs: List<Long> = _matchState.value.moveTimeSpentMs
    ) {
        navigateTo(AppScreenRoute.GAME_REVIEW)
        viewModelScope.launch {
            _isReviewLoading.value = true
            val report = container.gameReviewEngine.reviewGame(
                initialFen = initialFen,
                moves = moves,
                isChess960 = isChess960,
                existingClassifications = existingClass,
                reviewDepth = 9,
                referenceOpponentElo = _matchState.value.botConfig.targetElo,
                moveTimesMs = moveTimesMs
            )
            _reviewReport.value = report
            _isReviewLoading.value = false
        }
    }

    fun launchArchiveGameReview(saved: SavedGameEntity) {
        var b = ChessBoard.fromFen(saved.initialFen, saved.isChess960)
        val moves = mutableListOf<Move>()
        for (u in saved.uciMovesCsv.split(",").filter { it.isNotBlank() }) {
            val mv = b.findLegalMoveFromUci(u) ?: break
            moves.add(mv)
            b = b.makeMove(mv)
        }
        val moveTimes = saved.moveTimesMsCsv.split(",").mapNotNull { it.toLongOrNull() }
        val cached = runCatching { json.decodeFromString<List<ClassifiedMove>>(saved.classifiedMovesJson) }
            .getOrNull()?.takeIf { it.size == moves.size }
        launchPostGameReview(saved.initialFen, moves, saved.isChess960, cached, moveTimes)
    }

    fun retryFromReviewPly(report: FullGameReviewReport, plyIndex: Int, coachMode: Boolean = true) {
        var b = ChessBoard.fromFen(report.initialFen, report.ecoCode == "960")
        for (i in 0 until plyIndex) {
            val uci = report.classifiedMoves.getOrNull(i)?.moveUci ?: break
            val mv = b.findLegalMoveFromUci(uci) ?: break
            b = b.makeMove(mv)
        }
        startNewMatch(
            mode = if (coachMode) GameModeType.AI_COACH_MODE else GameModeType.CONTINUE_FROM_POSITION,
            playerColor = b.sideToMove,
            botConfig = _matchState.value.botConfig,
            customFen = b.toFen()
        )
    }

    fun openAnalysisBoard(fen: String = ChessBoard.START_FEN, pgnText: String? = null) {
        val (initFen, boards, moves, sans) = if (pgnText != null) {
            val parsed = SanPgnCodec.parsePgn(pgnText)
            var b = ChessBoard.fromFen(parsed.initialFen)
            val bList = mutableListOf(b)
            parsed.moves.forEach { mv -> b = b.makeMove(mv); bList.add(b) }
            Quad(parsed.initialFen, bList, parsed.moves, parsed.sanMoves)
        } else {
            val b = runCatching { ChessBoard.fromFen(fen) }.getOrDefault(ChessBoard.standardStartingBoard())
            Quad(b.toFen(), listOf(b), emptyList(), emptyList())
        }

        _analysisState.value = AnalysisBoardState(
            initialFen = initFen,
            boardHistory = boards,
            moveHistory = moves,
            sanHistory = sans,
            cursorIndex = boards.lastIndex
        )
        navigateTo(AppScreenRoute.ANALYSIS)
        restartLiveAnalysisStream()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun onAnalysisBoardMove(move: Move) {
        val st = _analysisState.value
        // If branching off an earlier ply when a main line already exists, automatically save the previous branch!
        val updatedBranches = if (st.cursorIndex < st.sanHistory.size) {
            val branchLabel = "Line ${st.savedVariations.size + 1} (from ply ${st.cursorIndex})"
            (st.savedVariations + (branchLabel to st.sanHistory)).takeLast(8)
        } else st.savedVariations

        val cur = st.viewedBoard
        val san = SanPgnCodec.moveToSan(cur, move)
        val next = cur.makeMove(move)
        val trimmedBoards = st.boardHistory.take(st.cursorIndex + 1) + next
        val trimmedMoves = st.moveHistory.take(st.cursorIndex) + move
        val trimmedSans = st.sanHistory.take(st.cursorIndex) + san
        _analysisState.update {
            it.copy(
                boardHistory = trimmedBoards,
                moveHistory = trimmedMoves,
                sanHistory = trimmedSans,
                cursorIndex = trimmedBoards.lastIndex,
                savedVariations = updatedBranches,
                userHighlightedSquares = emptySet(),
                userArrows = emptyList()
            )
        }
        playSfx(ChessSoundEffect.MOVE)
        restartLiveAnalysisStream()
    }

    fun stepAnalysisCursor(newIndex: Int) {
        val st = _analysisState.value
        val clamped = newIndex.coerceIn(0, st.boardHistory.lastIndex)
        _analysisState.update { it.copy(cursorIndex = clamped) }
        restartLiveAnalysisStream()
    }

    fun flipAnalysisBoard() {
        _analysisState.update { it.copy(isFlipped = !it.isFlipped) }
    }

    fun toggleAnalysisSquareHighlight(sq: Square) {
        _analysisState.update { st ->
            val next = if (sq in st.userHighlightedSquares) st.userHighlightedSquares - sq else st.userHighlightedSquares + sq
            st.copy(userHighlightedSquares = next)
        }
    }

    fun addOrToggleAnalysisArrow(from: Square, to: Square) {
        if (from == to) return
        _analysisState.update { st ->
            val exists = st.userArrows.any { it.from == from && it.to == to }
            val next = if (exists) st.userArrows.filterNot { it.from == from && it.to == to }
            else st.userArrows + BoardArrow(from, to, Color(0xDDF59E0B))
            st.copy(userArrows = next)
        }
    }

    fun clearAnalysisAnnotations() {
        _analysisState.update { it.copy(userHighlightedSquares = emptySet(), userArrows = emptyList()) }
    }

    fun setAnalysisMoveComment(plyIndex: Int, comment: String) {
        _analysisState.update { st ->
            val next = st.moveComments.toMutableMap()
            if (comment.isBlank()) next.remove(plyIndex) else next[plyIndex] = comment.trim()
            st.copy(moveComments = next)
        }
    }

    fun exportAnnotatedAnalysisPgn(): String {
        val st = _analysisState.value
        val sb = StringBuilder()
        sb.appendLine("[Event \"SHAHMAT Analysis Study\"]")
        sb.appendLine("[Site \"Offline\"]")
        sb.appendLine("[Date \"${LocalDate.now().toString().replace('-', '.')}\"]")
        if (st.initialFen != ChessBoard.START_FEN) {
            sb.appendLine("[SetUp \"1\"]")
            sb.appendLine("[FEN \"${st.initialFen}\"]")
        }
        sb.appendLine()
        for (i in st.sanHistory.indices) {
            if (i % 2 == 0) sb.append("${(i / 2) + 1}. ")
            sb.append(st.sanHistory[i]).append(' ')
            st.moveComments[i + 1]?.let { c ->
                sb.append("{ ").append(c.replace('}', ')')).append(" } ")
            }
        }
        if (st.savedVariations.isNotEmpty()) {
            sb.append("{ Variations: ")
            sb.append(st.savedVariations.joinToString(" | ") { "${it.first}: ${it.second.joinToString(" ")}" })
            sb.append(" } ")
        }
        sb.append("*")
        return sb.toString().trim()
    }

    fun saveCurrentAnalysisPosition(title: String) {
        if (title.isBlank()) return
        val st = _analysisState.value
        viewModelScope.launch {
            container.dao.upsertSavedPosition(
                SavedAnalysisPositionEntity(
                    title = title.trim(),
                    fen = st.viewedBoard.toFen(),
                    pgnWithAnnotations = exportAnnotatedAnalysisPgn(),
                    arrowsCsv = st.userArrows.joinToString(",") { "${it.from.toAlgebraic()}-${it.to.toAlgebraic()}" },
                    highlightedSquaresCsv = st.userHighlightedSquares.joinToString(",") { it.toAlgebraic() },
                    userComment = st.moveComments[st.cursorIndex].orEmpty()
                )
            )
        }
    }

    fun loadSavedAnalysisPosition(saved: SavedAnalysisPositionEntity) {
        openAnalysisBoard(fen = saved.fen)
        val sqs = saved.highlightedSquaresCsv.split(",").mapNotNull { Square.fromAlgebraic(it) }.toSet()
        val arrs = saved.arrowsCsv.split(",").mapNotNull { token ->
            val parts = token.split("-")
            if (parts.size == 2) {
                val f = Square.fromAlgebraic(parts[0])
                val t = Square.fromAlgebraic(parts[1])
                if (f != null && t != null) BoardArrow(f, t, Color(0xDDF59E0B)) else null
            } else null
        }
        _analysisState.update {
            it.copy(
                userHighlightedSquares = sqs,
                userArrows = arrs,
                moveComments = if (saved.userComment.isNotBlank()) mapOf(0 to saved.userComment) else emptyMap()
            )
        }
    }

    fun deleteSavedAnalysisPosition(id: Long) {
        viewModelScope.launch { container.dao.deleteSavedPosition(id) }
    }

    fun updateAnalysisDepthAndMultiPv(depth: Int, multiPv: Int) {
        _analysisState.update { it.copy(targetDepth = depth.coerceIn(4, 24), multiPv = multiPv.coerceIn(1, 5)) }
        restartLiveAnalysisStream()
    }

    fun generatePuzzleFromCurrentAnalysis() {
        viewModelScope.launch {
            val st = _analysisState.value
            val idx = st.cursorIndex
            val isAr = settings.value.languageCode == "ar"
            if (idx < 1) {
                _analysisState.update {
                    it.copy(generatedPuzzleBanner = if (isAr) "العب نقلة واحدة على الأقل لتوليد لغز تكتيكي منها." else "Make at least one move to test puzzle generation.")
                }
                return@launch
            }
            val preFen = st.boardHistory[idx - 1].toFen()
            val lastMvUci = st.moveHistory[idx - 1].toUci()
            val generated = container.puzzleRepository.generateVerifiedPuzzleFromPosition(preFen, lastMvUci)
            if (generated != null) {
                loadSpecificPuzzle(generated, PuzzlePlaySubMode.STANDARD)
                navigateTo(AppScreenRoute.PUZZLES)
            } else {
                _analysisState.update {
                    it.copy(
                        generatedPuzzleBanner = if (isAr) "هذا الوضع لا يحتوي على ضربة تكتيكية وحيدة حاسمة (يتطلب فرق تقييم ≥ 2.0 بيدق)."
                        else "Position lacks a unique winning tactic (requires PV1 - PV2 >= +2.0 pawns)."
                    )
                }
            }
        }
    }

    private fun restartLiveAnalysisStream() {
        analysisStreamJob?.cancel()
        val st = _analysisState.value
        val b = st.viewedBoard
        if (b.gameTermination().isGameOver) {
            _analysisState.update { it.copy(isAnalyzing = false, engineResult = null) }
            return
        }
        val fenToAnalyze = b.toFen()
        analysisStreamJob = viewModelScope.launch {
            _analysisState.update { it.copy(isAnalyzing = true) }
            try {
                container.engineService.streamPositionAnalysis(
                    fen = fenToAnalyze,
                    maxDepth = st.targetDepth,
                    multiPv = st.multiPv,
                    isChess960 = b.isChess960
                ).collect { result ->
                    _analysisState.update { cur ->
                        if (cur.viewedBoard.toFen() == fenToAnalyze) cur.copy(engineResult = result) else cur
                    }
                }
            } finally {
                _analysisState.update { it.copy(isAnalyzing = false) }
            }
        }
    }

    // ========================================================================
    // OFFLINE TOURNAMENT MODE (Part 13.1 — Round-Robin & Knockout)
    // ========================================================================

    fun createOfflineTournament(
        name: String,
        format: TournamentFormat,
        timeControl: TimeControlConfig,
        participants: List<TournamentParticipant>
    ) {
        if (name.isBlank() || participants.size < 2) return
        viewModelScope.launch {
            val seeded = participants.mapIndexed { idx, p -> p.copy(seed = idx + 1) }
            val matches = when (format) {
                TournamentFormat.ROUND_ROBIN -> OfflineTournamentEngine.generateRoundRobinPairings(seeded)
                TournamentFormat.KNOCKOUT -> OfflineTournamentEngine.generateKnockoutInitialPairings(seeded)
            }
            container.dao.upsertTournament(
                OfflineTournamentEntity(
                    name = name.trim(),
                    format = format.name,
                    timeControlJson = json.encodeToString(timeControl),
                    participantsJson = json.encodeToString(seeded),
                    matchesJson = json.encodeToString(matches),
                    currentRound = 1,
                    isCompleted = false
                )
            )
        }
    }

    fun launchTournamentMatch(tournament: OfflineTournamentEntity, pairing: TournamentPairing) {
        val participants = runCatching { json.decodeFromString<List<TournamentParticipant>>(tournament.participantsJson) }
            .getOrDefault(emptyList())
        val tc = runCatching { json.decodeFromString<TimeControlConfig>(tournament.timeControlJson) }
            .getOrDefault(TimeControlConfig("10+0", TimeControlCategory.RAPID, 600, 600, 0, 0))
        val whiteP = participants.firstOrNull { it.seed == pairing.whiteSeed }
        val blackP = participants.firstOrNull { it.seed == pairing.blackSeed }

        val bothHuman = (whiteP?.isBot != true) && (blackP?.isBot != true)
        if (bothHuman) {
            startNewMatch(
                mode = GameModeType.CLASSIC_CHESS,
                timeControl = tc,
                autoFlip2P = true,
                isTwoPlayerSubMode = true,
                whitePlayerName = pairing.whiteName,
                blackPlayerName = pairing.blackName,
                whiteProfileId = whiteP?.localProfileId,
                blackProfileId = blackP?.localProfileId,
                tournamentId = tournament.id,
                tournamentMatchId = pairing.matchId
            )
        } else {
            val humanIsWhite = whiteP?.isBot != true
            val botPart = if (humanIsWhite) blackP else whiteP
            startNewMatch(
                mode = GameModeType.CLASSIC_CHESS,
                playerColor = if (humanIsWhite) PieceColor.WHITE else PieceColor.BLACK,
                botConfig = BotConfig(
                    targetElo = botPart?.botElo ?: 1400,
                    botNameEn = botPart?.name ?: "Tournament Bot",
                    botNameAr = botPart?.name ?: "بوت البطولة"
                ),
                timeControl = tc,
                whitePlayerName = pairing.whiteName,
                blackPlayerName = pairing.blackName,
                whiteProfileId = whiteP?.localProfileId,
                blackProfileId = blackP?.localProfileId,
                tournamentId = tournament.id,
                tournamentMatchId = pairing.matchId
            )
        }
    }

    fun recordTournamentResultManually(tournamentId: Long, matchId: String, resultCode: String) {
        viewModelScope.launch {
            applyResultToTournament(tournamentId, matchId, resultCode, null)
        }
    }

    private suspend fun applyResultToTournament(
        tournamentId: Long,
        matchId: String,
        resultCode: String,
        archivedGameId: Long?
    ) {
        val t = container.dao.getTournamentById(tournamentId) ?: return
        val participants = runCatching { json.decodeFromString<List<TournamentParticipant>>(t.participantsJson) }.getOrDefault(emptyList())
        val matches = runCatching { json.decodeFromString<List<TournamentPairing>>(t.matchesJson) }.getOrDefault(emptyList())
        val updated = matches.map { m ->
            if (m.matchId == matchId) m.copy(resultCode = resultCode, archivedGameId = archivedGameId ?: m.archivedGameId) else m
        }

        if (t.format == TournamentFormat.KNOCKOUT.name) {
            val (advancedMatches, koWinner) = OfflineTournamentEngine.advanceKnockoutIfReady(participants, updated)
            val maxRound = advancedMatches.maxOfOrNull { it.round } ?: t.currentRound
            container.dao.upsertTournament(
                t.copy(
                    matchesJson = json.encodeToString(advancedMatches),
                    currentRound = maxRound,
                    isCompleted = koWinner != null,
                    winnerName = koWinner
                )
            )
        } else {
            val allDone = updated.isNotEmpty() && updated.all { it.isPlayed }
            val leader = if (allDone) OfflineTournamentEngine.computeStandings(participants, updated).firstOrNull()?.name else null
            val nextRound = updated.firstOrNull { !it.isPlayed }?.round ?: (updated.maxOfOrNull { it.round } ?: 1)
            container.dao.upsertTournament(
                t.copy(
                    matchesJson = json.encodeToString(updated),
                    currentRound = nextRound,
                    isCompleted = allDone,
                    winnerName = leader
                )
            )
        }
    }

    fun deleteTournament(id: Long) {
        viewModelScope.launch { container.dao.deleteTournament(id) }
    }

    // ========================================================================
    // STANDALONE OVER-THE-BOARD CHESS CLOCK MODE (Part 13.3)
    // ========================================================================

    fun configureStandaloneClock(config: TimeControlConfig) {
        standaloneClockJob?.cancel()
        val effective = if (config.isTimed) config else TimeControlConfig("5+3", TimeControlCategory.BLITZ, 300, 300, 3, 0)
        _standaloneClock.value = StandaloneClockState(
            config = effective,
            whiteRemainingMs = effective.initialSecondsWhite * 1000L,
            blackRemainingMs = effective.initialSecondsBlack * 1000L,
            delayRemainingMs = effective.delaySeconds * 1000L
        )
    }

    fun tapStandaloneClockPanel(tappedSide: PieceColor) {
        val st = _standaloneClock.value
        if (st.flaggedSide != null) return

        // Before game starts, tapping either panel starts the OPPONENT's clock (or tapping Black starts White's clock)
        if (st.activeSide == null) {
            val firstRunningSide = if (tappedSide == PieceColor.BLACK) PieceColor.WHITE else PieceColor.BLACK
            _standaloneClock.update {
                it.copy(
                    activeSide = firstRunningSide,
                    isRunning = true,
                    delayRemainingMs = it.config.delaySeconds * 1000L
                )
            }
            playSfx(ChessSoundEffect.MOVE)
            ensureStandaloneClockTicker()
            return
        }

        // During play, only tapping the currently active player's clock finishes their move & hands turn to opponent!
        if (st.activeSide != tappedSide || !st.isRunning) return

        val incMs = st.config.incrementSeconds * 1000L
        _standaloneClock.update { cur ->
            cur.copy(
                whiteRemainingMs = if (tappedSide == PieceColor.WHITE) cur.whiteRemainingMs + incMs else cur.whiteRemainingMs,
                blackRemainingMs = if (tappedSide == PieceColor.BLACK) cur.blackRemainingMs + incMs else cur.blackRemainingMs,
                whiteMoves = if (tappedSide == PieceColor.WHITE) cur.whiteMoves + 1 else cur.whiteMoves,
                blackMoves = if (tappedSide == PieceColor.BLACK) cur.blackMoves + 1 else cur.blackMoves,
                activeSide = tappedSide.opposite,
                delayRemainingMs = cur.config.delaySeconds * 1000L
            )
        }
        playSfx(ChessSoundEffect.MOVE)
        ensureStandaloneClockTicker()
    }

    fun toggleStandaloneClockPause() {
        val st = _standaloneClock.value
        if (st.activeSide == null || st.flaggedSide != null) return
        _standaloneClock.update { it.copy(isRunning = !it.isRunning) }
    }

    fun resetStandaloneClock() {
        configureStandaloneClock(_standaloneClock.value.config)
    }

    private fun ensureStandaloneClockTicker() {
        if (standaloneClockJob?.isActive == true) return
        standaloneClockJob = viewModelScope.launch {
            var lastMono = monotonicMillis()
            while (isActive) {
                delay(50L)
                val now = monotonicMillis()
                val dt = (now - lastMono).coerceIn(0L, 250L)
                lastMono = now

                val st = _standaloneClock.value
                if (!st.isRunning || st.activeSide == null || st.flaggedSide != null) continue
                if (st.delayRemainingMs > 0L) {
                    _standaloneClock.update { it.copy(delayRemainingMs = (it.delayRemainingMs - dt).coerceAtLeast(0L)) }
                    continue
                }
                if (st.activeSide == PieceColor.WHITE) {
                    val rem = (st.whiteRemainingMs - dt).coerceAtLeast(0L)
                    if (rem == 0L) {
                        playSfx(ChessSoundEffect.CHECKMATE)
                        _standaloneClock.update { it.copy(whiteRemainingMs = 0L, isRunning = false, flaggedSide = PieceColor.WHITE) }
                    } else {
                        _standaloneClock.update { it.copy(whiteRemainingMs = rem) }
                    }
                } else {
                    val rem = (st.blackRemainingMs - dt).coerceAtLeast(0L)
                    if (rem == 0L) {
                        playSfx(ChessSoundEffect.CHECKMATE)
                        _standaloneClock.update { it.copy(blackRemainingMs = 0L, isRunning = false, flaggedSide = PieceColor.BLACK) }
                    } else {
                        _standaloneClock.update { it.copy(blackRemainingMs = rem) }
                    }
                }
            }
        }
    }

    // ========================================================================
    // PUZZLE SYSTEM (All 5 Modes + 15 Categories + History & Favorites)
    // ========================================================================

    fun startPuzzleMode(subMode: PuzzlePlaySubMode, category: PuzzleCategory? = null) {
        puzzleRushTimerJob?.cancel()
        navigateTo(AppScreenRoute.PUZZLES)
        viewModelScope.launch {
            val puzzle = when (subMode) {
                PuzzlePlaySubMode.DAILY_OFFLINE -> container.puzzleRepository.getDailyOfflinePuzzle()
                PuzzlePlaySubMode.PUZZLE_STREAK -> container.puzzleRepository.getStreakSequence().firstOrNull()
                else -> container.puzzleRepository.getPuzzlesByCategory(category).randomOrNull()
            } ?: return@launch

            _puzzleState.value = PuzzleSessionState(
                subMode = subMode,
                selectedCategory = category,
                rushRemainingSeconds = 180,
                survivalLives = 3
            )
            loadSpecificPuzzle(puzzle, subMode)

            if (subMode == PuzzlePlaySubMode.PUZZLE_RUSH) {
                puzzleRushTimerJob = viewModelScope.launch {
                    while (isActive && _puzzleState.value.rushRemainingSeconds > 0) {
                        delay(1000L)
                        _puzzleState.update { st ->
                            val nextSec = (st.rushRemainingSeconds - 1).coerceAtLeast(0)
                            st.copy(
                                rushRemainingSeconds = nextSec,
                                failed = if (nextSec == 0) true else st.failed,
                                feedbackBanner = if (nextSec == 0) {
                                    if (settings.value.languageCode == "ar") "انتهى وقت سباق الألغاز! النتيجة: ${st.rushSolvedCount}"
                                    else "Time's up! Puzzle Rush Score: ${st.rushSolvedCount}"
                                } else st.feedbackBanner
                            )
                        }
                    }
                }
            }
        }
    }

    fun loadPuzzleById(puzzleId: String) {
        viewModelScope.launch {
            val target = container.puzzleRepository.getAllPuzzles().firstOrNull { it.id == puzzleId } ?: return@launch
            navigateTo(AppScreenRoute.PUZZLES)
            loadSpecificPuzzle(target, PuzzlePlaySubMode.STANDARD)
        }
    }

    fun toggleFavoriteCurrentPuzzle() {
        val p = _puzzleState.value.currentPuzzle ?: return
        viewModelScope.launch {
            val prev = container.dao.getPuzzleHistoryItem(p.id)
            container.dao.upsertPuzzleHistory(
                (prev ?: PuzzleHistoryEntity(puzzleId = p.id, category = p.category, rating = p.rating, solved = _puzzleState.value.solved))
                    .copy(isFavorite = !(prev?.isFavorite ?: false), lastPlayedEpochMs = System.currentTimeMillis())
            )
        }
    }

    private fun loadSpecificPuzzle(puzzle: ChessPuzzle, subMode: PuzzlePlaySubMode) {
        val preSetupBoard = ChessBoard.fromFen(puzzle.fen)
        val oppSetupMove = preSetupBoard.findLegalMoveFromUci(puzzle.moves.first())
        val startBoard = if (oppSetupMove != null) preSetupBoard.makeMove(oppSetupMove) else preSetupBoard

        _puzzleState.update {
            it.copy(
                subMode = subMode,
                currentPuzzle = puzzle,
                board = startBoard,
                previousBoard = preSetupBoard,
                lastOpponentMove = oppSetupMove,
                nextExpectedMoveIdx = 1,
                solved = false,
                failed = false,
                hintStage = 0,
                hintText = null,
                feedbackBanner = null
            )
        }
    }

    fun onPuzzleBoardMove(move: Move) {
        val st = _puzzleState.value
        val puzzle = st.currentPuzzle ?: return
        if (st.solved || st.failed) return

        val expectedUci = puzzle.moves.getOrNull(st.nextExpectedMoveIdx) ?: return
        val playedUci = move.toUci()
        val isAr = settings.value.languageCode == "ar"

        val afterPlayer = st.board.makeMove(move)
        val isImmediateMate = afterPlayer.generateLegalMoves().isEmpty() && afterPlayer.isInCheck()

        if (playedUci == expectedUci || isImmediateMate) {
            playSfx(ChessSoundEffect.MOVE)
            val nextReplyIdx = st.nextExpectedMoveIdx + 1
            if (nextReplyIdx >= puzzle.moves.size || isImmediateMate) {
                playSfx(ChessSoundEffect.BRILLIANT)
                val newStreak = st.streakCount + 1
                val newRush = st.rushSolvedCount + 1
                _puzzleState.update {
                    it.copy(
                        previousBoard = st.board,
                        board = afterPlayer,
                        lastOpponentMove = move,
                        solved = true,
                        streakCount = newStreak,
                        rushSolvedCount = newRush,
                        feedbackBanner = if (isAr) "أحسنت! حل تكتيكي صحيح (+${puzzle.xp} XP) — ${puzzle.explainAr}"
                        else "Correct! (+${puzzle.xp} XP) — ${puzzle.explainEn}"
                    )
                }
                viewModelScope.launch {
                    val cur = settings.value
                    val nextPuzzleElo = (cur.puzzleRating + 14).coerceAtMost(3000)
                    updateSettings {
                        it.copy(
                            puzzleRating = nextPuzzleElo,
                            bestPuzzleStreak = maxOf(it.bestPuzzleStreak, newStreak),
                            bestPuzzleRush = maxOf(it.bestPuzzleRush, newRush),
                            totalXp = it.totalXp + puzzle.xp
                        )
                    }
                    val prevHist = container.dao.getPuzzleHistoryItem(puzzle.id)
                    container.dao.upsertPuzzleHistory(
                        PuzzleHistoryEntity(
                            puzzleId = puzzle.id,
                            category = puzzle.category,
                            rating = puzzle.rating,
                            solved = true,
                            attempts = (prevHist?.attempts ?: 0) + 1,
                            isFavorite = prevHist?.isFavorite ?: false,
                            lastPlayedEpochMs = System.currentTimeMillis()
                        )
                    )
                    recordDailyActivity(0, 1, puzzle.xp, cur.playerRatedElo)
                    if (st.subMode in setOf(PuzzlePlaySubMode.PUZZLE_RUSH, PuzzlePlaySubMode.PUZZLE_STREAK)) {
                        delay(650L)
                        loadNextPuzzleInSession()
                    }
                }
            } else {
                val replyUci = puzzle.moves[nextReplyIdx]
                val replyMove = afterPlayer.findLegalMoveFromUci(replyUci)
                if (replyMove != null) {
                    val afterReply = afterPlayer.makeMove(replyMove)
                    _puzzleState.update {
                        it.copy(
                            previousBoard = afterPlayer,
                            board = afterReply,
                            lastOpponentMove = replyMove,
                            nextExpectedMoveIdx = nextReplyIdx + 1,
                            hintStage = 0,
                            hintText = null,
                            feedbackBanner = if (isAr) "نقلة ممتازة! أكمل السلسلة التكتيكية..." else "Good! Find the follow-up blow..."
                        )
                    }
                }
            }
        } else {
            playSfx(ChessSoundEffect.BLUNDER)
            val nextLives = (st.survivalLives - 1).coerceAtLeast(0)
            val endedStreak = st.subMode == PuzzlePlaySubMode.PUZZLE_STREAK ||
                (st.subMode == PuzzlePlaySubMode.PUZZLE_SURVIVAL && nextLives == 0)

            _puzzleState.update {
                it.copy(
                    survivalLives = nextLives,
                    streakCount = if (endedStreak) 0 else it.streakCount,
                    failed = endedStreak,
                    feedbackBanner = if (isAr) "ليست النقلة الأدق! فكّر في التهديدات الإجبارية أو اطلب تلميحًا."
                    else "Not the best tactical shot—check forcing moves or tap Hint!"
                )
            }
            viewModelScope.launch {
                val prevHist = container.dao.getPuzzleHistoryItem(puzzle.id)
                container.dao.upsertPuzzleHistory(
                    PuzzleHistoryEntity(
                        puzzleId = puzzle.id,
                        category = puzzle.category,
                        rating = puzzle.rating,
                        solved = prevHist?.solved ?: false,
                        attempts = (prevHist?.attempts ?: 0) + 1,
                        isFavorite = prevHist?.isFavorite ?: false,
                        lastPlayedEpochMs = System.currentTimeMillis()
                    )
                )
                updateSettings { it.copy(puzzleRating = (it.puzzleRating - 10).coerceAtLeast(400)) }
            }
        }
    }

    fun requestPuzzleHint() {
        val st = _puzzleState.value
        val puzzle = st.currentPuzzle ?: return
        val nextStage = (st.hintStage + 1).coerceAtMost(3)
        val txt = container.puzzleRepository.getProgressiveHint(
            puzzle = puzzle,
            currentBoard = st.board,
            solutionMoveIndex = st.nextExpectedMoveIdx,
            hintStage = nextStage,
            isArabic = settings.value.languageCode == "ar"
        )
        _puzzleState.update { it.copy(hintStage = nextStage, hintText = txt) }
    }

    fun loadNextPuzzleInSession() {
        viewModelScope.launch {
            val st = _puzzleState.value
            val all = container.puzzleRepository.getPuzzlesByCategory(st.selectedCategory)
            val next = if (st.subMode == PuzzlePlaySubMode.PUZZLE_STREAK) {
                val targetRating = 850 + st.streakCount * 95
                all.minByOrNull { kotlin.math.abs(it.rating - targetRating) } ?: all.random()
            } else {
                all.filter { it.id != st.currentPuzzle?.id }.randomOrNull() ?: all.random()
            }
            loadSpecificPuzzle(next, st.subMode)
        }
    }

    // ========================================================================
    // OPENINGS EXPLORER, ARCHIVE TRASH/RESTORE/IMPORT & BOARD EDITOR
    // ========================================================================

    fun toggleFavoriteOpening(entry: EcoOpeningEntry, currentlyFav: Boolean) {
        viewModelScope.launch {
            if (currentlyFav) {
                container.dao.removeFavoriteOpening(entry.id)
            } else {
                container.dao.addFavoriteOpening(
                    FavoriteOpeningEntity(
                        openingId = entry.id,
                        eco = entry.eco,
                        nameEn = entry.nameEn,
                        nameAr = entry.nameAr,
                        savedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun updateOpeningExplorerPrefix(sans: List<String>) {
        viewModelScope.launch {
            _openingContinuations.value = container.openingRepository.getContinuations(sans)
        }
    }

    fun updateBoardEditorSquare(sq: Square) {
        _editorState.update { st ->
            val next = st.squares.toMutableList()
            next[sq.index] = st.selectedBrush
            st.copy(squares = next, errorText = null)
        }
    }

    fun updateBoardEditorConfig(transform: (BoardEditorState) -> BoardEditorState) {
        _editorState.update(transform)
    }

    fun buildValidFenFromEditor(): String? {
        val st = _editorState.value
        val isAr = settings.value.languageCode == "ar"
        val wKings = st.squares.count { it == Piece(PieceColor.WHITE, PieceType.KING) }
        val bKings = st.squares.count { it == Piece(PieceColor.BLACK, PieceType.KING) }
        if (wKings != 1 || bKings != 1) {
            _editorState.update {
                it.copy(errorText = if (isAr) "يجب وجود ملك أبيض واحد وملك أسود واحد بالضبط!" else "Board must have exactly 1 White King and 1 Black King!")
            }
            return null
        }
        val pawnsOnBackRank = (0..7).any { f ->
            st.squares[Square.of(f, 0).index]?.type == PieceType.PAWN ||
                st.squares[Square.of(f, 7).index]?.type == PieceType.PAWN
        }
        if (pawnsOnBackRank) {
            _editorState.update {
                it.copy(errorText = if (isAr) "لا يمكن وضع الجنود (البيادق) في الصف الأول أو الثامن!" else "Pawns cannot stand on the 1st or 8th rank!")
            }
            return null
        }

        val sb = StringBuilder()
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val p = st.squares[Square.of(f, r).index]
                if (p == null) empty++
                else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    sb.append(p.toFenChar())
                }
            }
            if (empty > 0) sb.append(empty)
            if (r > 0) sb.append('/')
        }
        val castle = buildString {
            if (st.whiteCastleK) append('K')
            if (st.whiteCastleQ) append('Q')
            if (st.blackCastleK) append('k')
            if (st.blackCastleQ) append('q')
        }.ifEmpty { "-" }
        val fen = "$sb ${if (st.sideToMove == PieceColor.WHITE) "w" else "b"} $castle - 0 1"
        val checkBoard = runCatching { ChessBoard.fromFen(fen) }.getOrNull()
        if (checkBoard == null || checkBoard.isInCheck(st.sideToMove.opposite)) {
            _editorState.update {
                it.copy(errorText = if (isAr) "وضع غير قانوني: اللاعب غير المتحرك في حالة كش!" else "Illegal position: non-moving side is already in check!")
            }
            return null
        }
        return fen
    }

    // Soft-delete + Restore + Permanent Delete + PGN Import for Game Archive (Part 13.5)
    fun deleteArchivedGame(id: Long) {
        viewModelScope.launch { container.dao.moveGameToTrash(id) }
    }

    fun restoreArchivedGame(id: Long) {
        viewModelScope.launch { container.dao.restoreGameFromTrash(id) }
    }

    fun permanentlyDeleteArchivedGame(id: Long) {
        viewModelScope.launch { container.dao.permanentlyDeleteSavedGame(id) }
    }

    fun importPgnIntoArchive(pgnText: String): Boolean {
        val trimmed = pgnText.trim()
        if (trimmed.isBlank()) return false
        val parsed = runCatching { SanPgnCodec.parsePgn(trimmed) }.getOrNull() ?: return false
        if (parsed.moves.isEmpty() && parsed.initialFen == ChessBoard.START_FEN) return false

        viewModelScope.launch {
            var b = ChessBoard.fromFen(parsed.initialFen)
            parsed.moves.forEach { b = b.makeMove(it) }
            val opening = container.openingRepository.identifyOpening(parsed.sanMoves)
            val whiteTag = Regex("""\[White\s+"([^"]+)"]""").find(trimmed)?.groupValues?.getOrNull(1) ?: "Imported White"
            val blackTag = Regex("""\[Black\s+"([^"]+)"]""").find(trimmed)?.groupValues?.getOrNull(1) ?: "Imported Black"
            val resTag = Regex("""\[Result\s+"([^"]+)"]""").find(trimmed)?.groupValues?.getOrNull(1) ?: b.gameTermination().pgnResult()

            container.dao.insertSavedGame(
                SavedGameEntity(
                    createdAtEpochMs = System.currentTimeMillis(),
                    gameMode = "IMPORTED_PGN",
                    whiteName = whiteTag,
                    blackName = blackTag,
                    playerColor = "BOTH",
                    botElo = null,
                    botPersonality = null,
                    initialFen = parsed.initialFen,
                    finalFen = b.toFen(),
                    isChess960 = false,
                    uciMovesCsv = parsed.moves.joinToString(",") { it.toUci() },
                    sanMovesCsv = parsed.sanMoves.joinToString(","),
                    pgnText = trimmed,
                    resultCode = resTag,
                    terminationName = b.gameTermination().name,
                    openingEco = opening?.eco ?: "A00",
                    openingNameEn = opening?.nameEn ?: "Imported PGN",
                    openingNameAr = opening?.nameAr ?: "مباراة مستوردة PGN",
                    whiteAccuracy = 0.0,
                    blackAccuracy = 0.0,
                    classifiedMovesJson = "[]",
                    timeControlLabel = "PGN"
                )
            )
        }
        return true
    }

    // ========================================================================
    // LOCAL MODELS & SYZYGY TABLEBASE IMPORT (Part 10, Part 11, Part 13.7)
    // ========================================================================

    fun importLocalModelFile(context: Context, uri: Uri, isGgufModel: Boolean) {
        viewModelScope.launch {
            runCatching {
                val destDir = File(context.filesDir, "local_models").apply { mkdirs() }
                val destFile = File(destDir, if (isGgufModel) "custom_coach.gguf" else "custom_big.nnue")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out) }
                }
                if (isGgufModel) {
                    val ok = container.localAiRuntime.loadLocalGgufModel(destFile.absolutePath)
                    if (ok) updateSettings { it.copy(localGgufModelPath = destFile.absolutePath) }
                } else {
                    updateSettings { it.copy(localBigNnuePath = destFile.absolutePath) }
                }
            }
        }
    }

    fun importLocalSyzygyFiles(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val syzygyDir = File(context.filesDir, "syzygy").apply { mkdirs() }
                var copiedCount = 0
                for (uri in uris) {
                    val fileName = resolveDisplayName(context, uri) ?: continue
                    if (!fileName.endsWith(".rtbw", ignoreCase = true) && !fileName.endsWith(".rtbz", ignoreCase = true)) {
                        continue
                    }
                    val outFile = File(syzygyDir, fileName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { out -> input.copyTo(out) }
                    }
                    copiedCount++
                }
                if (copiedCount > 0) {
                    updateSettings { it.copy(localSyzygyPath = syzygyDir.absolutePath) }
                }
            }
        }
    }

    fun clearLocalSyzygyFiles(context: Context) {
        viewModelScope.launch {
            runCatching {
                File(context.filesDir, "syzygy").deleteRecursively()
            }
            updateSettings { it.copy(localSyzygyPath = "") }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun getCalibrationReport() = container.engineService.getFullCalibrationReport()
    fun getRatingBadge(elo: Int) = container.engineService.getCalibrationBadge(elo)

    private suspend fun recordDailyActivity(gamesDelta: Int, puzzlesDelta: Int, xpDelta: Int, ratingSnapshot: Int) {
        val today = LocalDate.now().toString()
        val prev = container.dao.getDailyActivity(today)
        container.dao.upsertDailyActivity(
            DailyActivityEntity(
                dateIso = today,
                gamesPlayed = (prev?.gamesPlayed ?: 0) + gamesDelta,
                puzzlesSolved = (prev?.puzzlesSolved ?: 0) + puzzlesDelta,
                xpEarned = (prev?.xpEarned ?: 0) + xpDelta,
                estimatedRatingSnapshot = ratingSnapshot
            )
        )
    }

    private fun playSfx(effect: ChessSoundEffect) {
        val s = settings.value
        container.soundManager.play(
            effect = effect,
            soundEnabled = s.soundEnabled,
            volume = s.soundVolume,
            vibrationEnabled = s.vibrationEnabled
        )
    }

    companion object {
        fun factory(container: AppServiceContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ShahmatMainViewModel(container) as T
                }
            }
    }
}
