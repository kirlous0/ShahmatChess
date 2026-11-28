package com.shahmat.chess

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

data class ActiveMatchState(
    val mode: GameModeType = GameModeType.PLAY_VS_COMPUTER,
    val initialFen: String = ChessBoard.START_FEN,
    val boardHistory: List<ChessBoard> = listOf(ChessBoard.standardStartingBoard()),
    val moveHistory: List<Move> = emptyList(),
    val sanHistory: List<String> = emptyList(),
    val redoStack: List<Move> = emptyList(),
    val moveTimeSpentMs: List<Long> = emptyList(),
    val classifications: Map<Int, ClassifiedMove> = emptyMap(),
    val playerColor: PieceColor = PieceColor.WHITE,
    val isBoardFlipped: Boolean = false,
    val autoFlipTwoPlayer: Boolean = false,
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
    val coachChatMessages: List<Pair<String, String>> = emptyList(), // (sender, message)
    val activeArrows: List<BoardArrow> = emptyList(),
    val whatIfSandboxActive: Boolean = false,
    val preSandboxHistorySnapshot: List<ChessBoard>? = null,
    val preSandboxMovesSnapshot: List<Move>? = null,
    val blindfoldMode: BlindfoldVisibility = BlindfoldVisibility.VISIBLE,
    val survivalStage: Int = 1,
    val activeOpeningDrill: EcoOpeningEntry? = null,
    val activeEndgameDrill: EndgameDrill? = null,
    val statusBannerMessage: String? = null
) {
    val currentBoard: ChessBoard get() = boardHistory.last()
    val lastMove: Move? get() = moveHistory.lastOrNull()
    val effectiveTermination: GameTermination
        get() = manualTermination ?: currentBoard.gameTermination()
}

data class PuzzleSessionState(
    val subMode: PuzzlePlaySubMode = PuzzlePlaySubMode.STANDARD,
    val selectedCategory: PuzzleCategory? = null,
    val currentPuzzle: ChessPuzzle? = null,
    val board: ChessBoard = ChessBoard.standardStartingBoard(),
    val lastOpponentMove: Move? = null,
    val nextExpectedMoveIdx: Int = 1, // moves[0] = setup, moves[1] = player first move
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
    val targetDepth: Int = 15,
    val multiPv: Int = 3,
    val engineResult: EngineAnalysisResult? = null,
    val isAnalyzing: Boolean = false,
    val generatedPuzzleBanner: String? = null
) {
    val viewedBoard: ChessBoard get() = boardHistory.getOrElse(cursorIndex.coerceIn(0, boardHistory.lastIndex)) { boardHistory.last() }
}

data class BoardEditorState(
    val squares: List<Piece?> = List(64) { idx -> ChessBoard.standardStartingBoard().pieceAt(Square(idx)) },
    val selectedBrush: Piece? = Piece(PieceColor.WHITE, PieceType.QUEEN), // null = eraser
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

    val settings: StateFlow<UserSettingsState> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettingsState())

    val archivedGames = container.dao.observeAllGames()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val activeCheckpoint = container.dao.observeActiveCheckpoint()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val mistakeMemory = container.dao.observeMistakeMemory()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val favoriteOpenings = container.dao.observeFavoriteOpenings()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val dailyActivities = container.dao.observeDailyActivity()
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
    private var botMoveJob: Job? = null
    private var analysisStreamJob: Job? = null
    private var puzzleRushTimerJob: Job? = null
    private var turnStartedEpochMs: Long = System.currentTimeMillis()
    private var lowTimeAlertFiredWhite = false
    private var lowTimeAlertFiredBlack = false

    init {
        viewModelScope.launch {
            val s = container.settingsRepository.settingsFlow.first()
            val profile = runCatching { PerformanceProfile.valueOf(s.performanceProfile) }
                .getOrDefault(PerformanceProfile.BALANCED)
            val budget = container.resourceArbiter.computeBudget(profile)
            container.engineService.ensureInitialized(
                threads = s.engineThreads.coerceAtMost(budget.engineThreads.coerceAtLeast(1)),
                hashMb = s.engineHashMb
            )
            if (s.localGgufModelPath.isNotBlank() && File(s.localGgufModelPath).exists()) {
                container.localAiRuntime.loadLocalGgufModel(s.localGgufModelPath)
            }
            _openingsList.value = container.openingRepository.getAllOpenings()
            _openingTraps.value = container.openingRepository.getFamousTraps()
            _openingContinuations.value = container.openingRepository.getContinuations(emptyList())
            delay(850)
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
        }
        _currentRoute.value = route
    }

    fun navigateBack(): Boolean {
        val prev = backStack.removeLastOrNull() ?: return false
        if (_currentRoute.value == AppScreenRoute.ANALYSIS) {
            analysisStreamJob?.cancel()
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
                customBigNetPath = latest.localBigNnuePath.takeIf { it.isNotBlank() }
            )
        }
    }

    // ========================================================================
    // GAME START, BOT PLAY, CLOCKS, LIVE CLASSIFICATION & AUTO-SAVE CHECKPOINT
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
        autoFlip2P: Boolean = false,
        survivalStage: Int = 1,
        openingDrill: EcoOpeningEntry? = null,
        endgameDrill: EndgameDrill? = null
    ) {
        botMoveJob?.cancel()
        clockJob?.cancel()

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
                botNameEn = "Survival Boss #$survivalStage",
                botNameAr = "خصم المرحلة #$survivalStage"
            )
        } else botConfig

        val whiteMs = timeControl.initialSecondsWhite * 1000L
        val blackMs = timeControl.initialSecondsBlack * 1000L
        lowTimeAlertFiredWhite = false
        lowTimeAlertFiredBlack = false
        turnStartedEpochMs = System.currentTimeMillis()

        val initialBlindfold = if (mode == GameModeType.BLINDFOLD_CHESS && blindfoldMode == BlindfoldVisibility.VISIBLE) {
            BlindfoldVisibility.SILHOUETTES_ONLY
        } else blindfoldMode

        _matchState.value = ActiveMatchState(
            mode = mode,
            initialFen = startBoard.toFen(),
            boardHistory = listOf(startBoard),
            playerColor = playerColor,
            isBoardFlipped = (playerColor == PieceColor.BLACK && mode != GameModeType.LOCAL_2_PLAYERS),
            autoFlipTwoPlayer = autoFlip2P,
            botConfig = effectiveBot,
            timeControl = timeControl,
            whiteRemainingMs = whiteMs,
            blackRemainingMs = blackMs,
            currentTurnDelayRemMs = timeControl.delaySeconds * 1000L,
            blindfoldMode = initialBlindfold,
            survivalStage = survivalStage,
            activeOpeningDrill = openingDrill,
            activeEndgameDrill = endgameDrill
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

    fun resumeFromCheckpoint() {
        viewModelScope.launch {
            val cp = container.dao.getActiveCheckpoint() ?: return@launch
            val mode = runCatching { GameModeType.valueOf(cp.gameMode) }.getOrDefault(GameModeType.PLAY_VS_COMPUTER)
            val initBoard = runCatching { ChessBoard.fromFen(cp.initialFen, cp.isChess960) }
                .getOrDefault(ChessBoard.standardStartingBoard())
            val uciList = cp.uciMovesCsv.split(",").filter { it.isNotBlank() }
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
            val tc = if (cp.useClock) {
                TimeControlConfig(
                    label = "Saved",
                    category = TimeControlCategory.RAPID,
                    initialSecondsWhite = (cp.whiteRemainingMs / 1000L).toInt().coerceAtLeast(1),
                    initialSecondsBlack = (cp.blackRemainingMs / 1000L).toInt().coerceAtLeast(1),
                    incrementSeconds = (cp.incrementMs / 1000L).toInt(),
                    delaySeconds = (cp.delayMs / 1000L).toInt()
                )
            } else TimeControlConfig.UNLIMITED

            _matchState.value = ActiveMatchState(
                mode = mode,
                initialFen = cp.initialFen,
                boardHistory = boards,
                moveHistory = moves,
                sanHistory = sans,
                classifications = classMap,
                playerColor = pColor,
                isBoardFlipped = (pColor == PieceColor.BLACK && mode != GameModeType.LOCAL_2_PLAYERS),
                botConfig = BotConfig(cp.botElo, personality, cp.botThinkTimeMs),
                timeControl = tc,
                whiteRemainingMs = cp.whiteRemainingMs,
                blackRemainingMs = cp.blackRemainingMs,
                survivalStage = cp.survivalStage
            )
            if (tc.isTimed) startMatchClockLoop()
            navigateTo(if (mode == GameModeType.AI_COACH_MODE) AppScreenRoute.AI_COACH else AppScreenRoute.GAME)
            triggerBotMoveIfBotTurn()
        }
    }

    private fun startMatchClockLoop() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive) {
                delay(100L)
                val now = System.currentTimeMillis()
                val elapsed = (now - lastTick).coerceIn(0L, 500L)
                lastTick = now

                val st = _matchState.value
                if (!st.timeControl.isTimed || st.isPaused || st.effectiveTermination.isGameOver || st.whatIfSandboxActive) {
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

    fun onUserBoardMove(move: Move) {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver || st.isPaused || st.isBotThinking) return
        if (!st.whatIfSandboxActive && isBotControlledSide(st.mode, st.currentBoard.sideToMove, st.playerColor)) return

        // Opening Training verification: guide the player if they deviate from the chosen ECO line!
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

        executeCommittedMove(move)
    }

    private fun executeCommittedMove(move: Move) {
        val st = _matchState.value
        val boardBefore = st.currentBoard
        val isCapture = boardBefore.pieceAt(move.to) != null || move.isEnPassant
        val san = SanPgnCodec.moveToSan(boardBefore, move)
        val boardAfter = runCatching { boardBefore.makeMove(move) }.getOrElse { return }
        val plyIndex = st.moveHistory.size

        val now = System.currentTimeMillis()
        val spentMs = (now - turnStartedEpochMs).coerceAtLeast(50L)
        turnStartedEpochMs = now

        val incMs = st.timeControl.incrementSeconds * 1000L
        val nextW = if (st.timeControl.isTimed && boardBefore.sideToMove == PieceColor.WHITE) st.whiteRemainingMs + incMs else st.whiteRemainingMs
        val nextB = if (st.timeControl.isTimed && boardBefore.sideToMove == PieceColor.BLACK) st.blackRemainingMs + incMs else st.blackRemainingMs

        val nextFlipped = if (st.mode == GameModeType.LOCAL_2_PLAYERS && st.autoFlipTwoPlayer) {
            boardAfter.sideToMove == PieceColor.BLACK
        } else st.isBoardFlipped

        val term = boardAfter.gameTermination()

        _matchState.update {
            it.copy(
                boardHistory = it.boardHistory + boardAfter,
                moveHistory = it.moveHistory + move,
                sanHistory = it.sanHistory + san,
                redoStack = emptyList(),
                moveTimeSpentMs = it.moveTimeSpentMs + spentMs,
                whiteRemainingMs = nextW,
                blackRemainingMs = nextB,
                currentTurnDelayRemMs = it.timeControl.delaySeconds * 1000L,
                isBoardFlipped = nextFlipped,
                activeArrows = emptyList(),
                statusBannerMessage = null
            )
        }

        // Immediate acoustic feedback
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
        }

        // Asynchronous Live Move Classification + Coach Commentary + Checkpoint Save
        viewModelScope.launch {
            val s = settings.value
            val updatedSans = _matchState.value.sanHistory
            if (s.showLiveMoveClassification || st.mode == GameModeType.AI_COACH_MODE || st.whatIfSandboxActive) {
                val depthBudget = if (s.lowEffectsMode || s.performanceProfile == "LOW_POWER") 6 else 8
                val anaBefore = container.engineService.analyzeFixed(boardBefore.toFen(), depth = depthBudget, multiPv = 2, isChess960 = boardBefore.isChess960)
                val anaAfter = container.engineService.analyzeFixed(boardAfter.toFen(), depth = depthBudget, multiPv = 2, isChess960 = boardAfter.isChess960)
                val isBook = !boardBefore.isChess960 && container.openingRepository.isBookPrefix(updatedSans)
                val prevClass = _matchState.value.classifications[plyIndex - 1]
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
                    curSt.copy(
                        classifications = curSt.classifications + (plyIndex to classified),
                        liveEvalWhite = evalWhite
                    )
                }

                // Generate Coach Feedback when player moved (or in What-If sandbox / Coach mode)
                val wasPlayerMove = (boardBefore.sideToMove == st.playerColor) || st.mode == GameModeType.LOCAL_2_PLAYERS || st.whatIfSandboxActive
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
                    _matchState.update { it.copy(latestCoachFeedback = feedback) }

                    // Speak commentary aloud if Voice Coach is enabled!
                    if (s.voiceCoachEnabled && (st.mode == GameModeType.AI_COACH_MODE || _currentRoute.value == AppScreenRoute.AI_COACH)) {
                        container.voiceCoach.speak(
                            text = if (isAr) feedback.explanationAr else feedback.explanationEn,
                            isArabic = isAr,
                            enabled = true
                        )
                    }

                    // Remember player's recurring mistakes in local Room DB!
                    if (classified.category in setOf(MoveCategory.INACCURACY, MoveCategory.MISTAKE, MoveCategory.BLUNDER, MoveCategory.MISS)) {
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

            if (!st.whatIfSandboxActive && !term.isGameOver) {
                persistCheckpoint()
                triggerBotMoveIfBotTurn()
            }
        }
    }

    private fun isBotControlledSide(mode: GameModeType, side: PieceColor, playerColor: PieceColor): Boolean {
        if (mode == GameModeType.LOCAL_2_PLAYERS || mode == GameModeType.CUSTOM_POSITION) return false
        return side != playerColor
    }

    private fun triggerBotMoveIfBotTurn() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver || st.whatIfSandboxActive) return
        if (!isBotControlledSide(st.mode, st.currentBoard.sideToMove, st.playerColor)) return

        botMoveJob?.cancel()
        botMoveJob = viewModelScope.launch {
            _matchState.update { it.copy(isBotThinking = true) }
            delay(180L) // Natural pacing so player sees own move settle

            val latestSt = _matchState.value
            val board = latestSt.currentBoard

            // In Opening Training, bot strictly plays the chosen opening's book reply while inside the book!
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
            if (chosen != null) {
                executeCommittedMove(chosen)
            }
        }
    }

    private fun onMatchTerminated(termination: GameTermination) {
        clockJob?.cancel()
        botMoveJob?.cancel()
        _matchState.update { it.copy(manualTermination = termination, isBotThinking = false) }

        val st = _matchState.value
        val playerWon = (termination.pgnResult() == "1-0" && st.playerColor == PieceColor.WHITE) ||
            (termination.pgnResult() == "0-1" && st.playerColor == PieceColor.BLACK)
        val isDraw = termination.pgnResult() == "1/2-1/2"

        when {
            st.mode == GameModeType.LOCAL_2_PLAYERS -> playSfx(if (isDraw) ChessSoundEffect.DRAW else ChessSoundEffect.VICTORY)
            playerWon -> playSfx(ChessSoundEffect.VICTORY)
            isDraw -> playSfx(ChessSoundEffect.DRAW)
            else -> playSfx(ChessSoundEffect.DEFEAT)
        }

        viewModelScope.launch {
            container.dao.clearActiveCheckpoint()
            saveFinishedMatchToArchive(_matchState.value, termination)

            // Update Rated Practice / Adaptive Bot / Daily Activity stats
            val s = settings.value
            val scoreActual = if (playerWon) 1.0 else if (isDraw) 0.5 else 0.0
            val oppElo = st.botConfig.targetElo
            val expected = 1.0 / (1.0 + 10.0.pow((oppElo - s.playerRatedElo) / 400.0))
            val kFactor = if (st.mode == GameModeType.RATED_PRACTICE) 32 else 14
            val newRatedElo = if (st.mode != GameModeType.LOCAL_2_PLAYERS) {
                (s.playerRatedElo + kFactor * (scoreActual - expected)).roundToInt().coerceIn(100, 3100)
            } else s.playerRatedElo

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
            recordDailyActivity(gamesDelta = 1, puzzlesDelta = 0, xpDelta = xpGain, ratingSnapshot = newRatedElo)
        }
    }

    private suspend fun saveFinishedMatchToArchive(st: ActiveMatchState, term: GameTermination) {
        if (st.moveHistory.isEmpty()) return
        val s = settings.value
        val whiteName = when {
            st.mode == GameModeType.LOCAL_2_PLAYERS -> if (s.languageCode == "ar") "اللاعب الأبيض" else "White Player"
            st.playerColor == PieceColor.WHITE -> s.playerName
            else -> "${st.botConfig.botNameEn} (${st.botConfig.targetElo})"
        }
        val blackName = when {
            st.mode == GameModeType.LOCAL_2_PLAYERS -> if (s.languageCode == "ar") "اللاعب الأسود" else "Black Player"
            st.playerColor == PieceColor.BLACK -> s.playerName
            else -> "${st.botConfig.botNameEn} (${st.botConfig.targetElo})"
        }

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

        container.dao.insertSavedGame(
            SavedGameEntity(
                createdAtEpochMs = System.currentTimeMillis(),
                gameMode = st.mode.name,
                whiteName = whiteName,
                blackName = blackName,
                playerColor = if (st.mode == GameModeType.LOCAL_2_PLAYERS) "BOTH" else st.playerColor.name,
                botElo = if (st.mode == GameModeType.LOCAL_2_PLAYERS) null else st.botConfig.targetElo,
                botPersonality = st.botConfig.personality.name,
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
                timeControlLabel = st.timeControl.label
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
                survivalStage = st.survivalStage
            )
        )
    }

    // ========================================================================
    // GAME MANAGEMENT CONTROLS (Undo, Redo, Flip, Pause, Draw, Resign, Save, Share)
    // ========================================================================

    fun undoMove() {
        botMoveJob?.cancel()
        val st = _matchState.value
        if (st.moveHistory.isEmpty()) return
        // If playing vs Bot and it's player's turn, pop 2 plies (bot + player) so player gets their turn back!
        val pliesToPop = if (st.mode != GameModeType.LOCAL_2_PLAYERS && !st.whatIfSandboxActive &&
            st.currentBoard.sideToMove == st.playerColor && st.moveHistory.size >= 2
        ) 2 else 1

        val poppedMoves = st.moveHistory.takeLast(pliesToPop)
        val remainingMoves = st.moveHistory.dropLast(pliesToPop)
        val remainingBoards = st.boardHistory.dropLast(pliesToPop)
        val remainingSans = st.sanHistory.dropLast(pliesToPop)
        val remainingClass = st.classifications.filterKeys { it < remainingMoves.size }

        _matchState.update {
            it.copy(
                boardHistory = remainingBoards,
                moveHistory = remainingMoves,
                sanHistory = remainingSans,
                redoStack = poppedMoves.reversed() + it.redoStack,
                classifications = remainingClass,
                manualTermination = null,
                isBotThinking = false,
                activeArrows = emptyList()
            )
        }
        viewModelScope.launch { persistCheckpoint() }
    }

    fun redoMove() {
        val st = _matchState.value
        val next = st.redoStack.firstOrNull() ?: return
        _matchState.update { it.copy(redoStack = it.redoStack.drop(1)) }
        executeCommittedMove(next)
    }

    fun flipBoard() {
        _matchState.update { it.copy(isBoardFlipped = !it.isBoardFlipped) }
    }

    fun togglePause() {
        _matchState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun resignMatch() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver) return
        val loser = if (st.mode == GameModeType.LOCAL_2_PLAYERS) st.currentBoard.sideToMove else st.playerColor
        val term = if (loser == PieceColor.WHITE) GameTermination.RESIGNATION_BLACK_WINS else GameTermination.RESIGNATION_WHITE_WINS
        onMatchTerminated(term)
    }

    fun offerDraw() {
        val st = _matchState.value
        if (st.effectiveTermination.isGameOver) return
        if (st.mode == GameModeType.LOCAL_2_PLAYERS) {
            onMatchTerminated(GameTermination.DRAW_AGREEMENT)
            return
        }
        // Bot evaluates draw offer realistically! Accepts if position is roughly equal/worse for bot after move 12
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

    fun exportCurrentMatchPgn(): String {
        val st = _matchState.value
        return SanPgnCodec.exportPgn(
            white = if (st.playerColor == PieceColor.WHITE) settings.value.playerName else st.botConfig.botNameEn,
            black = if (st.playerColor == PieceColor.BLACK) settings.value.playerName else st.botConfig.botNameEn,
            date = LocalDate.now().toString().replace('-', '.'),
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
    // ALL 10 AI COACH TOOLS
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
                    activeArrows = listOf(BoardArrow(mv.from, mv.to, androidx.compose.ui.graphics.Color(0xDD4CAF50))),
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
    // GAME REVIEW & INTERACTIVE ANALYSIS BOARD
    // ========================================================================

    fun launchPostGameReview(
        initialFen: String = _matchState.value.initialFen,
        moves: List<Move> = _matchState.value.moveHistory,
        isChess960: Boolean = _matchState.value.currentBoard.isChess960,
        existingClass: List<ClassifiedMove>? = _matchState.value.classifications.values.sortedBy { it.plyIndex }
            .takeIf { it.size == _matchState.value.moveHistory.size }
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
                referenceOpponentElo = _matchState.value.botConfig.targetElo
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
        val cached = runCatching { json.decodeFromString<List<ClassifiedMove>>(saved.classifiedMovesJson) }
            .getOrNull()?.takeIf { it.size == moves.size }
        launchPostGameReview(saved.initialFen, moves, saved.isChess960, cached)
    }

    fun retryFromReviewPly(report: FullGameReviewReport, plyIndex: Int) {
        var b = ChessBoard.fromFen(report.initialFen, report.ecoCode == "960")
        for (i in 0 until plyIndex) {
            val uci = report.classifiedMoves.getOrNull(i)?.moveUci ?: break
            val mv = b.findLegalMoveFromUci(uci) ?: break
            b = b.makeMove(mv)
        }
        startNewMatch(
            mode = GameModeType.AI_COACH_MODE,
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
                cursorIndex = trimmedBoards.lastIndex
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
        analysisStreamJob = viewModelScope.launch {
            _analysisState.update { it.copy(isAnalyzing = true) }
            container.engineService.streamPositionAnalysis(
                fen = b.toFen(),
                maxDepth = st.targetDepth,
                multiPv = st.multiPv,
                isChess960 = b.isChess960
            ).collect { result ->
                _analysisState.update { it.copy(engineResult = result) }
            }
            _analysisState.update { it.copy(isAnalyzing = false) }
        }
    }

    // ========================================================================
    // PUZZLE SYSTEM (All 5 Modes + 15 Categories + Progressive Hints)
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

    private fun loadSpecificPuzzle(puzzle: ChessPuzzle, subMode: PuzzlePlaySubMode) {
        val preSetupBoard = ChessBoard.fromFen(puzzle.fen)
        val oppSetupMove = preSetupBoard.findLegalMoveFromUci(puzzle.moves.first())
        val startBoard = if (oppSetupMove != null) preSetupBoard.makeMove(oppSetupMove) else preSetupBoard

        _puzzleState.update {
            it.copy(
                subMode = subMode,
                currentPuzzle = puzzle,
                board = startBoard,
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

        // Also accept any alternative move that delivers immediate checkmate in 1!
        val afterPlayer = st.board.makeMove(move)
        val isImmediateMate = afterPlayer.generateLegalMoves().isEmpty() && afterPlayer.isInCheck()

        if (playedUci == expectedUci || isImmediateMate) {
            playSfx(ChessSoundEffect.MOVE)
            val nextReplyIdx = st.nextExpectedMoveIdx + 1
            if (nextReplyIdx >= puzzle.moves.size || isImmediateMate) {
                // PUZZLE SOLVED!
                playSfx(ChessSoundEffect.BRILLIANT)
                val newStreak = st.streakCount + 1
                val newRush = st.rushSolvedCount + 1
                _puzzleState.update {
                    it.copy(
                        board = afterPlayer,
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
                    recordDailyActivity(0, 1, puzzle.xp, cur.playerRatedElo)
                    if (st.subMode in setOf(PuzzlePlaySubMode.PUZZLE_RUSH, PuzzlePlaySubMode.PUZZLE_STREAK)) {
                        delay(650L)
                        loadNextPuzzleInSession()
                    }
                }
            } else {
                // Play opponent's forced tactical reply automatically!
                val replyUci = puzzle.moves[nextReplyIdx]
                val replyMove = afterPlayer.findLegalMoveFromUci(replyUci)
                if (replyMove != null) {
                    val afterReply = afterPlayer.makeMove(replyMove)
                    _puzzleState.update {
                        it.copy(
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
            // Wrong move!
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
    // OPENINGS EXPLORER, FAVORITES & CUSTOM BOARD EDITOR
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

    fun deleteArchivedGame(id: Long) {
        viewModelScope.launch { container.dao.deleteSavedGame(id) }
    }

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
