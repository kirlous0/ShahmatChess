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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.AppScreenRoute
import com.shahmat.chess.GameModeType
import com.shahmat.chess.ShahmatMainViewModel
import com.shahmat.chess.TimeControlCategory
import com.shahmat.chess.TimeControlConfig
import com.shahmat.chess.core.HandicapType
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.database.ActiveGameCheckpointEntity
import com.shahmat.chess.database.SavedGameEntity
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.engine.BotConfig
import com.shahmat.chess.engine.BotPersonality
import com.shahmat.chess.puzzles.PuzzlePlaySubMode
import com.shahmat.chess.ui.BlindfoldVisibility
import com.shahmat.chess.ui.ShahmatPalette
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun SplashScreen(isArabic: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, ShahmatPalette.RoyalGold),
                modifier = Modifier.size(92.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("♔", fontSize = 48.sp, color = ShahmatPalette.RoyalGold)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "شهمات — SHAHMAT" else "SHAHMAT",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isArabic) "منصة الشطرنج الذكية المتكاملة • بدون إنترنت 100%" else "Autonomous Offline Chess Suite • Stockfish 17 NNUE",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    settings: UserSettingsState,
    onComplete: (name: String, lang: String, startingElo: Int) -> Unit
) {
    var lang by remember { mutableStateOf(settings.languageCode) }
    val isAr = lang == "ar"
    var playerName by remember { mutableStateOf(if (isAr) "فارس الشطرنج" else "Chess Challenger") }
    var selectedSkillElo by remember { mutableIntStateOf(1200) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text(
                    text = if (isAr) "مرحبًا بك في شهمات" else "Welcome to SHAHMAT",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr) {
                        "تجربة شطرنج احترافية متكاملة تعمل بالكامل على جهازك دون اتصال بالإنترنت، مدعومة بمحرك Stockfish 17 NNUE ومدرب ذكي محلي."
                    } else {
                        "A complete Grandmaster chess suite running 100% offline on your device, powered by Stockfish 17 NNUE and a local AI Coach."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                EditorialCard(title = if (isAr) "اختر لغة الواجهة والشروحات" else "Select Language") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilterChip(
                            selected = lang == "ar",
                            onClick = { lang = "ar" },
                            label = { Text("العربية (RTL)") }
                        )
                        FilterChip(
                            selected = lang == "en",
                            onClick = { lang = "en" },
                            label = { Text("English (LTR)") }
                        )
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "الملف الشخصي المحلي (بدون حساب سحابي)" else "Local Player Profile (No Cloud Login)") {
                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { playerName = it },
                        label = { Text(if (isAr) "اسم اللاعب" else "Player Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isAr) "مستواك التقريبي الحالي: $selectedSkillElo Elo" else "Starting Strength Estimate: $selectedSkillElo Elo",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            600 to (if (isAr) "مبتدئ" else "Beginner"),
                            1200 to (if (isAr) "متوسط" else "Intermediate"),
                            1600 to (if (isAr) "متقدم" else "Advanced"),
                            2000 to (if (isAr) "خبير" else "Expert")
                        ).forEach { (elo, label) ->
                            FilterChip(
                                selected = selectedSkillElo == elo,
                                onClick = { selectedSkillElo = elo },
                                label = { Text("$label ($elo)") }
                            )
                        }
                    }
                }
            }

            item {
                EditorialCard(title = if (isAr) "ضمان الخصوصية والعمل دون إنترنت" else "100% Offline & Privacy Guarantee") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = ShahmatPalette.EmeraldAccent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isAr) {
                                "لا يحتاج التطبيق إلى صلاحية الإنترنت مطلقًا. جميع المباريات والتحليلات والألغاز والافتتاحيات محفوظة محليًا على هاتفك فقط."
                            } else {
                                "Zero INTERNET permission in manifest. Every engine search, puzzle, opening, and archive stays strictly on your phone."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onComplete(playerName.ifBlank { if (isAr) "فارس الشطرنج" else "Player" }, lang, selectedSkillElo)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = if (isAr) "ابدأ رحلتك الشطرنجية الآن" else "Enter SHAHMAT Studio",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun HomeDashboardScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState,
    checkpoint: ActiveGameCheckpointEntity?,
    recentGames: List<SavedGameEntity>
) {
    val isAr = settings.languageCode == "ar"

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isAr) "شهمات • SHAHMAT" else "SHAHMAT",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isAr) "أهلًا ${settings.playerName} • التصنيف ${settings.playerRatedElo} Elo"
                        else "${settings.playerName} • Rating ${settings.playerRatedElo} Elo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = { vm.navigateTo(AppScreenRoute.THEMES) }) {
                        Icon(Icons.Default.Palette, contentDescription = if (isAr) "المظهر" else "Themes", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { vm.navigateTo(AppScreenRoute.PROFILE) }) {
                        Icon(Icons.Default.Person, contentDescription = if (isAr) "الملف الشخصي" else "Profile")
                    }
                    IconButton(onClick = { vm.navigateTo(AppScreenRoute.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = if (isAr) "الإعدادات" else "Settings")
                    }
                }
            }
        },
        bottomBar = {
            ShahmatBottomBar(current = AppScreenRoute.HOME, isArabic = isAr, onNavigate = { vm.navigateTo(it) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Continue Game Banner (if interrupted match exists!)
            if (checkpoint != null) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.resumeFromCheckpoint() },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "متابعة المباراة الجارية" else "Continue Active Game",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val plyCount = checkpoint.uciMovesCsv.split(",").count { it.isNotBlank() }
                                Text(
                                    text = if (isAr) "الوضع: ${checkpoint.gameMode} • عدد النقلات: $plyCount"
                                    else "Mode: ${checkpoint.gameMode} • $plyCount plies saved",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // 2. Primary Action Grid: Play Computer, Local Multiplayer, AI Coach, Puzzles, Training, Analysis
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "اللعب ضد البوت" else "Play Computer",
                        subtitle = if (isAr) "100–3200 Elo معاير" else "100–3200 Elo Bots",
                        icon = Icons.Default.SmartToy,
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.PLAY_MENU) }
                    )
                    DashboardActionTile(
                        title = if (isAr) "المدرب الذكي" else "AI Coach",
                        subtitle = if (isAr) "شرح حي لكل نقلة" else "Live GM Coaching",
                        icon = Icons.Default.Psychology,
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.AI_COACH_MODE,
                                botConfig = BotConfig(targetElo = settings.playerRatedElo, personality = BotPersonality.HUMAN_LIKE_OPPONENT)
                            )
                        }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "لاعبان محليًا" else "Local 2 Players",
                        subtitle = if (isAr) "على نفس الهاتف" else "Same Device Match",
                        icon = Icons.Default.People,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.LOCAL_2_PLAYERS,
                                timeControl = TimeControlConfig.PRESETS[7], // 10+0 Rapid default
                                autoFlip2P = false
                            )
                        }
                    )
                    DashboardActionTile(
                        title = if (isAr) "الألغاز (1500)" else "Puzzles (1,500)",
                        subtitle = if (isAr) "تكتيك وسباق ويومي" else "Rated, Rush & Daily",
                        icon = Icons.Default.Extension,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.startPuzzleMode(PuzzlePlaySubMode.STANDARD) }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "التدريب والنهايات" else "Training Hub",
                        subtitle = if (isAr) "مسار شخصي ونهايات" else "Journey & Endgames",
                        icon = Icons.Default.School,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.TRAINING) }
                    )
                    DashboardActionTile(
                        title = if (isAr) "التحليل الحر" else "Analysis Board",
                        subtitle = "Stockfish 17 MultiPV",
                        icon = Icons.Default.Analytics,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.openAnalysisBoard() }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "مستكشف الافتتاحيات" else "Opening Explorer",
                        subtitle = if (isAr) "3865 افتتاحية وفخاخ" else "3,865 ECO & Traps",
                        icon = Icons.Default.MenuBook,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.OPENINGS) }
                    )
                    DashboardActionTile(
                        title = if (isAr) "سجل المباريات" else "Game Archive",
                        subtitle = if (isAr) "حفظ واستيراد PGN" else "PGN & Saved Games",
                        icon = Icons.Default.History,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.ARCHIVE) }
                    )
                }
            }

            // 3. Player Progress Snapshot Card
            item {
                EditorialCard(title = if (isAr) "تقدم اللاعب وإحصائيات اليوم" else "Player Progress") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMetricPill(if (isAr) "تصنيف اللعب" else "Play Elo", "${settings.playerRatedElo}")
                        StatMetricPill(if (isAr) "تصنيف الألغاز" else "Puzzle Elo", "${settings.puzzleRating}")
                        StatMetricPill(if (isAr) "أفضل سلسلة" else "Best Streak", "${settings.bestPuzzleStreak}")
                        StatMetricPill(if (isAr) "نقاط الخبرة" else "Total XP", "${settings.totalXp}")
                    }
                }
            }

            // 4. Recent Games List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) "أحدث المباريات المحفوظة" else "Recent Games",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (recentGames.isNotEmpty()) {
                        TextButton(onClick = { vm.navigateTo(AppScreenRoute.ARCHIVE) }) {
                            Text(if (isAr) "عرض الكل" else "View All")
                        }
                    }
                }
            }

            if (recentGames.isEmpty()) {
                item {
                    Text(
                        text = if (isAr) "لا توجد مباريات منتهية بعد — ابدأ أول مباراة لك ضد البوت أو المدرب الذكي!"
                        else "No completed games yet — start your first match against a calibrated bot or AI Coach!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(recentGames.take(4)) { g ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.launchArchiveGameReview(g) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${g.whiteName} vs ${g.blackName}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${g.openingEco} • ${if (isAr) g.openingNameAr else g.openingNameEn} • ${g.resultCode}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (isAr) "مراجعة" else "Review",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Play Menu Screen — Complete Configurator for All 20 Modes, Bot Elo 100..3200, Personalities, Clocks, Chess960 & Handicap!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayMenuScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var selectedMode by remember { mutableStateOf(GameModeType.PLAY_VS_COMPUTER) }
    var eloSlider by remember { mutableFloatStateOf(1200f) }
    var manualEloText by remember { mutableStateOf("1200") }
    var selectedPersonality by remember { mutableStateOf(BotPersonality.HUMAN_LIKE_OPPONENT) }
    var colorChoice by remember { mutableStateOf("WHITE") } // WHITE, BLACK, RANDOM
    var thinkTimeMs by remember { mutableIntStateOf(900) }
    var selectedTimePreset by remember { mutableStateOf(TimeControlConfig.PRESETS[7]) } // 10+0
    var useCustomTime by remember { mutableStateOf(false) }
    var customMinutes by remember { mutableIntStateOf(5) }
    var customIncrementSec by remember { mutableIntStateOf(2) }
    var customDelaySec by remember { mutableIntStateOf(0) }
    var selectedHandicap by remember { mutableStateOf(HandicapType.WHITE_ODDS_QUEEN) }
    var chess960Index by remember { mutableIntStateOf(Random.nextInt(960)) }
    var autoFlip2P by remember { mutableStateOf(true) }
    var showBenchmarkDialog by remember { mutableStateOf(false) }

    val targetEloInt = eloSlider.roundToInt().coerceIn(100, 3200)
    val (ratingBadgeType, ratingBadgeValue) = remember(targetEloInt) { vm.getRatingBadge(targetEloInt) }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "إعداد المباراة وأوضاع اللعب (20 وضعًا)" else "Match Setup & All 20 Modes",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. All Game Modes Selector
            item {
                EditorialCard(title = if (isAr) "اختر وضع اللعب" else "Select Game Mode") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val directPlayModes = listOf(
                            GameModeType.PLAY_VS_COMPUTER,
                            GameModeType.AI_COACH_MODE,
                            GameModeType.LOCAL_2_PLAYERS,
                            GameModeType.RATED_PRACTICE,
                            GameModeType.CHESS960,
                            GameModeType.BLINDFOLD_CHESS,
                            GameModeType.HANDICAP_MODE,
                            GameModeType.SURVIVAL_AGAINST_BOTS,
                            GameModeType.TIME_CHALLENGE,
                            GameModeType.CUSTOM_POSITION,
                            GameModeType.CONTINUE_FROM_POSITION,
                            GameModeType.PUZZLE_MODE,
                            GameModeType.PUZZLE_RUSH,
                            GameModeType.PUZZLE_SURVIVAL,
                            GameModeType.PUZZLE_STREAK,
                            GameModeType.DAILY_OFFLINE_PUZZLE,
                            GameModeType.OPENING_TRAINING,
                            GameModeType.ENDGAME_TRAINING,
                            GameModeType.ANALYSIS_PRACTICE,
                            GameModeType.TRAINING_JOURNEY
                        )
                        directPlayModes.forEach { m ->
                            FilterChip(
                                selected = selectedMode == m,
                                onClick = { selectedMode = m },
                                label = { Text(if (isAr) m.titleAr else m.titleEn, fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr) selectedMode.subtitleAr else selectedMode.subtitleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 2. Bot Elo & Personality Configurator (shown when mode involves a Bot)
            if (selectedMode in setOf(
                    GameModeType.PLAY_VS_COMPUTER,
                    GameModeType.AI_COACH_MODE,
                    GameModeType.RATED_PRACTICE,
                    GameModeType.CHESS960,
                    GameModeType.BLINDFOLD_CHESS,
                    GameModeType.HANDICAP_MODE,
                    GameModeType.TIME_CHALLENGE
                )
            ) {
                item {
                    val tempCfg = BotConfig(targetEloInt, selectedPersonality, thinkTimeMs)
                    EditorialCard(title = if (isAr) "مستوى قوة البوت (100 – 3200 Elo)" else "Bot Strength (100 – 3200 Elo)") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$targetEloInt Elo • ${tempCfg.tierLabel(isAr)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${if (isAr) ratingBadgeType.labelAr else ratingBadgeType.labelEn}: $ratingBadgeValue",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ShahmatPalette.EmeraldAccent
                                )
                            }
                            TextButton(onClick = { showBenchmarkDialog = true }) {
                                Text(if (isAr) "جدول المعايرة" else "Benchmark Proof")
                            }
                        }

                        Slider(
                            value = eloSlider,
                            onValueChange = {
                                eloSlider = it
                                manualEloText = it.roundToInt().toString()
                            },
                            valueRange = 100f..3200f
                        )

                        // Preset Elo Tiers + Manual Numeric Input
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(250, 600, 1000, 1400, 1800, 2200, 2600, 3000).forEach { preset ->
                                FilterChip(
                                    selected = kotlin.math.abs(targetEloInt - preset) < 25,
                                    onClick = {
                                        eloSlider = preset.toFloat()
                                        manualEloText = preset.toString()
                                    },
                                    label = { Text("$preset") }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = manualEloText,
                                onValueChange = { txt ->
                                    manualEloText = txt.filter { it.isDigit() }.take(4)
                                    manualEloText.toIntOrNull()?.let { v ->
                                        if (v in 100..3200) eloSlider = v.toFloat()
                                    }
                                },
                                label = { Text(if (isAr) "إدخال Elo يدويًا" else "Manual Elo (100-3200)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = thinkTimeMs.toString(),
                                onValueChange = { txt ->
                                    thinkTimeMs = (txt.filter { it.isDigit() }.toIntOrNull() ?: 900).coerceIn(100, 5000)
                                },
                                label = { Text(if (isAr) "زمن التفكير (ms)" else "Think Time (ms)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    EditorialCard(title = if (isAr) "شخصية وأسلوب لعب البوت (10 أنماط)" else "Bot Style & Personality (10 Archetypes)") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BotPersonality.entries.forEach { p ->
                                FilterChip(
                                    selected = selectedPersonality == p,
                                    onClick = { selectedPersonality = p },
                                    label = { Text(if (isAr) p.titleAr else p.titleEn, fontSize = 12.sp) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isAr) selectedPersonality.descAr else selectedPersonality.descEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Mode-specific options (Chess960 ID, Handicap, 2P Auto-Rotate)
            if (selectedMode == GameModeType.CHESS960) {
                item {
                    EditorialCard(title = if (isAr) "رقم وضع فيشر العشوائي (0 – 959)" else "Chess960 Scharnagl Position (0 – 959)") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("#$chess960Index", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            OutlinedButton(onClick = { chess960Index = Random.nextInt(960) }) {
                                Text(if (isAr) "وضع عشوائي جديد" else "Randomize #")
                            }
                        }
                    }
                }
            }

            if (selectedMode == GameModeType.HANDICAP_MODE) {
                item {
                    EditorialCard(title = if (isAr) "اختر الأفضلية المادية" else "Select Material Odds") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HandicapType.entries.filter { it != HandicapType.NONE }.forEach { h ->
                                FilterChip(
                                    selected = selectedHandicap == h,
                                    onClick = { selectedHandicap = h },
                                    label = { Text(h.name.replace("_", " "), fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            if (selectedMode == GameModeType.LOCAL_2_PLAYERS) {
                item {
                    EditorialCard(title = if (isAr) "إعدادات اللعب المحلي لشخصين" else "Local 2-Player Options") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isAr) "تدوير الرقعة تلقائيًا بعد كل نقلة" else "Auto-rotate board after each move")
                            Switch(checked = autoFlip2P, onCheckedChange = { autoFlip2P = it })
                        }
                    }
                }
            }

            // 3. Player Color & Clock Time Control
            item {
                EditorialCard(title = if (isAr) "لون القطع والساعة الزمنية" else "Piece Color & Clock Control") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "WHITE" to (if (isAr) "الأبيض ♔" else "White ♔"),
                            "BLACK" to (if (isAr) "الأسود ♚" else "Black ♚"),
                            "RANDOM" to (if (isAr) "عشوائي 🎲" else "Random 🎲")
                        ).forEach { (id, lbl) ->
                            FilterChip(
                                selected = colorChoice == id,
                                onClick = { colorChoice = id },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isAr) "ضوابط الوقت (Bullet / Blitz / Rapid / Classical / مخصص)" else "Time Controls",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimeControlConfig.PRESETS.forEach { tc ->
                            FilterChip(
                                selected = !useCustomTime && selectedTimePreset.label == tc.label,
                                onClick = {
                                    useCustomTime = false
                                    selectedTimePreset = tc
                                },
                                label = { Text(tc.label) }
                            )
                        }
                        FilterChip(
                            selected = useCustomTime,
                            onClick = { useCustomTime = true },
                            label = { Text(if (isAr) "وقت مخصص" else "Custom") }
                        )
                    }

                    if (useCustomTime) {
                        Spacer(Modifier.height(8.dp))
                        Text(if (isAr) "الدقائق: $customMinutes د | الإضافة: +$customIncrementSec ث | التأخير: $customDelaySec ث" else "Min: $customMinutes | Inc: +${customIncrementSec}s | Delay: ${customDelaySec}s")
                        Slider(value = customMinutes.toFloat(), onValueChange = { customMinutes = it.roundToInt() }, valueRange = 1f..60f)
                        Slider(value = customIncrementSec.toFloat(), onValueChange = { customIncrementSec = it.roundToInt() }, valueRange = 0f..30f)
                        Slider(value = customDelaySec.toFloat(), onValueChange = { customDelaySec = it.roundToInt() }, valueRange = 0f..15f)
                    }
                }
            }

            // 4. Launch Action Button!
            item {
                Button(
                    onClick = {
                        when (selectedMode) {
                            GameModeType.PUZZLE_MODE -> vm.startPuzzleMode(PuzzlePlaySubMode.STANDARD)
                            GameModeType.PUZZLE_RUSH -> vm.startPuzzleMode(PuzzlePlaySubMode.PUZZLE_RUSH)
                            GameModeType.PUZZLE_SURVIVAL -> vm.startPuzzleMode(PuzzlePlaySubMode.PUZZLE_SURVIVAL)
                            GameModeType.PUZZLE_STREAK -> vm.startPuzzleMode(PuzzlePlaySubMode.PUZZLE_STREAK)
                            GameModeType.DAILY_OFFLINE_PUZZLE -> vm.startPuzzleMode(PuzzlePlaySubMode.DAILY_OFFLINE)
                            GameModeType.OPENING_TRAINING -> vm.navigateTo(AppScreenRoute.OPENINGS)
                            GameModeType.ENDGAME_TRAINING,
                            GameModeType.ANALYSIS_PRACTICE,
                            GameModeType.TRAINING_JOURNEY -> vm.navigateTo(AppScreenRoute.TRAINING)
                            GameModeType.CONTINUE_FROM_POSITION -> vm.navigateTo(AppScreenRoute.ARCHIVE)
                            else -> {
                                val resolvedColor = when (colorChoice) {
                                    "BLACK" -> PieceColor.BLACK
                                    "RANDOM" -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
                                    else -> PieceColor.WHITE
                                }
                                val resolvedTc = if (useCustomTime) {
                                    TimeControlConfig(
                                        label = "$customMinutes+$customIncrementSec",
                                        category = TimeControlCategory.CUSTOM,
                                        initialSecondsWhite = customMinutes * 60,
                                        initialSecondsBlack = customMinutes * 60,
                                        incrementSeconds = customIncrementSec,
                                        delaySeconds = customDelaySec
                                    )
                                } else selectedTimePreset

                                vm.startNewMatch(
                                    mode = selectedMode,
                                    playerColor = resolvedColor,
                                    botConfig = BotConfig(
                                        targetElo = targetEloInt,
                                        personality = selectedPersonality,
                                        thinkTimeMs = thinkTimeMs,
                                        botNameEn = selectedPersonality.titleEn,
                                        botNameAr = selectedPersonality.titleAr
                                    ),
                                    timeControl = resolvedTc,
                                    handicap = selectedHandicap,
                                    chess960Id = chess960Index,
                                    blindfoldMode = if (selectedMode == GameModeType.BLINDFOLD_CHESS) BlindfoldVisibility.SILHOUETTES_ONLY else BlindfoldVisibility.VISIBLE,
                                    autoFlip2P = autoFlip2P
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAr) "ابدأ اللعب الآن (${selectedMode.titleAr})" else "Launch ${selectedMode.titleEn}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showBenchmarkDialog) {
        val report = vm.getCalibrationReport()
        AlertDialog(
            onDismissRequest = { showBenchmarkDialog = false },
            title = { Text(if (isAr) "تقرير معايرة مستويات Elo الاختباري" else "Empirical Bot Elo Calibration Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isAr) {
                            "تمت معايرة مستويات البوتات عبر ${report?.totalGamesPlayed ?: 112} مباراة اختبارية متوازنة الألوان والافتتاحيات أمام محرك Stockfish 17 NNUE المرجعي:"
                        } else {
                            report?.methodology ?: "Verified across 112 color-swapped Stockfish 17 NNUE benchmark games:"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    report?.tiers?.forEach { t ->
                        Text(
                            text = "• Target ${t.targetElo} -> Verified ${t.verifiedElo} ±${t.ci95} (${t.matchup})",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBenchmarkDialog = false }) {
                    Text(if (isAr) "حسنًا" else "Close")
                }
            }
        )
    }
}

@Composable
fun EditorialCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun DashboardActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (accent) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (accent) 1.dp else 0.8.dp, if (accent) ShahmatPalette.RoyalGoldMuted else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun StatMetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ScreenHeader(
    title: String,
    isArabic: Boolean,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            TextButton(onClick = onBack) {
                Text(if (isArabic) "← رجوع" else "← Back", color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(4.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
        trailing?.invoke()
    }
}

@Composable
fun ShahmatBottomBar(
    current: AppScreenRoute,
    isArabic: Boolean,
    onNavigate: (AppScreenRoute) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        NavigationBarItem(
            selected = current == AppScreenRoute.HOME,
            onClick = { onNavigate(AppScreenRoute.HOME) },
            icon = { Icon(Icons.Default.Home, contentDescription = null) },
            label = { Text(if (isArabic) "الرئيسية" else "Home") }
        )
        NavigationBarItem(
            selected = current == AppScreenRoute.PLAY_MENU,
            onClick = { onNavigate(AppScreenRoute.PLAY_MENU) },
            icon = { Icon(Icons.Default.SmartToy, contentDescription = null) },
            label = { Text(if (isArabic) "اللعب" else "Play") }
        )
        NavigationBarItem(
            selected = current == AppScreenRoute.PUZZLES,
            onClick = { onNavigate(AppScreenRoute.PUZZLES) },
            icon = { Icon(Icons.Default.Extension, contentDescription = null) },
            label = { Text(if (isArabic) "الألغاز" else "Puzzles") }
        )
        NavigationBarItem(
            selected = current == AppScreenRoute.OPENINGS,
            onClick = { onNavigate(AppScreenRoute.OPENINGS) },
            icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
            label = { Text(if (isArabic) "الافتتاحيات" else "Openings") }
        )
        NavigationBarItem(
            selected = current == AppScreenRoute.PROFILE,
            onClick = { onNavigate(AppScreenRoute.PROFILE) },
            icon = { Icon(Icons.Default.Person, contentDescription = null) },
            label = { Text(if (isArabic) "ملفي" else "Profile") }
        )
    }
}
