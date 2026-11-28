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
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// ============================================================================
// 1. Room Entities & DAOs (100% Local Offline SQLite Persistence)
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
    val timeControlLabel: String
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
    val survivalStage: Int = 1
)

@Entity(tableName = "coach_mistake_memory")
data class CoachMistakeMemoryEntity(
    @PrimaryKey val conceptKey: String, // e.g., "FORK", "PIN", "BACK_RANK_MATE", "KING_SAFETY", "ENDGAME_PRINCIPLES"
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

@Dao
interface ShahmatDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedGame(game: SavedGameEntity): Long

    @Query("SELECT * FROM saved_games ORDER BY createdAtEpochMs DESC")
    fun observeAllGames(): Flow<List<SavedGameEntity>>

    @Query(
        """
        SELECT * FROM saved_games
        WHERE whiteName LIKE '%' || :query || '%'
           OR blackName LIKE '%' || :query || '%'
           OR openingNameEn LIKE '%' || :query || '%'
           OR openingNameAr LIKE '%' || :query || '%'
           OR openingEco LIKE '%' || :query || '%'
           OR gameMode LIKE '%' || :query || '%'
           OR pgnText LIKE '%' || :query || '%'
        ORDER BY createdAtEpochMs DESC
        """
    )
    suspend fun searchArchives(query: String): List<SavedGameEntity>

    @Query("SELECT * FROM saved_games WHERE id = :id LIMIT 1")
    suspend fun getSavedGameById(id: Long): SavedGameEntity?

    @Query("DELETE FROM saved_games WHERE id = :id")
    suspend fun deleteSavedGame(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveCheckpoint(checkpoint: ActiveGameCheckpointEntity)

    @Query("SELECT * FROM active_game_checkpoint WHERE slotId = 1 LIMIT 1")
    suspend fun getActiveCheckpoint(): ActiveGameCheckpointEntity?

    @Query("SELECT * FROM active_game_checkpoint WHERE slotId = 1 LIMIT 1")
    fun observeActiveCheckpoint(): Flow<ActiveGameCheckpointEntity?>

    @Query("DELETE FROM active_game_checkpoint WHERE slotId = 1")
    suspend fun clearActiveCheckpoint()

    @Query("SELECT * FROM coach_mistake_memory ORDER BY mistakeCount DESC")
    fun observeMistakeMemory(): Flow<List<CoachMistakeMemoryEntity>>

    @Query("SELECT * FROM coach_mistake_memory WHERE conceptKey = :key LIMIT 1")
    suspend fun getMistakeByKey(key: String): CoachMistakeMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistakeMemory(entity: CoachMistakeMemoryEntity)

    @Query("SELECT * FROM favorite_openings ORDER BY savedAtEpochMs DESC")
    fun observeFavoriteOpenings(): Flow<List<FavoriteOpeningEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteOpening(fav: FavoriteOpeningEntity)

    @Query("DELETE FROM favorite_openings WHERE openingId = :id")
    suspend fun removeFavoriteOpening(id: String)

    @Query("SELECT * FROM daily_activity ORDER BY dateIso ASC LIMIT 60")
    fun observeDailyActivity(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getDailyActivity(dateIso: String): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(activity: DailyActivityEntity)
}

@Database(
    entities = [
        SavedGameEntity::class,
        ActiveGameCheckpointEntity::class,
        CoachMistakeMemoryEntity::class,
        FavoriteOpeningEntity::class,
        DailyActivityEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ShahmatDatabase : RoomDatabase() {
    abstract fun dao(): ShahmatDao

    companion object {
        @Volatile
        private var instance: ShahmatDatabase? = null

        fun getInstance(context: Context): ShahmatDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShahmatDatabase::class.java,
                    "shahmat_offline_chess.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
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
    val borderThicknessDp: Float = 8f,
    val animationSpeedFactor: Float = 1.0f, // 0f = disabled, 0.5f = slow, 1f = normal, 1.6f = fast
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
        val UNLOCKED_THEMES = stringPreferencesKey("unlocked_themes_csv")
        val LOCAL_GGUF = stringPreferencesKey("local_gguf_path")
        val LOCAL_BIG_NNUE = stringPreferencesKey("local_big_nnue_path")
        val PLAYER_RATED_ELO = intPreferencesKey("player_rated_elo")
        val ADAPTIVE_OFFSET = intPreferencesKey("adaptive_bot_offset")
        val PUZZLE_RATING = intPreferencesKey("puzzle_rating")
        val BEST_STREAK = intPreferencesKey("best_puzzle_streak")
        val BEST_RUSH = intPreferencesKey("best_puzzle_rush")
        val TOTAL_XP = intPreferencesKey("total_xp")
    }

    val settingsFlow: Flow<UserSettingsState> = context.shahmatDataStore.data.map { p ->
        UserSettingsState(
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
            playerName = p[Keys.PLAYER_NAME] ?: "كابتن شهمات",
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
            borderThicknessDp = p[Keys.BORDER_DP] ?: 8f,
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
            playerRatedElo = p[Keys.PLAYER_RATED_ELO] ?: 1200,
            adaptiveBotOffset = p[Keys.ADAPTIVE_OFFSET] ?: 0,
            puzzleRating = p[Keys.PUZZLE_RATING] ?: 1200,
            bestPuzzleStreak = p[Keys.BEST_STREAK] ?: 0,
            bestPuzzleRush = p[Keys.BEST_RUSH] ?: 0,
            totalXp = p[Keys.TOTAL_XP] ?: 0,
            unlockedThemesCsv = p[Keys.UNLOCKED_THEMES] ?: "ROYAL,CLASSIC_WOOD,DARK_WOOD,MARBLE,MODERN_MINIMAL,CLASSIC_STAUNTON"
        )
    }

    suspend fun update(transform: (UserSettingsState) -> UserSettingsState) {
        context.shahmatDataStore.edit { p ->
            val current = UserSettingsState(
                onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
                playerName = p[Keys.PLAYER_NAME] ?: "كابتن شهمات",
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
                borderThicknessDp = p[Keys.BORDER_DP] ?: 8f,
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
                playerRatedElo = p[Keys.PLAYER_RATED_ELO] ?: 1200,
                adaptiveBotOffset = p[Keys.ADAPTIVE_OFFSET] ?: 0,
                puzzleRating = p[Keys.PUZZLE_RATING] ?: 1200,
                bestPuzzleStreak = p[Keys.BEST_STREAK] ?: 0,
                bestPuzzleRush = p[Keys.BEST_RUSH] ?: 0,
                totalXp = p[Keys.TOTAL_XP] ?: 0,
                unlockedThemesCsv = p[Keys.UNLOCKED_THEMES] ?: "ROYAL,CLASSIC_WOOD,DARK_WOOD,MARBLE,MODERN_MINIMAL,CLASSIC_STAUNTON"
            )
            val next = transform(current)
            p[Keys.ONBOARDING_DONE] = next.onboardingDone
            p[Keys.PLAYER_NAME] = next.playerName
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
