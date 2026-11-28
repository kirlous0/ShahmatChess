package com.shahmat.chess.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.AppScreenRoute
import com.shahmat.chess.GameModeType
import com.shahmat.chess.ShahmatMainViewModel
import com.shahmat.chess.classification.ClassifiedMove
import com.shahmat.chess.classification.MoveCategory
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.core.Square
import com.shahmat.chess.database.CoachMistakeMemoryEntity
import com.shahmat.chess.database.FavoriteOpeningEntity
import com.shahmat.chess.database.SavedGameEntity
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.engine.EvalScore
import com.shahmat.chess.localai.NativeLocalAiBridge
import com.shahmat.chess.localai.PerformanceProfile
import com.shahmat.chess.openings.EcoOpeningEntry
import com.shahmat.chess.openings.OpeningContinuationStat
import com.shahmat.chess.openings.OpeningTrapEntry
import com.shahmat.chess.themes.BoardThemePreset
import com.shahmat.chess.themes.PieceSetStyle
import com.shahmat.chess.training.AnalysisPracticePosition
import com.shahmat.chess.training.TrainingCurriculumCatalog
import com.shahmat.chess.ui.InteractiveChessboard
import com.shahmat.chess.ui.ShahmatLuxuryCard
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.ShahmatPillBadge
import com.shahmat.chess.ui.ShahmatStatTile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Offline Opening Explorer & Trap Trainer (3,865 ECO Openings + Live Interactive Board + Favorites).
 */
@Composable
fun OpeningsScreen(
    vm: ShahmatMainViewModel,
    allOpenings: List<EcoOpeningEntry>,
    traps: List<OpeningTrapEntry>,
    continuations: List<OpeningContinuationStat>,
    favoriteOpenings: List<FavoriteOpeningEntity>,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = ECO Encyclopedia, 1 = Traps
    var previewOpening by remember(allOpenings) { mutableStateOf(allOpenings.firstOrNull()) }
    var explorerBoard by remember { mutableStateOf(ChessBoard.standardStartingBoard()) }
    var explorerSans by remember { mutableStateOf<List<String>>(emptyList()) }

    val favIds = remember(favoriteOpenings) { favoriteOpenings.map { it.openingId }.toSet() }
    val filteredOpenings = remember(allOpenings, searchQuery) {
        if (searchQuery.isBlank()) allOpenings.take(120)
        else {
            val q = searchQuery.trim()
            allOpenings.filter {
                it.eco.contains(q, ignoreCase = true) ||
                    it.nameEn.contains(q, ignoreCase = true) ||
                    it.nameAr.contains(q, ignoreCase = true) ||
                    it.pgn.contains(q, ignoreCase = true)
            }.take(120)
        }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "مستكشف الافتتاحيات والفخاخ (3,865 ECO)" else "Opening Explorer (3,865 ECO)",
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
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text(if (isAr) "موسوعة ECO (${allOpenings.size})" else "ECO Encyclopedia (${allOpenings.size})") }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text(if (isAr) "الفخاخ الافتتاحية (${traps.size})" else "Opening Traps (${traps.size})") }
                    )
                }
            }

            if (selectedTab == 0) {
                item {
                    EditorialCard(
                        title = previewOpening?.let { "${it.eco} • ${if (isAr) it.nameAr else it.nameEn}" }
                            ?: (if (isAr) "استكشف النقلات على الرقعة" else "Explore on Board")
                    ) {
                        InteractiveChessboard(
                            board = explorerBoard,
                            onMoveSelected = { mv ->
                                val san = SanPgnCodec.moveToSan(explorerBoard, mv)
                                explorerBoard = explorerBoard.makeMove(mv)
                                val updatedSans = explorerSans + san
                                explorerSans = updatedSans
                                vm.updateOpeningExplorerPrefix(updatedSans)
                            },
                            boardTheme = BoardThemePreset.fromId(settings.boardThemeId),
                            pieceSetStyle = PieceSetStyle.fromId(settings.pieceSetId),
                            coordinateStyle = settings.coordinateStyle,
                            animationSpeedFactor = settings.animationSpeedFactor,
                            lowEffectsMode = settings.lowEffectsMode,
                            isArabic = isAr
                        )
                        Spacer(Modifier.height(8.dp))
                        previewOpening?.let { op ->
                            Text(if (isAr) op.ideaAr else op.ideaEn, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "✓ ${if (isAr) op.strengthsAr else op.strengthsEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ShahmatPalette.EmeraldAccent
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        vm.startNewMatch(
                                            mode = GameModeType.OPENING_TRAINING,
                                            openingDrill = op
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "تدريب تفاعلي" else "Practice Line")
                                }
                                OutlinedButton(
                                    onClick = {
                                        explorerBoard = ChessBoard.standardStartingBoard()
                                        explorerSans = emptyList()
                                        vm.updateOpeningExplorerPrefix(emptyList())
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAr) "إعادة الرقعة" else "Reset Board")
                                }
                            }
                        }

                        if (continuations.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                continuations.take(6).forEach { cont ->
                                    AssistChip(
                                        onClick = {
                                            val legal = explorerBoard.generateLegalMoves().firstOrNull {
                                                SanPgnCodec.moveToSan(explorerBoard, it) == cont.nextSan
                                            }
                                            if (legal != null) {
                                                explorerBoard = explorerBoard.makeMove(legal)
                                                val updated = explorerSans + cont.nextSan
                                                explorerSans = updated
                                                vm.updateOpeningExplorerPrefix(updated)
                                            }
                                        },
                                        label = { Text("${cont.nextSan} (${cont.totalGames})", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = {
                            Text(if (isAr) "ابحث برمز ECO أو اسم الافتتاحية (مثل Sicilian, C50)..." else "Search ECO or name (e.g., Sicilian, Queen's Gambit, B90)...")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(filteredOpenings, key = { it.id }) { op ->
                    val isFav = op.id in favIds
                    ShahmatLuxuryCard(
                        onClick = {
                            previewOpening = op
                            var b = ChessBoard.standardStartingBoard()
                            for (s in op.sanMoves) {
                                val mv = SanPgnCodec.parseSan(b, s) ?: break
                                b = b.makeMove(mv)
                            }
                            explorerBoard = b
                            explorerSans = op.sanMoves
                            vm.updateOpeningExplorerPrefix(op.sanMoves)
                        },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${op.eco} • ${if (isAr) op.nameAr else op.nameEn}", style = MaterialTheme.typography.titleMedium)
                                Text(op.pgn, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, maxLines = 1)
                            }
                            IconButton(onClick = { vm.toggleFavoriteOpening(op, isFav) }) {
                                Icon(
                                    if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Bookmark Opening",
                                    tint = ShahmatPalette.RoyalGold
                                )
                            }
                        }
                    }
                }
            } else {
                items(traps, key = { it.id }) { trap ->
                    EditorialCard(title = "${trap.eco} • ${if (isAr) trap.nameAr else trap.nameEn}") {
                        Text(trap.pgn, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(if (isAr) trap.lessonAr else trap.lessonEn, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { vm.openAnalysisBoard(fen = trap.fenAfterSetup, pgnText = trap.pgn) }) {
                            Text(if (isAr) "استعراض الفخ على لوحة التحليل" else "Inspect Trap on Analysis Board")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Training Academy, Personalized Journey, Middlegame Candidate Evaluation & Endgame Drills Screen.
 */
@Composable
fun TrainingScreen(
    vm: ShahmatMainViewModel,
    mistakeMemory: List<CoachMistakeMemoryEntity>,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Journey, 1 = Endgames, 2 = Candidate Eval
    var activePracticePos by remember { mutableStateOf<AnalysisPracticePosition?>(null) }

    val weakestArea = remember(mistakeMemory) {
        mistakeMemory.maxByOrNull { it.mistakeCount }?.conceptKey ?: "TACTICS"
    }
    val journeyStages = remember(weakestArea) { TrainingCurriculumCatalog.buildPersonalizedJourney(weakestArea) }
    val endgameDrills = remember { TrainingCurriculumCatalog.endgameDrills }
    val practicePositions = remember { TrainingCurriculumCatalog.analysisPracticePositions }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "أكاديمية التدريب والنهايات" else "Training Academy & Endgames",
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text(if (isAr) "مسار الإتقان (6 مراحل)" else "Mastery Journey (6)") }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text(if (isAr) "نهايات الأدوار" else "Endgame Drills") }
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text(if (isAr) "تقييم النقلات المرشحة" else "Candidate Evaluation") }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    items(journeyStages, key = { it.id }) { st ->
                        val unlocked = settings.totalXp >= (st.targetXp / 4) || st.stageNumber <= 2
                        EditorialCard(title = "${st.stageNumber}. ${if (isAr) st.titleAr else st.titleEn}") {
                            Text(if (isAr) st.descriptionAr else st.descriptionEn, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                ShahmatPillBadge(
                                    text = "Target ${st.targetXp} XP",
                                    accentColor = if (unlocked) ShahmatPalette.EmeraldAccent else ShahmatPalette.RoyalGold
                                )
                                Button(onClick = {
                                    when (st.recommendedMode) {
                                        "PUZZLES" -> vm.navigateTo(AppScreenRoute.PUZZLES)
                                        "OPENING_TRAINING" -> vm.navigateTo(AppScreenRoute.OPENINGS)
                                        "ENDGAME_TRAINING" -> selectedTab = 1
                                        "ANALYSIS_PRACTICE" -> selectedTab = 2
                                        else -> vm.startNewMatch(mode = GameModeType.AI_COACH_MODE)
                                    }
                                }) {
                                    Text(if (isAr) "ابدأ المرحلة" else "Launch")
                                }
                            }
                        }
                    }
                }

                1 -> {
                    items(endgameDrills, key = { it.id }) { drill ->
                        EditorialCard(title = "${if (isAr) drill.titleAr else drill.titleEn}  (${"★".repeat(drill.difficultyStars)})") {
                            Text(if (isAr) drill.goalAr else drill.goalEn, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isAr) "القاعدة الذهبية: ${drill.keyPrincipleAr}" else "Key Principle: ${drill.keyPrincipleEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                vm.startNewMatch(
                                    mode = GameModeType.ENDGAME_TRAINING,
                                    endgameDrill = drill
                                )
                            }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "تدرب الآن أمام Stockfish" else "Practice vs Stockfish")
                            }
                        }
                    }
                }

                else -> {
                    items(practicePositions, key = { it.id }) { pos ->
                        EditorialCard(title = if (isAr) pos.titleAr else pos.titleEn) {
                            Text(
                                text = if (isAr) "اختر النقلة الأعمق من المرشحين: ${pos.candidateSans.joinToString(" • ")}"
                                else "Evaluate candidate moves: ${pos.candidateSans.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { activePracticePos = pos }) {
                                Text(if (isAr) "اختبر قرارك الاستراتيجي" else "Test Your Judgment")
                            }
                        }
                    }
                }
            }
        }
    }

    val modalPos = activePracticePos
    if (modalPos != null) {
        var pickedSan by remember(modalPos) { mutableStateOf<String?>(null) }
        val posBoard = remember(modalPos) { ChessBoard.fromFen(modalPos.fen) }

        AlertDialog(
            onDismissRequest = { activePracticePos = null },
            title = { Text(if (isAr) modalPos.titleAr else modalPos.titleEn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InteractiveChessboard(board = posBoard, onMoveSelected = {}, interactionEnabled = false, isArabic = isAr)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        modalPos.candidateSans.forEach { cand ->
                            FilterChip(
                                selected = pickedSan == cand,
                                onClick = { pickedSan = cand },
                                label = { Text(cand, fontFamily = FontFamily.Monospace) }
                            )
                        }
                    }
                    if (pickedSan != null) {
                        val correct = pickedSan == modalPos.bestSan
                        Text(
                            text = if (correct) {
                                if (isAr) "✓ اختيار ماستر دقيق (${modalPos.bestSan})!" else "✓ Grandmaster Choice (${modalPos.bestSan})!"
                            } else {
                                if (isAr) "الأدق هو ${modalPos.bestSan}" else "Best is ${modalPos.bestSan}"
                            },
                            color = if (correct) ShahmatPalette.EmeraldAccent else ShahmatPalette.AmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                        Text(if (isAr) modalPos.gmExplanationAr else modalPos.gmExplanationEn, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activePracticePos = null }) { Text(if (isAr) "إغلاق" else "Close") }
            }
        )
    }
}

/**
 * Multi-Profile Local Player Hub, Honest Local Progress & Achievements Screen (Part 13.2 & Part 12).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState,
    savedGames: List<SavedGameEntity>
) {
    val isAr = settings.languageCode == "ar"
    val profiles by vm.localProfiles.collectAsState()
    var showCreateProfileDialog by remember { mutableStateOf(false) }

    val wins = savedGames.count {
        (it.resultCode == "1-0" && it.playerColor == "WHITE") || (it.resultCode == "0-1" && it.playerColor == "BLACK")
    }
    val draws = savedGames.count { it.resultCode == "1/2-1/2" }
    val losses = (savedGames.size - wins - draws).coerceAtLeast(0)
    val avgAcc = if (savedGames.isNotEmpty()) savedGames.map { it.whiteAccuracy }.average().roundToInt() else 0

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "الملفات الشخصية والإحصائيات المحلية" else "Local Player Profiles & Stats",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    Button(
                        onClick = { showCreateProfileDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "ملف جديد" else "Add Profile")
                    }
                }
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                EditorialCard(title = if (isAr) "تبديل الملف الشخصي المحلي النشط" else "Active Local Player Profile") {
                    profiles.forEach { prof ->
                        val isActive = prof.id == settings.activeProfileId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { vm.selectActiveLocalProfile(prof) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isActive) 1.4.dp else 0.8.dp,
                                color = if (isActive) ShahmatPalette.RoyalGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${prof.avatarSymbol}  ${prof.name}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (isAr) "تقييم محلي ~${prof.localEstimatedElo} • فوز ${prof.wins} / تعادل ${prof.draws} / خسارة ${prof.losses}"
                                        else "Local Est. ~${prof.localEstimatedElo} • ${prof.wins}W / ${prof.draws}D / ${prof.losses}L",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isActive) {
                                    ShahmatPillBadge(text = if (isAr) "نشط" else "ACTIVE", accentColor = ShahmatPalette.EmeraldAccent)
                                } else if (profiles.size > 1) {
                                    IconButton(onClick = { vm.deleteLocalProfile(prof.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Profile", tint = ShahmatPalette.CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr) "تنويه: جميع التقييمات المعروضة هي تقديرات محلية مبنية على مبارياتك داخل الجهاز وليست تصنيفات FIDE أو أونلاين رسمية."
                        else "Note: Ratings shown are local offline estimates computed on-device, not official FIDE or online ratings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShahmatStatTile(label = if (isAr) "تقييم اللعب" else "Play Est.", value = "${settings.playerRatedElo}", modifier = Modifier.weight(1f))
                    ShahmatStatTile(label = if (isAr) "تقييم الألغاز" else "Puzzle Est.", value = "${settings.puzzleRating}", accent = ShahmatPalette.EmeraldAccent, modifier = Modifier.weight(1f))
                    ShahmatStatTile(label = if (isAr) "متوسط الدقة" else "Avg Acc", value = "$avgAcc%", modifier = Modifier.weight(1f))
                    ShahmatStatTile(label = "XP", value = "${settings.totalXp}", modifier = Modifier.weight(1f))
                }
            }

            item {
                EditorialCard(title = if (isAr) "سجل المباريات والأوسمة" else "Match Record & Achievements") {
                    Text(
                        text = if (isAr) "إجمالي المباريات: ${savedGames.size}  •  انتصارات: $wins  •  تعادل: $draws  •  خسائر: $losses"
                        else "Total Matches: ${savedGames.size}  •  Wins: $wins  •  Draws: $draws  •  Losses: $losses",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    val badges = listOf(
                        (savedGames.isNotEmpty()) to (if (isAr) "أول مباراة محفوظة" else "First Match Completed"),
                        (wins >= 1) to (if (isAr) "أول انتصار" else "First Victory"),
                        (settings.bestPuzzleStreak >= 5) to (if (isAr) "سلسلة 5 ألغاز" else "5-Puzzle Streak"),
                        (settings.puzzleRating >= 1400) to (if (isAr) "تكتيكي متمرس (1400+)" else "Sharp Tactician (1400+)"),
                        (settings.totalXp >= 150) to (if (isAr) "طالب الأكاديمية" else "Academy Scholar")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        badges.forEach { (unlocked, title) ->
                            AssistChip(
                                onClick = {},
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = if (unlocked) ShahmatPalette.RoyalGold else Color.Gray
                                    )
                                },
                                label = { Text(title) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.navigateTo(AppScreenRoute.ARCHIVE) }, modifier = Modifier.weight(1f)) {
                            Text(if (isAr) "الأرشيف" else "Archive")
                        }
                        OutlinedButton(onClick = { vm.navigateTo(AppScreenRoute.TOURNAMENTS) }, modifier = Modifier.weight(1f)) {
                            Text(if (isAr) "البطولات" else "Tournaments")
                        }
                    }
                }
            }
        }
    }

    if (showCreateProfileDialog) {
        var name by remember { mutableStateOf("") }
        var avatar by remember { mutableStateOf("♞") }
        AlertDialog(
            onDismissRequest = { showCreateProfileDialog = false },
            title = { Text(if (isAr) "إضافة ملف لاعب محلي" else "New Local Player Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isAr) "اسم اللاعب" else "Player Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("♔", "♕", "♖", "♗", "♘", "♚", "♛", "♞").forEach { sym ->
                            FilterChip(
                                selected = avatar == sym,
                                onClick = { avatar = sym },
                                label = { Text(sym, fontSize = 16.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveLocalProfile(name = name.ifBlank { "Player" }, avatarSymbol = avatar)
                    showCreateProfileDialog = false
                }) { Text(if (isAr) "إضافة" else "Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateProfileDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Enhanced Game Archive & PGN/FEN Manager with Search, Mode Filters, Delete Confirmation & Soft-Delete Trash Restore (Part 12 & Bug I).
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
    val trashedGames by vm.trashedGames.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") } // ALL, CLASSIC, BOT, 2P, TRASH
    var showImportPgnDialog by remember { mutableStateOf(false) }
    var importPgnText by remember { mutableStateOf("") }
    var pendingDeleteGame by remember { mutableStateOf<SavedGameEntity?>(null) }

    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    val displayedGames = remember(games, trashedGames, searchQuery, activeFilter) {
        if (activeFilter == "TRASH") {
            trashedGames
        } else {
            games.filter { g ->
                val matchesSearch = searchQuery.isBlank() ||
                    g.whiteName.contains(searchQuery, ignoreCase = true) ||
                    g.blackName.contains(searchQuery, ignoreCase = true) ||
                    g.openingNameEn.contains(searchQuery, ignoreCase = true) ||
                    g.openingEco.contains(searchQuery, ignoreCase = true)
                val matchesMode = when (activeFilter) {
                    "BOT" -> g.gameMode != GameModeType.LOCAL_2_PLAYERS.name
                    "2P" -> g.gameMode == GameModeType.LOCAL_2_PLAYERS.name || g.playerColor == "BOTH"
                    "CLASSIC" -> g.gameMode == GameModeType.CLASSIC_CHESS.name
                    else -> true
                }
                matchesSearch && matchesMode
            }
        }
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "أرشيف المباريات واستيراد/تصدير PGN" else "Game Archive & PGN Manager",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    IconButton(onClick = { showImportPgnDialog = true }) {
                        Icon(Icons.Default.FileUpload, contentDescription = "Import PGN", tint = MaterialTheme.colorScheme.primary)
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
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text(if (isAr) "ابحث باسم اللاعب أو الافتتاحية أو رمز ECO..." else "Search player, opening, or ECO...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to (if (isAr) "الكل (${games.size})" else "All (${games.size})"),
                        "CLASSIC" to (if (isAr) "كلاسيكي" else "Classic"),
                        "BOT" to (if (isAr) "ضد البوت" else "Vs Bot"),
                        "2P" to (if (isAr) "لاعبان" else "Local 2P"),
                        "TRASH" to (if (isAr) "المهملات (${trashedGames.size})" else "Trash (${trashedGames.size})")
                    ).forEach { (id, lbl) ->
                        FilterChip(
                            selected = activeFilter == id,
                            onClick = { activeFilter = id },
                            label = { Text(lbl) }
                        )
                    }
                }
            }

            if (displayedGames.isEmpty()) {
                item {
                    ShahmatLuxuryCard {
                        Text(
                            text = if (activeFilter == "TRASH") {
                                if (isAr) "سلة المحذوفات فارغة." else "Trash is empty."
                            } else {
                                if (isAr) "لا توجد مباريات مطابقة للبحث — يمكنك استيراد ملف PGN من الأعلى."
                                else "No matching archived games — tap the upload icon above to import any PGN."
                            }
                        )
                    }
                }
            } else {
                items(displayedGames, key = { it.id }) { g ->
                    EditorialCard(title = "${g.whiteName} vs ${g.blackName}  (${g.resultCode})") {
                        Text(
                            text = "${g.openingEco} • ${if (isAr) g.openingNameAr else g.openingNameEn}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${fmt.format(Date(g.createdAtEpochMs))} • ${g.timeControlLabel} • Acc ${g.whiteAccuracy.roundToInt()}%/${g.blackAccuracy.roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        if (activeFilter == "TRASH") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.restoreArchivedGame(g.id) }) {
                                    Icon(Icons.Default.RestoreFromTrash, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "استعادة المباراة" else "Restore")
                                }
                                OutlinedButton(onClick = { vm.permanentlyDeleteArchivedGame(g.id) }) {
                                    Text(if (isAr) "حذف نهائي" else "Delete Forever", color = ShahmatPalette.CrimsonAlert)
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button(onClick = { vm.launchArchiveGameReview(g) }) {
                                    Text(if (isAr) "مراجعة" else "Review")
                                }
                                OutlinedButton(onClick = { vm.openAnalysisBoard(pgnText = g.pgnText) }) {
                                    Text(if (isAr) "تحليل" else "Analyze")
                                }
                                IconButton(onClick = { clipboard.setText(AnnotatedString(g.pgnText)) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy PGN")
                                }
                                IconButton(onClick = { vm.sharePgnFile(context, g.pgnText) }) {
                                    Icon(Icons.Default.Share, contentDescription = "Share PGN")
                                }
                                IconButton(onClick = { pendingDeleteGame = g }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Move to Trash", tint = ShahmatPalette.CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val toDelete = pendingDeleteGame
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteGame = null },
            title = { Text(if (isAr) "نقل المباراة إلى المهملات؟" else "Move Match to Trash?") },
            text = {
                Text(
                    if (isAr) "سيتم نقل (${toDelete.whiteName} ضد ${toDelete.blackName}) إلى سلة المحذوفات مع إمكانية استعادتها لاحقًا."
                    else "${toDelete.whiteName} vs ${toDelete.blackName} will move to Trash and can be restored anytime."
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.deleteArchivedGame(toDelete.id)
                    pendingDeleteGame = null
                }) { Text(if (isAr) "نقل للمهملات" else "Move to Trash") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGame = null }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }

    if (showImportPgnDialog) {
        AlertDialog(
            onDismissRequest = { showImportPgnDialog = false },
            title = { Text(if (isAr) "استيراد وحفظ PGN في الأرشيف" else "Import & Save PGN") },
            text = {
                OutlinedTextField(
                    value = importPgnText,
                    onValueChange = { importPgnText = it },
                    placeholder = { Text("Paste standard PGN game...") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.importPgnIntoArchive(importPgnText)
                    importPgnText = ""
                    showImportPgnDialog = false
                }) { Text(if (isAr) "حفظ وتحليل" else "Import & Open") }
            },
            dismissButton = {
                TextButton(onClick = { showImportPgnDialog = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}

/**
 * Interactive Board & Piece Customization Studio (Part 12: Live Playable Preview, 15 Boards, 10 Piece Sets, Coordinate Styles, Animation Intensity).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemesScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"

    var previewBoard by remember { mutableStateOf(ChessBoard.standardStartingBoard()) }
    var prevPreviewBoard by remember { mutableStateOf<ChessBoard?>(null) }
    var lastPreviewMove by remember { mutableStateOf<Move?>(null) }
    val sampleClassified = remember(lastPreviewMove) {
        val mv = lastPreviewMove ?: Move(Square.fromAlgebraic("g1")!!, Square.fromAlgebraic("f3")!!)
        ClassifiedMove(
            plyIndex = 0,
            moveUci = mv.toUci(),
            moveSan = "Nf3",
            bestMoveUci = mv.toUci(),
            bestMoveSan = "Nf3",
            category = MoveCategory.BEST,
            winProbBefore = 52.0,
            winProbAfter = 53.5,
            winProbLoss = 0.0,
            evalBeforeWhite = EvalScore(20),
            evalAfterWhite = EvalScore(32),
            reasonEn = "Strong developing move.",
            reasonAr = "نقلة انتشار قوية."
        )
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "استوديو تخصيص الرقعة والقطع" else "Board & Piece Studio",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                EditorialCard(title = if (isAr) "معاينة تفاعلية حية (حرّك أي قطعة للتجربة)" else "Live Interactive Preview (Move Any Piece)") {
                    InteractiveChessboard(
                        board = previewBoard,
                        previousBoard = prevPreviewBoard,
                        onMoveSelected = { mv ->
                            prevPreviewBoard = previewBoard
                            previewBoard = previewBoard.makeMove(mv)
                            lastPreviewMove = mv
                        },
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
                        lastMove = lastPreviewMove,
                        latestClassification = if (lastPreviewMove != null && settings.showLiveMoveClassification) sampleClassified else null,
                        colorBlindSafe = settings.colorBlindSafe,
                        isArabic = isAr
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        prevPreviewBoard = null
                        lastPreviewMove = null
                        previewBoard = ChessBoard.standardStartingBoard()
                    }) {
                        Text(if (isAr) "إعادة ضبط رقعة المعاينة" else "Reset Preview Board")
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "ثيمات الرقعة الفاخرة (15 ثيمًا + ألوان مخصصة)" else "15 Board Themes & Custom Colors") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoardThemePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.boardThemeId == preset.name,
                                onClick = { vm.updateSettings { it.copy(boardThemeId = preset.name) } },
                                label = { Text(if (isAr) preset.titleAr else preset.titleEn, fontSize = 12.sp) }
                            )
                        }
                    }

                    if (settings.boardThemeId == BoardThemePreset.CUSTOM_COLORS.name) {
                        Spacer(Modifier.height(10.dp))
                        val lr = ((settings.customLightSquareArgb shr 16) and 0xFF).toFloat()
                        val lg = ((settings.customLightSquareArgb shr 8) and 0xFF).toFloat()
                        val lb = (settings.customLightSquareArgb and 0xFF).toFloat()
                        Text(if (isAr) "لون المربعات الفاتحة (RGB)" else "Light Square RGB")
                        Slider(value = lr, onValueChange = { r ->
                            val argb = (0xFFL shl 24) or (r.toLong() shl 16) or (lg.toLong() shl 8) or lb.toLong()
                            vm.updateSettings { it.copy(customLightSquareArgb = argb) }
                        }, valueRange = 60f..255f)

                        val dr = ((settings.customDarkSquareArgb shr 16) and 0xFF).toFloat()
                        val dg = ((settings.customDarkSquareArgb shr 8) and 0xFF).toFloat()
                        val db = (settings.customDarkSquareArgb and 0xFF).toFloat()
                        Text(if (isAr) "لون المربعات الداكنة (RGB)" else "Dark Square RGB")
                        Slider(value = dr, onValueChange = { r ->
                            val argb = (0xFFL shl 24) or (r.toLong() shl 16) or (dg.toLong() shl 8) or db.toLong()
                            vm.updateSettings { it.copy(customDarkSquareArgb = argb) }
                        }, valueRange = 20f..200f)
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "أطقم القطع المتجهية عالية الدقة (10 أطقم)" else "10 High-DPI Vector Piece Sets") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PieceSetStyle.entries.forEach { ps ->
                            FilterChip(
                                selected = settings.pieceSetId == ps.name,
                                onClick = { vm.updateSettings { it.copy(pieceSetId = ps.name) } },
                                label = { Text(if (isAr) ps.titleAr else ps.titleEn, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "الإحداثيات، سرعة الحركة والحجم" else "Coordinates, Motion & Proportions") {
                    Text(if (isAr) "نمط إظهار الإحداثيات (A–H / 1–8):" else "Coordinate Style:", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "INSIDE" to (if (isAr) "داخل الزوايا" else "Inside Corners"),
                            "OUTSIDE" to (if (isAr) "خارج الإطار" else "Outside Gutter"),
                            "HIDDEN" to (if (isAr) "مخفية" else "Hidden")
                        ).forEach { (code, lbl) ->
                            FilterChip(
                                selected = settings.coordinateStyle == code,
                                onClick = { vm.updateSettings { it.copy(coordinateStyle = code) } },
                                label = { Text(lbl, fontSize = 12.sp) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(if (isAr) "شدة وسرعة الحركة البصرية:" else "Animation Intensity:", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            (true to 0.65f) to (if (isAr) "خفيفة" else "Subtle"),
                            (false to 1.0f) to (if (isAr) "قياسية" else "Standard"),
                            (false to 1.45f) to (if (isAr) "سريعة" else "Dynamic"),
                            (true to 0.0f) to (if (isAr) "بدون مؤثرات" else "Off / Battery Saver")
                        ).forEach { (pair, lbl) ->
                            val (lowFx, spd) = pair
                            FilterChip(
                                selected = settings.lowEffectsMode == lowFx && kotlin.math.abs(settings.animationSpeedFactor - spd) < 0.15f,
                                onClick = { vm.updateSettings { it.copy(lowEffectsMode = lowFx, animationSpeedFactor = spd) } },
                                label = { Text(lbl, fontSize = 12.sp) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(if (isAr) "حجم القطع: ${(settings.pieceScale * 100).roundToInt()}%" else "Piece Scale: ${(settings.pieceScale * 100).roundToInt()}%")
                    Slider(
                        value = settings.pieceScale,
                        onValueChange = { v -> vm.updateSettings { it.copy(pieceScale = v) } },
                        valueRange = 0.78f..1.14f
                    )

                    Text(if (isAr) "سُمك إطار الرقعة: ${settings.borderThicknessDp.roundToInt()} dp" else "Board Frame: ${settings.borderThicknessDp.roundToInt()} dp")
                    Slider(
                        value = settings.borderThicknessDp,
                        onValueChange = { v -> vm.updateSettings { it.copy(borderThicknessDp = v) } },
                        valueRange = 0f..14f
                    )
                }
            }
        }
    }
}

/**
 * Comprehensive Settings, Accessibility, Local Model Import & Optional Syzygy Endgame Tablebase Manager.
 */
@Composable
fun SettingsScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val context = LocalContext.current

    val ggufPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.importLocalModelFile(context, uri, isGgufModel = true)
    }

    val nnuePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.importLocalModelFile(context, uri, isGgufModel = false)
    }

    val syzygyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) vm.importLocalSyzygyFiles(context, uris)
    }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "الإعدادات المتقدمة والملفات المحلية" else "Settings, Accessibility & Offline Files",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                EditorialCard(title = if (isAr) "اللغة والمظهر وسهولة الوصول" else "Language, Theme & Accessibility") {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.darkTheme && !settings.highContrast,
                            onClick = { vm.updateSettings { it.copy(darkTheme = true, highContrast = false) } },
                            label = { Text(if (isAr) "ليلي فاخر" else "Obsidian Dark") }
                        )
                        FilterChip(
                            selected = !settings.darkTheme && !settings.highContrast,
                            onClick = { vm.updateSettings { it.copy(darkTheme = false, highContrast = false) } },
                            label = { Text(if (isAr) "نهاري عاجي" else "Ivory Light") }
                        )
                        FilterChip(
                            selected = settings.highContrast,
                            onClick = { vm.updateSettings { it.copy(darkTheme = true, highContrast = true) } },
                            label = { Text(if (isAr) "تباين عالٍ" else "High Contrast") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(if (isAr) "تكبير الخطوط: ${(settings.fontScale * 100).roundToInt()}%" else "Font Scale: ${(settings.fontScale * 100).roundToInt()}%")
                    Slider(
                        value = settings.fontScale,
                        onValueChange = { v -> vm.updateSettings { it.copy(fontScale = v) } },
                        valueRange = 0.85f..1.30f
                    )

                    SettingToggleRow(
                        label = if (isAr) "ألوان آمنة لعمى الألوان (Okabe-Ito)" else "Color-Blind Safe Palette (Okabe-Ito)",
                        checked = settings.colorBlindSafe,
                        onChange = { vm.updateSettings { s -> s.copy(colorBlindSafe = it) } }
                    )
                    SettingToggleRow(
                        label = if (isAr) "إظهار شريط القطع المأسورة وفارق المادة" else "Show Captured Pieces & Material Advantage",
                        checked = settings.showCapturedPieces,
                        onChange = { vm.updateSettings { s -> s.copy(showCapturedPieces = it) } }
                    )
                }
            }

            item {
                EditorialCard(title = if (isAr) "المؤثرات الصوتية ومساعدات اللعب" else "Audio, Haptics & Gameplay") {
                    SettingToggleRow(
                        label = if (isAr) "المؤثرات الصوتية الأصلية للشطرنج" else "Synthesized Chess Sound Effects",
                        checked = settings.soundEnabled,
                        onChange = { vm.updateSettings { s -> s.copy(soundEnabled = it) } }
                    )
                    SettingToggleRow(
                        label = if (isAr) "الاهتزاز اللمسي (Haptics)" else "Tactile Haptics",
                        checked = settings.vibrationEnabled,
                        onChange = { vm.updateSettings { s -> s.copy(vibrationEnabled = it) } }
                    )
                    SettingToggleRow(
                        label = if (isAr) "النطق الصوتي المحلي للمدرب (Android TTS)" else "Offline Voice Coach (Android TTS)",
                        checked = settings.voiceCoachEnabled,
                        onChange = { vm.updateSettings { s -> s.copy(voiceCoachEnabled = it) } }
                    )
                    SettingToggleRow(
                        label = if (isAr) "إظهار مؤشرات النقلات القانونية" else "Show Legal Move Dots",
                        checked = settings.showLegalMoves,
                        onChange = { vm.updateSettings { s -> s.copy(showLegalMoves = it) } }
                    )
                    SettingToggleRow(
                        label = if (isAr) "إظهار شريط التقييم الحي" else "Show Live Evaluation Bar",
                        checked = settings.showEvalBar,
                        onChange = { vm.updateSettings { s -> s.copy(showEvalBar = it) } }
                    )
                    SettingToggleRow(
                        label = if (isAr) "إظهار شارة تصنيف النقلة على الرقعة" else "Show On-Board Classification Badge",
                        checked = settings.showLiveMoveClassification,
                        onChange = { vm.updateSettings { s -> s.copy(showLiveMoveClassification = it) } }
                    )
                }
            }

            item {
                EditorialCard(title = if (isAr) "محرك Stockfish 17 وموازن الموارد" else "Stockfish 17 NNUE & Hardware Arbiter") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PerformanceProfile.entries.forEach { pf ->
                            FilterChip(
                                selected = settings.performanceProfile == pf.name,
                                onClick = { vm.updateSettings { it.copy(performanceProfile = pf.name) } },
                                label = { Text(if (isAr) pf.titleAr else pf.titleEn, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(if (isAr) "عدد خيوط المعالج (Threads): ${settings.engineThreads}" else "Engine Threads: ${settings.engineThreads}")
                    Slider(
                        value = settings.engineThreads.toFloat(),
                        onValueChange = { v -> vm.updateSettings { it.copy(engineThreads = v.roundToInt()) } },
                        valueRange = 1f..4f
                    )

                    Text(if (isAr) "ذاكرة جدول الهاش (Hash MB): ${settings.engineHashMb}" else "Engine Hash Table (MB): ${settings.engineHashMb}")
                    Slider(
                        value = settings.engineHashMb.toFloat(),
                        onValueChange = { v -> vm.updateSettings { it.copy(engineHashMb = v.roundToInt()) } },
                        valueRange = 16f..128f
                    )
                }
            }

            // Optional Syzygy Endgame Tablebase (.rtbw / .rtbz) Offline Import (Part 13.5)
            item {
                EditorialCard(
                    title = if (isAr) "قواعد نهايات Syzygy الاختيارية (.rtbw / .rtbz)"
                    else "Optional Syzygy Endgame Tablebases (.rtbw / .rtbz)"
                ) {
                    Text(
                        text = if (isAr) {
                            "استورد ملفات Syzygy لـ 3–5 قطع (.rtbw / .rtbz) من ذاكرة جهازك للحصول على تقييمات نهايات مثالية فورية دون إنترنت."
                        } else {
                            "Import local 3–5 piece Syzygy tablebase files (.rtbw / .rtbz) from device storage for instant mathematically perfect endgame probing."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (settings.localSyzygyPath.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Active Syzygy Path: ${settings.localSyzygyPath}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShahmatPalette.EmeraldAccent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { syzygyPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "استيراد Syzygy" else "Import .rtbw/.rtbz")
                        }
                        if (settings.localSyzygyPath.isNotBlank()) {
                            OutlinedButton(onClick = { vm.clearLocalSyzygyFiles(context) }) {
                                Text(if (isAr) "مسح" else "Clear")
                            }
                        }
                    }
                }
            }

            // Optional Local GGUF / NNUE Import + Honest Heuristic Scorer Disclosure
            item {
                EditorialCard(
                    title = if (isAr) "مُصنّف المفاهيم المحلي واستيراد GGUF / NNUE"
                    else "Heuristic Concept Scorer & Optional GGUF / NNUE"
                ) {
                    Text(
                        text = if (isAr) {
                            "الحالة المدمجة: مُقيّم المفاهيم الرقمي المدمج (INT8 Heuristic Concept Scorer: ${NativeLocalAiBridge.isLoaded}) + قواعد الشطرنج المؤكدة 100%"
                        } else {
                            "Embedded Status: Native INT8 Heuristic Concept Scorer (JNI: ${NativeLocalAiBridge.isLoaded}) + Grounded Stockfish Coach"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ShahmatPalette.EmeraldAccent
                    )
                    if (settings.localGgufModelPath.isNotBlank()) {
                        Text("Local GGUF: ${settings.localGgufModelPath}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (settings.localBigNnuePath.isNotBlank()) {
                        Text("Custom NNUE: ${settings.localBigNnuePath}", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { ggufPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "استيراد .gguf" else "Import .gguf")
                        }
                        OutlinedButton(
                            onClick = { nnuePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "استيراد .nnue" else "Import .nnue")
                        }
                    }
                }
            }

            // Offline Privacy Guarantee & Open-Source Attribution Links
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { vm.navigateTo(AppScreenRoute.PRIVACY_OFFLINE) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "ضمان الخصوصية" else "Offline Privacy")
                    }
                    OutlinedButton(
                        onClick = { vm.navigateTo(AppScreenRoute.LICENSES) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isAr) "التراخيص المفتوحة" else "Licenses")
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineInfoScreen(
    vm: ShahmatMainViewModel,
    isLicenses: Boolean,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isLicenses) {
                    if (isAr) "التراخيص مفتوحة المصدر" else "Open-Source Licenses"
                } else {
                    if (isAr) "ضمان العمل دون إنترنت والخصوصية" else "Offline & Privacy Guarantee"
                },
                isArabic = isAr,
                onBack = { vm.navigateBack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isLicenses) {
                item {
                    EditorialCard(title = if (isAr) "100% بدون إنترنت • صفر تتبع" else "100% Offline • Zero Telemetry") {
                        Text(
                            text = if (isAr) {
                                "• تمت إزالة صلاحيتي INTERNET وACCESS_NETWORK_STATE من ملف AndroidManifest بشكل صريح.\n" +
                                    "• لا توجد أي خوادم خارجية أو تحليلات سحابية أو حسابات مطلوبة.\n" +
                                    "• تُحفظ جميع المباريات والبطولات والملفات الشخصية محليًا في قاعدة بيانات Room SQLite على جهازك فقط."
                            } else {
                                "• Both android.permission.INTERNET and ACCESS_NETWORK_STATE are explicitly stripped from AndroidManifest.xml.\n" +
                                    "• Zero network SDKs, zero analytics trackers, zero cloud accounts.\n" +
                                    "• All matches, tournaments, profiles, and annotations remain strictly in your local Room SQLite database."
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                item {
                    EditorialCard(title = "Stockfish 17 NNUE — GPLv3") {
                        Text(
                            "SHAHMAT bundles official Stockfish 17 C++17 source and NNUE weights under the GNU General Public License v3.0 (GPL-3.0-or-later). Full source code is provided in this repository.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                item {
                    EditorialCard(title = "Open Chess Datasets — CC0 Public Domain") {
                        Text(
                            "• 1,500 verified tactical puzzles curated from Lichess Open Puzzle Database (CC0 1.0 Universal).\n" +
                                "• 3,865 ECO opening lines curated from Lichess chess-openings dataset (CC0 1.0 Universal).",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
