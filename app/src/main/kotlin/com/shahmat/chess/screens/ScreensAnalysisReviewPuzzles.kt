package com.shahmat.chess.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.AnalysisBoardState
import com.shahmat.chess.AppScreenRoute
import com.shahmat.chess.GameModeType
import com.shahmat.chess.PuzzleSessionState
import com.shahmat.chess.ShahmatMainViewModel
import com.shahmat.chess.analysis.FullGameReviewReport
import com.shahmat.chess.classification.MoveCategory
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.core.Square
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.engine.EvalScore
import com.shahmat.chess.puzzles.PuzzleCategory
import com.shahmat.chess.puzzles.PuzzlePlaySubMode
import com.shahmat.chess.themes.BoardThemePreset
import com.shahmat.chess.themes.PieceSetStyle
import com.shahmat.chess.ui.BoardArrow
import com.shahmat.chess.ui.InteractiveChessboard
import com.shahmat.chess.ui.InteractiveEvalGraph
import com.shahmat.chess.ui.InteractiveMoveTimeChart
import com.shahmat.chess.ui.ShahmatLuxuryCard
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.ShahmatPillBadge
import com.shahmat.chess.ui.VerticalEvalBar
import com.shahmat.chess.ui.moveCategoryColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Advanced Stockfish 17 MultiPV Analysis Board + Annotations + Variation Trees + Saved Positions (Part 9 & Part 13.4).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    vm: ShahmatMainViewModel,
    analysisState: AnalysisBoardState,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val clipboard = LocalClipboardManager.current
    val savedPositions by vm.savedAnalysisPositions.collectAsState()

    var showImportDialog by remember { mutableStateOf(false) }
    var showSavePositionDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }
    var saveTitleInput by remember { mutableStateOf("") }
    var commentDraft by remember(analysisState.cursorIndex) {
        mutableStateOf(analysisState.moveComments[analysisState.cursorIndex].orEmpty())
    }
    var arrowOriginSquare by remember { mutableStateOf<Square?>(null) }

    val board = analysisState.viewedBoard
    val rawEval = analysisState.engineResult?.primaryEval ?: EvalScore(0)
    val whiteEval = rawEval.toWhitePerspective(board.sideToMove)

    val pvArrows = remember(analysisState.engineResult, board) {
        analysisState.engineResult?.lines?.take(2)?.mapIndexedNotNull { idx, pv ->
            val uci = pv.pvUciMoves.firstOrNull() ?: return@mapIndexedNotNull null
            val mv = board.findLegalMoveFromUci(uci) ?: return@mapIndexedNotNull null
            BoardArrow(
                from = mv.from,
                to = mv.to,
                color = if (idx == 0) Color(0xDD10B981) else Color(0xAA3B82F6)
            )
        } ?: emptyList()
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "لوحة التحليل المتقدم (Stockfish 17)" else "Stockfish 17 Analysis Studio",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    Row {
                        IconButton(onClick = { showSavePositionDialog = true }) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Position", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { showImportDialog = true }) {
                            Icon(Icons.Default.FileUpload, contentDescription = "Import FEN/PGN")
                        }
                        IconButton(onClick = { clipboard.setText(AnnotatedString(vm.exportAnnotatedAnalysisPgn())) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Annotated PGN")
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
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Eval Bar + Annotated Interactive Board
            item {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    VerticalEvalBar(
                        evalWhitePerspective = whiteEval,
                        isFlipped = analysisState.isFlipped,
                        modifier = Modifier
                            .height(332.dp)
                            .padding(end = 5.dp)
                    )
                    InteractiveChessboard(
                        board = board,
                        previousBoard = analysisState.previousViewedBoard,
                        onMoveSelected = { vm.onAnalysisBoardMove(it) },
                        modifier = Modifier.weight(1f),
                        isFlipped = analysisState.isFlipped,
                        boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                        pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                        coordinateStyle = settings.coordinateStyle,
                        animationSpeedFactor = settings.animationSpeedFactor,
                        lowEffectsMode = settings.lowEffectsMode,
                        showThreatSquares = settings.showThreatSquares,
                        lastMove = analysisState.viewedLastMove,
                        arrows = pvArrows + analysisState.userArrows,
                        userHighlightedSquares = analysisState.userHighlightedSquares,
                        onSquareSecondaryToggle = { sq ->
                            // Long-press 1st square -> marks arrow origin or toggles square highlight; 2nd long-press draws arrow!
                            val prevOrigin = arrowOriginSquare
                            if (prevOrigin == null) {
                                arrowOriginSquare = sq
                                vm.toggleAnalysisSquareHighlight(sq)
                            } else if (prevOrigin == sq) {
                                arrowOriginSquare = null
                            } else {
                                vm.addOrToggleAnalysisArrow(prevOrigin, sq)
                                arrowOriginSquare = null
                            }
                        },
                        colorBlindSafe = settings.colorBlindSafe,
                        isArabic = isAr
                    )
                }
            }

            // 2. Cursor Navigation + Flip + Continue vs Bot / 2P + Puzzle Generator
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { vm.stepAnalysisCursor(0) }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Start")
                    }
                    IconButton(onClick = { vm.stepAnalysisCursor(analysisState.cursorIndex - 1) }) {
                        Icon(Icons.Default.NavigateBefore, contentDescription = "Previous")
                    }
                    IconButton(onClick = { vm.stepAnalysisCursor(analysisState.cursorIndex + 1) }) {
                        Icon(Icons.Default.NavigateNext, contentDescription = "Next")
                    }
                    IconButton(onClick = { vm.stepAnalysisCursor(analysisState.boardHistory.lastIndex) }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "End")
                    }
                    AssistChip(onClick = { vm.flipAnalysisBoard() }, label = { Text(if (isAr) "تدوير" else "Flip") })
                    AssistChip(
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.CLASSIC_CHESS,
                                playerColor = board.sideToMove,
                                customFen = board.toFen()
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                        label = { Text(if (isAr) "ضد البوت" else "Play vs Bot") }
                    )
                    AssistChip(
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.LOCAL_2_PLAYERS,
                                customFen = board.toFen(),
                                autoFlip2P = true
                            )
                        },
                        label = { Text(if (isAr) "لاعبان من هنا" else "Play 2P") }
                    )
                    AssistChip(
                        onClick = { vm.generatePuzzleFromCurrentAnalysis() },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null) },
                        label = { Text(if (isAr) "توليد لغز" else "Make Puzzle") }
                    )
                    if (analysisState.userHighlightedSquares.isNotEmpty() || analysisState.userArrows.isNotEmpty()) {
                        AssistChip(
                            onClick = { vm.clearAnalysisAnnotations() },
                            label = { Text(if (isAr) "مسح الرسوم" else "Clear Marks") }
                        )
                    }
                }
            }

            analysisState.generatedPuzzleBanner?.let { msg ->
                item {
                    Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // 3. Engine MultiPV Lines (1..5), WDL & Depth Controls
            item {
                EditorialCard(
                    title = "Stockfish 17 NNUE • Depth ${analysisState.engineResult?.depthReached ?: 0}/${analysisState.targetDepth}"
                ) {
                    val wdl = analysisState.engineResult?.lines?.firstOrNull()?.wdl
                    if (wdl != null) {
                        Text(
                            text = String.format("WDL: Win %.1f%%  •  Draw %.1f%%  •  Loss %.1f%%", wdl.winPct, wdl.drawPct, wdl.lossPct),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    val lines = analysisState.engineResult?.lines.orEmpty()
                    if (lines.isEmpty()) {
                        Text(
                            text = if (isAr) "جاري حساب الخطوط الرئيسية..." else "Calculating principal variations...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        lines.forEach { pv ->
                            val sanLine = formatPvLineToSan(board, pv.pvUciMoves.take(7))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable {
                                        val firstUci = pv.pvUciMoves.firstOrNull() ?: return@clickable
                                        board.findLegalMoveFromUci(firstUci)?.let { vm.onAnalysisBoardMove(it) }
                                    }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = pv.score.formattedString(),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ShahmatPalette.RoyalGold,
                                        modifier = Modifier.width(58.dp)
                                    )
                                    Text(sanLine, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isAr) "عمق البحث: ${analysisState.targetDepth} • عدد الخطوط (MultiPV): ${analysisState.multiPv}"
                        else "Search Depth: ${analysisState.targetDepth} • MultiPV Lines: ${analysisState.multiPv}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = analysisState.targetDepth.toFloat(),
                        onValueChange = { vm.updateAnalysisDepthAndMultiPv(it.roundToInt(), analysisState.multiPv) },
                        valueRange = 6f..24f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 4, 5).forEach { mpv ->
                            FilterChip(
                                selected = analysisState.multiPv == mpv,
                                onClick = { vm.updateAnalysisDepthAndMultiPv(analysisState.targetDepth, mpv) },
                                label = { Text("PV $mpv") }
                            )
                        }
                    }
                }
            }

            // 4. Move Tree, Branch Variations & Per-Move Comment Annotation
            item {
                EditorialCard(title = if (isAr) "شجرة النقلات والتفرعات والتعليقات" else "Move Tree, Variations & Annotations") {
                    if (analysisState.sanHistory.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            analysisState.sanHistory.forEachIndexed { idx, san ->
                                val num = if (idx % 2 == 0) "${(idx / 2) + 1}." else ""
                                val hasNote = analysisState.moveComments.containsKey(idx + 1)
                                FilterChip(
                                    selected = analysisState.cursorIndex == idx + 1,
                                    onClick = { vm.stepAnalysisCursor(idx + 1) },
                                    label = { Text("$num$san${if (hasNote) " 💬" else ""}", fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    if (analysisState.savedVariations.isNotEmpty()) {
                        Text(
                            text = if (isAr) "التفرعات المحفوظة:" else "Saved Branches:",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        analysisState.savedVariations.forEach { (lbl, line) ->
                            Text("• $lbl: ${line.joinToString(" ")}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    Text(
                        text = if (isAr) "ملاحظة: اضغط مطولًا على أي مربع لتمييزه أو رسم سهم تحليلي."
                        else "Tip: Long-press squares on the board to highlight or draw tactical arrows.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            label = { Text(if (isAr) "تعليق على هذه النقلة" else "Move Annotation / Comment") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { vm.setAnalysisMoveComment(analysisState.cursorIndex, commentDraft) }) {
                            Text(if (isAr) "حفظ" else "Annotate")
                        }
                    }
                }
            }

            // 5. Saved Study Positions Library
            if (savedPositions.isNotEmpty()) {
                item {
                    EditorialCard(title = if (isAr) "المواقف التحليلية المحفوظة (${savedPositions.size})" else "Saved Study Positions (${savedPositions.size})") {
                        savedPositions.take(8).forEach { sp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.loadSavedAnalysisPosition(sp) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sp.title, style = MaterialTheme.typography.titleSmall)
                                    Text(sp.fen, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                IconButton(onClick = { vm.deleteSavedAnalysisPosition(sp.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ShahmatPalette.CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(if (isAr) "استيراد FEN أو PGN" else "Import FEN or PGN") },
            text = {
                OutlinedTextField(
                    value = importInput,
                    onValueChange = { importInput = it },
                    placeholder = { Text("Paste FEN or full PGN...") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = importInput.trim()
                    if (trimmed.contains("/") && trimmed.lines().size == 1) {
                        vm.openAnalysisBoard(fen = trimmed)
                    } else if (trimmed.isNotBlank()) {
                        vm.openAnalysisBoard(pgnText = trimmed)
                    }
                    showImportDialog = false
                }) { Text(if (isAr) "فتح" else "Load") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }

    if (showSavePositionDialog) {
        AlertDialog(
            onDismissRequest = { showSavePositionDialog = false },
            title = { Text(if (isAr) "حفظ الموقف المشروح" else "Save Annotated Position") },
            text = {
                OutlinedTextField(
                    value = saveTitleInput,
                    onValueChange = { saveTitleInput = it },
                    label = { Text(if (isAr) "عنوان الدراسة / الموقف" else "Study Position Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveCurrentAnalysisPosition(saveTitleInput.ifBlank { "Study ${System.currentTimeMillis() % 1000}" })
                    saveTitleInput = ""
                    showSavePositionDialog = false
                }) { Text(if (isAr) "حفظ محليًا" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePositionDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Synchronized Post-Game Deep Review Screen (Part 9):
 * Eval Graph + Move-Time Chart + Compare Played vs Best + Autoplay PV + Retry Mistake + Continue vs Bot!
 */
@Composable
fun GameReviewScreen(
    vm: ShahmatMainViewModel,
    report: FullGameReviewReport?,
    isLoading: Boolean,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val clipboard = LocalClipboardManager.current
    var selectedPly by remember(report) { mutableIntStateOf(report?.classifiedMoves?.lastIndex?.coerceAtLeast(0) ?: 0) }
    var comparePlayedVsBest by remember { mutableStateOf(false) }
    var isAutoplayingReview by remember { mutableStateOf(false) }

    LaunchedEffect(isAutoplayingReview, report) {
        if (isAutoplayingReview && report != null) {
            while (isAutoplayingReview && selectedPly < report.classifiedMoves.lastIndex) {
                delay(780L)
                selectedPly = (selectedPly + 1).coerceAtMost(report.classifiedMoves.lastIndex)
            }
            isAutoplayingReview = false
        }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "المراجعة الاحترافية للمباراة" else "Post-Game Review",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = if (report != null) {
                    {
                        IconButton(onClick = {
                            val annotated = buildAnnotatedReviewPgn(report)
                            clipboard.setText(AnnotatedString(annotated))
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Annotated PGN")
                        }
                    }
                } else null
            )
        }
    ) { padding ->
        if (isLoading || report == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (isAr) "يقوم محرك Stockfish 17 بمراجعة النقلات وحساب الدقة واللحظات الحاسمة..."
                        else "Stockfish 17 is analyzing move accuracy, key swings & best continuations..."
                    )
                }
            }
            return@Scaffold
        }

        // Reconstruct pre-move board & post-move board at `selectedPly`
        val (boardBeforePly, boardAfterPly, playedMoveAtPly) = remember(report, selectedPly) {
            var b = ChessBoard.fromFen(report.initialFen, report.ecoCode == "960")
            var prev = b
            var lastMv: Move? = null
            for (i in 0..selectedPly.coerceAtMost(report.classifiedMoves.lastIndex)) {
                val uci = report.classifiedMoves.getOrNull(i)?.moveUci ?: break
                val mv = b.findLegalMoveFromUci(uci) ?: break
                prev = b
                b = b.makeMove(mv)
                lastMv = mv
            }
            Triple(prev, b, lastMv)
        }
        val selectedCm = report.classifiedMoves.getOrNull(selectedPly)

        // Compare Played vs Best Arrows on `boardBeforePly` when compare mode is active!
        val comparisonArrows = remember(comparePlayedVsBest, selectedCm, boardBeforePly, playedMoveAtPly) {
            if (!comparePlayedVsBest || selectedCm == null) emptyList()
            else buildList {
                if (playedMoveAtPly != null) {
                    add(BoardArrow(playedMoveAtPly.from, playedMoveAtPly.to, Color(0xDDF59E0B))) // Amber = Played
                }
                val bestMv = selectedCm.bestMoveUci?.let { boardBeforePly.findLegalMoveFromUci(it) }
                if (bestMv != null) {
                    add(BoardArrow(bestMv.from, bestMv.to, Color(0xDD10B981))) // Emerald = Engine Best
                }
            }
        }

        val displayedBoard = if (comparePlayedVsBest) boardBeforePly else boardAfterPly

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. White & Black Accuracy + Distinct Local Performance Estimate
            item {
                EditorialCard(title = "${report.ecoCode} • ${if (isAr) report.openingNameAr else report.openingNameEn}") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (isAr) "دقة الأبيض ♔" else "White Accuracy ♔", style = MaterialTheme.typography.labelSmall)
                            Text("${report.whiteSummary.accuracyScore}%", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            ShahmatPillBadge(
                                text = if (isAr) "أداء محلي ~${report.whiteSummary.performanceEstimateElo}"
                                else "Local Perf ~${report.whiteSummary.performanceEstimateElo}"
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (isAr) "دقة الأسود ♚" else "Black Accuracy ♚", style = MaterialTheme.typography.labelSmall)
                            Text("${report.blackSummary.accuracyScore}%", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            ShahmatPillBadge(
                                text = if (isAr) "أداء محلي ~${report.blackSummary.performanceEstimateElo}"
                                else "Local Perf ~${report.blackSummary.performanceEstimateElo}"
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isAr) {
                            "الافتتاحية: ${report.whiteSummary.openingAccuracy}% / ${report.blackSummary.openingAccuracy}%  •  وسط الدور: ${report.whiteSummary.middlegameAccuracy}% / ${report.blackSummary.middlegameAccuracy}%  •  النهاية: ${report.whiteSummary.endgameAccuracy}% / ${report.blackSummary.endgameAccuracy}%"
                        } else {
                            "Opening: ${report.whiteSummary.openingAccuracy}% / ${report.blackSummary.openingAccuracy}%  •  Middlegame: ${report.whiteSummary.middlegameAccuracy}% / ${report.blackSummary.middlegameAccuracy}%  •  Endgame: ${report.whiteSummary.endgameAccuracy}% / ${report.blackSummary.endgameAccuracy}%"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Synchronized Board + Eval Bar + Interactive Eval Curve + Move-Time Chart
            item {
                EditorialCard(title = if (isAr) "الرقعة المتزامنة ومنحنى التقييم" else "Synchronized Board & Evaluation Curve") {
                    InteractiveEvalGraph(
                        evalPawnsByPly = report.evalGraphWhitePawns,
                        selectedPly = selectedPly + 1,
                        onSelectPly = { ply -> selectedPly = (ply - 1).coerceIn(0, (report.classifiedMoves.size - 1).coerceAtLeast(0)) }
                    )

                    if (report.moveTimesMs.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isAr) "زمن التفكير لكل نقلة:" else "Time Spent per Move:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        InteractiveMoveTimeChart(
                            moveTimesMs = report.moveTimesMs,
                            selectedPly = selectedPly,
                            onSelectPly = { idx -> selectedPly = idx.coerceIn(0, (report.classifiedMoves.size - 1).coerceAtLeast(0)) }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (selectedCm != null) {
                            VerticalEvalBar(
                                evalWhitePerspective = selectedCm.evalAfterWhite,
                                modifier = Modifier.height(310.dp).padding(end = 5.dp)
                            )
                        }
                        InteractiveChessboard(
                            board = displayedBoard,
                            previousBoard = if (!comparePlayedVsBest) boardBeforePly else null,
                            onMoveSelected = {},
                            modifier = Modifier.weight(1f),
                            interactionEnabled = false,
                            boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                            pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                            coordinateStyle = settings.coordinateStyle,
                            animationSpeedFactor = settings.animationSpeedFactor,
                            lowEffectsMode = settings.lowEffectsMode,
                            lastMove = if (!comparePlayedVsBest) playedMoveAtPly else null,
                            latestClassification = if (!comparePlayedVsBest) selectedCm else null,
                            arrows = comparisonArrows,
                            colorBlindSafe = settings.colorBlindSafe,
                            isArabic = isAr
                        )
                    }

                    if (selectedCm != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Ply #${selectedCm.plyIndex + 1}: ${selectedCm.moveSan}  ${selectedCm.category.symbol}  (${if (isAr) selectedCm.category.titleAr else selectedCm.category.titleEn})",
                            fontWeight = FontWeight.ExtraBold,
                            color = moveCategoryColor(selectedCm.category, settings.colorBlindSafe)
                        )
                        Text(if (isAr) selectedCm.reasonAr else selectedCm.reasonEn, style = MaterialTheme.typography.bodyMedium)
                        if (selectedCm.bestMoveSan != null && selectedCm.bestMoveSan != selectedCm.moveSan) {
                            Text(
                                text = if (isAr) "أفضل نقلة للمحرك كانت: ${selectedCm.bestMoveSan} (الأخضر)"
                                else "Engine Best Move: ${selectedCm.bestMoveSan} (Green Arrow)",
                                style = MaterialTheme.typography.bodySmall,
                                color = ShahmatPalette.EmeraldAccent
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedPly = 0 }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "First")
                        }
                        IconButton(onClick = { selectedPly = (selectedPly - 1).coerceAtLeast(0) }) {
                            Icon(Icons.Default.NavigateBefore, contentDescription = "Prev")
                        }
                        FilterChip(
                            selected = isAutoplayingReview,
                            onClick = { isAutoplayingReview = !isAutoplayingReview },
                            label = { Text(if (isAr) "تشغيل تلقائي" else "Autoplay") }
                        )
                        IconButton(onClick = { selectedPly = (selectedPly + 1).coerceAtMost((report.classifiedMoves.size - 1).coerceAtLeast(0)) }) {
                            Icon(Icons.Default.NavigateNext, contentDescription = "Next")
                        }
                        IconButton(onClick = { selectedPly = (report.classifiedMoves.size - 1).coerceAtLeast(0) }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Last")
                        }
                        FilterChip(
                            selected = comparePlayedVsBest,
                            onClick = { comparePlayedVsBest = !comparePlayedVsBest },
                            leadingIcon = { Icon(Icons.Default.CompareArrows, contentDescription = null) },
                            label = { Text(if (isAr) "مقارنة بالأفضل" else "Compare Best") }
                        )
                    }

                    if (selectedCm != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { vm.retryFromReviewPly(report, selectedCm.plyIndex, coachMode = true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isAr) "أعد لعب النقلة" else "Retry Move")
                            }
                            Button(
                                onClick = { vm.retryFromReviewPly(report, selectedCm.plyIndex + 1, coachMode = false) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isAr) "استكمل ضد البوت" else "Continue vs Bot")
                            }
                        }
                    }
                }
            }

            // 3. All 11 Move Categories Table
            item {
                EditorialCard(title = if (isAr) "إحصائيات تصنيفات النقلات (11 فئة)" else "All 11 Move Classifications") {
                    MoveCategory.entries.forEach { cat ->
                        val wCount = report.whiteSummary.categoryCounts[cat] ?: 0
                        val bCount = report.blackSummary.categoryCounts[cat] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("$wCount", fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                            Text(
                                text = "${cat.symbol}  ${if (isAr) cat.titleAr else cat.titleEn}",
                                color = moveCategoryColor(cat, settings.colorBlindSafe),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("$bCount", fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                        }
                    }
                }
            }

            // 4. Key Turning Points & Mistakes
            if (report.criticalMoments.isNotEmpty()) {
                item {
                    EditorialCard(title = if (isAr) "اللحظات الحاسمة والفرص الضائعة" else "Key Moments & Turning Points") {
                        report.criticalMoments.forEach { cm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedPly = cm.plyIndex }
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isAr) cm.summaryAr else cm.summaryEn,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                TextButton(onClick = { vm.retryFromReviewPly(report, cm.plyIndex, coachMode = true) }) {
                                    Text(if (isAr) "تدريب" else "Retry")
                                }
                            }
                        }
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "خلاصة المدرب الذكي" else "Coach Review Narrative") {
                    Text(if (isAr) report.coachNarrativeAr else report.coachNarrativeEn, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private fun buildAnnotatedReviewPgn(report: FullGameReviewReport): String {
    val sb = StringBuilder()
    sb.appendLine("[Event \"SHAHMAT Reviewed Game\"]")
    sb.appendLine("[ECO \"${report.ecoCode}\"]")
    sb.appendLine("[Opening \"${report.openingNameEn}\"]")
    sb.appendLine()
    report.classifiedMoves.forEachIndexed { idx, cm ->
        if (idx % 2 == 0) sb.append("${(idx / 2) + 1}. ")
        sb.append(cm.moveSan).append(cm.category.symbol).append(' ')
        if (cm.category in setOf(MoveCategory.BRILLIANT, MoveCategory.GREAT, MoveCategory.MISTAKE, MoveCategory.MISS, MoveCategory.BLUNDER)) {
            sb.append("{ ${cm.evalAfterWhite.formattedString()} - ${cm.reasonEn} } ")
        }
    }
    return sb.toString().trim()
}

/**
 * Upgraded Offline Tactical & Strategic Puzzles Hub (1,500 Verified Puzzles, 15 Themes, 5 Modes, Favorites & History).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PuzzlesScreen(
    vm: ShahmatMainViewModel,
    puzzleState: PuzzleSessionState,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val puzzle = puzzleState.currentPuzzle
    val history by vm.puzzleHistory.collectAsState()
    var showHistoryDialog by remember { mutableStateOf(false) }

    val isCurrentFav = remember(history, puzzle?.id) {
        history.firstOrNull { it.puzzleId == puzzle?.id }?.isFavorite == true
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "مركز الألغاز التكتيكية (1500 لغز)" else "Tactical Puzzles (1,500 Offline)",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    Row {
                        if (puzzle != null) {
                            IconButton(onClick = { vm.toggleFavoriteCurrentPuzzle() }) {
                                Icon(
                                    if (isCurrentFav) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Favorite Puzzle",
                                    tint = ShahmatPalette.RoyalGold
                                )
                            }
                        }
                        IconButton(onClick = { showHistoryDialog = true }) {
                            Icon(Icons.Default.History, contentDescription = "Puzzle History")
                        }
                    }
                }
            )
        },
        bottomBar = {
            ShahmatBottomBar(current = AppScreenRoute.PUZZLES, isArabic = isAr, onNavigate = { vm.navigateTo(it) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PuzzlePlaySubMode.entries.forEach { sm ->
                        FilterChip(
                            selected = puzzleState.subMode == sm,
                            onClick = { vm.startPuzzleMode(sm, puzzleState.selectedCategory) },
                            label = { Text(if (isAr) sm.titleAr else sm.titleEn, fontSize = 12.sp) }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = puzzleState.selectedCategory == null,
                        onClick = { vm.startPuzzleMode(puzzleState.subMode, null) },
                        label = { Text(if (isAr) "جميع الفئات (15)" else "All 15 Themes") }
                    )
                    PuzzleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = puzzleState.selectedCategory == cat,
                            onClick = { vm.startPuzzleMode(puzzleState.subMode, cat) },
                            label = { Text(if (isAr) cat.titleAr else cat.titleEn, fontSize = 11.sp) }
                        )
                    }
                }
            }

            item {
                ShahmatLuxuryCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sideLabel = if (puzzleState.board.sideToMove == PieceColor.WHITE) {
                            if (isAr) "النقلة للأبيض ♔" else "White to Play ♔"
                        } else {
                            if (isAr) "النقلة للأسود ♚" else "Black to Play ♚"
                        }
                        Text(sideLabel, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = buildString {
                                append("★ ${puzzle?.rating ?: 1200}")
                                if (puzzleState.subMode == PuzzlePlaySubMode.PUZZLE_RUSH) append(" • ⏱ ${puzzleState.rushRemainingSeconds}s • #${puzzleState.rushSolvedCount}")
                                if (puzzleState.subMode == PuzzlePlaySubMode.PUZZLE_SURVIVAL) append(" • ❤ ${puzzleState.survivalLives}")
                                append(" • 🔥 ${puzzleState.streakCount}")
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            item {
                InteractiveChessboard(
                    board = puzzleState.board,
                    previousBoard = puzzleState.previousBoard,
                    onMoveSelected = { vm.onPuzzleBoardMove(it) },
                    isFlipped = puzzleState.board.sideToMove == PieceColor.BLACK && !puzzleState.solved,
                    interactionEnabled = !puzzleState.solved && !puzzleState.failed,
                    boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                    pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                    coordinateStyle = settings.coordinateStyle,
                    animationSpeedFactor = settings.animationSpeedFactor,
                    lowEffectsMode = settings.lowEffectsMode,
                    lastMove = puzzleState.lastOpponentMove,
                    colorBlindSafe = settings.colorBlindSafe,
                    isArabic = isAr
                )
            }

            item {
                puzzleState.hintText?.let { h ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(h, modifier = Modifier.padding(12.dp), color = ShahmatPalette.RoyalGold)
                    }
                    Spacer(Modifier.height(6.dp))
                }

                puzzleState.feedbackBanner?.let { fb ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (puzzleState.solved) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(fb, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { vm.requestPuzzleHint() },
                        enabled = !puzzleState.solved,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "تلميح (${puzzleState.hintStage}/3)" else "Hint (${puzzleState.hintStage}/3)")
                    }
                    Button(
                        onClick = { vm.loadNextPuzzleInSession() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isAr) "اللغز التالي →" else "Next Puzzle →")
                    }
                }
            }
        }
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text(if (isAr) "سجل الألغاز والمفضلة (${history.size})" else "Puzzle History & Favorites (${history.size})") },
            text = {
                if (history.isEmpty()) {
                    Text(if (isAr) "لم تقم بحل ألغاز بعد." else "No puzzle attempts recorded yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(history.take(30), key = { it.puzzleId }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistoryDialog = false
                                        vm.loadPuzzleById(item.puzzleId)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${if (item.isFavorite) "★ " else ""}${item.puzzleId} • ${item.category} (${item.rating})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = if (item.solved) "✓" else "↺",
                                    color = if (item.solved) ShahmatPalette.EmeraldAccent else ShahmatPalette.AmberWarning,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text(if (isAr) "إغلاق" else "Close") }
            }
        )
    }
}

private fun formatPvLineToSan(startBoard: ChessBoard, uciMoves: List<String>): String {
    var b = startBoard
    val out = mutableListOf<String>()
    for (u in uciMoves) {
        val mv = b.findLegalMoveFromUci(u) ?: break
        out.add(SanPgnCodec.moveToSan(b, mv))
        b = b.makeMove(mv)
    }
    return out.joinToString(" ")
}
