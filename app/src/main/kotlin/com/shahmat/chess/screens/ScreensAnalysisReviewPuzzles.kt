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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.engine.EvalScore
import com.shahmat.chess.puzzles.PuzzleCategory
import com.shahmat.chess.puzzles.PuzzlePlaySubMode
import com.shahmat.chess.themes.BoardThemePreset
import com.shahmat.chess.themes.PieceSetStyle
import com.shahmat.chess.ui.BoardArrow
import com.shahmat.chess.ui.InteractiveChessboard
import com.shahmat.chess.ui.InteractiveEvalGraph
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.VerticalEvalBar
import com.shahmat.chess.ui.moveCategoryColor
import kotlin.math.roundToInt

/**
 * Screen 7: Live Stockfish 17 MultiPV Analysis Board + WDL + FEN/PGN Import + Local Puzzle Generator.
 */
@Composable
fun AnalysisScreen(
    vm: ShahmatMainViewModel,
    analysisState: AnalysisBoardState,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val clipboard = LocalClipboardManager.current
    var showImportDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }
    var isFlipped by remember { mutableStateOf(false) }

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
                color = if (idx == 0) Color(0xDD4CAF50) else Color(0xAA42A5F5)
            )
        } ?: emptyList()
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "لوحة التحليل الحر (Stockfish 17)" else "Stockfish 17 Analysis",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    Row {
                        IconButton(onClick = { showImportDialog = true }) {
                            Icon(Icons.Default.FileUpload, contentDescription = "Import FEN/PGN")
                        }
                        IconButton(onClick = { clipboard.setText(AnnotatedString(board.toFen())) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy FEN")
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
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Eval Bar + Board
            item {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    VerticalEvalBar(
                        evalWhitePerspective = whiteEval,
                        isFlipped = isFlipped,
                        modifier = Modifier
                            .height(325.dp)
                            .padding(end = 4.dp)
                    )
                    InteractiveChessboard(
                        board = board,
                        onMoveSelected = { vm.onAnalysisBoardMove(it) },
                        modifier = Modifier.weight(1f),
                        isFlipped = isFlipped,
                        boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                        pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                        lastMove = analysisState.moveHistory.getOrNull(analysisState.cursorIndex - 1),
                        arrows = pvArrows,
                        colorBlindSafe = settings.colorBlindSafe,
                        isArabic = isAr
                    )
                }
            }

            // 2. Navigation Bar + Flip + Play vs Bot + Generate Puzzle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { vm.stepAnalysisCursor(0) }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "First")
                    }
                    IconButton(onClick = { vm.stepAnalysisCursor(analysisState.cursorIndex - 1) }) {
                        Icon(Icons.Default.NavigateBefore, contentDescription = "Prev")
                    }
                    IconButton(onClick = { vm.stepAnalysisCursor(analysisState.cursorIndex + 1) }) {
                        Icon(Icons.Default.NavigateNext, contentDescription = "Next")
                    }
                    IconButton(onClick = { vm.stepAnalysisCursor(analysisState.boardHistory.lastIndex) }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Last")
                    }
                    AssistChip(onClick = { isFlipped = !isFlipped }, label = { Text(if (isAr) "عكس" else "Flip") })
                    AssistChip(
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.PLAY_VS_COMPUTER,
                                playerColor = board.sideToMove,
                                customFen = board.toFen()
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                        label = { Text(if (isAr) "العب من هنا" else "Play Here") }
                    )
                    AssistChip(
                        onClick = { vm.generatePuzzleFromCurrentAnalysis() },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null) },
                        label = { Text(if (isAr) "توليد لغز" else "Make Puzzle") }
                    )
                }
            }

            analysisState.generatedPuzzleBanner?.let { msg ->
                item {
                    Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // 3. Engine MultiPV Principal Variations + WDL Bar + Depth/MultiPV Sliders
            item {
                EditorialCard(title = "Stockfish 17 NNUE • Depth ${analysisState.engineResult?.depthReached ?: 0}/${analysisState.targetDepth}") {
                    val wdl = analysisState.engineResult?.lines?.firstOrNull()?.wdl
                    if (wdl != null) {
                        Text(
                            text = String.format("WDL: Win %.1f%% | Draw %.1f%% | Loss %.1f%%", wdl.winPct, wdl.drawPct, wdl.lossPct),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    val lines = analysisState.engineResult?.lines.orEmpty()
                    if (lines.isEmpty()) {
                        Text(
                            text = if (isAr) "جاري حساب أفضل الخطوط..." else "Computing principal variations...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        lines.forEach { pv ->
                            val sanLine = formatPvLineToSan(board, pv.pvUciMoves.take(6))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable {
                                        val firstUci = pv.pvUciMoves.firstOrNull() ?: return@clickable
                                        board.findLegalMoveFromUci(firstUci)?.let { vm.onAnalysisBoardMove(it) }
                                    }
                            ) {
                                Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = pv.score.formattedString(),
                                        fontWeight = FontWeight.Bold,
                                        color = ShahmatPalette.RoyalGold,
                                        modifier = Modifier.width(56.dp)
                                    )
                                    Text(sanLine, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(if (isAr) "عمق البحث الأقصى: ${analysisState.targetDepth} | عدد الخطوط (MultiPV): ${analysisState.multiPv}" else "Max Depth: ${analysisState.targetDepth} | MultiPV: ${analysisState.multiPv}")
                    Slider(
                        value = analysisState.targetDepth.toFloat(),
                        onValueChange = { vm.updateAnalysisDepthAndMultiPv(it.roundToInt(), analysisState.multiPv) },
                        valueRange = 6f..22f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4).forEach { mpv ->
                            FilterChip(
                                selected = analysisState.multiPv == mpv,
                                onClick = { vm.updateAnalysisDepthAndMultiPv(analysisState.targetDepth, mpv) },
                                label = { Text("MultiPV $mpv") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(if (isAr) "استيراد وضع FEN أو مباراة PGN" else "Import FEN or PGN") },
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
                }) { Text(if (isAr) "استيراد" else "Load") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Screen 8: Post-Game Deep Review Screen (Accuracy vs Performance Estimate, All 11 Move Categories, Eval Graph, Critical Moments).
 */
@Composable
fun GameReviewScreen(
    vm: ShahmatMainViewModel,
    report: FullGameReviewReport?,
    isLoading: Boolean,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var selectedPly by remember(report) { mutableIntStateOf(report?.classifiedMoves?.lastIndex?.coerceAtLeast(0) ?: 0) }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "المراجعة الشاملة للمباراة" else "Full Game Review",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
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
                        text = if (isAr) "يقوم محرك Stockfish 17 بتدقيق كل نقلة وحساب الدقة واللحظات الحرجة..."
                        else "Stockfish 17 is reviewing every ply, phase accuracy & critical turns..."
                    )
                }
            }
            return@Scaffold
        }

        // Reconstruct board at `selectedPly`
        val previewBoard = remember(report, selectedPly) {
            var b = ChessBoard.fromFen(report.initialFen, report.ecoCode == "960")
            for (i in 0..selectedPly.coerceAtMost(report.classifiedMoves.lastIndex)) {
                val uci = report.classifiedMoves.getOrNull(i)?.moveUci ?: break
                val mv = b.findLegalMoveFromUci(uci) ?: break
                b = b.makeMove(mv)
            }
            b
        }
        val selectedCm = report.classifiedMoves.getOrNull(selectedPly)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Accuracy Score vs Performance Estimate (Distinct Metrics!)
            item {
                EditorialCard(title = "${report.ecoCode} • ${if (isAr) report.openingNameAr else report.openingNameEn}") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (isAr) "دقة الأبيض" else "White Accuracy", style = MaterialTheme.typography.labelMedium)
                            Text("${report.whiteSummary.accuracyScore}%", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isAr) "أداء تقديري: ~${report.whiteSummary.performanceEstimateElo}"
                                else "Game Perf: ~${report.whiteSummary.performanceEstimateElo}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (isAr) "دقة الأسود" else "Black Accuracy", style = MaterialTheme.typography.labelMedium)
                            Text("${report.blackSummary.accuracyScore}%", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isAr) "أداء تقديري: ~${report.blackSummary.performanceEstimateElo}"
                                else "Game Perf: ~${report.blackSummary.performanceEstimateElo}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isAr) {
                            "الافتتاحية: ${report.whiteSummary.openingAccuracy}% مقابل ${report.blackSummary.openingAccuracy}% • وسط اللعب: ${report.whiteSummary.middlegameAccuracy}% مقابل ${report.blackSummary.middlegameAccuracy}% • النهاية: ${report.whiteSummary.endgameAccuracy}% مقابل ${report.blackSummary.endgameAccuracy}%"
                        } else {
                            "Opening: ${report.whiteSummary.openingAccuracy}% vs ${report.blackSummary.openingAccuracy}% • Middlegame: ${report.whiteSummary.middlegameAccuracy}% vs ${report.blackSummary.middlegameAccuracy}% • Endgame: ${report.whiteSummary.endgameAccuracy}% vs ${report.blackSummary.endgameAccuracy}%"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // 2. Interactive Evaluation Graph + Board Preview + Selected Move Breakdown
            item {
                EditorialCard(title = if (isAr) "منحنى التقييم التفاعلي (اضغط على أي نقطة للانتقال للنقلة)" else "Interactive Evaluation Graph (Tap to Jump)") {
                    InteractiveEvalGraph(
                        evalPawnsByPly = report.evalGraphWhitePawns,
                        selectedPly = selectedPly + 1,
                        onSelectPly = { ply -> selectedPly = (ply - 1).coerceIn(0, (report.classifiedMoves.size - 1).coerceAtLeast(0)) }
                    )
                    Spacer(Modifier.height(8.dp))
                    InteractiveChessboard(
                        board = previewBoard,
                        onMoveSelected = {},
                        interactionEnabled = false,
                        boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                        pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                        latestClassification = selectedCm,
                        colorBlindSafe = settings.colorBlindSafe,
                        isArabic = isAr
                    )

                    if (selectedCm != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ply #${selectedCm.plyIndex + 1}: ${selectedCm.moveSan} (${if (isAr) selectedCm.category.titleAr else selectedCm.category.titleEn})",
                                    fontWeight = FontWeight.Bold,
                                    color = moveCategoryColor(selectedCm.category, settings.colorBlindSafe)
                                )
                                Text(if (isAr) selectedCm.reasonAr else selectedCm.reasonEn, style = MaterialTheme.typography.bodyMedium)
                            }
                            OutlinedButton(onClick = { vm.retryFromReviewPly(report, selectedCm.plyIndex) }) {
                                Text(if (isAr) "جرّب نقلة أفضل" else "Retry Here")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { selectedPly = (selectedPly - 1).coerceAtLeast(0) }) {
                            Text(if (isAr) "← النقلة السابقة" else "← Prev Move")
                        }
                        TextButton(onClick = { selectedPly = (selectedPly + 1).coerceAtMost((report.classifiedMoves.size - 1).coerceAtLeast(0)) }) {
                            Text(if (isAr) "النقلة التالية →" else "Next Move →")
                        }
                    }
                }
            }

            // 3. Counts of All 11 Move Classifications
            item {
                EditorialCard(title = if (isAr) "تفصيل تصنيفات النقلات الـ 11" else "All 11 Move Classifications Breakdown") {
                    MoveCategory.entries.forEach { cat ->
                        val wCount = report.whiteSummary.categoryCounts[cat] ?: 0
                        val bCount = report.blackSummary.categoryCounts[cat] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("$wCount", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp))
                            Text(
                                text = "${cat.symbol}  ${if (isAr) cat.titleAr else cat.titleEn}",
                                color = moveCategoryColor(cat, settings.colorBlindSafe),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("$bCount", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp))
                        }
                    }
                }
            }

            // 4. Critical Moments + Best/Worst Move + Coach Summary
            if (report.criticalMoments.isNotEmpty()) {
                item {
                    EditorialCard(title = if (isAr) "اللحظات الحاسمة ونقاط التحول" else "Critical Moments") {
                        report.criticalMoments.forEach { cm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedPly = cm.plyIndex }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isAr) cm.summaryAr else cm.summaryEn,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                TextButton(onClick = { vm.retryFromReviewPly(report, cm.plyIndex) }) {
                                    Text(if (isAr) "إعادة" else "Retry")
                                }
                            }
                        }
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "ملخص المدرب الذكي للمباراة" else "Game Review Coach Summary") {
                    Text(if (isAr) report.coachNarrativeAr else report.coachNarrativeEn, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/**
 * Screen 9: Offline Tactical & Strategic Puzzles Screen (1,500 Verified Puzzles, 15 Categories, 5 Modes, Progressive Hints).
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

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "مركز الألغاز التكتيكية (1500 لغز)" else "Tactical Puzzles (1,500 Offline)",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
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
            // 1. Sub-Mode Selector (Standard, Rush, Survival, Streak, Daily Offline)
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

            // 2. Category Filter (All 15 Categories!)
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

            // 3. Session Status Header (Rating, Streak, Rush Timer, Lives)
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sideLabel = if (puzzleState.board.sideToMove == PieceColor.WHITE) {
                            if (isAr) "النقلة للأبيض ♔" else "White to Play ♔"
                        } else {
                            if (isAr) "النقلة للأسود ♚" else "Black to Play ♚"
                        }
                        Text(sideLabel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = buildString {
                                append("Rating ${puzzle?.rating ?: 1200}")
                                if (puzzleState.subMode == PuzzlePlaySubMode.PUZZLE_RUSH) append(" • ⏱ ${puzzleState.rushRemainingSeconds}s • #${puzzleState.rushSolvedCount}")
                                if (puzzleState.subMode == PuzzlePlaySubMode.PUZZLE_SURVIVAL) append(" • ❤ ${puzzleState.survivalLives}")
                                append(" • 🔥 ${puzzleState.streakCount}")
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // 4. Interactive Puzzle Board
            item {
                InteractiveChessboard(
                    board = puzzleState.board,
                    onMoveSelected = { vm.onPuzzleBoardMove(it) },
                    isFlipped = puzzleState.board.sideToMove == PieceColor.BLACK && !puzzleState.solved,
                    interactionEnabled = !puzzleState.solved && !puzzleState.failed,
                    boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                    pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                    lastMove = puzzleState.lastOpponentMove,
                    colorBlindSafe = settings.colorBlindSafe,
                    isArabic = isAr
                )
            }

            // 5. Progressive Hint / Solution Explanation / Next Button
            item {
                puzzleState.hintText?.let { h ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(h, modifier = Modifier.padding(10.dp), color = ShahmatPalette.RoyalGold)
                    }
                    Spacer(Modifier.height(6.dp))
                }

                puzzleState.feedbackBanner?.let { fb ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (puzzleState.solved) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(fb, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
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
                        Text(if (isAr) "تلميح تدريجي (${puzzleState.hintStage}/3)" else "Hint (${puzzleState.hintStage}/3)")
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
