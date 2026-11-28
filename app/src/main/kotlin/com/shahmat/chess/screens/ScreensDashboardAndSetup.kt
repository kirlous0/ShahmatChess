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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.shahmat.chess.ui.ShahmatLuxuryCard
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.ShahmatPillBadge
import com.shahmat.chess.ui.ShahmatSectionHeader
import com.shahmat.chess.ui.ShahmatStatTile
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun SplashScreen(isArabic: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF182030), MaterialTheme.colorScheme.background)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.8.dp, ShahmatPalette.RoyalGold),
                shadowElevation = 14.dp,
                modifier = Modifier.size(104.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("♞", fontSize = 54.sp, color = ShahmatPalette.RoyalGold)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = if (isArabic) "شهمات • SHAHMAT" else "SHAHMAT",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isArabic) "منصة الشطرنج الملكية المتكاملة • بدون إنترنت 100%"
                else "Autonomous Grandmaster Chess Suite • 100% Offline",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            ShahmatPillBadge(
                text = "Stockfish 17 NNUE • 1,500 Puzzles • 3,865 ECO",
                accentColor = ShahmatPalette.EmeraldAccent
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
                .statusBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ShahmatPillBadge(
                    text = if (isAr) "بدون إنترنت • خصوصية مطلقة" else "100% Offline • Private by Design"
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isAr) "مرحبًا بك في شهمات" else "Welcome to SHAHMAT",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr) {
                        "تجربة شطرنج عالمية متكاملة تعمل بالكامل على جهازك دون اتصال بالإنترنت، مدعومة بمحرك Stockfish 17 NNUE ومدرب ذكي وبطولات محلية."
                    } else {
                        "An international-grade chess suite running 100% offline on your device with Stockfish 17 NNUE, Classic FIDE Chess, AI Coaching, and Local Tournaments."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                EditorialCard(title = if (isAr) "1. لغة الواجهة والشروحات" else "1. Interface & Coaching Language") {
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
                EditorialCard(title = if (isAr) "2. ملفك الشخصي المحلي" else "2. Local Player Profile") {
                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { playerName = it },
                        label = { Text(if (isAr) "اسم اللاعب" else "Player Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isAr) "المستوى التقديري الابتدائي (محلي): $selectedSkillElo"
                        else "Initial Local Strength Estimate: $selectedSkillElo",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(6.dp))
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
                EditorialCard(title = if (isAr) "3. ضمان العمل دون إنترنت" else "3. Strict Offline Guarantee") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = ShahmatPalette.EmeraldAccent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isAr) {
                                "لا يطلب التطبيق صلاحية الإنترنت نهائيًا. جميع المباريات والملفات الشخصية والألغاز والافتتاحيات محفوظة محليًا على جهازك فقط."
                            } else {
                                "Zero INTERNET permission in manifest. All matches, profiles, puzzles, and openings remain strictly on your device."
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
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = if (isAr) "الدخول إلى شهمات" else "Enter SHAHMAT Studio",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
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
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isAr) "شهمات" else "SHAHMAT",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ShahmatPillBadge(
                                text = if (isAr) "دون إنترنت" else "OFFLINE",
                                accentColor = ShahmatPalette.EmeraldAccent
                            )
                        }
                        Text(
                            text = if (isAr) "${settings.playerName} • تقييم محلي ~${settings.playerRatedElo}"
                            else "${settings.playerName} • Local Est. ~${settings.playerRatedElo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.navigateTo(AppScreenRoute.STANDALONE_CLOCK) }) {
                            Icon(
                                Icons.Default.Timer,
                                contentDescription = if (isAr) "ساعة الشطرنج" else "Chess Clock",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { vm.navigateTo(AppScreenRoute.THEMES) }) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = if (isAr) "تخصيص الرقعة" else "Themes",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { vm.navigateTo(AppScreenRoute.SETTINGS) }) {
                            Icon(Icons.Default.Settings, contentDescription = if (isAr) "الإعدادات" else "Settings")
                        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Continue Active Game Checkpoint Banner
            if (checkpoint != null) {
                item {
                    ShahmatLuxuryCard(
                        highlighted = true,
                        onClick = { vm.resumeFromCheckpoint() }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "استئناف المباراة الجارية" else "Resume Active Match",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val plyCount = checkpoint.uciMovesCsv.split(",").count { it.isNotBlank() }
                                Text(
                                    text = if (isAr) "${checkpoint.timeControlLabel} • عدد أنصاف النقلات: $plyCount"
                                    else "${checkpoint.timeControlLabel} • $plyCount plies saved",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Hero Featured Mode: Dedicated Classic Chess & Match Setup
            item {
                ShahmatLuxuryCard(
                    highlighted = true,
                    onClick = { vm.navigateTo(AppScreenRoute.PLAY_MENU) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ShahmatPillBadge(
                                text = if (isAr) "الوضع الرسمي • FIDE Rules" else "Featured • Official FIDE Rules"
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isAr) "الشطرنج الكلاسيكي وإعداد المباريات" else "Classic Chess & Match Setup",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isAr) "العب شطرنج كلاسيكي (30+0، 60+0، 90+30) أو سريع ضد Stockfish أو لاعبين محليين"
                                else "Play Classical (30+0, 60+0, 90+30), Rapid, Blitz, or Unlimited vs Stockfish or Local 2P",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Icon(
                            Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = ShahmatPalette.RoyalGold,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }

            // 3. Primary Quick-Launch Grid
            item {
                ShahmatSectionHeader(
                    title = if (isAr) "أوضاع اللعب السريع" else "Quick Play & Coaching"
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "ضد الكمبيوتر" else "Vs Computer",
                        subtitle = if (isAr) "100–3200 بشخصيات متنوعة" else "100–3200 Calibrated Bots",
                        icon = Icons.Default.SmartToy,
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.PLAY_MENU) }
                    )
                    DashboardActionTile(
                        title = if (isAr) "لاعبان وجهاً لوجه" else "Local 2 Players",
                        subtitle = if (isAr) "تدوير 180° سلس وساعتان" else "Smooth 180° Auto-Flip",
                        icon = Icons.Default.People,
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.LOCAL_2_PLAYERS,
                                timeControl = TimeControlConfig.PRESETS[8], // 10+0 Rapid
                                autoFlip2P = true
                            )
                        }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "المدرب الذكي" else "AI Coach Mode",
                        subtitle = if (isAr) "شرح تكتيكي بعد كل نقلة" else "Live Move Explanations",
                        icon = Icons.Default.Psychology,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            vm.startNewMatch(
                                mode = GameModeType.AI_COACH_MODE,
                                botConfig = BotConfig(targetElo = settings.playerRatedElo, personality = BotPersonality.HUMAN_LIKE_OPPONENT)
                            )
                        }
                    )
                    DashboardActionTile(
                        title = if (isAr) "الألغاز (1500)" else "Puzzles (1,500)",
                        subtitle = if (isAr) "مصنفة وسباق ولغز اليوم" else "Rated, Rush & Daily",
                        icon = Icons.Default.Extension,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.startPuzzleMode(PuzzlePlaySubMode.STANDARD) }
                    )
                }
            }

            // 4. Tournaments, Clock, Analysis & Study Tools
            item {
                ShahmatSectionHeader(
                    title = if (isAr) "البطولات، التحليل والأكاديمية" else "Tournaments, Analysis & Study"
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "البطولات المحلية" else "Tournaments",
                        subtitle = if (isAr) "دوري كامل وخروج مغلوب" else "Round-Robin & Knockout",
                        icon = Icons.Default.EmojiEvents,
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.TOURNAMENTS) }
                    )
                    DashboardActionTile(
                        title = if (isAr) "ساعة الشطرنج" else "Chess Clock",
                        subtitle = if (isAr) "ساعة مستقلة للرقعة الحقيقية" else "Standalone OTB Timer",
                        icon = Icons.Default.Timer,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.STANDALONE_CLOCK) }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "لوحة التحليل" else "Analysis Board",
                        subtitle = if (isAr) "خطوط MultiPV وتفرعات" else "MultiPV & Variations",
                        icon = Icons.Default.Analytics,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.openAnalysisBoard() }
                    )
                    DashboardActionTile(
                        title = if (isAr) "الافتتاحيات (3865)" else "Openings (3,865)",
                        subtitle = if (isAr) "موسوعة ECO والفخاخ" else "ECO Lines & Traps",
                        icon = Icons.Default.MenuBook,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.OPENINGS) }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionTile(
                        title = if (isAr) "أكاديمية التدريب" else "Training Hub",
                        subtitle = if (isAr) "مسار شخصي ونهايات" else "Curriculum & Endgames",
                        icon = Icons.Default.School,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.TRAINING) }
                    )
                    DashboardActionTile(
                        title = if (isAr) "أرشيف المباريات" else "Game Archive",
                        subtitle = if (isAr) "بحث واستيراد واستعادة" else "Search, PGN & Restore",
                        icon = Icons.Default.History,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.navigateTo(AppScreenRoute.ARCHIVE) }
                    )
                }
            }

            // 5. Tabular Local Progress Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShahmatStatTile(
                        label = if (isAr) "تقييم اللعب" else "Local Play",
                        value = "${settings.playerRatedElo}",
                        modifier = Modifier.weight(1f)
                    )
                    ShahmatStatTile(
                        label = if (isAr) "تقييم الألغاز" else "Puzzle Est.",
                        value = "${settings.puzzleRating}",
                        accent = ShahmatPalette.EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    ShahmatStatTile(
                        label = if (isAr) "أطول سلسلة" else "Best Streak",
                        value = "${settings.bestPuzzleStreak}",
                        modifier = Modifier.weight(1f)
                    )
                    ShahmatStatTile(
                        label = if (isAr) "الخبرة XP" else "Total XP",
                        value = "${settings.totalXp}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 6. Recent Games List
            item {
                ShahmatSectionHeader(
                    title = if (isAr) "أحدث المباريات المحفوظة" else "Recent Saved Matches",
                    trailing = if (recentGames.isNotEmpty()) {
                        {
                            TextButton(onClick = { vm.navigateTo(AppScreenRoute.ARCHIVE) }) {
                                Text(if (isAr) "عرض الأرشيف" else "View All")
                            }
                        }
                    } else null
                )
            }

            if (recentGames.isEmpty()) {
                item {
                    ShahmatLuxuryCard {
                        Text(
                            text = if (isAr) "لا توجد مباريات محفوظة بعد — ابدأ مباراة كلاسيكية أو العب ضد البوت لحفظها ومراجعتها تلقائيًا."
                            else "No archived matches yet — play a Classic, Bot, or Local 2-Player game to review your accuracy and critical moments.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(recentGames.take(4), key = { it.id }) { g ->
                    ShahmatLuxuryCard(
                        onClick = { vm.launchArchiveGameReview(g) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${g.whiteName} vs ${g.blackName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${g.openingEco} • ${if (isAr) g.openingNameAr else g.openingNameEn} • ${g.timeControlLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            ShahmatPillBadge(text = g.resultCode)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Match Setup & Mode Selection Screen (All 21 Modes + Dedicated Classic Chess + 2P Profiles + Classical Clocks).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayMenuScreen(
    vm: ShahmatMainViewModel,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val profiles by vm.localProfiles.collectAsState()

    var selectedMode by remember { mutableStateOf(GameModeType.CLASSIC_CHESS) }
    var classicOpponentIs2P by remember { mutableStateOf(false) }
    var eloSlider by remember { mutableFloatStateOf(settings.playerRatedElo.toFloat()) }
    var manualEloText by remember { mutableStateOf(settings.playerRatedElo.toString()) }
    var selectedPersonality by remember { mutableStateOf(BotPersonality.HUMAN_LIKE_OPPONENT) }
    var colorChoice by remember { mutableStateOf("WHITE") }
    var thinkTimeMs by remember { mutableIntStateOf(900) }

    var selectedTimePreset by remember { mutableStateOf(TimeControlConfig.CLASSICAL_PRESETS.first()) } // 30+0 default for Classic!
    var useCustomTime by remember { mutableStateOf(false) }
    var customMinutes by remember { mutableIntStateOf(30) }
    var customIncrementSec by remember { mutableIntStateOf(10) }
    var customDelaySec by remember { mutableIntStateOf(0) }

    var selectedHandicap by remember { mutableStateOf(HandicapType.WHITE_ODDS_QUEEN) }
    var chess960Index by remember { mutableIntStateOf(Random.nextInt(960)) }
    var autoFlip2P by remember { mutableStateOf(true) }
    var passAndPlayHandoff by remember { mutableStateOf(settings.passAndPlayHandoff) }
    var selectedWhiteProfileId by remember(profiles) { mutableStateOf(profiles.firstOrNull()?.id) }
    var selectedBlackProfileId by remember(profiles) { mutableStateOf(profiles.getOrNull(1)?.id ?: profiles.firstOrNull()?.id) }
    var customWhite2PName by remember { mutableStateOf("") }
    var customBlack2PName by remember { mutableStateOf("") }
    var showBenchmarkDialog by remember { mutableStateOf(false) }

    val isEffectiveTwoPlayer = selectedMode == GameModeType.LOCAL_2_PLAYERS ||
        (selectedMode == GameModeType.CLASSIC_CHESS && classicOpponentIs2P)

    val targetEloInt = eloSlider.roundToInt().coerceIn(100, 3200)
    val (ratingBadgeType, calibratedTier) = remember(targetEloInt) { vm.getRatingBadge(targetEloInt) }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "إعداد المباراة واختيار الوضع" else "Match Setup & Modes",
                isArabic = isAr,
                onBack = { vm.navigateBack() }
            )
        },
        bottomBar = {
            ShahmatBottomBar(current = AppScreenRoute.PLAY_MENU, isArabic = isAr, onNavigate = { vm.navigateTo(it) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Mode Selection Chips (Classic Chess First!)
            item {
                EditorialCard(title = if (isAr) "اختر وضع الشطرنج" else "Select Chess Mode") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameModeType.entries.forEach { m ->
                            FilterChip(
                                selected = selectedMode == m,
                                onClick = {
                                    selectedMode = m
                                    if (m == GameModeType.CLASSIC_CHESS) {
                                        selectedTimePreset = TimeControlConfig.CLASSICAL_PRESETS.first()
                                    } else if (m == GameModeType.PLAY_VS_COMPUTER || m == GameModeType.LOCAL_2_PLAYERS) {
                                        selectedTimePreset = TimeControlConfig.PRESETS[8] // 10+0
                                    }
                                },
                                label = { Text(if (isAr) m.titleAr else m.titleEn, fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isAr) selectedMode.subtitleAr else selectedMode.subtitleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Classic Chess Opponent Selector: vs Stockfish Bot OR Local 2-Player Over-the-Board!
                    if (selectedMode == GameModeType.CLASSIC_CHESS) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !classicOpponentIs2P,
                                onClick = { classicOpponentIs2P = false },
                                label = { Text(if (isAr) "ضد محرك Stockfish" else "Vs Stockfish Bot") }
                            )
                            FilterChip(
                                selected = classicOpponentIs2P,
                                onClick = { classicOpponentIs2P = true },
                                label = { Text(if (isAr) "لاعبان محليان (وجهاً لوجه)" else "Local 2-Player OTB") }
                            )
                        }
                    }
                }
            }

            // 2. Over-the-Board Local 2-Player Profiles & Rotation Setup
            if (isEffectiveTwoPlayer) {
                item {
                    EditorialCard(title = if (isAr) "إعدادات اللاعبين المحليين وتدوير الرقعة" else "Over-the-Board 2-Player Setup") {
                        if (profiles.isNotEmpty()) {
                            Text(
                                text = if (isAr) "ملف اللاعب الأبيض ♔:" else "White Player Profile ♔:",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                profiles.forEach { prof ->
                                    FilterChip(
                                        selected = selectedWhiteProfileId == prof.id,
                                        onClick = {
                                            selectedWhiteProfileId = prof.id
                                            customWhite2PName = prof.name
                                        },
                                        label = { Text("${prof.avatarSymbol} ${prof.name}") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isAr) "ملف اللاعب الأسود ♚:" else "Black Player Profile ♚:",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                profiles.forEach { prof ->
                                    FilterChip(
                                        selected = selectedBlackProfileId == prof.id,
                                        onClick = {
                                            selectedBlackProfileId = prof.id
                                            customBlack2PName = prof.name
                                        },
                                        label = { Text("${prof.avatarSymbol} ${prof.name}") }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customWhite2PName,
                                onValueChange = { customWhite2PName = it },
                                label = { Text(if (isAr) "اسم الأبيض (اختياري)" else "White Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customBlack2PName,
                                onValueChange = { customBlack2PName = it },
                                label = { Text(if (isAr) "اسم الأسود (اختياري)" else "Black Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isAr) "تدوير الرقعة 180° بسلاسة بعد كل نقلة" else "Smooth 180° Auto-Rotate After Move", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isAr) "تبقى جميع القطع معتدلة دائمًا وتنتقل الساعة تلقائيًا"
                                    else "Pieces stay upright throughout rotation & clocks swap sides",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = autoFlip2P, onCheckedChange = { autoFlip2P = it })
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isAr) "شاشة تسليم الهاتف الآمنة للساعة" else "Clock-Safe Pass-and-Play Handoff", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isAr) "إيقاف مؤقت للساعة ريثما يستلم اللاعب الآخر الهاتف"
                                    else "Pauses active clock briefly between turns during handoff",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = passAndPlayHandoff, onCheckedChange = { passAndPlayHandoff = it })
                        }
                    }
                }
            }

            // 3. Bot Strength & Personality Configurator (when playing vs Bot)
            if (!isEffectiveTwoPlayer && selectedMode in setOf(
                    GameModeType.CLASSIC_CHESS,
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
                    EditorialCard(title = if (isAr) "قوة المحرك المحلي (100 – 3200)" else "Bot Strength (100 – 3200)") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$targetEloInt • ${tempCfg.tierLabel(isAr)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val tierInfo = calibratedTier?.let { " (~${it.verifiedElo} ±${it.ci95})" }.orEmpty()
                                Text(
                                    text = "${if (isAr) ratingBadgeType.labelAr else ratingBadgeType.labelEn}$tierInfo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ShahmatPalette.EmeraldAccent
                                )
                            }
                            TextButton(onClick = { showBenchmarkDialog = true }) {
                                Text(if (isAr) "تفاصيل المعايرة" else "Calibration Info")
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = manualEloText,
                                onValueChange = { txt ->
                                    manualEloText = txt.filter { it.isDigit() }.take(4)
                                    manualEloText.toIntOrNull()?.let { v ->
                                        if (v in 100..3200) eloSlider = v.toFloat()
                                    }
                                },
                                label = { Text(if (isAr) "القوة يدويًا" else "Target Strength") },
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
                    EditorialCard(title = if (isAr) "أسلوب وشخصية البوت (10 أنماط)" else "Bot Personality (10 Archetypes)") {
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
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (selectedMode == GameModeType.CHESS960) {
                item {
                    EditorialCard(title = if (isAr) "رقم وضع فيشر العشوائي (0 – 959)" else "Chess960 Starting Position (0 – 959)") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("#$chess960Index", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            OutlinedButton(onClick = { chess960Index = Random.nextInt(960) }) {
                                Text(if (isAr) "اختيار عشوائي" else "Randomize #")
                            }
                        }
                    }
                }
            }

            if (selectedMode == GameModeType.HANDICAP_MODE) {
                item {
                    EditorialCard(title = if (isAr) "الأفضلية المادية (Odds)" else "Material Odds") {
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

            // 4. Piece Color & Time Controls (Highlighting Classical Presets in Classic Chess!)
            item {
                EditorialCard(title = if (isAr) "اللون وضوابط الوقت" else "Side & Time Controls") {
                    if (!isEffectiveTwoPlayer) {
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
                        Spacer(Modifier.height(10.dp))
                    }

                    val displayedPresets = if (selectedMode == GameModeType.CLASSIC_CHESS) {
                        TimeControlConfig.CLASSICAL_PRESETS + TimeControlConfig.PRESETS.filter { it.category != TimeControlCategory.CLASSICAL && it.category != TimeControlCategory.UNLIMITED }
                    } else {
                        TimeControlConfig.PRESETS
                    }

                    Text(
                        text = if (selectedMode == GameModeType.CLASSIC_CHESS) {
                            if (isAr) "الأزمنة الكلاسيكية المعتمدة (30+0، 60+0، 90+30، 120+0) وبقية الأزمنة:"
                            else "Classical Presets (30+0, 60+0, 90+30, 120+0) & All Clocks:"
                        } else {
                            if (isAr) "اختر نظام الساعة (Bullet / Blitz / Rapid / Classical / مخصص):"
                            else "Time Control Presets:"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        displayedPresets.forEach { tc ->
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
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (isAr) "الدقائق: $customMinutes د | الزيادة: +$customIncrementSec ث | التأخير: $customDelaySec ث"
                            else "Minutes: $customMinutes m | Increment: +${customIncrementSec}s | Delay: ${customDelaySec}s",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(value = customMinutes.toFloat(), onValueChange = { customMinutes = it.roundToInt() }, valueRange = 1f..180f)
                        Slider(value = customIncrementSec.toFloat(), onValueChange = { customIncrementSec = it.roundToInt() }, valueRange = 0f..60f)
                        Slider(value = customDelaySec.toFloat(), onValueChange = { customDelaySec = it.roundToInt() }, valueRange = 0f..30f)
                    }
                }
            }

            // 5. Launch Match Button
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
                                    TimeControlConfig.buildCustom(
                                        minutesWhite = customMinutes,
                                        minutesBlack = customMinutes,
                                        incrementSeconds = customIncrementSec,
                                        delaySeconds = customDelaySec,
                                        isClassicalCustom = (selectedMode == GameModeType.CLASSIC_CHESS)
                                    )
                                } else selectedTimePreset

                                val wProf = profiles.firstOrNull { it.id == selectedWhiteProfileId }
                                val bProf = profiles.firstOrNull { it.id == selectedBlackProfileId }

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
                                    autoFlip2P = autoFlip2P,
                                    passAndPlayHandoff = passAndPlayHandoff,
                                    isTwoPlayerSubMode = classicOpponentIs2P && selectedMode == GameModeType.CLASSIC_CHESS,
                                    whitePlayerName = if (isEffectiveTwoPlayer) customWhite2PName.ifBlank { wProf?.name.orEmpty() } else "",
                                    blackPlayerName = if (isEffectiveTwoPlayer) customBlack2PName.ifBlank { bProf?.name.orEmpty() } else "",
                                    whiteProfileId = if (isEffectiveTwoPlayer) selectedWhiteProfileId else settings.activeProfileId,
                                    blackProfileId = if (isEffectiveTwoPlayer) selectedBlackProfileId else null
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAr) "ابدأ الآن • ${selectedMode.titleAr}" else "Start ${selectedMode.titleEn}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }

    if (showBenchmarkDialog) {
        val report = vm.getCalibrationReport()
        AlertDialog(
            onDismissRequest = { showBenchmarkDialog = false },
            title = { Text(if (isAr) "منهجية معايرة قوة البوتات المحلية" else "Local Bot Strength Calibration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isAr) {
                            "هذه المستويات معايرة محليًا عبر ${report?.totalGamesPlayed ?: 112} مباراة اختبارية ذاتية أمام Stockfish 17 NNUE (وهي تقديرات محلية إرشادية وليست تصنيفات FIDE رسمية):"
                        } else {
                            "Strength tiers are calibrated via ${report?.totalGamesPlayed ?: 112} local self-play games against Stockfish 17 NNUE (local estimates, not official FIDE ratings):"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    report?.tiers?.forEach { t ->
                        Text(
                            text = "• Level ${t.targetElo} -> Local Bench ${t.verifiedElo} ±${t.ci95} (${t.matchup})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBenchmarkDialog = false }) {
                    Text(if (isAr) "إغلاق" else "Close")
                }
            }
        )
    }
}

// ============================================================================
// Shared Screen Building Blocks
// ============================================================================

@Composable
fun EditorialCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    ShahmatLuxuryCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(10.dp))
        content()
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
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (accent) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (accent) 1.2.dp else 0.8.dp,
            color = if (accent) ShahmatPalette.RoyalGold.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatMetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ScreenHeader(
    title: String,
    isArabic: Boolean,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isArabic) "رجوع" else "Back",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            trailing?.invoke()
        }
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
