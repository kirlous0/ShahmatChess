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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.AppScreenRoute
import com.shahmat.chess.GameModeType
import com.shahmat.chess.ShahmatMainViewModel
import com.shahmat.chess.coach.ChessConcept
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.database.CoachMistakeMemoryEntity
import com.shahmat.chess.database.DailyActivityEntity
import com.shahmat.chess.database.FavoriteOpeningEntity
import com.shahmat.chess.database.SavedGameEntity
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.localai.PerformanceProfile
import com.shahmat.chess.openings.EcoOpeningEntry
import com.shahmat.chess.openings.OpeningContinuationStat
import com.shahmat.chess.openings.OpeningTrapEntry
import com.shahmat.chess.puzzles.PuzzleCategory
import com.shahmat.chess.puzzles.PuzzlePlaySubMode
import com.shahmat.chess.themes.BoardThemePreset
import com.shahmat.chess.themes.ExportableThemePack
import com.shahmat.chess.themes.PieceSetStyle
import com.shahmat.chess.training.TrainingCurriculumCatalog
import com.shahmat.chess.ui.InteractiveChessboard
import com.shahmat.chess.ui.ShahmatPalette
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Screen 10: Offline Opening Explorer (3,865 ECO Openings, Plans, Continuations, Traps & Favorites).
 */
@Composable
fun OpeningsScreen(
    vm: ShahmatMainViewModel,
    openings: List<EcoOpeningEntry>,
    traps: List<OpeningTrapEntry>,
    continuations: List<OpeningContinuationStat>,
    favorites: List<FavoriteOpeningEntity>,
    archivedGames: List<SavedGameEntity>,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) } // 0=All ECO, 1=Favorites, 2=Traps
    var selectedOpening by remember(openings) { mutableStateOf(openings.firstOrNull()) }

    val favIds = remember(favorites) { favorites.map { it.openingId }.toSet() }
    val localEcoCounts = remember(archivedGames) { archivedGames.groupingBy { it.openingEco }.eachCount() }

    val filteredOpenings = remember(openings, searchQuery, activeTab, favIds) {
        val base = if (activeTab == 1) openings.filter { it.id in favIds } else openings
        if (searchQuery.isBlank()) base.take(80)
        else {
            val q = searchQuery.trim().lowercase()
            base.filter {
                it.eco.lowercase().contains(q) ||
                    it.nameEn.lowercase().contains(q) ||
                    it.nameAr.contains(q) ||
                    it.pgn.lowercase().contains(q)
            }.take(80)
        }
    }

    val previewBoard = remember(selectedOpening) {
        var b = ChessBoard.standardStartingBoard()
        selectedOpening?.sanMoves?.forEach { san ->
            SanPgnCodec.parseSan(b, san)?.let { b = b.makeMove(it) }
        }
        b
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "مستكشف الافتتاحيات (3865 افتتاحية ECO)" else "Opening Explorer (3,865 ECO)",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
            )
        },
        bottomBar = {
            ShahmatBottomBar(current = AppScreenRoute.OPENINGS, isArabic = isAr, onNavigate = { vm.navigateTo(it) })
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text(if (isAr) "موسوعة ECO" else "ECO Library") }
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text(if (isAr) "المفضلة (${favorites.size})" else "Favorites (${favorites.size})") }
                    )
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        label = { Text(if (isAr) "الفخاخ الشهيرة (${traps.size})" else "Famous Traps (${traps.size})") }
                    )
                }
            }

            if (activeTab == 2) {
                items(traps) { trap ->
                    EditorialCard(title = "${trap.eco} • ${if (isAr) trap.nameAr else trap.nameEn}") {
                        val trapBoard = remember(trap.fenAfterSetup) {
                            runCatching { ChessBoard.fromFen(trap.fenAfterSetup) }.getOrDefault(ChessBoard.standardStartingBoard())
                        }
                        InteractiveChessboard(
                            board = trapBoard,
                            onMoveSelected = {},
                            interactionEnabled = false,
                            boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                            pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                            isArabic = isAr
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(trap.pgn, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(if (isAr) trap.lessonAr else trap.lessonEn, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { vm.openAnalysisBoard(fen = trap.fenAfterSetup) }) {
                            Text(if (isAr) "افتح في لوحة التحليل" else "Analyze Trap")
                        }
                    }
                }
            } else {
                // Selected Opening Preview + Plans + Play / Train Buttons
                selectedOpening?.let { op ->
                    item {
                        val isFav = op.id in favIds
                        val localPlayed = localEcoCounts[op.eco] ?: op.localGamesCount
                        EditorialCard(title = "${op.eco} • ${if (isAr) op.nameAr else op.nameEn}") {
                            InteractiveChessboard(
                                board = previewBoard,
                                onMoveSelected = {},
                                interactionEnabled = false,
                                boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                                pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                                isArabic = isAr
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${op.pgn} • ${if (isAr) "مبارياتك المحلية: $localPlayed" else "Local games: $localPlayed"}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { vm.toggleFavoriteOpening(op, isFav) }) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Favorite",
                                        tint = ShahmatPalette.RoyalGold
                                    )
                                }
                            }
                            Text(if (isAr) "الفكرة الاستراتيجية: ${op.ideaAr}" else "Main Idea: ${op.ideaEn}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isAr) "نقاط القوة: ${op.strengthsAr}" else "Strengths: ${op.strengthsEn}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ShahmatPalette.EmeraldAccent
                            )
                            Text(
                                text = if (isAr) "نقاط الحذر: ${op.weaknessesAr}" else "Watch Out: ${op.weaknessesEn}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ShahmatPalette.CrimsonAlert
                            )

                            if (continuations.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = (if (isAr) "النقلات الافتتاحية الأكثر شيوعًا: " else "Common Root Moves: ") +
                                        continuations.take(5).joinToString("  ") { "${it.nextSan} (${it.totalGames})" },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        vm.startNewMatch(
                                            mode = GameModeType.OPENING_TRAINING,
                                            playerColor = PieceColor.WHITE,
                                            openingDrill = op
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAr) "تدرّب على الخط" else "Train Line")
                                }
                                OutlinedButton(
                                    onClick = {
                                        vm.startNewMatch(
                                            mode = GameModeType.PLAY_VS_COMPUTER,
                                            playerColor = previewBoard.sideToMove,
                                            customFen = previewBoard.toFen()
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAr) "العب ضد البوت من هنا" else "Play vs Bot")
                                }
                            }
                        }
                    }
                }

                // Search Box + ECO Entries List
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text(if (isAr) "ابحث بالاسم أو كود ECO أو النقلات (مثل Sicilian أو B90)" else "Search ECO, Opening Name, or Moves (e.g. Sicilian, C50)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(filteredOpenings) { op ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedOpening = op },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedOpening?.id == op.id) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${op.eco} • ${if (isAr) op.nameAr else op.nameEn}", style = MaterialTheme.typography.titleMedium)
                                Text(op.pgn, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (op.id in favIds) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = ShahmatPalette.RoyalGold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 11: Training Hub (Personalized 6-Stage Training Journey + Endgame Drills + Analysis Practice).
 */
@Composable
fun TrainingScreen(
    vm: ShahmatMainViewModel,
    mistakes: List<CoachMistakeMemoryEntity>,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Journey, 1=Endgames, 2=Analysis Practice
    var practiceIdx by remember { mutableIntStateOf(0) }
    var chosenCandidateSan by remember { mutableStateOf<String?>(null) }

    val primaryWeakness = remember(mistakes) { mistakes.firstOrNull()?.conceptKey ?: "TACTICS" }
    val journeyStages = remember(primaryWeakness) {
        TrainingCurriculumCatalog.buildPersonalizedJourney(primaryWeakness)
    }
    val endgameDrills = remember { TrainingCurriculumCatalog.endgameDrills }
    val practicePositions = remember { TrainingCurriculumCatalog.analysisPracticePositions }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "الأكاديمية والمسار التدريبي الشخصي" else "Training Journey & Endgames",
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text(if (isAr) "المسار الشخصي" else "Journey (6)") }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text(if (isAr) "تدريبات النهايات" else "Endgames (6)") }
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text(if (isAr) "تدريب التقييم" else "Analysis Quiz") }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    items(journeyStages) { stage ->
                        val completed = settings.totalXp >= stage.targetXp
                        EditorialCard(
                            title = "${stage.stageNumber}. ${if (isAr) stage.titleAr else stage.titleEn}" +
                                if (completed) " ✓" else ""
                        ) {
                            Text(if (isAr) stage.descriptionAr else stage.descriptionEn, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isAr) "نقاط الخبرة المطلوبة للإتمام: ${stage.targetXp} XP (رصيدك: ${settings.totalXp} XP)"
                                else "Milestone XP: ${stage.targetXp} XP (Yours: ${settings.totalXp} XP)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (completed) ShahmatPalette.EmeraldAccent else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    when (stage.stageNumber) {
                                        1 -> vm.startPuzzleMode(PuzzlePlaySubMode.STANDARD, PuzzleCategory.MATE_IN_1)
                                        2 -> vm.startPuzzleMode(PuzzlePlaySubMode.STANDARD, PuzzleCategory.FORK)
                                        3 -> vm.navigateTo(AppScreenRoute.OPENINGS)
                                        4 -> selectedTab = 2
                                        5 -> selectedTab = 1
                                        else -> vm.startPuzzleMode(PuzzlePlaySubMode.STANDARD, PuzzleCategory.ADVANCED_COMBINATIONS)
                                    }
                                }) {
                                    Text(if (isAr) "ابدأ تمرين المرحلة" else "Start Stage Drill")
                                }
                            }
                        }
                    }
                }

                1 -> {
                    items(endgameDrills) { drill ->
                        val stars = "★".repeat(drill.difficultyStars.coerceIn(1, 5))
                        EditorialCard(title = "${if (isAr) drill.titleAr else drill.titleEn} ($stars)") {
                            val dBoard = remember(drill.fen) { ChessBoard.fromFen(drill.fen) }
                            InteractiveChessboard(
                                board = dBoard,
                                onMoveSelected = {},
                                interactionEnabled = false,
                                boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                                pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                                isArabic = isAr
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(if (isAr) drill.goalAr else drill.goalEn, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(if (isAr) drill.keyPrincipleAr else drill.keyPrincipleEn, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    vm.startNewMatch(
                                        mode = GameModeType.ENDGAME_TRAINING,
                                        playerColor = dBoard.sideToMove,
                                        endgameDrill = drill
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "العب هذه النهاية ضد Stockfish" else "Practice vs Stockfish")
                            }
                        }
                    }
                }

                else -> {
                    item {
                        val pos = practicePositions[practiceIdx % practicePositions.size]
                        val pBoard = remember(pos.fen) { ChessBoard.fromFen(pos.fen) }
                        EditorialCard(title = if (isAr) pos.titleAr else pos.titleEn) {
                            InteractiveChessboard(
                                board = pBoard,
                                onMoveSelected = { mv -> chosenCandidateSan = SanPgnCodec.moveToSan(pBoard, mv) },
                                boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                                pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                                isArabic = isAr
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (isAr) "اختر النقلة الأفضل من بين النقلات المرشحة وقارنها بتقييم الماستر:"
                                else "Select the best Grandmaster continuation among the candidate moves:",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pos.candidateSans.forEach { candSan ->
                                    FilterChip(
                                        selected = chosenCandidateSan == candSan,
                                        onClick = { chosenCandidateSan = candSan },
                                        label = { Text(candSan) }
                                    )
                                }
                            }

                            if (chosenCandidateSan != null) {
                                val correct = chosenCandidateSan == pos.bestSan
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (correct) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = (if (correct) "✓ " else "✗ ") + (if (isAr) pos.gmExplanationAr else pos.gmExplanationEn),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { vm.openAnalysisBoard(pos.fen) }, modifier = Modifier.weight(1f)) {
                                    Text(if (isAr) "تحليل عميق" else "Open in Engine")
                                }
                                Button(onClick = {
                                    chosenCandidateSan = null
                                    practiceIdx = (practiceIdx + 1) % practicePositions.size
                                }, modifier = Modifier.weight(1f)) {
                                    Text(if (isAr) "الموقف التالي →" else "Next Position →")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 12: Player Profile & Statistics Screen (Local Profile, W/L/D, Accuracy, Weaknesses, Progress Graph & Daily Activity).
 */
@Composable
fun ProfileScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState,
    games: List<SavedGameEntity>,
    mistakes: List<CoachMistakeMemoryEntity>,
    favorites: List<FavoriteOpeningEntity>,
    dailyActivity: List<DailyActivityEntity>
) {
    val isAr = settings.languageCode == "ar"
    var editedName by remember(settings.playerName) { mutableStateOf(settings.playerName) }

    val totalGames = games.size
    val wins = games.count {
        (it.resultCode == "1-0" && it.playerColor == "WHITE") || (it.resultCode == "0-1" && it.playerColor == "BLACK")
    }
    val draws = games.count { it.resultCode == "1/2-1/2" }
    val losses = (totalGames - wins - draws).coerceAtLeast(0)
    val winRate = if (totalGames > 0) (wins * 100.0 / totalGames) else 0.0
    val avgAcc = if (games.isNotEmpty()) {
        games.map { if (it.playerColor == "BLACK") it.blackAccuracy else it.whiteAccuracy }.average()
    } else 0.0

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "الملف الشخصي والإحصائيات الشاملة" else "Player Profile & Statistics",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
            )
        },
        bottomBar = {
            ShahmatBottomBar(current = AppScreenRoute.PROFILE, isArabic = isAr, onNavigate = { vm.navigateTo(it) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Editable Player Identity & Strength
            item {
                EditorialCard(title = if (isAr) "هوية اللاعب والتقييم المحلي" else "Player Identity & Estimated Strength") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = editedName,
                            onValueChange = { editedName = it },
                            label = { Text(if (isAr) "اسم اللاعب" else "Player Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (editedName.isNotBlank()) vm.updateSettings { it.copy(playerName = editedName.trim()) }
                        }) {
                            Text(if (isAr) "حفظ" else "Save")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatMetricPill(if (isAr) "قوة اللعب" else "Est. Elo", "${settings.playerRatedElo}")
                        StatMetricPill(if (isAr) "تصنيف الألغاز" else "Puzzle Elo", "${settings.puzzleRating}")
                        StatMetricPill(if (isAr) "نسبة الفوز" else "Win Rate", String.format("%.0f%%", winRate))
                        StatMetricPill(if (isAr) "متوسط الدقة" else "Avg Acc.", String.format("%.1f%%", avgAcc))
                    }
                }
            }

            // 2. Match Record W / L / D
            item {
                EditorialCard(title = if (isAr) "سجل النتائج (${totalGames} مباراة)" else "Match Record ($totalGames Games)") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatMetricPill(if (isAr) "فوز" else "Wins", "$wins")
                        StatMetricPill(if (isAr) "تعادل" else "Draws", "$draws")
                        StatMetricPill(if (isAr) "خسارة" else "Losses", "$losses")
                        StatMetricPill(if (isAr) "سباق الألغاز" else "Best Rush", "${settings.bestPuzzleRush}")
                    }
                }
            }

            // 3. Rating Progress Graph
            item {
                EditorialCard(title = if (isAr) "منحنى التقدم الزمني" else "Rating Progress Graph") {
                    val snapshots = remember(dailyActivity, settings.playerRatedElo) {
                        val list = dailyActivity.reversed().map { it.estimatedRatingSnapshot.toFloat() }
                        if (list.size >= 2) list else listOf(1150f, settings.playerRatedElo.toFloat())
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        val minV = (snapshots.minOrNull() ?: 800f) - 60f
                        val maxV = (snapshots.maxOrNull() ?: 1600f) + 60f
                        val span = (maxV - minV).coerceAtLeast(100f)
                        val stepX = size.width / (snapshots.size - 1).coerceAtLeast(1)
                        val path = Path()
                        snapshots.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = size.height * (1f - (v - minV) / span)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(ShahmatPalette.RoyalGold, radius = 4.dp.toPx(), center = Offset(x, y))
                        }
                        drawPath(path, color = ShahmatPalette.RoyalGold, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }

            // 4. Weakest & Strongest Areas + Targeted Training Recommendation
            item {
                EditorialCard(title = if (isAr) "تحليل نقاط القوة والضعف واقتراحات التدريب" else "Strengths, Weaknesses & Coach Suggestions") {
                    if (mistakes.isEmpty()) {
                        Text(
                            text = if (isAr) "العب بضع مباريات مع تفعيل التصنيف الحي ليقوم المدرب برصد أنماطك المتكررة بدقة!"
                            else "Play a few matches with live classification so the Coach maps your tactical patterns!",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        val topWeak = mistakes.take(3)
                        Text(
                            text = if (isAr) "أكثر المجالات التي تحتاج إلى تدريب:" else "Recurring Areas to Reinforce:",
                            fontWeight = FontWeight.SemiBold,
                            color = ShahmatPalette.CrimsonAlert
                        )
                        topWeak.forEach { m ->
                            val concept = runCatching { ChessConcept.valueOf(m.conceptKey) }.getOrNull()
                            val label = if (concept != null) {
                                if (isAr) concept.titleAr else concept.titleEn
                            } else m.conceptKey
                            Text("• $label (${m.mistakeCount}x)", style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { vm.navigateTo(AppScreenRoute.TRAINING) }) {
                            Text(if (isAr) "افتح التدريب المخصص لمعالجة نقاط الضعف" else "Launch Targeted Weakness Training")
                        }
                    }

                    val usedConceptKeys = mistakes.map { it.conceptKey }.toSet()
                    val strongConcept = ChessConcept.entries.firstOrNull { it.name !in usedConceptKeys } ?: ChessConcept.PAWN_STRUCTURE
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = (if (isAr) "نقطة استقرار بارزة: " else "Solid Area: ") +
                            (if (isAr) strongConcept.titleAr else strongConcept.titleEn),
                        color = ShahmatPalette.EmeraldAccent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // 5. Favorite Openings & Daily Activity Log
            if (favorites.isNotEmpty()) {
                item {
                    EditorialCard(title = if (isAr) "الافتتاحيات المفضلة" else "Favorite Openings") {
                        favorites.take(5).forEach { fav ->
                            Text("★ ${fav.eco} • ${if (isAr) fav.nameAr else fav.nameEn}")
                        }
                    }
                }
            }

            if (dailyActivity.isNotEmpty()) {
                item {
                    EditorialCard(title = if (isAr) "النشاط اليومي المحلي" else "Daily Activity Log") {
                        dailyActivity.take(7).forEach { day ->
                            Text(
                                text = "${day.dateIso}: ${day.gamesPlayed} games • ${day.puzzlesSolved} puzzles • +${day.xpEarned} XP",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 13: Local Game Archive & PGN/FEN Manager Screen.
 */
@Composable
fun GameArchiveScreen(
    vm: ShahmatMainViewModel,
    games: List<SavedGameEntity>,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showImportModal by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val filtered = remember(games, query) {
        if (query.isBlank()) games
        else {
            val q = query.trim().lowercase()
            games.filter {
                it.whiteName.lowercase().contains(q) ||
                    it.blackName.lowercase().contains(q) ||
                    it.openingEco.lowercase().contains(q) ||
                    it.openingNameEn.lowercase().contains(q) ||
                    it.openingNameAr.contains(q) ||
                    it.resultCode.contains(q)
            }
        }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "أرشيف المباريات المحفوظة (${games.size})" else "Saved Game Archive (${games.size})",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    IconButton(onClick = { showImportModal = true }) {
                        Icon(Icons.Default.FileUpload, contentDescription = "Import PGN/FEN")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(if (isAr) "ابحث باسم اللاعب أو الافتتاحية أو النتيجة..." else "Search player, ECO, opening, result...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = if (isAr) "لا توجد مباريات مطابقة. يمكنك أيضًا استيراد PGN أو FEN من الزر العلوي!"
                        else "No matching games found. Tap the top upload icon to import any PGN or FEN!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(filtered, key = { it.id }) { g ->
                    EditorialCard(title = "${g.whiteName} vs ${g.blackName} (${g.resultCode})") {
                        Text(
                            text = "${g.openingEco} • ${if (isAr) g.openingNameAr else g.openingNameEn} • Acc: ${g.whiteAccuracy}% / ${g.blackAccuracy}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(onClick = { vm.launchArchiveGameReview(g) }) {
                                Text(if (isAr) "مراجعة" else "Review")
                            }
                            OutlinedButton(onClick = { vm.openAnalysisBoard(pgnText = g.pgnText) }) {
                                Text(if (isAr) "إعادة عرض" else "Replay")
                            }
                            OutlinedButton(onClick = {
                                vm.startNewMatch(
                                    mode = GameModeType.CONTINUE_FROM_POSITION,
                                    customFen = g.finalFen
                                )
                            }) {
                                Text(if (isAr) "استكمال" else "Continue")
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(g.pgnText)) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy PGN")
                            }
                            IconButton(onClick = { vm.sharePgnFile(context, g.pgnText) }) {
                                Icon(Icons.Default.Share, contentDescription = "Share PGN File")
                            }
                            IconButton(onClick = { vm.deleteArchivedGame(g.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ShahmatPalette.CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportModal) {
        AlertDialog(
            onDismissRequest = { showImportModal = false },
            title = { Text(if (isAr) "استيراد PGN أو FEN" else "Import PGN or FEN") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Paste PGN or FEN...") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val t = importText.trim()
                    if (t.contains("/") && t.lines().size == 1) vm.openAnalysisBoard(fen = t)
                    else if (t.isNotBlank()) vm.openAnalysisBoard(pgnText = t)
                    showImportModal = false
                }) { Text(if (isAr) "فتح وتحليل" else "Open & Analyze") }
            },
            dismissButton = {
                TextButton(onClick = { showImportModal = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Screen 14: Board Themes, Piece Sets & Offline Customization Store (15 Boards + Custom RGB + 10 Piece Sets).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemesScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val clipboard = LocalClipboardManager.current
    val unlockedSet = remember(settings.unlockedThemesCsv) {
        settings.unlockedThemesCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    val activeTheme = BoardThemePreset.fromId(settings.boardThemeId)
    val activePieces = PieceSetStyle.fromId(settings.pieceSetId)

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "تخصيص الرقعة والقطع (متجر محلي • ${settings.totalXp} XP)" else "Themes & Piece Sets (${settings.totalXp} XP)",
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
            // 1. Live Interactive Preview Board
            item {
                InteractiveChessboard(
                    board = ChessBoard.standardStartingBoard(),
                    onMoveSelected = {},
                    interactionEnabled = false,
                    boardTheme = activeTheme,
                    customLightSquare = Color(settings.customLightSquareArgb),
                    customDarkSquare = Color(settings.customDarkSquareArgb),
                    customWhitePiece = Color(settings.customWhitePieceArgb),
                    customBlackPiece = Color(settings.customBlackPieceArgb),
                    pieceSetStyle = activePieces,
                    pieceScale = settings.pieceScale,
                    borderDp = settings.borderThicknessDp,
                    isArabic = isAr
                )
            }

            // 2. All 15 Board Themes + Offline XP Unlock Store
            item {
                EditorialCard(title = if (isAr) "ثيمات الرقعة (15 تصميمًا احترافيًا)" else "Board Themes (15 Presets + Store)") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BoardThemePreset.entries.forEach { preset ->
                            val isUnlocked = preset.xpCost == 0 || preset.name in unlockedSet
                            FilterChip(
                                selected = settings.boardThemeId == preset.name,
                                onClick = {
                                    if (isUnlocked) {
                                        vm.updateSettings { it.copy(boardThemeId = preset.name) }
                                    } else if (settings.totalXp >= preset.xpCost) {
                                        vm.updateSettings {
                                            it.copy(
                                                totalXp = it.totalXp - preset.xpCost,
                                                unlockedThemesCsv = it.unlockedThemesCsv + ",${preset.name}",
                                                boardThemeId = preset.name
                                            )
                                        }
                                    }
                                },
                                leadingIcon = if (!isUnlocked) {
                                    { Icon(Icons.Default.Lock, contentDescription = null, Modifier.size(14.dp)) }
                                } else null,
                                label = {
                                    val title = if (isAr) preset.titleAr else preset.titleEn
                                    Text(if (isUnlocked) title else "$title (${preset.xpCost} XP)", fontSize = 12.sp)
                                }
                            )
                        }
                    }

                    // Custom RGB Color Sliders when CUSTOM_COLORS is selected!
                    if (activeTheme == BoardThemePreset.CUSTOM_COLORS) {
                        Spacer(Modifier.height(10.dp))
                        RgbColorPickerRow(
                            label = if (isAr) "لون المربعات الفاتحة" else "Light Squares",
                            currentColor = Color(settings.customLightSquareArgb),
                            onColorChange = { c -> vm.updateSettings { it.copy(customLightSquareArgb = c.toArgb().toLong() and 0xFFFFFFFFL) } }
                        )
                        RgbColorPickerRow(
                            label = if (isAr) "لون المربعات الداكنة" else "Dark Squares",
                            currentColor = Color(settings.customDarkSquareArgb),
                            onColorChange = { c -> vm.updateSettings { it.copy(customDarkSquareArgb = c.toArgb().toLong() and 0xFFFFFFFFL) } }
                        )
                    }
                }
            }

            // 3. All 10 Piece Styles
            item {
                EditorialCard(title = if (isAr) "أطقم القطع (10 أنماط متجهة وثلاثية الأبعاد)" else "Piece Styles (10 Sets)") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PieceSetStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.pieceSetId == style.name,
                                onClick = {
                                    vm.updateSettings { it.copy(pieceSetId = style.name) }
                                },
                                label = {
                                    val title = if (isAr) style.titleAr else style.titleEn
                                    Text(title, fontSize = 12.sp)
                                }
                            )
                        }
                    }
                }
            }

            // 4. Piece Scale, Frame Border, Overlays & Theme Pack JSON Export
            item {
                EditorialCard(title = if (isAr) "الأبعاد والمؤشرات البصرية" else "Scale, Borders & Overlays") {
                    Text(if (isAr) "حجم القطع: ${(settings.pieceScale * 100).roundToInt()}%" else "Piece Scale: ${(settings.pieceScale * 100).roundToInt()}%")
                    Slider(
                        value = settings.pieceScale,
                        onValueChange = { v -> vm.updateSettings { it.copy(pieceScale = v) } },
                        valueRange = 0.68f..1.0f
                    )
                    Text(if (isAr) "سمك إطار الرقعة: ${settings.borderThicknessDp.roundToInt()} dp" else "Frame Border: ${settings.borderThicknessDp.roundToInt()} dp")
                    Slider(
                        value = settings.borderThicknessDp,
                        onValueChange = { v -> vm.updateSettings { it.copy(borderThicknessDp = v) } },
                        valueRange = 0f..14f
                    )

                    SettingToggleRow(if (isAr) "إظهار النقاط القانونية للنقلة" else "Show Legal Move Dots", settings.showLegalMoves) { v ->
                        vm.updateSettings { it.copy(showLegalMoves = v) }
                    }
                    SettingToggleRow(if (isAr) "تمييز آخر نقلة" else "Highlight Last Move", settings.highlightLastMove) { v ->
                        vm.updateSettings { it.copy(highlightLastMove = v) }
                    }
                    SettingToggleRow(if (isAr) "تمييز المربعات المهددة" else "Show Threatened Squares", settings.showThreatSquares) { v ->
                        vm.updateSettings { it.copy(showThreatSquares = v) }
                    }
                    SettingToggleRow(if (isAr) "إظهار شريط التقييم الجانبي" else "Show Live Evaluation Bar", settings.showEvalBar) { v ->
                        vm.updateSettings { it.copy(showEvalBar = v) }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val pack = ExportableThemePack(
                            name = "SHAHMAT Custom Pack",
                            lightSquareArgb = settings.customLightSquareArgb,
                            darkSquareArgb = settings.customDarkSquareArgb,
                            whitePieceArgb = settings.customWhitePieceArgb,
                            blackPieceArgb = settings.customBlackPieceArgb,
                            pieceSetId = settings.pieceSetId
                        )
                        clipboard.setText(AnnotatedString(Json.encodeToString(pack)))
                    }) {
                        Text(if (isAr) "تصدير حزمة الثيم (JSON)" else "Export Theme Pack JSON")
                    }
                }
            }
        }
    }
}

/**
 * Screen 15: Comprehensive Settings, Engine Hardware Arbiter, Offline Models, Privacy & OSS Licenses.
 */
@Composable
fun SettingsScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState,
    onPickGgufModel: () -> Unit,
    onPickBigNnue: () -> Unit
) {
    val isAr = settings.languageCode == "ar"

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "الإعدادات والنظام المحلي" else "Settings & Local Engine",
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
            // 1. Language, UI Theme & Accessibility
            item {
                EditorialCard(title = if (isAr) "اللغة والمظهر وإمكانية الوصول" else "Language, Theme & Accessibility") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.languageCode == "ar",
                            onClick = { vm.updateSettings { it.copy(languageCode = "ar") } },
                            label = { Text("العربية (RTL)") }
                        )
                        FilterChip(
                            selected = settings.languageCode == "en",
                            onClick = { vm.updateSettings { it.copy(languageCode = "en") } },
                            label = { Text("English (LTR)") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingToggleRow(if (isAr) "المظهر الداكن الفاخر (Dark Mode)" else "Luxury Dark Mode", settings.darkTheme) { v ->
                        vm.updateSettings { it.copy(darkTheme = v) }
                    }
                    SettingToggleRow(if (isAr) "وضع التباين العالي (High Contrast)" else "High Contrast Mode", settings.highContrast) { v ->
                        vm.updateSettings { it.copy(highContrast = v) }
                    }
                    SettingToggleRow(if (isAr) "ألوان آمنة لعمى الألوان" else "Color-Blind Safe Palette", settings.colorBlindSafe) { v ->
                        vm.updateSettings { it.copy(colorBlindSafe = v) }
                    }
                    Text(if (isAr) "حجم الخط: ${(settings.fontScale * 100).roundToInt()}%" else "Font Scale: ${(settings.fontScale * 100).roundToInt()}%")
                    Slider(
                        value = settings.fontScale,
                        onValueChange = { v -> vm.updateSettings { it.copy(fontScale = v) } },
                        valueRange = 0.85f..1.25f
                    )
                }
            }

            // 2. Audio, Vibration, Animations & Live Classification
            item {
                EditorialCard(title = if (isAr) "الصوتيات والاهتزاز وتصنيف النقلات" else "Audio, Haptics & Move Classification") {
                    SettingToggleRow(if (isAr) "تفعيل المؤثرات الصوتية المحلية (12 صوتًا)" else "Offline Sound Effects (12 Cues)", settings.soundEnabled) { v ->
                        vm.updateSettings { it.copy(soundEnabled = v) }
                    }
                    Text(if (isAr) "مستوى الصوت: ${(settings.soundVolume * 100).roundToInt()}%" else "Sound Volume: ${(settings.soundVolume * 100).roundToInt()}%")
                    Slider(
                        value = settings.soundVolume,
                        onValueChange = { v -> vm.updateSettings { it.copy(soundVolume = v) } },
                        valueRange = 0f..1f
                    )
                    SettingToggleRow(if (isAr) "الاهتزاز اللمسي عند النقلات" else "Haptic Vibration", settings.vibrationEnabled) { v ->
                        vm.updateSettings { it.copy(vibrationEnabled = v) }
                    }
                    SettingToggleRow(if (isAr) "تصنيف النقلات الحي في كل الأوضاع (Brilliant..Blunder)" else "Live Move Classification in All Modes", settings.showLiveMoveClassification) { v ->
                        vm.updateSettings { it.copy(showLiveMoveClassification = v) }
                    }
                    SettingToggleRow(if (isAr) "وضع المؤثرات المنخفضة للأجهزة الضعيفة" else "Low-Effects / Reduced Motion Mode", settings.lowEffectsMode) { v ->
                        vm.updateSettings { it.copy(lowEffectsMode = v, animationSpeedFactor = if (v) 0f else 1f) }
                    }
                }
            }

            // 3. Stockfish 17 Hardware Resource Arbiter + Local GGUF / Big NNUE Import
            item {
                EditorialCard(title = if (isAr) "أداء المحرك والنماذج الذكية المحلية" else "Engine Performance & Local AI Models") {
                    PerformanceProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = settings.performanceProfile == prof.name,
                            onClick = { vm.updateSettings { it.copy(performanceProfile = prof.name) } },
                            label = { Text(if (isAr) prof.titleAr else prof.titleEn) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Stockfish Threads: ${settings.engineThreads} • Hash: ${settings.engineHashMb} MB")
                    Slider(
                        value = settings.engineThreads.toFloat(),
                        onValueChange = { v -> vm.updateSettings { it.copy(engineThreads = v.roundToInt()) } },
                        valueRange = 1f..4f
                    )
                    Slider(
                        value = settings.engineHashMb.toFloat(),
                        onValueChange = { v -> vm.updateSettings { it.copy(engineHashMb = v.roundToInt()) } },
                        valueRange = 16f..128f
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isAr) {
                            "استيراد اختياري من ذاكرة الهاتف (بدون إنترنت): يمكنك استيراد ملف نموذج لغوي `.gguf` لتعزيز صياغة المدرب عبر `llama.cpp` المدمج، أو شبكة `.nnue` الكبرى."
                        } else {
                            "Optional Offline Import from Device Storage: Load a quantized `.gguf` LLM into the bundled `llama.cpp` JNI runtime, or a full-size `.nnue` network."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onPickGgufModel, modifier = Modifier.weight(1f)) {
                            Text(if (isAr) "استيراد ملف .gguf" else "Load Local .gguf")
                        }
                        OutlinedButton(onClick = onPickBigNnue, modifier = Modifier.weight(1f)) {
                            Text(if (isAr) "استيراد ملف .nnue" else "Load Big .nnue")
                        }
                    }
                }
            }

            // 4. Privacy & Offline Guarantee + Open Source Licenses Navigation
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { vm.navigateTo(AppScreenRoute.PRIVACY_OFFLINE) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "ضمان عدم الاتصال والخصوصية" else "Offline & Privacy")
                    }
                    OutlinedButton(
                        onClick = { vm.navigateTo(AppScreenRoute.LICENSES) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isAr) "التراخيص مفتوحة المصدر (GPLv3)" else "Open Source Licenses")
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacyOfflineScreen(vm: ShahmatMainViewModel, isArabic: Boolean) {
    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isArabic) "ضمان الخصوصية والعمل دون إنترنت 100%" else "100% Offline & Privacy Guarantee",
                isArabic = isArabic,
                onBack = { vm.navigateBack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                EditorialCard(title = if (isArabic) "انعدام صلاحية الإنترنت نهائيًا" else "Zero Network Permission") {
                    Text(
                        text = if (isArabic) {
                            "تم بناء شهمات (SHAHMAT) بدون صلاحية android.permission.INTERNET في ملف البيان (AndroidManifest.xml). لا يمكن للتطبيق تقنيًا إرسال أي حزمة بيانات خارج جهازك تحت أي ظرف."
                        } else {
                            "SHAHMAT strictly omits android.permission.INTERNET from AndroidManifest.xml. The Android OS kernel prevents this application from opening any network socket."
                        }
                    )
                }
            }
            item {
                EditorialCard(title = if (isArabic) "التخزين والذكاء الاصطناعي المحلي" else "On-Device Storage & Local AI") {
                    Text(
                        text = if (isArabic) {
                            "• لا توجد حسابات سحابية أو تسجيل دخول.\n• لا توجد إعلانات أو تتبع تحليلات (No Firebase / No Analytics).\n• يعمل محرك Stockfish 17 NNUE والمدرب الذكي الهجين وقاعدة الـ 1500 لغز والـ 3865 افتتاحية محليًا بالكامل على معالج هاتفك."
                        } else {
                            "• No accounts, cloud sync, ads, or analytics SDKs.\n• Stockfish 17 NNUE, Hybrid AI Coach, 1,500 verified puzzles, and 3,865 ECO openings execute 100% locally on your device CPU."
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun OpenSourceLicensesScreen(vm: ShahmatMainViewModel, isArabic: Boolean) {
    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isArabic) "التراخيص مفتوحة المصدر وحقوق الملكية" else "Open Source Licenses & Attribution",
                isArabic = isArabic,
                onBack = { vm.navigateBack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                EditorialCard(title = "Stockfish 17 Chess Engine + NNUE — GNU GPL v3.0") {
                    Text(
                        text = "SHAHMAT incorporates Stockfish 17 (official tag sf_17, https://github.com/official-stockfish/Stockfish) and network nn-37f18f62d772.nnue, licensed under the GNU General Public License v3.0 (GPL-3.0-or-later). In full compliance with GPLv3, the complete corresponding source code of SHAHMAT and all JNI/CMake build scripts are distributed under GPL-3.0-or-later."
                    )
                }
            }
            item {
                EditorialCard(title = "llama.cpp On-Device Inference Runtime — MIT License") {
                    Text(
                        text = "Local GGUF neural coach runtime powered by ggml-org/llama.cpp (Copyright (c) Georgi Gerganov and contributors), licensed under the MIT License."
                    )
                }
            }
            item {
                EditorialCard(title = "Puzzles & ECO Opening Datasets — CC0 1.0 Public Domain") {
                    Text(
                        text = "Offline tactical puzzles curated from the Lichess Open Puzzle Database (https://database.lichess.org/#puzzles) and ECO classification data derived from lichess-org/chess-openings, both dedicated to the public domain under Creative Commons CC0 1.0 Universal."
                    )
                }
            }
            item {
                EditorialCard(title = "Android Jetpack, Kotlin & Material 3 — Apache License 2.0") {
                    Text(
                        text = "Jetpack Compose, Room SQLite, DataStore, AndroidX, and Kotlinx libraries are licensed under the Apache License, Version 2.0."
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}

@Composable
private fun RgbColorPickerRow(label: String, currentColor: Color, onColorChange: (Color) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = currentColor.red,
            onValueChange = { r -> onColorChange(Color(r, currentColor.green, currentColor.blue, 1f)) }
        )
        Slider(
            value = currentColor.green,
            onValueChange = { g -> onColorChange(Color(currentColor.red, g, currentColor.blue, 1f)) }
        )
        Slider(
            value = currentColor.blue,
            onValueChange = { b -> onColorChange(Color(currentColor.red, currentColor.green, b, 1f)) }
        )
    }
}
