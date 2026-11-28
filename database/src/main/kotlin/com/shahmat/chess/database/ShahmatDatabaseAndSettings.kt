package com.shahmat.chess.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// ============================================================================
// 1. Room Entities & DAOs (100% Local Offline SQLite Persistence, Version 2)
// ============================================================================

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAtEpochMs: Long,
    val gameMode: String,
    val whiteName: String,
    val blackName: String,
    val playerColor: String, // "WHITE", "BLACK", or "BOTH"
    val botElo: Int?,
    val botPersonality: String?,
    val initialFen: String,
    val finalFen: String,
    val isChess960: Boolean,
    val uciMovesCsv: String,
    val sanMovesCsv: String,
    val pgnText: String,
    val resultCode: String, // "1-0", "0-1", "1/2-1/2", "*"
    val terminationName: String,
    val openingEco: String,
    val openingNameEn: String,
    val openingNameAr: String,
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val classifiedMovesJson: String,
    val timeControlLabel: String,
    @ColumnInfo(defaultValue = "") val moveTimesMsCsv: String = "",
    @ColumnInfo(defaultValue = "0") val isDeletedTrash: Boolean = false,
    val whiteProfileId: Long? = null,
    val blackProfileId: Long? = null
)

@Entity(tableName = "active_game_checkpoint")
data class ActiveGameCheckpointEntity(
    @PrimaryKey val slotId: Int = 1,
    val updatedAtEpochMs: Long,
    val gameMode: String,
    val initialFen: String,
    val currentFen: String,
    val isChess960: Boolean,
    val playerColor: String,
    val botElo: Int,
    val botPersonality: String,
    val botThinkTimeMs: Int,
    val uciMovesCsv: String,
    val moveTimesMsCsv: String,
    val classifiedMovesJson: String,
    val whiteRemainingMs: Long,
    val blackRemainingMs: Long,
    val incrementMs: Long,
    val delayMs: Long,
    val useClock: Boolean,
    val survivalStage: Int = 1,
    @ColumnInfo(defaultValue = "0") val autoFlipTwoPlayer: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isBoardFlipped: Boolean = false,
    @ColumnInfo(defaultValue = "0") val passAndPlayHandoff: Boolean = false,
    @ColumnInfo(defaultValue = "") val whitePlayerName: String = "",
    @ColumnInfo(defaultValue = "") val blackPlayerName: String = "",
    val whiteProfileId: Long? = null,
    val blackProfileId: Long? = null,
    @ColumnInfo(defaultValue = "∞") val timeControlLabel: String = "∞",
    @ColumnInfo(defaultValue = "UNLIMITED") val timeControlCategory: String = "UNLIMITED",
    @ColumnInfo(defaultValue = "0") val initialSecondsWhite: Int = 0,
    @ColumnInfo(defaultValue = "0") val initialSecondsBlack: Int = 0,
    @ColumnInfo(defaultValue = "0") val isTwoPlayerSubMode: Boolean = false
)

@Entity(tableName = "coach_mistake_memory")
data class CoachMistakeMemoryEntity(
    @PrimaryKey val conceptKey: String,
    val mistakeCount: Int,
    val lastSeenEpochMs: Long
)

@Entity(tableName = "favorite_openings")
data class FavoriteOpeningEntity(
    @PrimaryKey val openingId: String,
    val eco: String,
    val nameEn: String,
    val nameAr: String,
    val savedAtEpochMs: Long
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val dateIso: String, // YYYY-MM-DD
    val gamesPlayed: Int = 0,
    val puzzlesSolved: Int = 0,
    val xpEarned: Int = 0,
    val estimatedRatingSnapshot: Int = 1200
)

/**
 * Multiple Local Player Profiles (Part 13.2).
 * Ratings are explicitly stored and presented as local estimates, never official FIDE/online ratings.
 */
@Entity(tableName = "local_player_profiles")
data class LocalPlayerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val avatarSymbol: String = "♔",
    val localEstimatedElo: Int = 1200,
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val puzzleRating: Int = 1200,
    val totalXp: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Offline Tournament Mode Persistence (Part 13.1 — Round-Robin & Knockout).
 */
@Entity(tableName = "offline_tournaments")
data class OfflineTournamentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val format: String, // "ROUND_ROBIN" or "KNOCKOUT"
    val timeControlJson: String,
    val participantsJson: String,
    val matchesJson: String,
    val currentRound: Int = 1,
    val isCompleted: Boolean = false,
    val winnerName: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Saved Annotated Analysis Positions & Variations (Part 9 & Part 13.4).
 */
@Entity(tableName = "saved_analysis_positions")
data class SavedAnalysisPositionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val fen: String,
    val pgnWithAnnotations: String,
    val arrowsCsv: String = "",
    val highlightedSquaresCsv: String = "",
    val userComment: String = "",
    val savedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Puzzle Attempt History & Favorite Puzzles (Part 12).
 */
@Entity(tableName = "puzzle_history")
data class PuzzleHistoryEntity(
    @PrimaryKey val puzzleId: String,
    val category: String,
    val rating: Int,
    val solved: Boolean,
    val attempts: Int = 1,
    val isFavorite: Boolean = false,
    val lastPlayedEpochMs: Long = System.currentTimeMillis()
)

@Dao
interface ShahmatDao {
    // --- Saved Games & Trash Recovery ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedGame(game: SavedGameEntity): Long

    @Query("SELECT * FROM saved_games WHERE isDeletedTrash = 0 ORDER BY createdAtEpochMs DESC")
    fun observeAllGames(): Flow<List<SavedGameEntity>>

    @Query("SELECT * FROM saved_games WHERE isDeletedTrash = 1 ORDER BY createdAtEpochMs DESC")
    fun observeTrashGames(): Flow<List<SavedGameEntity>>

    @Query(
        """
        SELECT * FROM saved_games
        WHERE isDeletedTrash = 0 AND (
              whiteName LIKE '%' || :query || '%'
           OR blackName LIKE '%' || :query || '%'
           OR openingNameEn LIKE '%' || :query || '%'
           OR openingNameAr LIKE '%' || :query || '%'
           OR openingEco LIKE '%' || :query || '%'
           OR gameMode LIKE '%' || :query || '%'
           OR pgnText LIKE '%' || :query || '%'
        )
        ORDER BY createdAtEpochMs DESC
        """
    )
    suspend fun searchArchives(query: String): List<SavedGameEntity>

    @Query("SELECT * FROM saved_games WHERE id = :id LIMIT 1")
    suspend fun getSavedGameById(id: Long): SavedGameEntity?

    @Query("UPDATE saved_games SET isDeletedTrash = 1 WHERE id = :id")
    suspend fun moveGameToTrash(id: Long)

    @Query("UPDATE saved_games SET isDeletedTrash = 0 WHERE id = :id")
    suspend fun restoreGameFromTrash(id: Long)

    @Query("DELETE FROM saved_games WHERE id = :id")
    suspend fun permanentlyDeleteSavedGame(id: Long)

    // Backward-compatible soft delete
    suspend fun deleteSavedGame(id: Long) = moveGameToTrash(id)

    // --- Atomic Match Checkpoint ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveCheckpoint(checkpoint: ActiveGameCheckpointEntity)

    @Query("SELECT * FROM active_game_checkpoint WHERE slotId = 1 LIMIT 1")
    suspend fun getActiveCheckpoint(): ActiveGameCheckpointEntity?

    @Query("SELECT * FROM active_game_checkpoint WHERE slotId = 1 LIMIT 1")
    fun observeActiveCheckpoint(): Flow<ActiveGameCheckpointEntity?>

    @Query("DELETE FROM active_game_checkpoint WHERE slotId = 1")
    suspend fun clearActiveCheckpoint()

    // --- Coach Mistake Memory ---
    @Query("SELECT * FROM coach_mistake_memory ORDER BY mistakeCount DESC")
    fun observeMistakeMemory(): Flow<List<CoachMistakeMemoryEntity>>

    @Query("SELECT * FROM coach_mistake_memory WHERE conceptKey = :key LIMIT 1")
    suspend fun getMistakeByKey(key: String): CoachMistakeMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistakeMemory(entity: CoachMistakeMemoryEntity)

    // --- Favorite Openings ---
    @Query("SELECT * FROM favorite_openings ORDER BY savedAtEpochMs DESC")
    fun observeFavoriteOpenings(): Flow<List<FavoriteOpeningEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteOpening(fav: FavoriteOpeningEntity)

    @Query("DELETE FROM favorite_openings WHERE openingId = :id")
    suspend fun removeFavoriteOpening(id: String)

    // --- Daily Activity ---
    @Query("SELECT * FROM daily_activity ORDER BY dateIso DESC LIMIT 30")
    fun observeDailyActivity(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getDailyActivity(dateIso: String): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(activity: DailyActivityEntity)

    // --- Multiple Local Player Profiles ---
    @Query("SELECT * FROM local_player_profiles ORDER BY id ASC")
    fun observeLocalProfiles(): Flow<List<LocalPlayerProfileEntity>>

    @Query("SELECT * FROM local_player_profiles ORDER BY id ASC")
    suspend fun getLocalProfiles(): List<LocalPlayerProfileEntity>

    @Query("SELECT * FROM local_player_profiles WHERE id = :id LIMIT 1")
    suspend fun getLocalProfileById(id: Long): LocalPlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalProfile(profile: LocalPlayerProfileEntity): Long

    @Query("DELETE FROM local_player_profiles WHERE id = :id")
    suspend fun deleteLocalProfile(id: Long)

    // --- Offline Tournaments ---
    @Query("SELECT * FROM offline_tournaments ORDER BY createdAtEpochMs DESC")
    fun observeTournaments(): Flow<List<OfflineTournamentEntity>>

    @Query("SELECT * FROM offline_tournaments WHERE id = :id LIMIT 1")
    suspend fun getTournamentById(id: Long): OfflineTournamentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTournament(tournament: OfflineTournamentEntity): Long

    @Query("DELETE FROM offline_tournaments WHERE id = :id")
    suspend fun deleteTournament(id: Long)

    // --- Saved Annotated Analysis Positions ---
    @Query("SELECT * FROM saved_analysis_positions ORDER BY savedAtEpochMs DESC")
    fun observeSavedPositions(): Flow<List<SavedAnalysisPositionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedPosition(pos: SavedAnalysisPositionEntity): Long

    @Query("DELETE FROM saved_analysis_positions WHERE id = :id")
    suspend fun deleteSavedPosition(id: Long)

    // --- Puzzle History & Favorites ---
    @Query("SELECT * FROM puzzle_history ORDER BY lastPlayedEpochMs DESC")
    fun observePuzzleHistory(): Flow<List<PuzzleHistoryEntity>>

    @Query("SELECT * FROM puzzle_history WHERE puzzleId = :puzzleId LIMIT 1")
    suspend fun getPuzzleHistoryItem(puzzleId: String): PuzzleHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPuzzleHistory(entry: PuzzleHistoryEntity)
}

@Database(
    entities = [
        SavedGameEntity::class,
        ActiveGameCheckpointEntity::class,
        CoachMistakeMemoryEntity::class,
        FavoriteOpeningEntity::class,
        DailyActivityEntity::class,
        LocalPlayerProfileEntity::class,
        OfflineTournamentEntity::class,
        SavedAnalysisPositionEntity::class,
        PuzzleHistoryEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class ShahmatDatabase : RoomDatabase() {
    abstract fun dao(): ShahmatDao

    companion object {
        @Volatile
        private var instance: ShahmatDatabase? = null

        /**
         * Explicit non-destructive SQL statements upgrading Schema v1 -> Schema v2.
         * Preserves 100% of user saved games, checkpoints, mistake memory, favorites, and daily activity.
         */
        val MIGRATION_1_2_SQL: List<String> = listOf(
            "ALTER TABLE `saved_games` ADD COLUMN `moveTimesMsCsv` TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE `saved_games` ADD COLUMN `isDeletedTrash` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `saved_games` ADD COLUMN `whiteProfileId` INTEGER",
            "ALTER TABLE `saved_games` ADD COLUMN `blackProfileId` INTEGER",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `autoFlipTwoPlayer` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `isBoardFlipped` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `passAndPlayHandoff` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `whitePlayerName` TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `blackPlayerName` TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `whiteProfileId` INTEGER",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `blackProfileId` INTEGER",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `timeControlLabel` TEXT NOT NULL DEFAULT '∞'",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `timeControlCategory` TEXT NOT NULL DEFAULT 'UNLIMITED'",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `initialSecondsWhite` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `initialSecondsBlack` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `active_game_checkpoint` ADD COLUMN `isTwoPlayerSubMode` INTEGER NOT NULL DEFAULT 0",
            """
            CREATE TABLE IF NOT EXISTS `local_player_profiles` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `avatarSymbol` TEXT NOT NULL,
                `localEstimatedElo` INTEGER NOT NULL,
                `gamesPlayed` INTEGER NOT NULL,
                `wins` INTEGER NOT NULL,
                `draws` INTEGER NOT NULL,
                `losses` INTEGER NOT NULL,
                `puzzleRating` INTEGER NOT NULL,
                `totalXp` INTEGER NOT NULL,
                `createdAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS `offline_tournaments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `format` TEXT NOT NULL,
                `timeControlJson` TEXT NOT NULL,
                `participantsJson` TEXT NOT NULL,
                `matchesJson` TEXT NOT NULL,
                `currentRound` INTEGER NOT NULL,
                `isCompleted` INTEGER NOT NULL,
                `winnerName` TEXT,
                `createdAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS `saved_analysis_positions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `fen` TEXT NOT NULL,
                `pgnWithAnnotations` TEXT NOT NULL,
                `arrowsCsv` TEXT NOT NULL,
                `highlightedSquaresCsv` TEXT NOT NULL,
                `userComment` TEXT NOT NULL,
                `savedAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS `puzzle_history` (
                `puzzleId` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `rating` INTEGER NOT NULL,
                `solved` INTEGER NOT NULL,
                `attempts` INTEGER NOT NULL,
                `isFavorite` INTEGER NOT NULL,
                `lastPlayedEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`puzzleId`)
            )
            """.trimIndent()
        )

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (sql in MIGRATION_1_2_SQL) {
                    db.execSQL(sql)
                }
            }
        }

        fun getInstance(context: Context): ShahmatDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShahmatDatabase::class.java,
                    "shahmat_offline_chess.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

// ============================================================================
// 2. Preferences DataStore (Settings, Customization & Local Player Profile)
// ============================================================================

private val Context.shahmatDataStore: DataStore<Preferences> by preferencesDataStore(name = "shahmat_settings")

data class UserSettingsState(
    val onboardingDone: Boolean = false,
    val playerName: String = "كابتن شهمات",
    val activeProfileId: Long = 1L,
    val languageCode: String = "ar", // "ar" (RTL) or "en" (LTR)
    val darkTheme: Boolean = true,
    val highContrast: Boolean = false,
    val colorBlindSafe: Boolean = false,
    val fontScale: Float = 1.0f,
    val boardThemeId: String = "ROYAL",
    val customLightSquareArgb: Long = 0xFFEADBC4,
    val customDarkSquareArgb: Long = 0xFF6F4E37,
    val customWhitePieceArgb: Long = 0xFFFDFBF7,
    val customBlackPieceArgb: Long = 0xFF1E2229,
    val pieceSetId: String = "CLASSIC_STAUNTON",
    val pieceScale: Float = 0.88f,
    val borderThicknessDp: Float = 6f,
    val coordinateStyle: String = "INSIDE", // "INSIDE", "OUTSIDE", "HIDDEN"
    val showCapturedPieces: Boolean = true,
    val passAndPlayHandoff: Boolean = false,
    val animationSpeedFactor: Float = 1.0f, // 0f = off, 0.65f = subtle, 1f = standard, 1.5f = dynamic
    val showLegalMoves: Boolean = true,
    val highlightLastMove: Boolean = true,
    val showArrows: Boolean = true,
    val showThreatSquares: Boolean = true,
    val showEvalBar: Boolean = true,
    val showLiveMoveClassification: Boolean = true,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.85f,
    val vibrationEnabled: Boolean = true,
    val lowEffectsMode: Boolean = false,
    val voiceCoachEnabled: Boolean = false,
    val coachLevel: String = "INTERMEDIATE",
    val performanceProfile: String = "BALANCED",
    val engineThreads: Int = 2,
    val engineHashMb: Int = 32,
    val localGgufModelPath: String = "",
    val localBigNnuePath: String = "",
    val localSyzygyPath: String = "",
    val playerRatedElo: Int = 1200,
    val adaptiveBotOffset: Int = 0,
    val puzzleRating: Int = 1200,
    val bestPuzzleStreak: Int = 0,
    val bestPuzzleRush: Int = 0,
    val totalXp: Int = 0,
    val unlockedThemesCsv: String = "ROYAL,CLASSIC_WOOD,DARK_WOOD,MARBLE,MODERN_MINIMAL,CLASSIC_STAUNTON"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val COLOR_BLIND = booleanPreferencesKey("color_blind_safe")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val BOARD_THEME = stringPreferencesKey("board_theme_id")
        val CUSTOM_LIGHT_SQ = longPreferencesKey("custom_light_sq")
        val CUSTOM_DARK_SQ = longPreferencesKey("custom_dark_sq")
        val CUSTOM_WHITE_PC = longPreferencesKey("custom_white_pc")
        val CUSTOM_BLACK_PC = longPreferencesKey("custom_black_pc")
        val PIECE_SET = stringPreferencesKey("piece_set_id")
        val PIECE_SCALE = floatPreferencesKey("piece_scale")
        val BORDER_DP = floatPreferencesKey("border_dp")
        val COORD_STYLE = stringPreferencesKey("coordinate_style")
        val SHOW_CAPTURED = booleanPreferencesKey("show_captured_pieces")
        val PASS_PLAY_HANDOFF = booleanPreferencesKey("pass_and_play_handoff")
        val ANIM_SPEED = floatPreferencesKey("anim_speed")
        val SHOW_LEGAL = booleanPreferencesKey("show_legal_moves")
        val HIGHLIGHT_LAST = booleanPreferencesKey("highlight_last_move")
        val SHOW_ARROWS = booleanPreferencesKey("show_arrows")
        val SHOW_THREATS = booleanPreferencesKey("show_threat_squares")
        val SHOW_EVAL_BAR = booleanPreferencesKey("show_eval_bar")
        val SHOW_MOVE_CLASS = booleanPreferencesKey("show_live_move_class")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val LOW_EFFECTS = booleanPreferencesKey("low_effects_mode")
        val VOICE_COACH = booleanPreferencesKey("voice_coach_enabled")
        val COACH_LEVEL = stringPreferencesKey("coach_level")
        val PERF_PROFILE = stringPreferencesKey("perf_profile")
        val ENGINE_THREADS = intPreferencesKey("engine_threads")
        val ENGINE_HASH = intPreferencesKey("engine_hash_mb")
        val LOCAL_GGUF = stringPreferencesKey("local_gguf_path")
        val LOCAL_BIG_NNUE = stringPreferencesKey("local_big_nnue_path")
        val LOCAL_SYZYGY = stringPreferencesKey("local_syzygy_path")
        val PLAYER_RATED_ELO = intPreferencesKey("player_rated_elo")
        val ADAPTIVE_OFFSET = intPreferencesKey("adaptive_bot_offset")
        val PUZZLE_RATING = intPreferencesKey("puzzle_rating")
        val BEST_STREAK = intPreferencesKey("best_puzzle_streak")
        val BEST_RUSH = intPreferencesKey("best_puzzle_rush")
        val TOTAL_XP = intPreferencesKey("total_xp")
        val UNLOCKED_THEMES = stringPreferencesKey("unlocked_themes_csv")
    }

    private fun mapPrefs(p: Preferences): UserSettingsState = UserSettingsState(
        onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
        playerName = p[Keys.PLAYER_NAME] ?: "كابتن شهمات",
        activeProfileId = p[Keys.ACTIVE_PROFILE_ID] ?: 1L,
        languageCode = p[Keys.LANGUAGE] ?: "ar",
        darkTheme = p[Keys.DARK_THEME] ?: true,
        highContrast = p[Keys.HIGH_CONTRAST] ?: false,
        colorBlindSafe = p[Keys.COLOR_BLIND] ?: false,
        fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
        boardThemeId = p[Keys.BOARD_THEME] ?: "ROYAL",
        customLightSquareArgb = p[Keys.CUSTOM_LIGHT_SQ] ?: 0xFFEADBC4,
        customDarkSquareArgb = p[Keys.CUSTOM_DARK_SQ] ?: 0xFF6F4E37,
        customWhitePieceArgb = p[Keys.CUSTOM_WHITE_PC] ?: 0xFFFDFBF7,
        customBlackPieceArgb = p[Keys.CUSTOM_BLACK_PC] ?: 0xFF1E2229,
        pieceSetId = p[Keys.PIECE_SET] ?: "CLASSIC_STAUNTON",
        pieceScale = p[Keys.PIECE_SCALE] ?: 0.88f,
        borderThicknessDp = p[Keys.BORDER_DP] ?: 6f,
        coordinateStyle = p[Keys.COORD_STYLE] ?: "INSIDE",
        showCapturedPieces = p[Keys.SHOW_CAPTURED] ?: true,
        passAndPlayHandoff = p[Keys.PASS_PLAY_HANDOFF] ?: false,
        animationSpeedFactor = p[Keys.ANIM_SPEED] ?: 1.0f,
        showLegalMoves = p[Keys.SHOW_LEGAL] ?: true,
        highlightLastMove = p[Keys.HIGHLIGHT_LAST] ?: true,
        showArrows = p[Keys.SHOW_ARROWS] ?: true,
        showThreatSquares = p[Keys.SHOW_THREATS] ?: true,
        showEvalBar = p[Keys.SHOW_EVAL_BAR] ?: true,
        showLiveMoveClassification = p[Keys.SHOW_MOVE_CLASS] ?: true,
        soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
        soundVolume = p[Keys.SOUND_VOLUME] ?: 0.85f,
        vibrationEnabled = p[Keys.VIBRATION_ENABLED] ?: true,
        lowEffectsMode = p[Keys.LOW_EFFECTS] ?: false,
        voiceCoachEnabled = p[Keys.VOICE_COACH] ?: false,
        coachLevel = p[Keys.COACH_LEVEL] ?: "INTERMEDIATE",
        performanceProfile = p[Keys.PERF_PROFILE] ?: "BALANCED",
        engineThreads = p[Keys.ENGINE_THREADS] ?: 2,
        engineHashMb = p[Keys.ENGINE_HASH] ?: 32,
        localGgufModelPath = p[Keys.LOCAL_GGUF] ?: "",
        localBigNnuePath = p[Keys.LOCAL_BIG_NNUE] ?: "",
        localSyzygyPath = p[Keys.LOCAL_SYZYGY] ?: "",
        playerRatedElo = p[Keys.PLAYER_RATED_ELO] ?: 1200,
        adaptiveBotOffset = p[Keys.ADAPTIVE_OFFSET] ?: 0,
        puzzleRating = p[Keys.PUZZLE_RATING] ?: 1200,
        bestPuzzleStreak = p[Keys.BEST_STREAK] ?: 0,
        bestPuzzleRush = p[Keys.BEST_RUSH] ?: 0,
        totalXp = p[Keys.TOTAL_XP] ?: 0,
        unlockedThemesCsv = p[Keys.UNLOCKED_THEMES] ?: "ROYAL,CLASSIC_WOOD,DARK_WOOD,MARBLE,MODERN_MINIMAL,CLASSIC_STAUNTON"
    )

    val settingsFlow: Flow<UserSettingsState> = context.shahmatDataStore.data.map(::mapPrefs)

    suspend fun update(transform: (UserSettingsState) -> UserSettingsState) {
        context.shahmatDataStore.edit { p ->
            val next = transform(mapPrefs(p))
            p[Keys.ONBOARDING_DONE] = next.onboardingDone
            p[Keys.PLAYER_NAME] = next.playerName
            p[Keys.ACTIVE_PROFILE_ID] = next.activeProfileId
            p[Keys.LANGUAGE] = next.languageCode
            p[Keys.DARK_THEME] = next.darkTheme
            p[Keys.HIGH_CONTRAST] = next.highContrast
            p[Keys.COLOR_BLIND] = next.colorBlindSafe
            p[Keys.FONT_SCALE] = next.fontScale
            p[Keys.BOARD_THEME] = next.boardThemeId
            p[Keys.CUSTOM_LIGHT_SQ] = next.customLightSquareArgb
            p[Keys.CUSTOM_DARK_SQ] = next.customDarkSquareArgb
            p[Keys.CUSTOM_WHITE_PC] = next.customWhitePieceArgb
            p[Keys.CUSTOM_BLACK_PC] = next.customBlackPieceArgb
            p[Keys.PIECE_SET] = next.pieceSetId
            p[Keys.PIECE_SCALE] = next.pieceScale
            p[Keys.BORDER_DP] = next.borderThicknessDp
            p[Keys.COORD_STYLE] = next.coordinateStyle
            p[Keys.SHOW_CAPTURED] = next.showCapturedPieces
            p[Keys.PASS_PLAY_HANDOFF] = next.passAndPlayHandoff
            p[Keys.ANIM_SPEED] = next.animationSpeedFactor
            p[Keys.SHOW_LEGAL] = next.showLegalMoves
            p[Keys.HIGHLIGHT_LAST] = next.highlightLastMove
            p[Keys.SHOW_ARROWS] = next.showArrows
            p[Keys.SHOW_THREATS] = next.showThreatSquares
            p[Keys.SHOW_EVAL_BAR] = next.showEvalBar
            p[Keys.SHOW_MOVE_CLASS] = next.showLiveMoveClassification
            p[Keys.SOUND_ENABLED] = next.soundEnabled
            p[Keys.SOUND_VOLUME] = next.soundVolume
            p[Keys.VIBRATION_ENABLED] = next.vibrationEnabled
            p[Keys.LOW_EFFECTS] = next.lowEffectsMode
            p[Keys.VOICE_COACH] = next.voiceCoachEnabled
            p[Keys.COACH_LEVEL] = next.coachLevel
            p[Keys.PERF_PROFILE] = next.performanceProfile
            p[Keys.ENGINE_THREADS] = next.engineThreads
            p[Keys.ENGINE_HASH] = next.engineHashMb
            p[Keys.LOCAL_GGUF] = next.localGgufModelPath
            p[Keys.LOCAL_BIG_NNUE] = next.localBigNnuePath
            p[Keys.LOCAL_SYZYGY] = next.localSyzygyPath
            p[Keys.PLAYER_RATED_ELO] = next.playerRatedElo
            p[Keys.ADAPTIVE_OFFSET] = next.adaptiveBotOffset
            p[Keys.PUZZLE_RATING] = next.puzzleRating
            p[Keys.BEST_STREAK] = next.bestPuzzleStreak
            p[Keys.BEST_RUSH] = next.bestPuzzleRush
            p[Keys.TOTAL_XP] = next.totalXp
            p[Keys.UNLOCKED_THEMES] = next.unlockedThemesCsv
        }
    }
}
