package com.shahmat.chess.analysis

import com.shahmat.chess.classification.ClassifiedMove
import com.shahmat.chess.classification.MoveCategory
import com.shahmat.chess.classification.MoveClassifier
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.engine.StockfishEngineService
import com.shahmat.chess.openings.OpeningExplorerRepository
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class PlayerReviewSummary(
    val accuracyScore: Double,
    val openingAccuracy: Double,
    val middlegameAccuracy: Double,
    val endgameAccuracy: Double,
    val performanceEstimateElo: Int, // Distinct metric from Accuracy!
    val categoryCounts: Map<MoveCategory, Int>,
    val bestMove: ClassifiedMove?,
    val worstMove: ClassifiedMove?
)

@Serializable
data class CriticalMoment(
    val plyIndex: Int,
    val moveSan: String,
    val bestMoveSan: String?,
    val winProbSwing: Double,
    val summaryEn: String,
    val summaryAr: String
)

@Serializable
data class FullGameReviewReport(
    val initialFen: String,
    val openingNameEn: String,
    val openingNameAr: String,
    val ecoCode: String,
    val whiteSummary: PlayerReviewSummary,
    val blackSummary: PlayerReviewSummary,
    val classifiedMoves: List<ClassifiedMove>,
    val evalGraphWhitePawns: List<Float>, // One value per ply [-10f .. +10f]
    val criticalMoments: List<CriticalMoment>,
    val coachNarrativeEn: String,
    val coachNarrativeAr: String,
    val moveTimesMs: List<Long> = emptyList()
)

/**
 * Post-Game Deep Review & Critical Moment Analyzer.
 */
class GameReviewEngine(
    private val engineService: StockfishEngineService,
    private val openingRepository: OpeningExplorerRepository
) {

    suspend fun reviewGame(
        initialFen: String,
        moves: List<Move>,
        isChess960: Boolean = false,
        existingClassifications: List<ClassifiedMove>? = null,
        reviewDepth: Int = 10,
        referenceOpponentElo: Int = 1500,
        moveTimesMs: List<Long> = emptyList(),
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): FullGameReviewReport {
        val boards = mutableListOf<ChessBoard>()
        var cur = ChessBoard.fromFen(initialFen, isChess960)
        boards.add(cur)
        val sans = mutableListOf<String>()
        for (mv in moves) {
            sans.add(com.shahmat.chess.core.SanPgnCodec.moveToSan(cur, mv))
            cur = cur.makeMove(mv)
            boards.add(cur)
        }

        val opening = if (!isChess960) openingRepository.identifyOpening(sans) else null

        val classifiedList = if (existingClassifications != null && existingClassifications.size == moves.size) {
            existingClassifications
        } else {
            // Analyze every position uniformly at reviewDepth
            val posAnalyses = boards.mapIndexed { idx, b ->
                onProgress(idx + 1, boards.size)
                engineService.analyzeFixed(b.toFen(), depth = reviewDepth, multiPv = 2, isChess960 = isChess960)
            }
            val list = mutableListOf<ClassifiedMove>()
            var prevBlunder = false
            for (i in moves.indices) {
                val isBook = !isChess960 && openingRepository.isBookPrefix(sans.subList(0, i + 1))
                val cm = MoveClassifier.classifyMove(
                    plyIndex = i,
                    boardBefore = boards[i],
                    move = moves[i],
                    boardAfter = boards[i + 1],
                    analysisBefore = posAnalyses[i],
                    analysisAfter = posAnalyses[i + 1],
                    isBookMove = isBook,
                    previousPlyOpponentBlundered = prevBlunder,
                    playerEstimatedElo = referenceOpponentElo
                )
                list.add(cm)
                prevBlunder = cm.category in setOf(MoveCategory.BLUNDER, MoveCategory.MISTAKE)
            }
            list
        }

        val whiteMoves = classifiedList.filter { it.plyIndex % 2 == 0 }
        val blackMoves = classifiedList.filter { it.plyIndex % 2 == 1 }

        val whiteSummary = buildPlayerSummary(whiteMoves, referenceOpponentElo)
        val blackSummary = buildPlayerSummary(blackMoves, referenceOpponentElo)

        val evalGraph = mutableListOf(0.2f)
        for (cm in classifiedList) {
            val pawns = cm.evalAfterWhite.mateInMoves?.let { if (it > 0) 10f else -10f }
                ?: ((cm.evalAfterWhite.centipawns ?: 0) / 100f).coerceIn(-10f, 10f)
            evalGraph.add(pawns)
        }

        val criticalMoments = classifiedList
            .filter { it.winProbLoss >= 0.12 || it.category in setOf(MoveCategory.BRILLIANT, MoveCategory.GREAT, MoveCategory.BLUNDER, MoveCategory.MISS) }
            .sortedByDescending { it.winProbLoss }
            .take(5)
            .sortedBy { it.plyIndex }
            .map { cm ->
                CriticalMoment(
                    plyIndex = cm.plyIndex,
                    moveSan = cm.moveSan,
                    bestMoveSan = cm.bestMoveSan,
                    winProbSwing = cm.winProbLoss,
                    summaryEn = "Move ${(cm.plyIndex / 2) + 1}: ${cm.reasonEn}",
                    summaryAr = "النقلة ${(cm.plyIndex / 2) + 1}: ${cm.reasonAr}"
                )
            }

        val (narrativeEn, narrativeAr) = buildCoachSummaryNarrative(
            openingNameEn = opening?.nameEn ?: if (isChess960) "Chess960 Position" else "Unclassified Opening",
            openingNameAr = opening?.nameAr ?: if (isChess960) "وضع شطرنج 960" else "افتتاحية حرة",
            whiteSummary = whiteSummary,
            blackSummary = blackSummary,
            criticalMoments = criticalMoments
        )

        return FullGameReviewReport(
            initialFen = initialFen,
            openingNameEn = opening?.nameEn ?: if (isChess960) "Fischer Random (Chess960)" else "Custom / Open Game",
            openingNameAr = opening?.nameAr ?: if (isChess960) "شطرنج فيشر العشوائي 960" else "مباراة مفتوحة",
            ecoCode = opening?.eco ?: if (isChess960) "960" else "A00",
            whiteSummary = whiteSummary,
            blackSummary = blackSummary,
            classifiedMoves = classifiedList,
            evalGraphWhitePawns = evalGraph,
            criticalMoments = criticalMoments,
            coachNarrativeEn = narrativeEn,
            coachNarrativeAr = narrativeAr,
            moveTimesMs = moveTimesMs
        )
    }

    private fun buildPlayerSummary(moves: List<ClassifiedMove>, refElo: Int): PlayerReviewSummary {
        val acc = MoveClassifier.computeAccuracyScore(moves)
        val opMoves = moves.filter { it.plyIndex < 20 }
        val midMoves = moves.filter { it.plyIndex in 20..59 }
        val endMoves = moves.filter { it.plyIndex >= 60 }

        val counts = MoveCategory.entries.associateWith { cat -> moves.count { it.category == cat } }

        // Distinct Performance Estimate (anchored to opponent complexity + move quality distribution, never equated 1:1 with Accuracy!)
        val blunderPenalty = (counts[MoveCategory.BLUNDER] ?: 0) * 115 + (counts[MoveCategory.MISTAKE] ?: 0) * 45
        val brillianceBonus = (counts[MoveCategory.BRILLIANT] ?: 0) * 90 + (counts[MoveCategory.GREAT] ?: 0) * 55
        val perfEstimate = (refElo + ((acc - 74.0) * 16.0).roundToInt() + brillianceBonus - blunderPenalty).coerceIn(200, 3100)

        val bestMove = moves.minByOrNull {
            when (it.category) {
                MoveCategory.BRILLIANT -> -100.0
                MoveCategory.GREAT -> -50.0
                else -> it.winProbLoss
            }
        }
        val worstMove = moves.maxByOrNull { it.winProbLoss }?.takeIf { it.winProbLoss >= 0.06 }

        return PlayerReviewSummary(
            accuracyScore = acc,
            openingAccuracy = if (opMoves.isEmpty()) acc else MoveClassifier.computeAccuracyScore(opMoves),
            middlegameAccuracy = if (midMoves.isEmpty()) acc else MoveClassifier.computeAccuracyScore(midMoves),
            endgameAccuracy = if (endMoves.isEmpty()) acc else MoveClassifier.computeAccuracyScore(endMoves),
            performanceEstimateElo = perfEstimate,
            categoryCounts = counts,
            bestMove = bestMove,
            worstMove = worstMove
        )
    }

    private fun buildCoachSummaryNarrative(
        openingNameEn: String,
        openingNameAr: String,
        whiteSummary: PlayerReviewSummary,
        blackSummary: PlayerReviewSummary,
        criticalMoments: List<CriticalMoment>
    ): Pair<String, String> {
        val weakestPhaseWhiteEn = listOf(
            "Opening" to whiteSummary.openingAccuracy,
            "Middlegame" to whiteSummary.middlegameAccuracy,
            "Endgame" to whiteSummary.endgameAccuracy
        ).minByOrNull { it.second }?.first ?: "Middlegame"

        val weakestPhaseWhiteAr = when (weakestPhaseWhiteEn) {
            "Opening" -> "الافتتاح"
            "Endgame" -> "النهايات"
            else -> "وسط الدور"
        }

        val en = buildString {
            append("Game Review Coach: This game featured $openingNameEn. ")
            append("White achieved ${whiteSummary.accuracyScore}% accuracy (Estimated Game Performance: ${whiteSummary.performanceEstimateElo}), ")
            append("while Black scored ${blackSummary.accuracyScore}% accuracy (Performance: ${blackSummary.performanceEstimateElo}). ")
            if (criticalMoments.isNotEmpty()) {
                append("The decisive turning point occurred at ${criticalMoments.first().summaryEn} ")
            }
            append("Focus your next training session on $weakestPhaseWhiteEn precision.")
        }

        val ar = buildString {
            append("تقرير مدرب المراجعة: جرت المباراة في «$openingNameAr». ")
            append("حقق الأبيض دقة نقلات ${whiteSummary.accuracyScore}% (تقدير الأداء في المباراة: ${whiteSummary.performanceEstimateElo}، وهو مقياس مستقل عن الدقة)، ")
            append("بينما حقق الأسود دقة ${blackSummary.accuracyScore}% (أداء المباراة: ${blackSummary.performanceEstimateElo}). ")
            if (criticalMoments.isNotEmpty()) {
                append("أبرز لحظة حرجة كانت عند ${criticalMoments.first().summaryAr} ")
            }
            append("ينصحك المدرب بالتركيز في تدريبك القادم على مرحلة $weakestPhaseWhiteAr.")
        }
        return en to ar
    }
}
