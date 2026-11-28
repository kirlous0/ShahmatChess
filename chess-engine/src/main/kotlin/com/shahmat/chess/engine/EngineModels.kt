package com.shahmat.chess.engine

import com.shahmat.chess.core.PieceColor
import kotlinx.serialization.Serializable
import kotlin.math.exp

@Serializable
data class EvalScore(
    val centipawns: Int? = null,
    val mateInMoves: Int? = null
) {
    /**
     * Converts engine score (from sideToMove perspective) to White's perspective.
     */
    fun toWhitePerspective(sideToMove: PieceColor): EvalScore {
        val sign = if (sideToMove == PieceColor.WHITE) 1 else -1
        return EvalScore(
            centipawns = centipawns?.let { it * sign },
            mateInMoves = mateInMoves?.let { it * sign }
        )
    }

    fun formattedString(): String {
        if (mateInMoves != null) {
            return if (mateInMoves >= 0) "+M$mateInMoves" else "-M${-mateInMoves}"
        }
        val cp = centipawns ?: 0
        val pawns = cp / 100.0
        return if (cp >= 0) String.format("+%.2f", pawns) else String.format("%.2f", pawns)
    }

    /**
     * Win probability [0.0 .. 1.0] from the perspective of this score's owner.
     * Calibrated logistic fishtest curve: 1 / (1 + exp(-0.00368208 * cp)).
     */
    fun winProbability(): Double {
        if (mateInMoves != null) {
            return when {
                mateInMoves > 0 -> (1.0 - 0.001 * mateInMoves.coerceAtMost(30)).coerceIn(0.96, 0.999)
                mateInMoves < 0 -> (0.001 * (-mateInMoves).coerceAtMost(30)).coerceIn(0.001, 0.04)
                else -> 0.0
            }
        }
        val cp = (centipawns ?: 0).coerceIn(-4000, 4000)
        return 1.0 / (1.0 + exp(-0.00368208 * cp))
    }
}

@Serializable
data class WdlProbabilities(
    val winPermille: Int,
    val drawPermille: Int,
    val lossPermille: Int
) {
    val winPct: Float get() = winPermille / 10f
    val drawPct: Float get() = drawPermille / 10f
    val lossPct: Float get() = lossPermille / 10f
}

@Serializable
data class PrincipalVariation(
    val multiPvRank: Int,
    val depth: Int,
    val selDepth: Int,
    val score: EvalScore,
    val wdl: WdlProbabilities? = null,
    val pvUciMoves: List<String>,
    val nodes: Long = 0L,
    val nps: Long = 0L,
    val timeMs: Long = 0L
)

@Serializable
data class EngineAnalysisResult(
    val fen: String,
    val depthReached: Int,
    val bestMoveUci: String?,
    val ponderMoveUci: String?,
    val lines: List<PrincipalVariation>
) {
    val primaryEval: EvalScore
        get() = lines.firstOrNull()?.score ?: EvalScore(centipawns = 0)
}

@Serializable
enum class BotPersonality(
    val titleEn: String,
    val titleAr: String,
    val descEn: String,
    val descAr: String
) {
    BALANCED(
        "Balanced Player", "لاعب متوازن",
        "Harmonious blend of positional soundness and tactical calculation.",
        "مزيج متناغم بين الصلابة الاستراتيجية والحساب التكتيكي الدقيق."
    ),
    AGGRESSIVE_ATTACKER(
        "Aggressive Attacker", "مهاجم شرس",
        "Prioritizes king-zone attacks, sacrifices, checks, and open tactical clashes.",
        "يفضل الهجوم المباشر على الملك والتضحيات وفتح الخطوط الهجومية."
    ),
    DEFENSIVE_PLAYER(
        "Defensive Player", "مدافع صلب",
        "Fortifies king safety, neutralizes threats, and simplifies when ahead.",
        "يحصّن الملك ويحيّد تهديدات الخصم ويبسط الموقف عند التفوق."
    ),
    POSITIONAL_PLAYER(
        "Positional Player", "أستاذ استراتيجي",
        "Values outposts, healthy pawn structures, space, and long-term pressure.",
        "يركز على مربعات الارتكاز وهيكل البيادق السليم والضغط بعيد المدى."
    ),
    TACTICAL_MASTER(
        "Tactical Master", "سيد التكتيك",
        "Searches sharper forcing lines, forks, pins, and complex combinations.",
        "يبحث عن الخطوط الإجبارية الحادة والشوكات والتركيبات التكتيكية."
    ),
    ENDGAME_SPECIALIST(
        "Endgame Specialist", "خبير النهايات",
        "Steers into simplified technical endgames and converts small edges cleanly.",
        "يتجه نحو النهايات التقنية ويحول الأفضليات الطفيفة بدقة عالية."
    ),
    OPENING_SPECIALIST(
        "Opening Specialist", "خبير الافتتاحيات",
        "Deep theoretical book knowledge with principled classical development.",
        "معرفة نظرية عميقة بالافتتاحيات وانتشار كلاسيكي منضبط."
    ),
    ADAPTIVE_OPPONENT(
        "Adaptive Opponent", "خصم متكيّف ذكي",
        "Continuously adapts strength and style to your mistakes and win streak.",
        "يكيّف قوته وأسلوبه تلقائيًا وفق مستواك وأخطائك المتكررة."
    ),
    RANDOMIZED_BEGINNER(
        "Randomized Beginner", "مبتدئ عفوي",
        "Plays spontaneous novice moves with realistic tunnel-vision oversights.",
        "يلعب نقلات عفوية تحاكي أنماط تفكير وهفوات اللاعبين الجدد."
    ),
    HUMAN_LIKE_OPPONENT(
        "Human-like Opponent", "خصم بشري طبيعي",
        "Natural move pacing, practical decisions, and human-style calculation.",
        "إيقاع تفكير طبيعي وقرارات عملية تحاكي أسلوب اللعب البشري."
    )
}

@Serializable
enum class RatingConfidenceBadge(val labelEn: String, val labelAr: String) {
    VERIFIED_BENCHMARK("Local Self-Play Calibrated", "معاير محليًا (اختبار محرك ذاتي)"),
    ESTIMATED_CALIBRATED("Local Estimated Strength", "قوة محلية مقدّرة (غير رسمية)"),
    TARGET_STRENGTH("Target Bot Level", "مستوى مستهدف للمحرك")
}

@Serializable
data class CalibratedTierEntry(
    val targetElo: Int,
    val verifiedElo: Int,
    val ci95: Int,
    val ratingType: String,
    val matchup: String = ""
)

@Serializable
data class EloCalibrationReport(
    val engine: String,
    val methodology: String,
    val durationSeconds: Double = 0.0,
    val totalGamesPlayed: Int = 112,
    val tiers: List<CalibratedTierEntry>
)

@Serializable
data class BotConfig(
    val targetElo: Int = 1200,
    val personality: BotPersonality = BotPersonality.HUMAN_LIKE_OPPONENT,
    val thinkTimeMs: Int = 900,
    val botNameEn: String = "SHAHMAT Challenger",
    val botNameAr: String = "متحدي شهمات"
) {
    fun tierLabel(isArabic: Boolean): String = when (targetElo) {
        in 100..399 -> if (isArabic) "مبتدئ جدًا (100–400)" else "Novice (100–400)"
        in 400..799 -> if (isArabic) "مبتدئ (400–800)" else "Beginner (400–800)"
        in 800..1199 -> if (isArabic) "متوسط منخفض (800–1200)" else "Lower Intermediate (800–1200)"
        in 1200..1599 -> if (isArabic) "متوسط (1200–1600)" else "Intermediate (1200–1600)"
        in 1600..1999 -> if (isArabic) "متقدم (1600–2000)" else "Advanced (1600–2000)"
        in 2000..2399 -> if (isArabic) "خبير (2000–2400)" else "Expert (2000–2400)"
        in 2400..2799 -> if (isArabic) "ماستر (2400–2800)" else "Master (2400–2800)"
        else -> if (isArabic) "محرك احترافي (2800–3200)" else "Pro Engine (2800–3200)"
    }
}
