package com.shahmat.chess.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahmat.chess.OfflineTournamentEngine
import com.shahmat.chess.ShahmatMainViewModel
import com.shahmat.chess.StandaloneClockState
import com.shahmat.chess.TimeControlConfig
import com.shahmat.chess.TournamentFormat
import com.shahmat.chess.TournamentPairing
import com.shahmat.chess.TournamentParticipant
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.database.LocalPlayerProfileEntity
import com.shahmat.chess.database.OfflineTournamentEntity
import com.shahmat.chess.database.UserSettingsState
import com.shahmat.chess.ui.ShahmatLuxuryCard
import com.shahmat.chess.ui.ShahmatPalette
import com.shahmat.chess.ui.ShahmatPillBadge
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Offline Tournament Mode Screen (Part 13.1 — Round-Robin & Knockout, Standings, Sonneborn-Berger Tie-Break).
 */
@Composable
fun TournamentsScreen(
    vm: ShahmatMainViewModel,
    tournaments: List<OfflineTournamentEntity>,
    profiles: List<LocalPlayerProfileEntity>,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    val json = remember { Json { ignoreUnknownKeys = true } }
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedTournamentId by remember(tournaments) { mutableStateOf(tournaments.firstOrNull()?.id) }

    val activeTournament = tournaments.firstOrNull { it.id == selectedTournamentId } ?: tournaments.firstOrNull()

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "البطولات المحلية (بدون إنترنت)" else "Offline Tournaments",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    Button(
                        onClick = { showCreateDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "بطولة جديدة" else "New")
                    }
                }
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
            if (tournaments.isEmpty()) {
                item {
                    ShahmatLuxuryCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = ShahmatPalette.RoyalGold)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isAr) "أنشئ بطولة محلية بنظام الدوري الكامل (Round-Robin) أو خروج المغلوب (Knockout) بين أصدقائك أو مع بوتات Stockfish!"
                                else "Create an offline Round-Robin or Knockout tournament with local players and calibrated Stockfish bots!",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { showCreateDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isAr) "إنشاء أول بطولة محلية" else "Create First Tournament")
                        }
                    }
                }
            } else {
                // Tournament Selector Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tournaments.forEach { t ->
                            FilterChip(
                                selected = activeTournament?.id == t.id,
                                onClick = { selectedTournamentId = t.id },
                                label = { Text(if (t.isCompleted) "🏆 ${t.name}" else t.name) }
                            )
                        }
                    }
                }

                if (activeTournament != null) {
                    val participants = runCatching {
                        json.decodeFromString<List<TournamentParticipant>>(activeTournament.participantsJson)
                    }.getOrDefault(emptyList())
                    val matches = runCatching {
                        json.decodeFromString<List<TournamentPairing>>(activeTournament.matchesJson)
                    }.getOrDefault(emptyList())
                    val standings = OfflineTournamentEngine.computeStandings(participants, matches)

                    // Champion Banner if finished
                    if (activeTournament.isCompleted && activeTournament.winnerName != null) {
                        item {
                            ShahmatLuxuryCard(highlighted = true) {
                                Text(
                                    text = if (isAr) "🏆 بطل البطولة: ${activeTournament.winnerName}"
                                    else "🏆 Tournament Champion: ${activeTournament.winnerName}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ShahmatPalette.RoyalGold
                                )
                            }
                        }
                    }

                    // Standings Table with Sonneborn-Berger Tie-Break
                    item {
                        EditorialCard(
                            title = if (isAr) "جدول الترتيب وكسر التعادل (Sonneborn-Berger)"
                            else "Standings & Sonneborn-Berger Tie-Break"
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                                Text("#", modifier = Modifier.width(26.dp), fontWeight = FontWeight.Bold)
                                Text(if (isAr) "اللاعب" else "Player", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                Text(if (isAr) "لعب" else "P", modifier = Modifier.width(34.dp), fontWeight = FontWeight.Bold)
                                Text(if (isAr) "نقاط" else "Pts", modifier = Modifier.width(44.dp), fontWeight = FontWeight.Bold)
                                Text("SB", modifier = Modifier.width(44.dp), fontWeight = FontWeight.Bold)
                            }
                            standings.forEachIndexed { idx, row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${idx + 1}", modifier = Modifier.width(26.dp), color = MaterialTheme.colorScheme.primary)
                                    Text(row.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Text("${row.played}", modifier = Modifier.width(34.dp), fontFamily = FontFamily.Monospace)
                                    Text(
                                        String.format("%.1f", row.points),
                                        modifier = Modifier.width(44.dp),
                                        fontWeight = FontWeight.Bold,
                                        color = ShahmatPalette.RoyalGold
                                    )
                                    Text(
                                        String.format("%.2f", row.sonnebornBerger),
                                        modifier = Modifier.width(44.dp),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // Pairings by Round
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAr) "المواجهات والجولات" else "Pairings & Rounds",
                                style = MaterialTheme.typography.titleLarge
                            )
                            IconButton(onClick = { vm.deleteTournament(activeTournament.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Tournament", tint = ShahmatPalette.CrimsonAlert)
                            }
                        }
                    }

                    items(matches, key = { it.matchId }) { m ->
                        ShahmatLuxuryCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isAr) "الجولة ${m.round}: ${m.whiteName} ♔ ضد ${m.blackName} ♚"
                                        else "Round ${m.round}: ${m.whiteName} ♔ vs ${m.blackName} ♚",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (m.resultCode != null) {
                                        Text(
                                            text = if (isAr) "النتيجة المسجلة: ${m.resultCode}" else "Official Result: ${m.resultCode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ShahmatPalette.EmeraldAccent
                                        )
                                    }
                                }
                                if (!m.isPlayed) {
                                    Button(onClick = { vm.launchTournamentMatch(activeTournament, m) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAr) "العب" else "Play")
                                    }
                                } else {
                                    ShahmatPillBadge(text = m.resultCode ?: "*", accentColor = ShahmatPalette.EmeraldAccent)
                                }
                            }
                            if (!m.isPlayed) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { vm.recordTournamentResultManually(activeTournament.id, m.matchId, "1-0") },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("1-0") }
                                    OutlinedButton(
                                        onClick = { vm.recordTournamentResultManually(activeTournament.id, m.matchId, "1/2-1/2") },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("½-½") }
                                    OutlinedButton(
                                        onClick = { vm.recordTournamentResultManually(activeTournament.id, m.matchId, "0-1") },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("0-1") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var tName by remember { mutableStateOf(if (isAr) "بطولة شهمات الملكية" else "SHAHMAT Masters Cup") }
        var format by remember { mutableStateOf(TournamentFormat.ROUND_ROBIN) }
        var playerCount by remember { mutableIntStateOf(4) }
        var timePreset by remember { mutableStateOf(TimeControlConfig.PRESETS[8]) } // 10+0
        var includeBots by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (isAr) "إنشاء بطولة محلية جديدة" else "Create Offline Tournament") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tName,
                        onValueChange = { tName = it },
                        label = { Text(if (isAr) "اسم البطولة" else "Tournament Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TournamentFormat.entries.forEach { f ->
                            FilterChip(
                                selected = format == f,
                                onClick = {
                                    format = f
                                    if (f == TournamentFormat.KNOCKOUT && playerCount !in listOf(4, 8)) playerCount = 4
                                },
                                label = { Text(if (isAr) f.titleAr else f.titleEn, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val counts = if (format == TournamentFormat.KNOCKOUT) listOf(4, 8) else listOf(3, 4, 6)
                        counts.forEach { c ->
                            FilterChip(
                                selected = playerCount == c,
                                onClick = { playerCount = c },
                                label = { Text(if (isAr) "$c مشاركين" else "$c Players") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(TimeControlConfig.PRESETS[5], TimeControlConfig.PRESETS[8], TimeControlConfig.CLASSICAL_PRESETS[0]).forEach { tc ->
                            FilterChip(
                                selected = timePreset.label == tc.label,
                                onClick = { timePreset = tc },
                                label = { Text(tc.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = includeBots,
                            onClick = { includeBots = !includeBots },
                            label = { Text(if (isAr) "إكمال المقاعد ببوتات معايرة" else "Fill extra seats with Bots") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val built = (0 until playerCount).map { idx ->
                        val prof = profiles.getOrNull(idx)
                        if (prof != null && (!includeBots || idx == 0)) {
                            TournamentParticipant(seed = idx + 1, name = prof.name, isBot = false, localProfileId = prof.id)
                        } else if (includeBots && idx > 0) {
                            val elo = 1000 + idx * 250
                            TournamentParticipant(seed = idx + 1, name = "Bot $elo", isBot = true, botElo = elo)
                        } else {
                            TournamentParticipant(seed = idx + 1, name = if (isAr) "لاعب ${idx + 1}" else "Player ${idx + 1}")
                        }
                    }
                    vm.createOfflineTournament(tName, format, timePreset, built)
                    showCreateDialog = false
                }) {
                    Text(if (isAr) "إنشاء" else "Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

/**
 * Standalone Over-the-Board Chess Clock Screen (Part 13.3 — Increment, Delay, Rotated Top Timer, Low-Time Alert).
 */
@Composable
fun StandaloneClockScreen(
    vm: ShahmatMainViewModel,
    clockState: StandaloneClockState,
    settings: UserSettingsState
) {
    val isAr = settings.languageCode == "ar"
    var showConfigModal by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = if (isAr) "ساعة الشطرنج المستقلة (${clockState.config.label})"
                else "Standalone Chess Clock (${clockState.config.label})",
                isArabic = isAr,
                onBack = { vm.navigateBack() },
                trailing = {
                    IconButton(onClick = { showConfigModal = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Configure Clock", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Player Clock Panel (Rotated 180° so the player across the physical board reads it upright!)
            ClockTouchPad(
                side = PieceColor.BLACK,
                label = if (isAr) "الأسود ♚" else "BLACK ♚",
                remainingMs = clockState.blackRemainingMs,
                moves = clockState.blackMoves,
                isActive = clockState.activeSide == PieceColor.BLACK && clockState.isRunning,
                isFlagged = clockState.flaggedSide == PieceColor.BLACK,
                rotated180 = true,
                onTap = { vm.tapStandaloneClockPanel(PieceColor.BLACK) },
                modifier = Modifier.weight(1f)
            )

            // Center Control Bar (Pause/Resume, Delay Readout, Reset, Time Settings)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, ShahmatPalette.RoyalGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { vm.toggleStandaloneClockPause() },
                        enabled = clockState.activeSide != null && clockState.flaggedSide == null
                    ) {
                        Icon(
                            if (clockState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Pause/Resume",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = clockState.config.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (clockState.delayRemainingMs > 0L) {
                            Text(
                                text = String.format("Delay %.1fs", clockState.delayRemainingMs / 1000.0),
                                style = MaterialTheme.typography.labelSmall,
                                color = ShahmatPalette.EmeraldAccent
                            )
                        } else if (clockState.activeSide == null) {
                            Text(
                                text = if (isAr) "اضغط على أي جانب لبدء ساعة الخصم" else "Tap either pad to start opponent's clock",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = { vm.resetStandaloneClock() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Clock")
                    }
                }
            }

            // Bottom Player Clock Panel (White)
            ClockTouchPad(
                side = PieceColor.WHITE,
                label = if (isAr) "الأبيض ♔" else "WHITE ♔",
                remainingMs = clockState.whiteRemainingMs,
                moves = clockState.whiteMoves,
                isActive = clockState.activeSide == PieceColor.WHITE && clockState.isRunning,
                isFlagged = clockState.flaggedSide == PieceColor.WHITE,
                rotated180 = false,
                onTap = { vm.tapStandaloneClockPanel(PieceColor.WHITE) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showConfigModal) {
        var mins by remember { mutableIntStateOf((clockState.config.initialSecondsWhite / 60).coerceAtLeast(1)) }
        var inc by remember { mutableIntStateOf(clockState.config.incrementSeconds) }
        var dly by remember { mutableIntStateOf(clockState.config.delaySeconds) }

        AlertDialog(
            onDismissRequest = { showConfigModal = false },
            title = { Text(if (isAr) "ضبط ساعة الشطرنج" else "Configure Chess Clock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimeControlConfig.PRESETS.filter { it.isTimed }.forEach { preset ->
                            FilterChip(
                                selected = mins * 60 == preset.initialSecondsWhite && inc == preset.incrementSeconds,
                                onClick = {
                                    vm.configureStandaloneClock(preset)
                                    showConfigModal = false
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Text(if (isAr) "الدقائق: $mins | الزيادة: +$inc ث | التأخير: $dly ث" else "Min: $mins | Inc: +${inc}s | Delay: ${dly}s")
                    Slider(value = mins.toFloat(), onValueChange = { mins = it.roundToInt() }, valueRange = 1f..120f)
                    Slider(value = inc.toFloat(), onValueChange = { inc = it.roundToInt() }, valueRange = 0f..60f)
                    Slider(value = dly.toFloat(), onValueChange = { dly = it.roundToInt() }, valueRange = 0f..30f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.configureStandaloneClock(TimeControlConfig.buildCustom(mins, mins, inc, dly))
                    showConfigModal = false
                }) {
                    Text(if (isAr) "تطبيق" else "Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfigModal = false }) { Text(if (isAr) "إغلاق" else "Close") }
            }
        )
    }
}

@Composable
private fun ClockTouchPad(
    side: PieceColor,
    label: String,
    remainingMs: Long,
    moves: Int,
    isActive: Boolean,
    isFlagged: Boolean,
    rotated180: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowTime = remainingMs in 1L..15_000L
    val bgColor = when {
        isFlagged -> ShahmatPalette.CrimsonAlert.copy(alpha = 0.28f)
        isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isFlagged -> ShahmatPalette.CrimsonAlert
        isActive -> ShahmatPalette.RoyalGold
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    val totalTenths = (remainingMs / 100L).coerceAtLeast(0L)
    val totalSec = totalTenths / 10L
    val tenths = totalTenths % 10L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    val timeText = when {
        hours > 0L -> String.format("%d:%02d:%02d", hours, mins, secs)
        totalSec < 20L -> String.format("%02d:%02d.%d", mins, secs, tenths)
        else -> String.format("%02d:%02d", mins, secs)
    }

    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onTap),
        shape = shape,
        color = bgColor,
        border = BorderStroke(if (isActive || isFlagged) 2.2.dp else 1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { if (rotated180) it.rotate(180f) else it }
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$label  •  Moves: $moves",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = timeText,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 52.sp,
                    color = when {
                        isFlagged || lowTime -> ShahmatPalette.CrimsonAlert
                        isActive -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
