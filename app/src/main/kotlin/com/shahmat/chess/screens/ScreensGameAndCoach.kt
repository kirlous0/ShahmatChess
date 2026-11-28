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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.ActiveMatchState
import com.shahmat.chess.AppScreenRoute
import com.shahmat.chess.BoardEditorState
import com.shahmat.chess.GameModeType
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
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.VerticalEvalBar
import com.shahmat.chess.ui.moveCategoryColor

/**
 * Main Game Screen & AI Coach Screen (Maximizes Board Real Estate + Full Controls + All 10 Coach Tools + Custom Position Editor).
 */
@OptIn(ExperimentalLayoutApi::class)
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

    // If mode is CUSTOM_POSITION, show the interactive Board Position Setup Editor!
    if (matchState.mode == GameModeType.CUSTOM_POSITION && matchState.moveHistory.isEmpty()) {
        CustomPositionEditorView(vm = vm, editorState = editorState, settings = settings)
        return
    }

    var selectedClassifiedPopup by remember { mutableStateOf<ClassifiedMove?>(null) }
    var coachQuestionInput by remember { mutableStateOf("") }
    var confirmResignDialog by remember { mutableStateOf(false) }

    val latestPly = matchState.moveHistory.size - 1
    val latestClassified = if (settings.showLiveMoveClassification && latestPly >= 0) {
        matchState.classifications[latestPly]
    } else null

    val topColor = if (matchState.isBoardFlipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (showDedicatedCoachPanel) {
                    if (isAr) "المدرب الذكي AI Coach" else "AI Chess Coach"
                } else {
                    if (isAr) matchState.mode.titleAr else matchState.mode.titleEn
                },
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    Row {
                        IconButton(onClick = {
                            vm.updateSettings { it.copy(voiceCoachEnabled = !it.voiceCoachEnabled) }
                        }) {
                            Icon(
                                Icons.Default.VolumeUp,
                                contentDescription = "Voice Coach",
                                tint = if (settings.voiceCoachEnabled) ShahmatPalette.RoyalGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            vm.openAnalysisBoard(fen = matchState.currentBoard.toFen())
                        }) {
                            Icon(Icons.Default.Analytics, contentDescription = "Analyze")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Top Opponent / Player Clock Strip
            item {
                PlayerClockStrip(
                    name = playerDisplayName(matchState, topColor, settings.playerName, isAr),
                    remainingMs = if (topColor == PieceColor.WHITE) matchState.whiteRemainingMs else matchState.blackRemainingMs,
                    isActiveTurn = matchState.currentBoard.sideToMove == topColor && !matchState.effectiveTermination.isGameOver,
                    isTimed = matchState.timeControl.isTimed,
                    isThinking = matchState.isBotThinking && matchState.currentBoard.sideToMove == topColor,
                    lastMoveTimeMs = matchState.moveTimeSpentMs.lastOrNull()
                )
            }

            // 2. Maximized Interactive Chessboard + Live Eval Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.showEvalBar) {
                        VerticalEvalBar(
                            evalWhitePerspective = matchState.liveEvalWhite,
                            isFlipped = matchState.isBoardFlipped,
                            modifier = Modifier
                                .height(330.dp)
                                .padding(end = 4.dp)
                        )
                    }

                    InteractiveChessboard(
                        board = matchState.currentBoard,
                        onMoveSelected = { mv -> vm.onUserBoardMove(mv) },
                        modifier = Modifier.weight(1f),
                        isFlipped = matchState.isBoardFlipped,
                        interactionEnabled = !matchState.effectiveTermination.isGameOver && !matchState.isPaused,
                        boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                        customLightSquare = Color(settings.customLightSquareArgb),
                        customDarkSquare = Color(settings.customDarkSquareArgb),
                        customWhitePiece = Color(settings.customWhitePieceArgb),
                        customBlackPiece = Color(settings.customBlackPieceArgb),
                        pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                        pieceScale = settings.pieceScale,
                        borderDp = settings.borderThicknessDp,
                        animationSpeedFactor = settings.animationSpeedFactor,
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
            }

            // 3. Bottom Player Clock Strip
            item {
                PlayerClockStrip(
                    name = playerDisplayName(matchState, bottomColor, settings.playerName, isAr),
                    remainingMs = if (bottomColor == PieceColor.WHITE) matchState.whiteRemainingMs else matchState.blackRemainingMs,
                    isActiveTurn = matchState.currentBoard.sideToMove == bottomColor && !matchState.effectiveTermination.isGameOver,
                    isTimed = matchState.timeControl.isTimed,
                    isThinking = false,
                    lastMoveTimeMs = matchState.moveTimeSpentMs.lastOrNull()
                )
            }

            // 4. Status / Endgame / Opening Drill Goal / Game Over Banner
            item {
                val term = matchState.effectiveTermination
                if (term.isGameOver) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.2.dp, ShahmatPalette.RoyalGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = terminationLabel(term, isAr),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.launchPostGameReview() }) {
                                    Text(if (isAr) "مراجعة شاملة للمباراة" else "Game Review")
                                }
                                if (matchState.mode == GameModeType.SURVIVAL_AGAINST_BOTS &&
                                    ((term.pgnResult() == "1-0" && matchState.playerColor == PieceColor.WHITE) ||
                                        (term.pgnResult() == "0-1" && matchState.playerColor == PieceColor.BLACK))
                                ) {
                                    OutlinedButton(onClick = {
                                        vm.startNewMatch(
                                            mode = GameModeType.SURVIVAL_AGAINST_BOTS,
                                            playerColor = matchState.playerColor,
                                            botConfig = matchState.botConfig,
                                            survivalStage = matchState.survivalStage + 1
                                        )
                                    }) {
                                        Text(if (isAr) "البوت التالي (+250 Elo) →" else "Next Boss (+250 Elo)")
                                    }
                                } else {
                                    OutlinedButton(onClick = {
                                        vm.startNewMatch(
                                            mode = matchState.mode,
                                            playerColor = matchState.playerColor,
                                            botConfig = matchState.botConfig,
                                            timeControl = matchState.timeControl
                                        )
                                    }) {
                                        Text(if (isAr) "مباراة جديدة" else "Rematch")
                                    }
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
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = banner,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 5. Move List with Live Move Classification Icons
            if (matchState.sanHistory.isNotEmpty()) {
                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(matchState.sanHistory) { idx, san ->
                            val cm = if (settings.showLiveMoveClassification) matchState.classifications[idx] else null
                            val movePrefix = if (idx % 2 == 0) "${(idx / 2) + 1}." else ""
                            Row(
                                modifier = Modifier
                                    .clickable { if (cm != null) selectedClassifiedPopup = cm }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("$movePrefix$san", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                                if (cm != null) {
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = cm.category.symbol,
                                        color = moveCategoryColor(cm.category, settings.colorBlindSafe),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Blindfold Controls (when in Blindfold mode)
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

            // 7. Match Control Action Bar (Undo, Redo, Flip, Hint, Pause, Draw, Resign, Copy FEN/PGN, Share)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { vm.undoMove() }, enabled = matchState.moveHistory.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { vm.redoMove() }, enabled = matchState.redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { vm.flipBoard() }) {
                        Icon(Icons.Default.SwapVert, contentDescription = "Flip")
                    }
                    IconButton(onClick = { vm.requestCoachHint() }) {
                        Icon(Icons.Default.Lightbulb, contentDescription = "Hint", tint = ShahmatPalette.RoyalGold)
                    }
                    if (matchState.timeControl.isTimed) {
                        IconButton(onClick = { vm.togglePause() }) {
                            Icon(if (matchState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = "Pause")
                        }
                    }
                    IconButton(onClick = { vm.offerDraw() }, enabled = !matchState.effectiveTermination.isGameOver) {
                        Icon(Icons.Default.Handshake, contentDescription = "Offer Draw")
                    }
                    IconButton(onClick = { confirmResignDialog = true }, enabled = !matchState.effectiveTermination.isGameOver) {
                        Icon(Icons.Default.Flag, contentDescription = "Resign", tint = ShahmatPalette.CrimsonAlert)
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(matchState.currentBoard.toFen()))
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy FEN")
                    }
                    IconButton(onClick = {
                        val pgn = vm.exportCurrentMatchPgn()
                        clipboard.setText(AnnotatedString(pgn))
                        vm.sharePgnFile(context, pgn)
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share PGN")
                    }
                    if (!showDedicatedCoachPanel) {
                        AssistChip(
                            onClick = { vm.navigateTo(AppScreenRoute.AI_COACH) },
                            leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, Modifier.size(16.dp)) },
                            label = { Text(if (isAr) "أدوات المدرب" else "Coach") }
                        )
                    }
                }
            }

            // 8. Interactive AI Coach Panel (Always active in AI_COACH mode/screen or when Coach feedback arrives!)
            if (showDedicatedCoachPanel || matchState.mode == GameModeType.AI_COACH_MODE || matchState.latestCoachFeedback != null) {
                item {
                    EditorialCard(title = if (isAr) "المدرب الذكي الهجين (Stockfish + قاعدة المعرفة + نموذج محلي)" else "Hybrid AI Chess Coach") {
                        // Explanation Depth Level Selector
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
                                style = MaterialTheme.typography.labelMedium,
                                color = ShahmatPalette.CrimsonAlert
                            )
                            Text(
                                text = if (isAr) fb.suggestedPlanAr else fb.suggestedPlanEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = ShahmatPalette.EmeraldAccent
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isAr) "العب نقلة على الرقعة ليقوم المدرب بتحليلها وشرح الفكرة والتهديدات فورًا."
                                else "Make a move on the board to receive live tactical & strategic coaching.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        // All Coach Interactive Tools
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(onClick = { vm.requestCoachHint() }, label = { Text(if (isAr) "تلميح (Hint)" else "Hint") })
                            AssistChip(onClick = { vm.showCoachBestMoveArrow() }, label = { Text(if (isAr) "أفضل نقلة" else "Best Move") })
                            AssistChip(onClick = { vm.findOpponentThreatTool() }, label = { Text(if (isAr) "تهديد الخصم" else "Find Threat") })
                            AssistChip(
                                onClick = { vm.toggleWhatIfSandbox() },
                                label = {
                                    Text(
                                        if (matchState.whatIfSandboxActive) {
                                            if (isAr) "إنهاء ماذا لو؟" else "Exit What-If"
                                        } else {
                                            if (isAr) "ماذا لو؟ (What If)" else "What If?"
                                        }
                                    )
                                }
                            )
                            AssistChip(onClick = { vm.continueVariationStep() }, label = { Text(if (isAr) "متابعة الخط" else "Continue Line") })
                            AssistChip(onClick = { vm.undoMove() }, label = { Text(if (isAr) "إعادة المحاولة (Retry)" else "Retry Move") })
                            AssistChip(
                                onClick = { vm.openAnalysisBoard(matchState.currentBoard.toFen()) },
                                label = { Text(if (isAr) "تحليل عميق" else "Analyze Position") }
                            )
                        }

                        // Free-Form "Ask Coach" Q&A Chat!
                        Spacer(Modifier.height(10.dp))
                        if (matchState.coachChatMessages.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                matchState.coachChatMessages.takeLast(4).forEach { (who, msg) ->
                                    Text("$who: $msg", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = coachQuestionInput,
                                onValueChange = { coachQuestionInput = it },
                                placeholder = {
                                    Text(if (isAr) "اسأل المدرب: ما خطتي؟ ما التهديد؟" else "Ask Coach: What is my plan? Any threat?")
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

    // Classification Explanation Popup when tapping a move badge on board or move list!
    val popupCm = selectedClassifiedPopup
    if (popupCm != null) {
        AlertDialog(
            onDismissRequest = { selectedClassifiedPopup = null },
            title = {
                Text(
                    text = "${popupCm.moveSan}  ${popupCm.category.symbol}  ${if (isAr) popupCm.category.titleAr else popupCm.category.titleEn}",
                    color = moveCategoryColor(popupCm.category, settings.colorBlindSafe)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isAr) popupCm.reasonAr else popupCm.reasonEn)
                    Text(
                        text = "Eval: ${popupCm.evalBeforeWhite.formattedString()} → ${popupCm.evalAfterWhite.formattedString()}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (popupCm.bestMoveSan != null) {
                        Text(
                            text = if (isAr) "أفضل نقلة للمحرك: ${popupCm.bestMoveSan}" else "Engine Best: ${popupCm.bestMoveSan}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ShahmatPalette.EmeraldAccent
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedClassifiedPopup = null }) {
                    Text(if (isAr) "إغلاق" else "OK")
                }
            }
        )
    }

    if (confirmResignDialog) {
        AlertDialog(
            onDismissRequest = { confirmResignDialog = false },
            title = { Text(if (isAr) "تأكيد الاستسلام" else "Confirm Resignation") },
            text = { Text(if (isAr) "هل ترغب في إنهاء المباراة بالاستسلام؟" else "Are you sure you want to resign this match?") },
            confirmButton = {
                Button(onClick = {
                    confirmResignDialog = false
                    vm.resignMatch()
                }) { Text(if (isAr) "نعم، استسلام" else "Resign") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResignDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Custom Position Board Setup Editor (Place/erase pieces freely, set turn & castling, play or analyze!).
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
                title = if (isAr) "إنشاء وتعديل وضع شطرنج مخصص" else "Custom Position Editor",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. 8x8 Tappable Setup Grid
            item {
                val theme = BoardThemePreset.fromId(settings.boardThemeId)
                val pieceStyle = PieceSetStyle.fromId(settings.pieceSetId)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(theme.frameArgb),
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

            // 2. Piece Brush Palette + Eraser
            item {
                EditorialCard(title = if (isAr) "اختر القطعة للوضع على الرقعة (أو الممحاة)" else "Select Piece Brush or Eraser") {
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
                            label = { Text(if (isAr) "ممحاة المربع" else "Eraser") }
                        )
                        OutlinedButton(onClick = {
                            vm.updateBoardEditorConfig { st ->
                                st.copy(
                                    squares = List(64) { idx ->
                                        val sq = Square(idx)
                                        when (sq) {
                                            Square.fromAlgebraic("e1") -> Piece(PieceColor.WHITE, PieceType.KING)
                                            Square.fromAlgebraic("e8") -> Piece(PieceColor.BLACK, PieceType.KING)
                                            else -> null
                                        }
                                    }
                                )
                            }
                        }) { Text(if (isAr) "إفراغ (ملكان فقط)" else "Clear (Kings Only)") }
                        OutlinedButton(onClick = {
                            vm.updateBoardEditorConfig { BoardEditorState() }
                        }) { Text(if (isAr) "الوضع الابتدائي" else "Reset") }
                    }
                }
            }

            // 3. Side to move + FEN Import + Play/Analyze Buttons
            item {
                EditorialCard(title = if (isAr) "إعدادات الدور واستيراد FEN" else "Turn & FEN") {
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
                                    mode = GameModeType.PLAY_VS_COMPUTER,
                                    playerColor = editorState.sideToMove,
                                    customFen = fen
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isAr) "العب ضد البوت" else "Play vs Bot") }

                        OutlinedButton(
                            onClick = {
                                val fen = vm.buildValidFenFromEditor() ?: return@OutlinedButton
                                vm.openAnalysisBoard(fen = fen)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isAr) "تحليل الوضع" else "Analyze") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerClockStrip(
    name: String,
    remainingMs: Long,
    isActiveTurn: Boolean,
    isTimed: Boolean,
    isThinking: Boolean,
    lastMoveTimeMs: Long?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (isActiveTurn) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isActiveTurn) 1.2.dp else 0.6.dp,
            color = if (isActiveTurn) ShahmatPalette.RoyalGold else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (isThinking) {
                    Spacer(Modifier.width(8.dp))
                    Text("•••", color = ShahmatPalette.RoyalGold, fontWeight = FontWeight.Bold)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (lastMoveTimeMs != null && !isActiveTurn) {
                    Text(
                        text = String.format("%.1fs", lastMoveTimeMs / 1000.0),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isTimed) {
                    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
                    val mins = totalSec / 60L
                    val secs = totalSec % 60L
                    val lowTime = remainingMs <= 15_000L
                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (lowTime) ShahmatPalette.CrimsonAlert else MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text("∞", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun playerDisplayName(
    st: ActiveMatchState,
    side: PieceColor,
    userName: String,
    isAr: Boolean
): String {
    if (st.mode == GameModeType.LOCAL_2_PLAYERS) {
        return if (side == PieceColor.WHITE) {
            if (isAr) "اللاعب الأول (الأبيض)" else "Player 1 (White)"
        } else {
            if (isAr) "اللاعب الثاني (الأسود)" else "Player 2 (Black)"
        }
    }
    return if (side == st.playerColor) {
        userName
    } else {
        val botTitle = if (isAr) st.botConfig.botNameAr else st.botConfig.botNameEn
        "$botTitle (${st.botConfig.targetElo})"
    }
}

private fun terminationLabel(term: GameTermination, isAr: Boolean): String = when (term) {
    GameTermination.CHECKMATE_WHITE_WINS -> if (isAr) "كش مات! فاز الأبيض (1-0)" else "Checkmate! White Wins (1-0)"
    GameTermination.CHECKMATE_BLACK_WINS -> if (isAr) "كش مات! فاز الأسود (0-1)" else "Checkmate! Black Wins (0-1)"
    GameTermination.STALEMATE -> if (isAr) "تعادل بالـ Stalemate (1/2-1/2)" else "Draw by Stalemate (1/2-1/2)"
    GameTermination.DRAW_THREEFOLD_REPETITION -> if (isAr) "تعادل بالتكرار الثلاثي للموقف" else "Draw by Threefold Repetition"
    GameTermination.DRAW_FIFTY_MOVE_RULE -> if (isAr) "تعادل بقاعدة الـ 50 نقلة" else "Draw by 50-Move Rule"
    GameTermination.DRAW_INSUFFICIENT_MATERIAL -> if (isAr) "تعادل لنقص القطع الكافية للمات" else "Draw by Insufficient Material"
    GameTermination.DRAW_AGREEMENT -> if (isAr) "تعادل بالاتفاق (1/2-1/2)" else "Draw by Agreement (1/2-1/2)"
    GameTermination.TIMEOUT_WHITE_WINS -> if (isAr) "انتهى وقت الأسود — فاز الأبيض!" else "Time Out — White Wins!"
    GameTermination.TIMEOUT_BLACK_WINS -> if (isAr) "انتهى وقت الأبيض — فاز الأسود!" else "Time Out — Black Wins!"
    GameTermination.RESIGNATION_WHITE_WINS -> if (isAr) "استسلم الأسود — فاز الأبيض!" else "Black Resigned — White Wins!"
    GameTermination.RESIGNATION_BLACK_WINS -> if (isAr) "استسلم الأبيض — فاز الأسود!" else "White Resigned — Black Wins!"
    GameTermination.ONGOING -> ""
}
