package com.shahmat.chess.coach

import android.content.Context
import android.speech.tts.TextToSpeech
import com.shahmat.chess.classification.ClassifiedMove
import com.shahmat.chess.classification.MoveCategory
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.engine.EngineAnalysisResult
import com.shahmat.chess.engine.StockfishEngineService
import com.shahmat.chess.localai.LocalAiRuntime
import com.shahmat.chess.localai.PerformanceProfile
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
enum class CoachExplanationLevel(val titleEn: String, val titleAr: String) {
    BEGINNER("Beginner (Simple)", "مبتدئ (شرح مبسط جدًا)"),
    INTERMEDIATE("Intermediate (Reasons)", "متوسط (مع توضيح السبب)"),
    ADVANCED("Advanced (Tactics & Strategy)", "متقدم (تكتيكي واستراتيجي)"),
    EXPERT("Expert (Deep Lines)", "خبير (تحليل عميق وخطوط بديلة)")
}

@Serializable
data class CoachFeedback(
    val headlineEn: String,
    val headlineAr: String,
    val explanationEn: String,
    val explanationAr: String,
    val threatDescriptionEn: String,
    val threatDescriptionAr: String,
    val suggestedPlanEn: String,
    val suggestedPlanAr: String,
    val primaryConcept: ChessConcept,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val pvPreviewSan: List<String>,
    val generatedByLocalLlm: Boolean = false
)

/**
 * Offline Android Text-To-Speech Voice Coach (Arabic + English, zero internet required).
 */
class OfflineVoiceCoach(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                ready = (status == TextToSpeech.SUCCESS)
            }
        }
    }

    fun speak(text: String, isArabic: Boolean, enabled: Boolean) {
        if (!enabled || !ready || text.isBlank()) return
        val targetLocale = if (isArabic) Locale("ar") else Locale.US
        tts?.language = targetLocale
        tts?.setSpeechRate(0.96f)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shahmat_coach_utterance")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}

/**
 * Hybrid AI Chess Coach:
 * Combines (A) Stockfish 17 NNUE Engine Facts + (B) 17-Concept Chess Knowledge System +
 * (C) Local On-Device Quantized AI Runtime (with verified HallucinationGuard & deterministic NLG fallback).
 */
class HybridChessCoach(
    private val engineService: StockfishEngineService,
    private val localAiRuntime: LocalAiRuntime
) {

    suspend fun evaluatePlayedMove(
        boardBefore: ChessBoard,
        move: Move,
        boardAfter: ChessBoard,
        classified: ClassifiedMove,
        analysisBefore: EngineAnalysisResult,
        analysisAfter: EngineAnalysisResult,
        level: CoachExplanationLevel,
        performanceProfile: PerformanceProfile,
        isArabic: Boolean
    ): CoachFeedback {
        val evalBeforePawns = (classified.evalBeforeWhite.centipawns ?: 0) / 100.0
        val evalAfterPawns = (classified.evalAfterWhite.centipawns ?: 0) / 100.0

        val insights = ChessKnowledgeSystem.analyzePositionAndMove(
            boardBefore = boardBefore,
            move = move,
            boardAfter = boardAfter,
            evalBeforePawns = evalBeforePawns,
            evalAfterPawns = evalAfterPawns,
            wpLoss = classified.winProbLoss
        )
        val (neuralFocus, _) = localAiRuntime.scorePedagogicalFocus(insights.featureVector24)
        val primaryConcept = insights.detectedConcepts.first()

        // Format PV moves into readable SAN
        val pvSans = formatPvLineToSan(boardBefore, analysisBefore.lines.firstOrNull()?.pvUciMoves.orEmpty())
        val oppReplyPvSans = formatPvLineToSan(boardAfter, analysisAfter.lines.firstOrNull()?.pvUciMoves.orEmpty())

        // Determine opponent's active threat on boardAfter
        val oppBestReply = oppReplyPvSans.firstOrNull()
        val (threatEn, threatAr) = buildThreatSummary(boardAfter, insights, oppBestReply)
        val (planEn, planAr) = buildStrategicPlan(boardBefore, classified.bestMoveSan, pvSans, primaryConcept)

        // Base deterministic Grandmaster explanation tailored to CoachExplanationLevel
        val (baseEn, baseAr) = synthesizeStructuredExplanation(
            classified = classified,
            insights = insights,
            primaryConcept = primaryConcept,
            pvSans = pvSans,
            oppReplyPvSans = oppReplyPvSans,
            level = level,
            neuralFocusName = neuralFocus.name
        )

        // Optional Local GGUF Language Model refinement (strictly verified by HallucinationGuard!)
        var finalEn = baseEn
        var finalAr = baseAr
        var usedLlm = false

        if (localAiRuntime.isLocalGgufReady()) {
            val allowedSans = (pvSans + oppReplyPvSans + listOfNotNull(classified.moveSan, classified.bestMoveSan)).toSet()
            val langTag = if (isArabic) "Arabic" else "English"
            val prompt = buildGroundedLlmPrompt(classified, primaryConcept, pvSans, threatEn, level, langTag)
            val llmText = localAiRuntime.generateGroundedExplanationOrNull(
                structuredPrompt = prompt,
                boardBefore = boardBefore,
                boardAfter = boardAfter,
                allowedSans = allowedSans,
                whiteEvalPawns = evalAfterPawns,
                profile = performanceProfile
            )
            if (llmText != null) {
                usedLlm = true
                if (isArabic) finalAr = llmText else finalEn = llmText
            }
        }

        val (headEn, headAr) = buildHeadline(classified, primaryConcept)

        return CoachFeedback(
            headlineEn = headEn,
            headlineAr = headAr,
            explanationEn = finalEn,
            explanationAr = finalAr,
            threatDescriptionEn = threatEn,
            threatDescriptionAr = threatAr,
            suggestedPlanEn = planEn,
            suggestedPlanAr = planAr,
            primaryConcept = primaryConcept,
            bestMoveUci = classified.bestMoveUci,
            bestMoveSan = classified.bestMoveSan,
            pvPreviewSan = pvSans.take(6),
            generatedByLocalLlm = usedLlm
        )
    }

    /**
     * Progressive Hint without revealing the exact destination square!
     */
    suspend fun generateHint(board: ChessBoard, isChess960: Boolean): Pair<String, String> {
        val analysis = engineService.analyzeFixed(board.toFen(), depth = 10, multiPv = 2, isChess960 = isChess960)
        val bestUci = analysis.bestMoveUci ?: return (
            "Look for central piece activity." to "ابحث عن تنشيط قطعك نحو المربعات المركزية."
            )
        val bestMove = board.findLegalMoveFromUci(bestUci) ?: return (
            "Improve your least active piece." to "طوّر قطعتك الأقل نشاطًا."
            )
        val movingPiece = board.pieceAt(bestMove.from)
        val after = board.makeMove(bestMove)
        val insights = ChessKnowledgeSystem.analyzePositionAndMove(board, bestMove, after, 0.0, 0.0, 0.0)
        val concept = insights.detectedConcepts.first()
        val pieceEn = movingPiece?.type?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "piece"
        val pieceAr = when (movingPiece?.type) {
            com.shahmat.chess.core.PieceType.PAWN -> "البيدق"
            com.shahmat.chess.core.PieceType.KNIGHT -> "الحصان"
            com.shahmat.chess.core.PieceType.BISHOP -> "الفيل"
            com.shahmat.chess.core.PieceType.ROOK -> "الرخ"
            com.shahmat.chess.core.PieceType.QUEEN -> "الوزير"
            com.shahmat.chess.core.PieceType.KING -> "الملك"
            null -> "إحدى قطعك"
        }
        val fromAlg = bestMove.from.toAlgebraic()
        val en = "Coach Hint: Activate your $pieceEn on $fromAlg focusing on ${concept.titleEn} (${concept.principleEn})"
        val ar = "تلميح المدرب: فكّر في تحريك $pieceAr من المربع $fromAlg لتطبيق فكرة «${concept.titleAr}»."
        return en to ar
    }

    /**
     * Find the Threat: evaluates what the opponent threatens if given the move right now!
     */
    suspend fun findOpponentThreat(board: ChessBoard): Pair<String, String> {
        // Flip sideToMove in FEN safely (if current side is not in check) to see opponent's direct threat!
        val parts = board.toFen().split(" ").toMutableList()
        if (!board.isInCheck() && parts.size >= 4) {
            parts[1] = if (board.sideToMove == PieceColor.WHITE) "b" else "w"
            parts[3] = "-"
        }
        val flippedFen = parts.joinToString(" ")
        val oppBoard = runCatching { ChessBoard.fromFen(flippedFen, board.isChess960) }.getOrDefault(board)
        val res = engineService.analyzeFixed(oppBoard.toFen(), depth = 9, multiPv = 1, isChess960 = board.isChess960)
        val threatUci = res.bestMoveUci
        val threatMove = threatUci?.let { oppBoard.findLegalMoveFromUci(it) }
        if (threatMove == null) {
            return "No immediate tactical threat; focus on improving your position." to
                "لا يوجد تهديد تكتيكي فوري؛ ركّز على تطوير انتشار قطعك وتأمين الملك."
        }
        val threatSan = SanPgnCodec.moveToSan(oppBoard, threatMove)
        val isCap = oppBoard.pieceAt(threatMove.to) != null
        val en = if (isCap) {
            "Watch out! Your opponent threatens $threatSan, targeting ${threatMove.to.toAlgebraic()}."
        } else {
            "Opponent's main plan is $threatSan (${res.primaryEval.formattedString()}). Prepare prophylaxis!"
        }
        val ar = if (isCap) {
            "انتبه! يهدد خصمك بلعب $threatSan واقتناص المربع ${threatMove.to.toAlgebraic()}."
        } else {
            "خطة الخصم القادمة هي $threatSan (التقييم ${res.primaryEval.formattedString()})؛ استعد لإبطالها!"
        }
        return en to ar
    }

    /**
     * Ask Coach: Answers free-form natural questions in Arabic or English grounded in live Stockfish analysis!
     */
    suspend fun answerFreeQuestion(
        question: String,
        board: ChessBoard,
        isArabic: Boolean
    ): String {
        val analysis = engineService.analyzeFixed(board.toFen(), depth = 11, multiPv = 3, isChess960 = board.isChess960)
        val topPv = analysis.lines.firstOrNull()
        val bestMove = analysis.bestMoveUci?.let { board.findLegalMoveFromUci(it) }
        val bestSan = bestMove?.let { SanPgnCodec.moveToSan(board, it) } ?: "—"
        val secondMove = analysis.lines.getOrNull(1)?.pvUciMoves?.firstOrNull()?.let { board.findLegalMoveFromUci(it) }
        val secondSan = secondMove?.let { SanPgnCodec.moveToSan(board, it) }
        val pvSans = formatPvLineToSan(board, topPv?.pvUciMoves.orEmpty()).take(5)
        val afterBest = bestMove?.let { board.makeMove(it) } ?: board
        val insights = ChessKnowledgeSystem.analyzePositionAndMove(board, bestMove, afterBest, 0.0, 0.0, 0.0)
        val concept = insights.detectedConcepts.first()
        val evalWhite = analysis.primaryEval.toWhitePerspective(board.sideToMove).formattedString()

        val q = question.lowercase()
        val asksThreat = q.contains("تهديد") || q.contains("خطر") || q.contains("threat") || q.contains("danger")
        val asksKing = q.contains("ملك") || q.contains("تبييت") || q.contains("king") || q.contains("castle") || q.contains("safe")
        val asksPlan = q.contains("خط") || q.contains("افضل") || q.contains("أفضل") || q.contains("ماذا") || q.contains("plan") || q.contains("best") || q.contains("should")

        if (asksThreat) {
            val (tEn, tAr) = findOpponentThreat(board)
            return if (isArabic) "$tAr أفضل رد وقائي هو $bestSan." else "$tEn Best prophylactic reply: $bestSan."
        }
        if (asksKing) {
            val inChk = board.isInCheck()
            return if (isArabic) {
                if (inChk) "ملكك في حالة كش الآن! النقلة الدقيقة للتأمين هي $bestSan."
                else "لتعزيز أمان الملك في هذا الوضع (التقييم $evalWhite)، ينصح المحرك بالنقلة $bestSan مع الانتباه لفكرة «${concept.titleAr}»."
            } else {
                if (inChk) "Your King is currently in check! Play $bestSan immediately."
                else "Regarding King Safety (Eval $evalWhite): the strongest continuation is $bestSan, guided by ${concept.titleEn}."
            }
        }
        return if (isArabic) {
            buildString {
                append("تقييم الوضع الحالي هو $evalWhite. ")
                append("أقوى نقلة لك هي $bestSan لأنها تخدم مبدأ «${concept.titleAr}»: ${concept.principleAr} ")
                if (pvSans.size >= 2) append("الخط الرئيسي المتوقع: ${pvSans.joinToString(" ← ")}. ")
                if (secondSan != null) append("ومن البدائل الممكنة أيضًا $secondSan.")
            }
        } else {
            buildString {
                append("Current evaluation is $evalWhite. ")
                append("Your strongest continuation is $bestSan, applying ${concept.titleEn}: ${concept.principleEn} ")
                if (pvSans.size >= 2) append("Main line: ${pvSans.joinToString(" -> ")}. ")
                if (secondSan != null) append("Alternative candidate: $secondSan.")
            }
        }
    }

    private fun buildHeadline(classified: ClassifiedMove, concept: ChessConcept): Pair<String, String> {
        return when (classified.category) {
            MoveCategory.BRILLIANT -> "Brilliant Sacrifice (!!) — ${concept.titleEn}" to "تضحية بارعة (!!) — ${concept.titleAr}"
            MoveCategory.GREAT -> "Great Find (!) — ${concept.titleEn}" to "نقلة رائعة (!) — ${concept.titleAr}"
            MoveCategory.BEST -> "Best Move — ${concept.titleEn}" to "أفضل نقلة — ${concept.titleAr}"
            MoveCategory.BOOK -> "Theoretical Book Move" to "نقلة نظرية من كتاب الافتتاحيات"
            MoveCategory.EXCELLENT -> "Excellent Move — ${concept.titleEn}" to "نقلة ممتازة — ${concept.titleAr}"
            MoveCategory.GOOD -> "Solid Move — ${concept.titleEn}" to "نقلة جيدة — ${concept.titleAr}"
            MoveCategory.FORCED -> "Forced Response" to "نقلة إجبارية وحيدة"
            MoveCategory.INACCURACY -> "Slight Inaccuracy (?!)" to "عدم دقة طفيف (?!)"
            MoveCategory.MISTAKE -> "Tactical/Positional Mistake (?)" to "خطأ مؤثر (?)"
            MoveCategory.MISS -> "Missed Tactical Opportunity" to "فرصة تكتيكية ضائعة"
            MoveCategory.BLUNDER -> "Critical Blunder (??)" to "خطأ فادح (??)"
        }
    }

    private fun buildThreatSummary(
        boardAfter: ChessBoard,
        insights: BoardConceptInsights,
        oppBestReplySan: String?
    ): Pair<String, String> {
        if (insights.hangingFriendlySquares.isNotEmpty()) {
            val sq = insights.hangingFriendlySquares.first().toAlgebraic()
            val p = boardAfter.pieceAt(insights.hangingFriendlySquares.first())?.type?.name?.lowercase() ?: "piece"
            return "Alert: Your $p on $sq is undefended! Opponent can reply ${oppBestReplySan ?: "immediately"}." to
                "انتبه! تركت قطعتك في المربع $sq دون حماية، وقد يستغل الخصم ذلك بلعب ${oppBestReplySan ?: "الرد المباشر"}."
        }
        if (oppBestReplySan != null) {
            return "Opponent's strongest counter-idea is $oppBestReplySan." to
                "أقوى رد متوقع لخصمك الآن هو $oppBestReplySan."
        }
        return "Position is tactically stable." to "لا توجد تهديدات فورية خطيرة في هذه اللحظة."
    }

    private fun buildStrategicPlan(
        boardBefore: ChessBoard,
        bestSan: String?,
        pvSans: List<String>,
        concept: ChessConcept
    ): Pair<String, String> {
        val lineStr = pvSans.take(4).joinToString(" ")
        val en = if (bestSan != null) {
            "Recommended plan: $bestSan (${concept.titleEn}) — continuation: $lineStr"
        } else {
            "Focus on ${concept.titleEn}: ${concept.principleEn}"
        }
        val ar = if (bestSan != null) {
            "الخطة المثلى: لعب $bestSan لتفعيل «${concept.titleAr}» — الخط المقترح: $lineStr"
        } else {
            "ركّز على «${concept.titleAr}»: ${concept.principleAr}"
        }
        return en to ar
    }

    private fun synthesizeStructuredExplanation(
        classified: ClassifiedMove,
        insights: BoardConceptInsights,
        primaryConcept: ChessConcept,
        pvSans: List<String>,
        oppReplyPvSans: List<String>,
        level: CoachExplanationLevel,
        neuralFocusName: String
    ): Pair<String, String> {
        val isPositive = classified.category in setOf(
            MoveCategory.BRILLIANT, MoveCategory.GREAT, MoveCategory.BEST,
            MoveCategory.EXCELLENT, MoveCategory.GOOD, MoveCategory.BOOK, MoveCategory.FORCED
        )
        val evalAfterStr = classified.evalAfterWhite.formattedString()
        val detailNoteEn = buildPositionSpecificDetail(insights, isArabic = false)
        val detailNoteAr = buildPositionSpecificDetail(insights, isArabic = true)

        return when (level) {
            CoachExplanationLevel.BEGINNER -> {
                if (isPositive) {
                    "Well played! ${classified.moveSan} supports ${primaryConcept.titleEn.lowercase()} and keeps your pieces coordinated. $detailNoteEn".trim() to
                        "ممتاز! النقلة ${classified.moveSan} تدعم «${primaryConcept.titleAr}» وتحافظ على سلامة وتناغم قطعك. $detailNoteAr".trim()
                } else {
                    val hangMsgEn = if (insights.hangingFriendlySquares.isNotEmpty()) {
                        "Watch out—you left ${insights.hangingFriendlySquares.first().toAlgebraic()} undefended! "
                    } else ""
                    val hangMsgAr = if (insights.hangingFriendlySquares.isNotEmpty()) {
                        "انتبه، لقد تركت المربع ${insights.hangingFriendlySquares.first().toAlgebraic()} دون حماية! "
                    } else ""
                    "${hangMsgEn}Playing ${classified.bestMoveSan ?: "a safer developing move"} was stronger here.".trim() to
                        "${hangMsgAr}كان من الأفضل لعب ${classified.bestMoveSan ?: "نقلة آمنة"} لحماية موقفك.".trim()
                }
            }
            CoachExplanationLevel.INTERMEDIATE -> {
                val en = "${classified.reasonEn} Key theme: ${primaryConcept.titleEn} — ${primaryConcept.principleEn} $detailNoteEn".trim()
                val ar = "${classified.reasonAr} الفكرة المحورية هنا هي «${primaryConcept.titleAr}»: ${primaryConcept.principleAr} $detailNoteAr".trim()
                en to ar
            }
            CoachExplanationLevel.ADVANCED -> {
                val oppLine = oppReplyPvSans.take(3).joinToString(" ")
                val en = "${classified.reasonEn} Evaluation shifts to $evalAfterStr. Concept: ${primaryConcept.titleEn}. $detailNoteEn " +
                    if (oppLine.isNotEmpty()) "Opponent can respond with $oppLine." else ""
                val ar = "${classified.reasonAr} أصبح تقييم الموقف $evalAfterStr وفق مبدأ «${primaryConcept.titleAr}». $detailNoteAr " +
                    if (oppLine.isNotEmpty()) "يمكن للخصم الآن الرد عبر السلسلة: $oppLine." else ""
                en.trim() to ar.trim()
            }
            CoachExplanationLevel.EXPERT -> {
                val bestLine = pvSans.take(5).joinToString(" ")
                val oppLine = oppReplyPvSans.take(5).joinToString(" ")
                val wpPct = String.format("%.1f%%", classified.winProbLoss * 100.0)
                val en = "[Heuristic Focus: $neuralFocusName | ΔWP: -$wpPct | Eval: $evalAfterStr] ${classified.reasonEn} $detailNoteEn " +
                    "Principal variation: $bestLine. Counter-variation after ${classified.moveSan}: $oppLine."
                val ar = "[تركيز التحليل الاستدلالي: ${primaryConcept.titleAr} | فرق احتمالية الفوز: -$wpPct | التقييم: $evalAfterStr] " +
                    "${classified.reasonAr} $detailNoteAr الخط الرئيسي الأفضل: ($bestLine)، والرد التكتيكي بعد نقلتك: ($oppLine)."
                en.trim() to ar.trim()
            }
        }
    }

    private fun buildPositionSpecificDetail(insights: BoardConceptInsights, isArabic: Boolean): String {
        if (insights.overloadedEnemySquares.isNotEmpty()) {
            val sq = insights.overloadedEnemySquares.first().toAlgebraic()
            return if (isArabic) "توجد قطعة معادية مثقلة بالمهام الدفاعية في المربع $sq."
            else "Notice the overloaded enemy defender on $sq."
        }
        if (insights.passedPawnSquares.isNotEmpty()) {
            val sq = insights.passedPawnSquares.first().toAlgebraic()
            return if (isArabic) "البيدق السالك في $sq يمنحك ورقة رابحة بعيدة المدى."
            else "Your passed pawn on $sq creates a lasting promotion asset."
        }
        if (insights.hangingEnemySquares.isNotEmpty()) {
            val sq = insights.hangingEnemySquares.first().toAlgebraic()
            return if (isArabic) "قطعة الخصم في $sq غير محمية حاليًا."
            else "Opponent's piece on $sq is currently loose."
        }
        return ""
    }

    private fun buildGroundedLlmPrompt(
        classified: ClassifiedMove,
        concept: ChessConcept,
        pvSans: List<String>,
        threatEn: String,
        level: CoachExplanationLevel,
        language: String
    ): String = buildString {
        appendLine("You are SHAHMAT Grandmaster Chess Coach. Explain ONLY the verified Stockfish facts below in $language (${level.name}).")
        appendLine("STRICT RULE: Do NOT mention any move outside PlayedMove, BestMove, and PrincipalVariation.")
        appendLine("PlayedMove: ${classified.moveSan} (${classified.category.titleEn})")
        appendLine("BestMove: ${classified.bestMoveSan ?: classified.moveSan}")
        appendLine("EvalAfterWhite: ${classified.evalAfterWhite.formattedString()}")
        appendLine("Concept: ${concept.titleEn} - ${concept.principleEn}")
        appendLine("Threat: $threatEn")
        appendLine("PrincipalVariation: ${pvSans.take(4).joinToString(" ")}")
        append("Coach Explanation ($language): ")
    }

    fun formatPvLineToSan(startBoard: ChessBoard, uciMoves: List<String>): List<String> {
        var b = startBoard
        val out = mutableListOf<String>()
        for (u in uciMoves) {
            val mv = b.findLegalMoveFromUci(u) ?: break
            out.add(SanPgnCodec.moveToSan(b, mv))
            b = b.makeMove(mv)
        }
        return out
    }
}
