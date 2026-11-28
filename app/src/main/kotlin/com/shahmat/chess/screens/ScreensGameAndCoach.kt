package com.shahmat.chess.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.ActiveMatchState
import com.shahmat.chess.AppScreenRoute
import com.shahmat.chess.BoardEditorState
import com.shahmat.chess.GameModeType
import com.shahmat.chess.MatchHistoryReducer
import com.shahmat.chess.ShahmatMainViewModel
import com.shahmat.chess.classification.ClassifiedMove
import com.shahmat.chess.coach.CoachExplanationLevel
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.GameTermination
import com.shahmat.chess.core.Piece
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.PieceType
import com.shahmat.chess.core.Square
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.themes.BoardThemePreset
import com.shahmat.chess.themes.PieceSetStyle
import com.shahmat.chess.ui.BlindfoldVisibility
import com.shahmat.chess.ui.ChessPieceRenderer.drawChessPiece
import com.shahmat.chess.ui.InteractiveChessboard
import com.shahmat.chess.ui.ShahmatLuxuryCard
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.ShahmatPillBadge
import com.shahmat.chess.ui.VerticalEvalBar
import com.shahmat.chess.ui.moveCategoryColor

/**
 * Professional Board-First In-Game Match UI & Hybrid AI Coach Screen (Part 6 & Part 8).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GameAndCoachScreen(
    vm: ShahmatMainViewModel,
    matchState: ActiveMatchState,
    editorState: BoardEditorState,
    settings: UserSettingsState,
    showDedicatedCoachPanel: Boolean
) {
    val isAr = settings.languageCode == "ar"
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    if (matchState.mode == GameModeType.CUSTOM_POSITION && matchState.moveHistory.isEmpty()) {
        CustomPositionEditorView(vm = vm, editorState = editorState, settings = settings)
        return
    }

    var selectedClassifiedPopup by remember { mutableStateOf<ClassifiedMove?>(null) }
    var coachQuestionInput by remember { mutableStateOf("") }
    var confirmResignDialog by remember { mutableStateOf(false) }
    var confirmDrawDialog by remember { mutableStateOf(false) }
    var showMatchOptionsSheet by remember { mutableStateOf(false) }

    val latestPly = matchState.moveHistory.size - 1
    val latestClassified = if (settings.showLiveMoveClassification && latestPly >= 0) {
        matchState.classifications[latestPly]
    } else null

    val topColor = if (matchState.isBoardFlipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite
    val (whiteDisplayName, blackDisplayName) = remember(matchState, settings.playerName, isAr) {
        MatchHistoryReducer.resolvePlayerNames(matchState, settings.playerName, isAr)
    }

    Scaffold(
        topBar = {
            if (!matchState.isFullscreenBoard) {
                ScreenHeader(
                    title = if (showDedicatedCoachPanel) {
                        if (isAr) "المدرب الذكي AI Coach" else "AI Chess Coach"
                    } else {
                        if (isAr) matchState.mode.titleAr else matchState.mode.titleEn
                    },
                    isArabic = isAr,
                    onBack = { vm.navigateBack() },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { vm.toggleFullscreenBoard() }) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "Immersive Board")
                            }
                            IconButton(onClick = { vm.openAnalysisBoard(fen = matchState.currentBoard.toFen()) }) {
                                Icon(Icons.Default.Analytics, contentDescription = "Analyze", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { showMatchOptionsSheet = true }) {
                                Icon(Icons.Default.MoreHoriz, contentDescription = "Match Options")
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .let { if (matchState.isFullscreenBoard) it.statusBarsPadding() else it },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Immersive Exit Bar when in Fullscreen Mode
            if (matchState.isFullscreenBoard) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShahmatPillBadge(text = "${matchState.mode.titleEn} • ${matchState.timeControl.label}")
                        IconButton(onClick = { vm.toggleFullscreenBoard() }) {
                            Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Fullscreen", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // 1. Top Player / Opponent Clock & Captured Pieces Strip
            item {
                PlayerClockStrip(
                    name = if (topColor == PieceColor.WHITE) whiteDisplayName else blackDisplayName,
                    side = topColor,
                    board = matchState.currentBoard,
                    showCapturedPieces = settings.showCapturedPieces,
                    remainingMs = if (topColor == PieceColor.WHITE) matchState.whiteRemainingMs else matchState.blackRemainingMs,
                    isActiveTurn = matchState.currentBoard.sideToMove == topColor && !matchState.effectiveTermination.isGameOver,
                    isTimed = matchState.timeControl.isTimed,
                    isThinking = matchState.isBotThinking && matchState.currentBoard.sideToMove == topColor
                )
            }

            // 2. Interactive Board + Smooth Eval Bar + Optional Clock-Safe Pass-and-Play Handoff Overlay
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (settings.showEvalBar) {
                            VerticalEvalBar(
                                evalWhitePerspective = matchState.liveEvalWhite,
                                isFlipped = matchState.isBoardFlipped,
                                modifier = Modifier
                                    .height(336.dp)
                                    .padding(end = 5.dp)
                            )
                        }

                        InteractiveChessboard(
                            board = matchState.currentBoard,
                            previousBoard = matchState.previousBoard,
                            onMoveSelected = { mv -> vm.onUserBoardMove(mv) },
                            modifier = Modifier.weight(1f),
                            isFlipped = matchState.isBoardFlipped,
                            interactionEnabled = !matchState.effectiveTermination.isGameOver &&
                                !matchState.isPaused &&
                                !matchState.awaitingPassAndPlayHandoff,
                            boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                            customLightSquare = Color(settings.customLightSquareArgb),
                            customDarkSquare = Color(settings.customDarkSquareArgb),
                            customWhitePiece = Color(settings.customWhitePieceArgb),
                            customBlackPiece = Color(settings.customBlackPieceArgb),
                            pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                            pieceScale = settings.pieceScale,
                            borderDp = settings.borderThicknessDp,
                            coordinateStyle = settings.coordinateStyle,
                            animationSpeedFactor = settings.animationSpeedFactor,
                            lowEffectsMode = settings.lowEffectsMode,
                            showLegalMoves = settings.showLegalMoves,
                            highlightLastMove = settings.highlightLastMove,
                            showArrows = settings.showArrows,
                            showThreatSquares = settings.showThreatSquares,
                            colorBlindSafe = settings.colorBlindSafe,
                            lastMove = matchState.lastMove,
                            latestClassification = latestClassified,
                            onClassificationBadgeTap = { cm -> selectedClassifiedPopup = cm },
                            arrows = matchState.activeArrows,
                            blindfoldMode = matchState.blindfoldMode,
                            isArabic = isAr
                        )
                    }

                    // Pass-and-Play Clock-Safe Handoff Card (Part 6)
                    if (matchState.awaitingPassAndPlayHandoff) {
                        val nextSideName = if (matchState.currentBoard.sideToMove == PieceColor.WHITE) whiteDisplayName else blackDisplayName
                        Surface(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            border = BorderStroke(1.6.dp, ShahmatPalette.RoyalGold),
                            shadowElevation = 18.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ShahmatPillBadge(
                                    text = if (isAr) "الساعة متوقفة مؤقتًا للتسليم" else "Clock Paused for Handoff",
                                    accentColor = ShahmatPalette.EmeraldAccent
                                )
                                Text(
                                    text = if (isAr) "الدور الآن على: $nextSideName" else "Turn: $nextSideName",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Button(
                                    onClick = { vm.dismissPassAndPlayHandoff() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isAr) "جاهز — ابدأ دوري" else "Ready — Start My Turn", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Bottom Player Clock & Captured Pieces Strip
            item {
                PlayerClockStrip(
                    name = if (bottomColor == PieceColor.WHITE) whiteDisplayName else blackDisplayName,
                    side = bottomColor,
                    board = matchState.currentBoard,
                    showCapturedPieces = settings.showCapturedPieces,
                    remainingMs = if (bottomColor == PieceColor.WHITE) matchState.whiteRemainingMs else matchState.blackRemainingMs,
                    isActiveTurn = matchState.currentBoard.sideToMove == bottomColor && !matchState.effectiveTermination.isGameOver,
                    isTimed = matchState.timeControl.isTimed,
                    isThinking = false
                )
            }

            // 4. Game Over Result Card OR Active Hint / Drill Banner
            item {
                val term = matchState.effectiveTermination
                if (term.isGameOver) {
                    ShahmatLuxuryCard(highlighted = true) {
                        Text(
                            text = terminationLabel(term, isAr),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$whiteDisplayName vs $blackDisplayName • ${term.pgnResult()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { vm.launchPostGameReview() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isAr) "مراجعة المباراة" else "Game Review")
                            }
                            if (matchState.mode == GameModeType.SURVIVAL_AGAINST_BOTS &&
                                ((term.pgnResult() == "1-0" && matchState.playerColor == PieceColor.WHITE) ||
                                    (term.pgnResult() == "0-1" && matchState.playerColor == PieceColor.BLACK))
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        vm.startNewMatch(
                                            mode = GameModeType.SURVIVAL_AGAINST_BOTS,
                                            playerColor = matchState.playerColor,
                                            botConfig = matchState.botConfig,
                                            survivalStage = matchState.survivalStage + 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAr) "المرحلة التالية →" else "Next Boss →")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { vm.rematchCurrentGame(swapColors = true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "إعادة المباراة" else "Rematch")
                                }
                            }
                        }
                    }
                } else {
                    val banner = matchState.statusBannerMessage
                        ?: matchState.activeEndgameDrill?.let { if (isAr) it.goalAr else it.goalEn }
                        ?: matchState.activeOpeningDrill?.let { "${it.eco} • ${if (isAr) it.ideaAr else it.ideaEn}" }

                    if (banner != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ShahmatPalette.RoyalGold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = banner,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 5. Horizontal SAN Move Tape with Tappable Classification Badges
            if (matchState.sanHistory.isNotEmpty() && !matchState.isFullscreenBoard) {
                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(matchState.sanHistory) { idx, san ->
                            val cm = if (settings.showLiveMoveClassification) matchState.classifications[idx] else null
                            val movePrefix = if (idx % 2 == 0) "${(idx / 2) + 1}." else ""
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (idx == matchState.sanHistory.lastIndex) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else Color.Transparent,
                                modifier = Modifier.clickable { if (cm != null) selectedClassifiedPopup = cm }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("$movePrefix$san", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                                    if (cm != null) {
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = cm.category.symbol,
                                            color = moveCategoryColor(cm.category, settings.colorBlindSafe),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Blindfold Quick Controls
            if (matchState.mode == GameModeType.BLINDFOLD_CHESS) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BlindfoldVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = matchState.blindfoldMode == vis,
                                onClick = { vm.setBlindfoldVisibility(vis) },
                                label = { Text(vis.name.replace("_", " "), fontSize = 11.sp) }
                            )
                        }
                        AssistChip(
                            onClick = { vm.peekBlindfoldBoard3Seconds() },
                            leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null, Modifier.size(16.dp)) },
                            label = { Text(if (isAr) "نظرة 3 ثوانٍ" else "Peek 3s") }
                        )
                    }
                }
            }

            // 7. Clean Grouped Primary Control Bar (No Cluttered Icon Sprawl!)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.undoMove() }, enabled = matchState.moveHistory.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = if (isAr) "تراجع" else "Undo")
                        }
                        IconButton(onClick = { vm.redoMove() }, enabled = matchState.redoStack.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = if (isAr) "إعادة" else "Redo")
                        }
                        IconButton(onClick = { vm.flipBoard() }) {
                            Icon(Icons.Default.SwapVert, contentDescription = if (isAr) "تدوير الرقعة" else "Flip Board")
                        }
                        IconButton(onClick = { vm.requestCoachHint() }) {
                            Icon(Icons.Default.Lightbulb, contentDescription = if (isAr) "تلميح" else "Hint", tint = ShahmatPalette.RoyalGold)
                        }
                        if (matchState.timeControl.isTimed) {
                            IconButton(onClick = { vm.togglePause() }) {
                                Icon(
                                    if (matchState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = if (isAr) "إيقاف مؤقت" else "Pause"
                                )
                            }
                        }
                        IconButton(onClick = { showMatchOptionsSheet = true }) {
                            Icon(Icons.Default.MoreHoriz, contentDescription = if (isAr) "خيارات المباراة" else "More Controls")
                        }
                    }
                }
            }

            // 8. Hybrid AI Coach Panel
            if (!matchState.isFullscreenBoard &&
                (showDedicatedCoachPanel || matchState.mode == GameModeType.AI_COACH_MODE || matchState.latestCoachFeedback != null)
            ) {
                item {
                    EditorialCard(
                        title = if (isAr) "المدرب الذكي المحلي (Stockfish 17 + تحليل المفاهيم)"
                        else "Local Hybrid AI Chess Coach"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CoachExplanationLevel.entries.forEach { lvl ->
                                FilterChip(
                                    selected = settings.coachLevel == lvl.name,
                                    onClick = { vm.updateSettings { it.copy(coachLevel = lvl.name) } },
                                    label = { Text(if (isAr) lvl.titleAr else lvl.titleEn, fontSize = 11.sp) }
                                )
                            }
                        }

                        val fb = matchState.latestCoachFeedback
                        if (fb != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isAr) fb.headlineAr else fb.headlineEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isAr) fb.explanationAr else fb.explanationEn,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isAr) fb.threatDescriptionAr else fb.threatDescriptionEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = ShahmatPalette.CrimsonAlert
                            )
                            Text(
                                text = if (isAr) fb.suggestedPlanAr else fb.suggestedPlanEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = ShahmatPalette.EmeraldAccent
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isAr) "العب نقلة على الرقعة ليقوم المدرب بتحليلها وشرح الفكرة والتهديدات."
                                else "Play a move on the board to receive live tactical and positional coaching.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(onClick = { vm.requestCoachHint() }, label = { Text(if (isAr) "تلميح" else "Hint") })
                            AssistChip(onClick = { vm.showCoachBestMoveArrow() }, label = { Text(if (isAr) "أفضل نقلة" else "Best Arrow") })
                            AssistChip(onClick = { vm.findOpponentThreatTool() }, label = { Text(if (isAr) "تهديد الخصم" else "Find Threat") })
                            AssistChip(
                                onClick = { vm.toggleWhatIfSandbox() },
                                label = {
                                    Text(
                                        if (matchState.whatIfSandboxActive) {
                                            if (isAr) "إنهاء ماذا لو؟" else "Exit What-If"
                                        } else {
                                            if (isAr) "ماذا لو؟" else "What If?"
                                        }
                                    )
                                }
                            )
                            AssistChip(onClick = { vm.continueVariationStep() }, label = { Text(if (isAr) "متابعة الخط" else "Step Best") })
                        }

                        Spacer(Modifier.height(10.dp))
                        if (matchState.coachChatMessages.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                matchState.coachChatMessages.takeLast(4).forEach { (who, msg) ->
                                    Text("$who: $msg", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = coachQuestionInput,
                                onValueChange = { coachQuestionInput = it },
                                placeholder = {
                                    Text(if (isAr) "اسأل المدرب عن الخطة أو التهديد..." else "Ask Coach about plans or threats...")
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                vm.askCoachQuestion(coachQuestionInput)
                                coachQuestionInput = ""
                            }) {
                                Text(if (isAr) "اسأل" else "Ask")
                            }
                        }
                    }
                }
            }
        }
    }

    // Grouped Match Controls & Options Modal Bottom Sheet (Part 8)
    if (showMatchOptionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMatchOptionsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isAr) "إدارة المباراة والأدوات" else "Match Controls & Tools",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                // Group 1: Match Actions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showMatchOptionsSheet = false
                            confirmDrawDialog = true
                        },
                        enabled = !matchState.effectiveTermination.isGameOver,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "عرض تعادل" else "Offer Draw")
                    }
                    OutlinedButton(
                        onClick = {
                            showMatchOptionsSheet = false
                            confirmResignDialog = true
                        },
                        enabled = !matchState.effectiveTermination.isGameOver,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = ShahmatPalette.CrimsonAlert, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "استسلام" else "Resign", color = ShahmatPalette.CrimsonAlert)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showMatchOptionsSheet = false
                            vm.rematchCurrentGame(swapColors = false)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "إعادة البدء" else "Restart")
                    }
                    OutlinedButton(
                        onClick = {
                            showMatchOptionsSheet = false
                            vm.navigateTo(AppScreenRoute.AI_COACH)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "المدرب الذكي" else "AI Coach")
                    }
                }

                // Group 2: Over-the-Board 2-Player Controls (when in 2P)
                if (matchState.isTwoPlayerMatch) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isAr) "تدوير الرقعة 180° تلقائيًا بعد كل نقلة" else "Auto-Rotate 180° After Move")
                        Switch(checked = matchState.autoFlipTwoPlayer, onCheckedChange = { vm.setAutoFlipTwoPlayer(it) })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isAr) "شاشة تسليم الهاتف الآمنة للساعة" else "Clock-Safe Turn Handoff")
                        Switch(checked = matchState.passAndPlayHandoff, onCheckedChange = { vm.setPassAndPlayHandoff(it) })
                    }
                }

                // Group 3: Quick Audio, Haptics & Board Theme Shortcuts
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = settings.soundEnabled,
                        onClick = { vm.updateSettings { it.copy(soundEnabled = !it.soundEnabled) } },
                        leadingIcon = {
                            Icon(if (settings.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(if (isAr) "الصوت" else "Sound") }
                    )
                    FilterChip(
                        selected = settings.vibrationEnabled,
                        onClick = { vm.updateSettings { it.copy(vibrationEnabled = !it.vibrationEnabled) } },
                        label = { Text(if (isAr) "الاهتزاز" else "Haptics") }
                    )
                    AssistChip(
                        onClick = {
                            showMatchOptionsSheet = false
                            vm.navigateTo(AppScreenRoute.THEMES)
                        },
                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isAr) "تخصيص الرقعة" else "Board Style") }
                    )
                }

                // Group 4: Export & Analysis
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(matchState.currentBoard.toFen()))
                            vm.setStatusBanner(if (isAr) "تم نسخ رمز FEN إلى الحافظة." else "Copied position FEN to clipboard.")
                            showMatchOptionsSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "نسخ FEN" else "Copy FEN")
                    }
                    Button(
                        onClick = {
                            val pgn = vm.exportCurrentMatchPgn()
                            clipboard.setText(AnnotatedString(pgn))
                            vm.sharePgnFile(context, pgn)
                            showMatchOptionsSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "تصدير PGN" else "Share PGN")
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Classification Explanation Popup when tapping the on-board badge or move list!
    val popupCm = selectedClassifiedPopup
    if (popupCm != null) {
        AlertDialog(
            onDismissRequest = { selectedClassifiedPopup = null },
            title = {
                Text(
                    text = "${popupCm.moveSan}  ${popupCm.category.symbol}  ${if (isAr) popupCm.category.titleAr else popupCm.category.titleEn}",
                    color = moveCategoryColor(popupCm.category, settings.colorBlindSafe),
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isAr) popupCm.reasonAr else popupCm.reasonEn)
                    Text(
                        text = "Eval: ${popupCm.evalBeforeWhite.formattedString()} → ${popupCm.evalAfterWhite.formattedString()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (popupCm.bestMoveSan != null) {
                        Text(
                            text = if (isAr) "أفضل نقلة للمحرك: ${popupCm.bestMoveSan}" else "Engine Best: ${popupCm.bestMoveSan}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ShahmatPalette.EmeraldAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedClassifiedPopup = null }) {
                    Text(if (isAr) "تم" else "OK")
                }
            }
        )
    }

    if (confirmResignDialog) {
        AlertDialog(
            onDismissRequest = { confirmResignDialog = false },
            title = { Text(if (isAr) "تأكيد الاستسلام" else "Confirm Resignation") },
            text = { Text(if (isAr) "هل ترغب فعلًا في إنهاء هذه المباراة بالاستسلام؟" else "Are you sure you want to resign this game?") },
            confirmButton = {
                Button(onClick = {
                    confirmResignDialog = false
                    vm.resignMatch()
                }) { Text(if (isAr) "تأكيد الاستسلام" else "Resign") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResignDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }

    if (confirmDrawDialog) {
        AlertDialog(
            onDismissRequest = { confirmDrawDialog = false },
            title = { Text(if (isAr) "عرض التعادل" else "Offer Draw") },
            text = {
                Text(
                    if (matchState.isTwoPlayerMatch) {
                        if (isAr) "هل يتفق اللاعبان على إنهاء المباراة بالتعادل؟" else "Do both players agree to a draw?"
                    } else {
                        if (isAr) "إرسال عرض تعادل إلى البوت؟" else "Send a draw offer to the bot?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmDrawDialog = false
                    vm.offerDraw()
                }) { Text(if (isAr) "تأكيد" else "Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDrawDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Custom Position Board Setup Editor (Place/erase pieces, set turn & castling, play vs Bot/2P or analyze).
 */
@Composable
private fun CustomPositionEditorView(
    vm: ShahmatMainViewModel,
    editorState: BoardEditorState,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var customFenInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "إنشاء وضع شطرنج مخصص" else "Custom Position Editor",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val theme = BoardThemePreset.fromId(settings.boardThemeId)
                val pieceStyle = PieceSetStyle.fromId(settings.pieceSetId)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(theme.frameArgb),
                    border = BorderStroke(1.dp, ShahmatPalette.RoyalGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        for (r in 7 downTo 0) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (f in 0..7) {
                                    val sq = Square.of(f, r)
                                    val piece = editorState.squares[sq.index]
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .background(if (sq.isLightSquare) Color(theme.lightSquareArgb) else Color(theme.darkSquareArgb))
                                            .clickable { vm.updateBoardEditorSquare(sq) }
                                    ) {
                                        if (piece != null) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                drawChessPiece(
                                                    piece = piece,
                                                    style = pieceStyle,
                                                    topLeft = Offset.Zero,
                                                    cellSize = size.minDimension,
                                                    scaleFactor = 0.86f
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "لوحة اختيار القطع والممحاة" else "Piece Brush & Eraser") {
                    for (color in listOf(PieceColor.WHITE, PieceColor.BLACK)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (pt in PieceType.entries) {
                                val candidate = Piece(color, pt)
                                val selected = editorState.selectedBrush == candidate
                                Surface(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable { vm.updateBoardEditorConfig { it.copy(selectedBrush = candidate) } },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (selected) BorderStroke(1.5.dp, ShahmatPalette.RoyalGold) else null
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawChessPiece(
                                            piece = candidate,
                                            style = PieceSetStyle.CLASSIC_STAUNTON,
                                            topLeft = Offset.Zero,
                                            cellSize = size.minDimension
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editorState.selectedBrush == null,
                            onClick = { vm.updateBoardEditorConfig { it.copy(selectedBrush = null) } },
                            label = { Text(if (isAr) "ممحاة" else "Eraser") }
                        )
                        OutlinedButton(onClick = {
                            vm.updateBoardEditorConfig { st ->
                                st.copy(
                                    squares = List(64) { idx ->
                                        when (Square(idx)) {
                                            Square.fromAlgebraic("e1") -> Piece(PieceColor.WHITE, PieceType.KING)
                                            Square.fromAlgebraic("e8") -> Piece(PieceColor.BLACK, PieceType.KING)
                                            else -> null
                                        }
                                    }
                                )
                            }
                        }) { Text(if (isAr) "ملكان فقط" else "Kings Only") }
                        OutlinedButton(onClick = {
                            vm.updateBoardEditorConfig { BoardEditorState() }
                        }) { Text(if (isAr) "ابتدائي" else "Reset") }
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "صاحب الدور وبدء اللعب أو التحليل" else "Turn, FEN & Launch") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editorState.sideToMove == PieceColor.WHITE,
                            onClick = { vm.updateBoardEditorConfig { it.copy(sideToMove = PieceColor.WHITE) } },
                            label = { Text(if (isAr) "النقلة للأبيض" else "White to Move") }
                        )
                        FilterChip(
                            selected = editorState.sideToMove == PieceColor.BLACK,
                            onClick = { vm.updateBoardEditorConfig { it.copy(sideToMove = PieceColor.BLACK) } },
                            label = { Text(if (isAr) "النقلة للأسود" else "Black to Move") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customFenInput,
                            onValueChange = { customFenInput = it },
                            placeholder = { Text("Paste FEN string...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = {
                            runCatching {
                                val parsed = ChessBoard.fromFen(customFenInput)
                                vm.updateBoardEditorConfig {
                                    it.copy(
                                        squares = List(64) { idx -> parsed.pieceAt(Square(idx)) },
                                        sideToMove = parsed.sideToMove,
                                        errorText = null
                                    )
                                }
                            }
                        }) { Text(if (isAr) "تطبيق" else "Load") }
                    }

                    editorState.errorText?.let { err ->
                        Spacer(Modifier.height(6.dp))
                        Text(err, color = ShahmatPalette.CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val fen = vm.buildValidFenFromEditor() ?: return@Button
                                vm.startNewMatch(
                                    mode = GameModeType.CLASSIC_CHESS,
                                    playerColor = editorState.sideToMove,
                                    customFen = fen
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isAr) "ضد البوت" else "Vs Bot") }

                        OutlinedButton(
                            onClick = {
                                val fen = vm.buildValidFenFromEditor() ?: return@OutlinedButton
                                vm.startNewMatch(
                                    mode = GameModeType.LOCAL_2_PLAYERS,
                                    customFen = fen,
                                    autoFlip2P = true
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isAr) "لاعبان" else "2 Players") }

                        OutlinedButton(
                            onClick = {
                                val fen = vm.buildValidFenFromEditor() ?: return@OutlinedButton
                                vm.openAnalysisBoard(fen = fen)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isAr) "تحليل" else "Analyze") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerClockStrip(
    name: String,
    side: PieceColor,
    board: ChessBoard,
    showCapturedPieces: Boolean,
    remainingMs: Long,
    isActiveTurn: Boolean,
    isTimed: Boolean,
    isThinking: Boolean
) {
    val (capturedSymbols, materialDiff) = remember(board, side) {
        computeCapturedSummaryForSide(board, side)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isActiveTurn) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isActiveTurn) 1.4.dp else 0.7.dp,
            color = if (isActiveTurn) ShahmatPalette.RoyalGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (side == PieceColor.WHITE) "♔ $name" else "♚ $name",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isThinking) {
                        Spacer(Modifier.width(8.dp))
                        Text("•••", color = ShahmatPalette.RoyalGold, fontWeight = FontWeight.ExtraBold)
                    }
                }
                if (showCapturedPieces && (capturedSymbols.isNotEmpty() || materialDiff > 0)) {
                    Text(
                        text = buildString {
                            if (capturedSymbols.isNotEmpty()) append(capturedSymbols)
                            if (materialDiff > 0) append("  +$materialDiff")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isActiveTurn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.background.copy(alpha = 0.5f)
            ) {
                if (isTimed) {
                    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
                    val hrs = totalSec / 3600L
                    val mins = (totalSec % 3600L) / 60L
                    val secs = totalSec % 60L
                    val lowTime = remainingMs in 1L..15_000L
                    Text(
                        text = if (hrs > 0L) String.format("%d:%02d:%02d", hrs, mins, secs) else String.format("%02d:%02d", mins, secs),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = if (lowTime) ShahmatPalette.CrimsonAlert else MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = "∞",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun computeCapturedSummaryForSide(board: ChessBoard, side: PieceColor): Pair<String, Int> {
    val opp = side.opposite
    val initialCounts = mapOf(
        PieceType.QUEEN to 1,
        PieceType.ROOK to 2,
        PieceType.BISHOP to 2,
        PieceType.KNIGHT to 2,
        PieceType.PAWN to 8
    )
    val currentOppCounts = HashMap<PieceType, Int>()
    var myMat = 0
    var oppMat = 0
    for (idx in 0..63) {
        val p = board.pieceAt(Square(idx)) ?: continue
        if (p.type == PieceType.KING) continue
        val pts = when (p.type) {
            PieceType.QUEEN -> 9
            PieceType.ROOK -> 5
            PieceType.BISHOP, PieceType.KNIGHT -> 3
            PieceType.PAWN -> 1
            PieceType.KING -> 0
        }
        if (p.color == side) myMat += pts else {
            oppMat += pts
            currentOppCounts[p.type] = (currentOppCounts[p.type] ?: 0) + 1
        }
    }
    val sb = StringBuilder()
    for ((pt, startCount) in initialCounts) {
        val missing = (startCount - (currentOppCounts[pt] ?: 0)).coerceAtLeast(0)
        val glyph = when (pt) {
            PieceType.QUEEN -> "♛"
            PieceType.ROOK -> "♜"
            PieceType.BISHOP -> "♝"
            PieceType.KNIGHT -> "♞"
            PieceType.PAWN -> "♟"
            PieceType.KING -> ""
        }
        repeat(missing) { sb.append(glyph) }
    }
    return sb.toString() to (myMat - oppMat).coerceAtLeast(0)
}

private fun terminationLabel(term: GameTermination, isAr: Boolean): String = when (term) {
    GameTermination.CHECKMATE_WHITE_WINS -> if (isAr) "كش مات! فاز الأبيض (1-0)" else "Checkmate! White Wins (1-0)"
    GameTermination.CHECKMATE_BLACK_WINS -> if (isAr) "كش مات! فاز الأسود (0-1)" else "Checkmate! Black Wins (0-1)"
    GameTermination.STALEMATE -> if (isAr) "تعادل بالـ Stalemate (1/2-1/2)" else "Draw by Stalemate (1/2-1/2)"
    GameTermination.DRAW_THREEFOLD_REPETITION -> if (isAr) "تعادل بالتكرار الثلاثي للموقف" else "Draw by Threefold Repetition"
    GameTermination.DRAW_FIFTY_MOVE_RULE -> if (isAr) "تعادل بقاعدة الـ 50 نقلة" else "Draw by 50-Move Rule"
    GameTermination.DRAW_INSUFFICIENT_MATERIAL -> if (isAr) "تعادل لعدم كفاية القطع للمات" else "Draw by Insufficient Material"
    GameTermination.DRAW_AGREEMENT -> if (isAr) "تعادل بالاتفاق (1/2-1/2)" else "Draw by Agreement (1/2-1/2)"
    GameTermination.TIMEOUT_WHITE_WINS -> if (isAr) "انتهى وقت الأسود — فاز الأبيض!" else "Time Out — White Wins!"
    GameTermination.TIMEOUT_BLACK_WINS -> if (isAr) "انتهى وقت الأبيض — فاز الأسود!" else "Time Out — Black Wins!"
    GameTermination.RESIGNATION_WHITE_WINS -> if (isAr) "استسلم الأسود — فاز الأبيض!" else "Black Resigned — White Wins!"
    GameTermination.RESIGNATION_BLACK_WINS -> if (isAr) "استسلم الأبيض — فاز الأسود!" else "White Resigned — Black Wins!"
    GameTermination.ONGOING -> ""
}
