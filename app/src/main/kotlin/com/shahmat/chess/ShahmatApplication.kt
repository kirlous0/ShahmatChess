package com.shahmat.chess

import android.app.Application
import com.shahmat.chess.analysis.GameReviewEngine
import com.shahmat.chess.coach.HybridChessCoach
import com.shahmat.chess.coach.OfflineVoiceCoach
import com.shahmat.chess.database.SettingsRepository
import com.shahmat.chess.database.ShahmatDatabase
import com.shahmat.chess.engine.StockfishEngineService
import com.shahmat.chess.localai.LocalAiRuntime
import com.shahmat.chess.localai.ResourceArbiter
import com.shahmat.chess.openings.OpeningExplorerRepository
import com.shahmat.chess.puzzles.PuzzleRepository
import com.shahmat.chess.sound.SoundAndHapticsManager

class ShahmatApplication : Application() {

    lateinit var container: AppServiceContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppServiceContainer(this)
    }

    override fun onTerminate() {
        container.voiceCoach.shutdown()
        container.soundManager.release()
        container.engineService.shutdown()
        super.onTerminate()
    }
}

class AppServiceContainer(app: Application) {
    val database: ShahmatDatabase = ShahmatDatabase.getInstance(app)
    val dao = database.dao()
    val settingsRepository = SettingsRepository(app)
    val resourceArbiter = ResourceArbiter(app)
    val engineService = StockfishEngineService(app)
    val localAiRuntime = LocalAiRuntime(resourceArbiter)
    val voiceCoach = OfflineVoiceCoach(app)
    val openingRepository = OpeningExplorerRepository(app)
    val coachEngine = HybridChessCoach(engineService, localAiRuntime)
    val puzzleRepository = PuzzleRepository(app, engineService)
    val gameReviewEngine = GameReviewEngine(engineService, openingRepository)
    val soundManager = SoundAndHapticsManager(app)
}
