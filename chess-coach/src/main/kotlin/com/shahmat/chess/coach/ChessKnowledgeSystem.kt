package com.shahmat.chess.coach

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.Piece
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.PieceType
import com.shahmat.chess.core.Square
import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * 19 Grandmaster Tactical, Strategic & Endgame Concepts (Part 11):
 * Covers pins, forks, discovered attacks, skewers, deflections, overloaded pieces,
 * weak squares, king safety, passed pawns, endgame technique, tactical opportunities,
 * and positional structures.
 */
@Serializable
enum class ChessConcept(
    val titleEn: String,
    val titleAr: String,
    val principleEn: String,
    val principleAr: String
) {
    FORK(
        "Fork", "الشوكة التكتيكية",
        "One piece attacks two or more valuable enemy targets simultaneously.",
        "قطعة واحدة تهاجم هدفين ثمينين أو أكثر للخصم في نفس اللحظة."
    ),
    PIN(
        "Pin", "الربط التكتيكي",
        "An attacked piece cannot move without exposing a higher-value piece or the King behind it.",
        "قطعة مقيّدة لا تستطيع التحرك دون كشف الملك أو قطعة أثمن خلفها."
    ),
    SKEWER(
        "Skewer", "السيخ التكتيكي",
        "A line attack hits a high-value piece first, forcing it to move and exposing the piece behind it.",
        "هجوم خطي يصيب قطعة عالية القيمة أولًا فيجبرها على الابتعاد وكشف ما وراءها."
    ),
    DISCOVERED_ATTACK(
        "Discovered Attack", "الهجوم المكشوف",
        "Moving a front piece unveils a hidden line attack from a Rook, Bishop, or Queen.",
        "تحريك قطعة أمامية يكشف خط هجوم مخفي من رخ أو فيل أو وزير."
    ),
    DOUBLE_CHECK(
        "Double Check", "الكش المزدوج",
        "Two pieces check the enemy King simultaneously, forcing the King itself to move.",
        "قطعتان توجهان كشًا للملك معًا، مما يجبر الملك نفسه على التحرك."
    ),
    DEFLECTION(
        "Deflection", "الإلهاء والإبعاد",
        "Forcing a key defending piece away from a critical square or piece it protects.",
        "إجبار القطعة المدافعة الأساسية على ترك المربع الحيوي الذي تحميه."
    ),
    OVERLOADED_PIECE(
        "Overloaded Piece", "القطعة المثقلة بالمهام",
        "A single defender is tasked with protecting two attacked targets at once and cannot hold both.",
        "قطعة مدافعة وحيدة تتحمل عبء حماية هدفين مهددين معًا، فلا تستطيع إنقاذهما في آنٍ واحد."
    ),
    ATTRACTION(
        "Attraction", "الاستدراج",
        "Luring the enemy King or a valuable piece onto an exposed tactical square.",
        "استدراج ملك الخصم أو قطعة ثمينة إلى مربع مكشوف لتنفيذ ضربة حاسمة."
    ),
    ZWISCHENZUG(
        "Zwischenzug (In-Between Move)", "النقلة البينية (زفيشنزوغ)",
        "Inserting a forcing check or threat before making an expected recapture.",
        "إدراج كش أو تهديد إجباري مفاجئ قبل تنفيذ الاسترجاع المتوقع."
    ),
    BACK_RANK_MATE(
        "Back Rank Mate", "مات الصف الأخير",
        "A Rook or Queen mates a King trapped behind its own unmoved pawn shield.",
        "تهديد كش مات بالرخ أو الوزير لملك محصور خلف بيادقه في الصف الأخير."
    ),
    WEAK_SQUARES(
        "Weak Squares", "المربعات الضعيفة",
        "Squares in enemy territory that can no longer be defended by any enemy pawn.",
        "مربعات في معسكر الخصم لم يعد بإمكان أي بيدق الدفاع عنها."
    ),
    OUTPOSTS(
        "Outposts", "مربعات الارتكاز",
        "A protected central/advanced square—ideal for a Knight—immune to enemy pawn attacks.",
        "مربع متقدم محمي ببيدق ولا يستطيع بيدق الخصم طرد الحصان المتمركز فيه."
    ),
    OPEN_FILES(
        "Open Files", "الأعمدة المفتوحة",
        "Files with no pawns where Rooks and Queens penetrate into the 7th and 8th ranks.",
        "أعمدة خالية من البيادق تمنح الرخاخ والوزير طريق التغلغل للصف السابع والثامن."
    ),
    PASSED_PAWN(
        "Passed Pawn", "البيدق السالك",
        "A pawn with no opposing pawns ahead on its file or adjacent files—a potent promotion threat.",
        "بيدق لا يعترض طريقه أي بيدق معادٍ في عموده أو الأعمدة المجاورة ويمثل مشروع ترقية خطير."
    ),
    PAWN_STRUCTURE(
        "Pawn Structure", "هيكل البيادق",
        "Long-term strengths and weaknesses: isolated, doubled, backward, and connected pawns.",
        "نقاط القوة والضعف طويلة الأمد كالبيدق المعزول أو المزدوج أو المتأخر."
    ),
    KING_SAFETY(
        "King Safety", "أمان الملك",
        "Timely castling and keeping an intact pawn shelter in front of the King.",
        "التبييت المبكر والحفاظ على درع البيادق متماسكًا أمام الملك."
    ),
    OPPOSITION(
        "Opposition", "المقابلة في النهايات",
        "Kings face each other with one square between them, forcing the side to move to yield ground.",
        "مواجهة الملكين بمربع فاصل واحد بحيث يُجبر صاحب الدور على إفساح الطريق."
    ),
    ZUGZWANG(
        "Zugzwang", "الزوغزوانغ (إجبار النقلة الخاسرة)",
        "Any legal move available weakens the position—wishing one could pass the turn.",
        "موقف تكون فيه أي نقلة قانونية متاحة ضارة بصاحب الدور وتؤدي لخسارة موقعه."
    ),
    ENDGAME_TECHNIQUE(
        "Endgame Technique", "تقنيات النهايات",
        "Centralize the King, push passed pawns, and place Rooks behind passed pawns.",
        "تفعيل الملك نحو المركز، دفع البيادق السالكة، ووضع الرخ خلف البيدق السالك."
    );

    companion object {
        val ENDGAME_PRINCIPLES: ChessConcept get() = ENDGAME_TECHNIQUE
    }
}

data class BoardConceptInsights(
    val detectedConcepts: List<ChessConcept>,
    val hangingFriendlySquares: List<Square>,
    val hangingEnemySquares: List<Square>,
    val overloadedEnemySquares: List<Square> = emptyList(),
    val passedPawnSquares: List<Square> = emptyList(),
    val featureVector24: FloatArray
)

/**
 * Deterministic Geometric & Structural Chess Knowledge Analyzer.
 * Inspects exact board state before/after a move to extract verified concepts and build
 * the 24-dimensional feature vector for the domain-calibrated heuristic scorer.
 */
object ChessKnowledgeSystem {

    fun analyzePositionAndMove(
        boardBefore: ChessBoard,
        move: Move?,
        boardAfter: ChessBoard,
        evalBeforePawns: Double,
        evalAfterPawns: Double,
        wpLoss: Double
    ): BoardConceptInsights {
        val mover = boardBefore.sideToMove
        val opp = mover.opposite
        val concepts = LinkedHashSet<ChessConcept>()

        val hangingFriendly = mutableListOf<Square>()
        val hangingEnemy = mutableListOf<Square>()
        var nonPawnPieces = 0

        for (idx in 0..63) {
            val sq = Square(idx)
            val p = boardAfter.pieceAt(sq) ?: continue
            if (p.type != PieceType.PAWN && p.type != PieceType.KING) nonPawnPieces++
            if (p.type == PieceType.KING) continue

            val attByOpp = boardAfter.isSquareAttacked(sq, p.color.opposite)
            val defByOwn = boardAfter.isSquareAttacked(sq, p.color)
            if (attByOpp && !defByOwn && p.type.materialCp >= 320) {
                if (p.color == mover) hangingFriendly.add(sq) else hangingEnemy.add(sq)
            }
        }

        val isEndgame = nonPawnPieces <= 6

        if (move != null) {
            val movedPiece = boardAfter.pieceAt(move.to)
            if (boardAfter.isInCheck(opp)) {
                val oppKing = boardAfter.findKing(opp)
                if (oppKing != null) {
                    val attackersCount = countAttackersOfSquare(boardAfter, oppKing, mover)
                    if (attackersCount >= 2) {
                        concepts.add(ChessConcept.DOUBLE_CHECK)
                        concepts.add(ChessConcept.DISCOVERED_ATTACK)
                    } else if (!doesSquareDirectlyAttack(boardAfter, move.to, oppKing)) {
                        concepts.add(ChessConcept.DISCOVERED_ATTACK)
                    }
                }
            }

            if (movedPiece != null) {
                val attackedHighTargets = findSquaresAttackedFrom(boardAfter, move.to, mover).count { sq ->
                    val target = boardAfter.pieceAt(sq)
                    target != null && target.color == opp &&
                        (target.type == PieceType.KING || target.type.materialCp >= 320 || !boardAfter.isSquareAttacked(sq, opp))
                }
                if (attackedHighTargets >= 2) {
                    concepts.add(ChessConcept.FORK)
                }
            }

            val (hasPin, hasSkewer) = detectPinOrSkewer(boardAfter, mover)
            if (hasPin) concepts.add(ChessConcept.PIN)
            if (hasSkewer) concepts.add(ChessConcept.SKEWER)

            if (boardAfter.isInCheck(opp) && boardBefore.pieceAt(move.to) == null && wpLoss < 0.03) {
                if (hangingEnemy.isNotEmpty()) concepts.add(ChessConcept.ZWISCHENZUG)
            }

            val capBefore = boardBefore.pieceAt(move.to)
            if (movedPiece != null && movedPiece.type.materialCp >= 320 &&
                boardAfter.isSquareAttacked(move.to, opp) &&
                (capBefore == null || capBefore.type.materialCp < movedPiece.type.materialCp) &&
                wpLoss <= 0.03
            ) {
                if (boardAfter.isInCheck(opp)) concepts.add(ChessConcept.ATTRACTION)
                else concepts.add(ChessConcept.DEFLECTION)
            }
        }

        // Overloaded defender detection (single enemy piece solely guarding >= 2 attacked enemy targets)
        val overloadedEnemy = detectOverloadedDefenders(boardAfter, opp)
        if (overloadedEnemy.isNotEmpty()) {
            concepts.add(ChessConcept.OVERLOADED_PIECE)
        }

        if (hasBackRankWeakness(boardAfter, opp) || hasBackRankWeakness(boardAfter, mover)) {
            concepts.add(ChessConcept.BACK_RANK_MATE)
        }

        val moverKing = boardAfter.findKing(mover)
        if (!isEndgame && moverKing != null) {
            val uncastledCenter = moverKing.file in 3..4 && boardAfter.fullMoveNumber >= 9
            if (uncastledCenter || move?.isCastling == true) {
                concepts.add(ChessConcept.KING_SAFETY)
            }
        }

        if (hasPieceOnOpenFile(boardAfter, mover)) {
            concepts.add(ChessConcept.OPEN_FILES)
        }

        if (hasKnightOutpost(boardAfter, mover)) {
            concepts.add(ChessConcept.OUTPOSTS)
            concepts.add(ChessConcept.WEAK_SQUARES)
        }

        val passedSquares = findPassedPawnSquares(boardAfter, mover)
        val isolatedCount = countIsolatedPawns(boardAfter, mover)
        if (passedSquares.isNotEmpty()) {
            concepts.add(ChessConcept.PASSED_PAWN)
        }
        if (isolatedCount >= 2) {
            concepts.add(ChessConcept.PAWN_STRUCTURE)
        }

        if (isEndgame) {
            concepts.add(ChessConcept.ENDGAME_TECHNIQUE)
            val wK = boardAfter.findKing(PieceColor.WHITE)
            val bK = boardAfter.findKing(PieceColor.BLACK)
            if (wK != null && bK != null) {
                val df = abs(wK.file - bK.file)
                val dr = abs(wK.rank - bK.rank)
                if ((df == 0 && dr == 2) || (dr == 0 && df == 2)) {
                    concepts.add(ChessConcept.OPPOSITION)
                }
            }
            if (nonPawnPieces <= 2 && boardAfter.generateLegalMoves().size in 1..4 && abs(evalAfterPawns) >= 1.5) {
                concepts.add(ChessConcept.ZUGZWANG)
            }
        }

        if (concepts.isEmpty()) {
            concepts.add(if (isEndgame) ChessConcept.ENDGAME_TECHNIQUE else ChessConcept.PAWN_STRUCTURE)
        }

        val fv = FloatArray(24)
        fv[0] = (evalBeforePawns / 5.0).coerceIn(-1.0, 1.0).toFloat()
        fv[1] = (evalAfterPawns / 5.0).coerceIn(-1.0, 1.0).toFloat()
        fv[2] = (-wpLoss * 3.0).coerceIn(-1.0, 1.0).toFloat()
        fv[3] = (wpLoss * 3.0).coerceIn(0.0, 1.0).toFloat()
        fv[4] = (boardAfter.materialBalanceCp(mover) / 900f).coerceIn(-1f, 1f)
        fv[5] = if (move != null && boardBefore.pieceAt(move.to) != null) 1f else 0f
        fv[6] = if (boardAfter.isInCheck(opp)) 1f else 0f
        fv[7] = if (ChessConcept.ATTRACTION in concepts || ChessConcept.DEFLECTION in concepts) 1f else 0f
        fv[8] = (hangingFriendly.size / 2f).coerceAtMost(1f)
        fv[9] = (hangingEnemy.size / 2f).coerceAtMost(1f)
        fv[10] = if (ChessConcept.FORK in concepts) 1f else 0f
        fv[11] = if (ChessConcept.PIN in concepts || ChessConcept.SKEWER in concepts || ChessConcept.OVERLOADED_PIECE in concepts) 1f else 0f
        fv[12] = if (ChessConcept.DISCOVERED_ATTACK in concepts || ChessConcept.DOUBLE_CHECK in concepts) 1f else 0f
        fv[13] = if (ChessConcept.BACK_RANK_MATE in concepts) 1f else 0f
        fv[14] = if (ChessConcept.KING_SAFETY in concepts) 1f else 0f
        fv[15] = if (move != null && move.to.file in 2..5 && move.to.rank in 2..5) 0.8f else 0.2f
        fv[16] = if (boardAfter.fullMoveNumber <= 10) 0.8f else 0.2f
        fv[17] = if (ChessConcept.OPEN_FILES in concepts) 1f else 0f
        fv[18] = if (ChessConcept.OUTPOSTS in concepts) 1f else 0f
        fv[19] = (isolatedCount / 3f).coerceAtMost(1f)
        fv[20] = (passedSquares.size / 2f).coerceAtMost(1f)
        fv[21] = if (isEndgame) 1f else 0f
        fv[22] = if (ChessConcept.OPPOSITION in concepts || ChessConcept.ZUGZWANG in concepts) 1f else 0f
        fv[23] = if (boardBefore.generateLegalMoves().size == 1) 1f else 0f

        return BoardConceptInsights(
            detectedConcepts = concepts.toList(),
            hangingFriendlySquares = hangingFriendly,
            hangingEnemySquares = hangingEnemy,
            overloadedEnemySquares = overloadedEnemy,
            passedPawnSquares = passedSquares,
            featureVector24 = fv
        )
    }

    private fun detectOverloadedDefenders(board: ChessBoard, defenderColor: PieceColor): List<Square> {
        val attackerColor = defenderColor.opposite
        // Map each defender square -> how many attacked friendly pieces (>=320cp) rely on it as their SOLE defender
        val soleDefenseLoad = HashMap<Square, Int>()
        for (i in 0..63) {
            val targetSq = Square(i)
            val targetPiece = board.pieceAt(targetSq) ?: continue
            if (targetPiece.color != defenderColor || targetPiece.type == PieceType.KING || targetPiece.type.materialCp < 320) continue
            if (!board.isSquareAttacked(targetSq, attackerColor)) continue

            val defenders = mutableListOf<Square>()
            for (dIdx in 0..63) {
                val dSq = Square(dIdx)
                val dPiece = board.pieceAt(dSq) ?: continue
                if (dPiece.color == defenderColor && targetSq in findSquaresAttackedFrom(board, dSq, defenderColor)) {
                    defenders.add(dSq)
                }
            }
            if (defenders.size == 1) {
                val onlyDef = defenders.first()
                soleDefenseLoad[onlyDef] = (soleDefenseLoad[onlyDef] ?: 0) + 1
            }
        }
        return soleDefenseLoad.filterValues { it >= 2 }.keys.sortedBy { it.index }
    }

    private fun findSquaresAttackedFrom(board: ChessBoard, from: Square, color: PieceColor): List<Square> {
        val p = board.pieceAt(from) ?: return emptyList()
        val res = mutableListOf<Square>()
        when (p.type) {
            PieceType.KNIGHT -> {
                for ((df, dr) in arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)) {
                    val nf = from.file + df
                    val nr = from.rank + dr
                    if (nf in 0..7 && nr in 0..7) res.add(Square.of(nf, nr))
                }
            }
            PieceType.PAWN -> {
                val nr = from.rank + (if (color == PieceColor.WHITE) 1 else -1)
                if (nr in 0..7) {
                    if (from.file - 1 >= 0) res.add(Square.of(from.file - 1, nr))
                    if (from.file + 1 <= 7) res.add(Square.of(from.file + 1, nr))
                }
            }
            PieceType.KING -> {
                for (df in -1..1) for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val nf = from.file + df
                    val nr = from.rank + dr
                    if (nf in 0..7 && nr in 0..7) res.add(Square.of(nf, nr))
                }
            }
            else -> {
                val dirs = when (p.type) {
                    PieceType.BISHOP -> arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
                    PieceType.ROOK -> arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
                    else -> arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
                }
                for ((df, dr) in dirs) {
                    var nf = from.file + df
                    var nr = from.rank + dr
                    while (nf in 0..7 && nr in 0..7) {
                        val sq = Square.of(nf, nr)
                        res.add(sq)
                        if (board.pieceAt(sq) != null) break
                        nf += df
                        nr += dr
                    }
                }
            }
        }
        return res
    }

    private fun countAttackersOfSquare(board: ChessBoard, target: Square, attackerColor: PieceColor): Int {
        var count = 0
        for (i in 0..63) {
            val sq = Square(i)
            val p = board.pieceAt(sq) ?: continue
            if (p.color == attackerColor && target in findSquaresAttackedFrom(board, sq, attackerColor)) {
                count++
            }
        }
        return count
    }

    private fun doesSquareDirectlyAttack(board: ChessBoard, from: Square, target: Square): Boolean {
        val p = board.pieceAt(from) ?: return false
        return target in findSquaresAttackedFrom(board, from, p.color)
    }

    private fun detectPinOrSkewer(board: ChessBoard, attacker: PieceColor): Pair<Boolean, Boolean> {
        var foundPin = false
        var foundSkewer = false
        for (i in 0..63) {
            val sq = Square(i)
            val p = board.pieceAt(sq) ?: continue
            if (p.color != attacker) continue
            val dirs = when (p.type) {
                PieceType.BISHOP -> arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
                PieceType.ROOK -> arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
                PieceType.QUEEN -> arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
                else -> continue
            }
            for ((df, dr) in dirs) {
                var nf = sq.file + df
                var nr = sq.rank + dr
                var firstDef: PieceType? = null
                var secondDef: PieceType? = null
                while (nf in 0..7 && nr in 0..7) {
                    val hit = board.pieceAt(nf, nr)
                    if (hit != null) {
                        if (hit.color == attacker) break
                        if (firstDef == null) {
                            firstDef = hit.type
                        } else {
                            secondDef = hit.type
                            break
                        }
                    }
                    nf += df
                    nr += dr
                }
                if (firstDef != null && secondDef != null) {
                    if (secondDef.materialCp > firstDef.materialCp && secondDef.materialCp >= 500) {
                        foundPin = true
                    } else if (firstDef.materialCp > secondDef.materialCp && firstDef.materialCp >= 500) {
                        foundSkewer = true
                    }
                }
            }
        }
        return foundPin to foundSkewer
    }

    private fun hasBackRankWeakness(board: ChessBoard, color: PieceColor): Boolean {
        val backRank = if (color == PieceColor.WHITE) 0 else 7
        val shieldRank = if (color == PieceColor.WHITE) 1 else 6
        val kingSq = board.findKing(color) ?: return false
        if (kingSq.rank != backRank || kingSq.file !in 5..7 && kingSq.file !in 0..2) return false
        val blockedEscape = (-1..1).all { df ->
            val f = kingSq.file + df
            f !in 0..7 || board.pieceAt(f, shieldRank)?.color == color
        }
        val enemyHasMajor = (0..63).any {
            val p = board.pieceAt(Square(it))
            p != null && p.color == color.opposite && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)
        }
        return blockedEscape && enemyHasMajor
    }

    private fun hasPieceOnOpenFile(board: ChessBoard, color: PieceColor): Boolean {
        for (f in 0..7) {
            val hasPawns = (0..7).any { r -> board.pieceAt(f, r)?.type == PieceType.PAWN }
            if (!hasPawns) {
                val hasMajor = (0..7).any { r ->
                    val p = board.pieceAt(f, r)
                    p != null && p.color == color && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)
                }
                if (hasMajor) return true
            }
        }
        return false
    }

    private fun hasKnightOutpost(board: ChessBoard, color: PieceColor): Boolean {
        val outpostRanks = if (color == PieceColor.WHITE) 3..5 else 2..4
        for (f in 2..5) {
            for (r in outpostRanks) {
                val p = board.pieceAt(f, r)
                if (p?.color == color && p.type == PieceType.KNIGHT) {
                    val checkRanks = if (color == PieceColor.WHITE) (r + 1)..6 else 1 until r
                    val enemyPawnCanAttack = checkRanks.any { er ->
                        (f - 1 >= 0 && board.pieceAt(f - 1, er) == Piece(color.opposite, PieceType.PAWN)) ||
                            (f + 1 <= 7 && board.pieceAt(f + 1, er) == Piece(color.opposite, PieceType.PAWN))
                    }
                    if (!enemyPawnCanAttack) return true
                }
            }
        }
        return false
    }

    private fun findPassedPawnSquares(board: ChessBoard, color: PieceColor): List<Square> {
        val passed = mutableListOf<Square>()
        for (f in 0..7) {
            for (r in 1..6) {
                if (board.pieceAt(f, r) == Piece(color, PieceType.PAWN)) {
                    val aheadRanks = if (color == PieceColor.WHITE) (r + 1)..6 else 1 until r
                    val blocked = aheadRanks.any { er ->
                        (-1..1).any { df ->
                            val ef = f + df
                            ef in 0..7 && board.pieceAt(ef, er) == Piece(color.opposite, PieceType.PAWN)
                        }
                    }
                    if (!blocked) passed.add(Square.of(f, r))
                }
            }
        }
        return passed
    }

    private fun countIsolatedPawns(board: ChessBoard, color: PieceColor): Int {
        var isolated = 0
        for (f in 0..7) {
            val ownOnFile = (1..6).count { r -> board.pieceAt(f, r) == Piece(color, PieceType.PAWN) }
            if (ownOnFile > 0) {
                val neighborLeft = f > 0 && (1..6).any { r -> board.pieceAt(f - 1, r) == Piece(color, PieceType.PAWN) }
                val neighborRight = f < 7 && (1..6).any { r -> board.pieceAt(f + 1, r) == Piece(color, PieceType.PAWN) }
                if (!neighborLeft && !neighborRight) isolated += ownOnFile
            }
        }
        return isolated
    }
}
