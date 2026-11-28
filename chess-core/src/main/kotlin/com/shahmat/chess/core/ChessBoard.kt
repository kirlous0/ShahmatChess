package com.shahmat.chess.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, immutable FIDE + Chess960 legal Chess Rules Core.
 * Zero UI or Android dependencies; serves as mathematical ground truth alongside Stockfish.
 */
data class ChessBoard(
    private val squares: List<Piece?>,
    val sideToMove: PieceColor = PieceColor.WHITE,
    val castlingRights: CastlingRights = CastlingRights(),
    val enPassantTarget: Square? = null,
    val halfMoveClock: Int = 0,
    val fullMoveNumber: Int = 1,
    val isChess960: Boolean = false,
    val positionCounts: Map<String, Int> = emptyMap()
) {
    init {
        require(squares.size == 64) { "Board must have 64 squares" }
    }

    fun pieceAt(sq: Square): Piece? = squares[sq.index]
    fun pieceAt(file: Int, rank: Int): Piece? =
        if (file in 0..7 && rank in 0..7) squares[(rank shl 3) or file] else null

    fun findKing(color: PieceColor): Square? {
        for (i in 0..63) {
            val p = squares[i]
            if (p != null && p.color == color && p.type == PieceType.KING) {
                return Square(i)
            }
        }
        return null
    }

    fun isInCheck(color: PieceColor = sideToMove): Boolean {
        val kingSq = findKing(color) ?: return false
        return isSquareAttacked(kingSq, color.opposite)
    }

    fun isSquareAttacked(target: Square, byColor: PieceColor): Boolean {
        val tf = target.file
        val tr = target.rank

        // 1. Pawn attacks
        val pawnRank = if (byColor == PieceColor.WHITE) tr - 1 else tr + 1
        if (pawnRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val p = pieceAt(pf, pawnRank)
                    if (p?.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // 2. Knight attacks
        val knightOffsets = arrayOf(
            -2 to -1, -2 to 1, -1 to -2, -1 to 2,
            1 to -2, 1 to 2, 2 to -1, 2 to 1
        )
        for ((df, dr) in knightOffsets) {
            val p = pieceAt(tf + df, tr + dr)
            if (p?.color == byColor && p.type == PieceType.KNIGHT) return true
        }

        // 3. King adjacency
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val p = pieceAt(tf + df, tr + dr)
                if (p?.color == byColor && p.type == PieceType.KING) return true
            }
        }

        // 4. Orthogonal rays (Rook / Queen)
        val orthoDirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((df, dr) in orthoDirs) {
            var f = tf + df
            var r = tr + dr
            while (f in 0..7 && r in 0..7) {
                val p = pieceAt(f, r)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                f += df
                r += dr
            }
        }

        // 5. Diagonal rays (Bishop / Queen)
        val diagDirs = arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        for ((df, dr) in diagDirs) {
            var f = tf + df
            var r = tr + dr
            while (f in 0..7 && r in 0..7) {
                val p = pieceAt(f, r)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                f += df
                r += dr
            }
        }
        return false
    }

    fun generateLegalMoves(): List<Move> {
        val pseudo = mutableListOf<Move>()
        for (i in 0..63) {
            val p = squares[i] ?: continue
            if (p.color != sideToMove) continue
            val from = Square(i)
            when (p.type) {
                PieceType.PAWN -> generatePawnMoves(from, p.color, pseudo)
                PieceType.KNIGHT -> generateKnightMoves(from, p.color, pseudo)
                PieceType.BISHOP -> generateSlidingMoves(from, p.color, arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1), pseudo)
                PieceType.ROOK -> generateSlidingMoves(from, p.color, arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1), pseudo)
                PieceType.QUEEN -> generateSlidingMoves(
                    from,
                    p.color,
                    arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1),
                    pseudo
                )
                PieceType.KING -> {
                    generateKingStepMoves(from, p.color, pseudo)
                    generateCastlingMoves(from, p.color, pseudo)
                }
            }
        }

        // Filter strictly for king safety after move execution
        return pseudo.filter { mv ->
            val next = applyUnchecked(mv)
            !next.isInCheck(sideToMove)
        }
    }

    private fun generatePawnMoves(from: Square, color: PieceColor, out: MutableList<Move>) {
        val dir = if (color == PieceColor.WHITE) 1 else -1
        val startRank = if (color == PieceColor.WHITE) 1 else 6
        val promoRank = if (color == PieceColor.WHITE) 7 else 0
        val f = from.file
        val r = from.rank
        val nr = r + dir
        if (nr !in 0..7) return

        val promotions = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

        // Single push
        if (pieceAt(f, nr) == null) {
            val to = Square.of(f, nr)
            if (nr == promoRank) {
                for (pr in promotions) out.add(Move(from, to, promotion = pr))
            } else {
                out.add(Move(from, to))
                // Double push from starting rank
                val nnr = r + 2 * dir
                if (r == startRank && pieceAt(f, nnr) == null) {
                    out.add(Move(from, Square.of(f, nnr)))
                }
            }
        }

        // Captures & En Passant
        for (df in intArrayOf(-1, 1)) {
            val nf = f + df
            if (nf !in 0..7) continue
            val to = Square.of(nf, nr)
            val target = pieceAt(to)
            if (target != null && target.color != color) {
                if (nr == promoRank) {
                    for (pr in promotions) out.add(Move(from, to, promotion = pr))
                } else {
                    out.add(Move(from, to))
                }
            } else if (enPassantTarget == to) {
                val capturedPawnSq = Square.of(nf, r)
                val capPiece = pieceAt(capturedPawnSq)
                if (capPiece != null && capPiece.color != color && capPiece.type == PieceType.PAWN) {
                    out.add(Move(from, to, isEnPassant = true))
                }
            }
        }
    }

    private fun generateKnightMoves(from: Square, color: PieceColor, out: MutableList<Move>) {
        val offsets = arrayOf(
            -2 to -1, -2 to 1, -1 to -2, -1 to 2,
            1 to -2, 1 to 2, 2 to -1, 2 to 1
        )
        for ((df, dr) in offsets) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..7 && nr in 0..7) {
                val target = pieceAt(nf, nr)
                if (target == null || target.color != color) {
                    out.add(Move(from, Square.of(nf, nr)))
                }
            }
        }
    }

    private fun generateSlidingMoves(
        from: Square,
        color: PieceColor,
        dirs: Array<Pair<Int, Int>>,
        out: MutableList<Move>
    ) {
        for ((df, dr) in dirs) {
            var nf = from.file + df
            var nr = from.rank + dr
            while (nf in 0..7 && nr in 0..7) {
                val target = pieceAt(nf, nr)
                if (target == null) {
                    out.add(Move(from, Square.of(nf, nr)))
                } else {
                    if (target.color != color) {
                        out.add(Move(from, Square.of(nf, nr)))
                    }
                    break
                }
                nf += df
                nr += dr
            }
        }
    }

    private fun generateKingStepMoves(from: Square, color: PieceColor, out: MutableList<Move>) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val nf = from.file + df
                val nr = from.rank + dr
                if (nf in 0..7 && nr in 0..7) {
                    val target = pieceAt(nf, nr)
                    if (target == null || target.color != color) {
                        out.add(Move(from, Square.of(nf, nr)))
                    }
                }
            }
        }
    }

    private fun generateCastlingMoves(kingSq: Square, color: PieceColor, out: MutableList<Move>) {
        val backRank = if (color == PieceColor.WHITE) 0 else 7
        if (kingSq.rank != backRank) return
        if (isSquareAttacked(kingSq, color.opposite)) return

        val candidates = listOfNotNull(
            castlingRights.kingsideFile(color)?.let { it to true },
            castlingRights.queensideFile(color)?.let { it to false }
        )

        for ((rookFile, isKingside) in candidates) {
            val rookSq = Square.of(rookFile, backRank)
            val rookPiece = pieceAt(rookSq)
            if (rookPiece?.color != color || rookPiece.type != PieceType.ROOK) continue

            val kingDestFile = if (isKingside) 6 else 2
            val rookDestFile = if (isKingside) 5 else 3
            val kingDest = Square.of(kingDestFile, backRank)
            val rookDest = Square.of(rookDestFile, backRank)

            // Every square between kingSq..kingDest and rookSq..rookDest must be empty (ignoring moving King & Rook)
            var pathClear = true
            for (f in min(kingSq.file, kingDestFile)..max(kingSq.file, kingDestFile)) {
                val sq = Square.of(f, backRank)
                if (sq != kingSq && sq != rookSq && pieceAt(sq) != null) {
                    pathClear = false
                    break
                }
            }
            if (!pathClear) continue
            for (f in min(rookSq.file, rookDestFile)..max(rookSq.file, rookDestFile)) {
                val sq = Square.of(f, backRank)
                if (sq != kingSq && sq != rookSq && pieceAt(sq) != null) {
                    pathClear = false
                    break
                }
            }
            if (!pathClear) continue

            // King cannot pass through or land on any attacked square
            var safePath = true
            val stepMin = min(kingSq.file, kingDestFile)
            val stepMax = max(kingSq.file, kingDestFile)
            for (f in stepMin..stepMax) {
                val sq = Square.of(f, backRank)
                if (sq != kingSq && isSquareAttacked(sq, color.opposite)) {
                    safePath = false
                    break
                }
            }
            if (!safePath) continue

            // Also verify final board doesn't leave king in check (e.g. pinned rook edge case in Chess960)
            val castlingMove = Move(
                from = kingSq,
                to = kingDest,
                isCastling = true,
                isKingsideCastling = isKingside,
                castlingRookFrom = rookSq,
                castlingRookTo = rookDest
            )
            out.add(castlingMove)
        }
    }

    private fun applyUnchecked(move: Move): ChessBoard {
        val nextSquares = squares.toMutableList()
        val movingPiece = nextSquares[move.from.index] ?: return this
        var nextRights = castlingRights
        var nextEp: Square? = null
        val isCapture = (nextSquares[move.to.index] != null && !move.isCastling) || move.isEnPassant

        if (move.isCastling && move.castlingRookFrom != null && move.castlingRookTo != null) {
            val rookPiece = nextSquares[move.castlingRookFrom.index]
            nextSquares[move.from.index] = null
            nextSquares[move.castlingRookFrom.index] = null
            nextSquares[move.to.index] = movingPiece
            nextSquares[move.castlingRookTo.index] = rookPiece
            nextRights = nextRights.withoutAll(movingPiece.color)
        } else {
            nextSquares[move.from.index] = null
            if (move.isEnPassant) {
                val capSq = Square.of(move.to.file, move.from.rank)
                nextSquares[capSq.index] = null
            }
            val placedPiece = if (move.promotion != null) {
                Piece(movingPiece.color, move.promotion)
            } else {
                movingPiece
            }
            nextSquares[move.to.index] = placedPiece

            if (movingPiece.type == PieceType.KING) {
                nextRights = nextRights.withoutAll(movingPiece.color)
            } else if (movingPiece.type == PieceType.ROOK) {
                val homeRank = if (movingPiece.color == PieceColor.WHITE) 0 else 7
                if (move.from.rank == homeRank) {
                    nextRights = nextRights.withoutRookAt(movingPiece.color, move.from.file)
                }
            }

            // If enemy rook captured on its back rank, clear enemy castling right on that file
            val oppBackRank = if (movingPiece.color == PieceColor.WHITE) 7 else 0
            if (move.to.rank == oppBackRank) {
                nextRights = nextRights.withoutRookAt(movingPiece.color.opposite, move.to.file)
            }

            // Double pawn push sets en-passant target
            if (movingPiece.type == PieceType.PAWN && abs(move.to.rank - move.from.rank) == 2) {
                nextEp = Square.of(move.from.file, (move.from.rank + move.to.rank) / 2)
            }
        }

        val nextHalfMove = if (movingPiece.type == PieceType.PAWN || isCapture) 0 else halfMoveClock + 1
        val nextFullMove = if (sideToMove == PieceColor.BLACK) fullMoveNumber + 1 else fullMoveNumber

        return ChessBoard(
            squares = nextSquares,
            sideToMove = sideToMove.opposite,
            castlingRights = nextRights,
            enPassantTarget = nextEp,
            halfMoveClock = nextHalfMove,
            fullMoveNumber = nextFullMove,
            isChess960 = isChess960,
            positionCounts = positionCounts
        )
    }

    fun makeMove(move: Move): ChessBoard {
        val legal = generateLegalMoves().firstOrNull {
            it.from == move.from &&
                it.to == move.to &&
                it.promotion == move.promotion &&
                it.isCastling == move.isCastling
        } ?: generateLegalMoves().firstOrNull {
            // Match Chess960 king-onto-rook tap/UCI
            it.isCastling && it.from == move.from && (it.to == move.to || it.castlingRookFrom == move.to)
        } ?: throw IllegalArgumentException("Illegal move: ${move.toUci(isChess960)} in FEN ${toFen()}")

        val updated = applyUnchecked(legal)
        val key = updated.repetitionKey()
        val newCounts = updated.positionCounts.toMutableMap()
        newCounts[key] = (newCounts[key] ?: 0) + 1
        return updated.copy(positionCounts = newCounts)
    }

    fun findLegalMoveFromUci(uci: String): Move? {
        val clean = uci.trim().lowercase()
        if (clean.length < 4) return null
        val from = Square.fromAlgebraic(clean.substring(0, 2)) ?: return null
        val to = Square.fromAlgebraic(clean.substring(2, 4)) ?: return null
        val promo = if (clean.length >= 5) PieceType.fromPromotionChar(clean[4]) else null

        val legals = generateLegalMoves()
        return legals.firstOrNull { mv ->
            if (mv.isCastling) {
                mv.from == from && (mv.to == to || mv.castlingRookFrom == to)
            } else {
                mv.from == from && mv.to == to && mv.promotion == promo
            }
        }
    }

    fun repetitionKey(): String {
        val sb = StringBuilder(96)
        sb.append(piecePlacementFen()).append(' ').append(if (sideToMove == PieceColor.WHITE) 'w' else 'b')
        sb.append(' ').append(castlingFenToken())
        // FIDE rule: en-passant square only counts in repetition identity if an actual legal EP capture exists!
        val hasLegalEp = enPassantTarget != null && generateLegalMoves().any { it.isEnPassant }
        sb.append(' ').append(if (hasLegalEp) enPassantTarget!!.toAlgebraic() else "-")
        return sb.toString()
    }

    fun isInsufficientMaterial(): Boolean {
        val whitePieces = mutableListOf<Pair<PieceType, Square>>()
        val blackPieces = mutableListOf<Pair<PieceType, Square>>()
        for (i in 0..63) {
            val p = squares[i] ?: continue
            if (p.type == PieceType.KING) continue
            if (p.type == PieceType.PAWN || p.type == PieceType.ROOK || p.type == PieceType.QUEEN) {
                return false
            }
            if (p.color == PieceColor.WHITE) whitePieces.add(p.type to Square(i))
            else blackPieces.add(p.type to Square(i))
        }
        val totalMinors = whitePieces.size + blackPieces.size
        if (totalMinors <= 1) return true // K vs K, K+N vs K, K+B vs K
        if (whitePieces.size == 1 && blackPieces.size == 1) {
            val (wt, wsq) = whitePieces[0]
            val (bt, bsq) = blackPieces[0]
            // K+B vs K+B with bishops on same square color cannot deliver checkmate
            if (wt == PieceType.BISHOP && bt == PieceType.BISHOP && wsq.isLightSquare == bsq.isLightSquare) {
                return true
            }
        }
        return false
    }

    fun isThreefoldRepetition(): Boolean {
        val count = positionCounts[repetitionKey()] ?: 1
        return count >= 3
    }

    fun isFiftyMoveDraw(): Boolean = halfMoveClock >= 100

    fun gameTermination(): GameTermination {
        val legals = generateLegalMoves()
        if (legals.isEmpty()) {
            return if (isInCheck(sideToMove)) {
                if (sideToMove == PieceColor.WHITE) GameTermination.CHECKMATE_BLACK_WINS
                else GameTermination.CHECKMATE_WHITE_WINS
            } else {
                GameTermination.STALEMATE
            }
        }
        if (isThreefoldRepetition()) return GameTermination.DRAW_THREEFOLD_REPETITION
        if (isFiftyMoveDraw()) return GameTermination.DRAW_FIFTY_MOVE_RULE
        if (isInsufficientMaterial()) return GameTermination.DRAW_INSUFFICIENT_MATERIAL
        return GameTermination.ONGOING
    }

    fun materialBalanceCp(perspective: PieceColor = PieceColor.WHITE): Int {
        var whiteCp = 0
        var blackCp = 0
        for (p in squares) {
            if (p == null || p.type == PieceType.KING) continue
            if (p.color == PieceColor.WHITE) whiteCp += p.type.materialCp
            else blackCp += p.type.materialCp
        }
        return if (perspective == PieceColor.WHITE) whiteCp - blackCp else blackCp - whiteCp
    }

    private fun piecePlacementFen(): String {
        val sb = StringBuilder()
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val p = pieceAt(f, r)
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(p.toFenChar())
                }
            }
            if (empty > 0) sb.append(empty)
            if (r > 0) sb.append('/')
        }
        return sb.toString()
    }

    private fun castlingFenToken(): String {
        if (castlingRights.isEmpty()) return "-"
        val sb = StringBuilder()
        if (!isChess960) {
            if (castlingRights.whiteKingsideRookFile != null) sb.append('K')
            if (castlingRights.whiteQueensideRookFile != null) sb.append('Q')
            if (castlingRights.blackKingsideRookFile != null) sb.append('k')
            if (castlingRights.blackQueensideRookFile != null) sb.append('q')
        } else {
            castlingRights.whiteKingsideRookFile?.let { sb.append('A' + it) }
            castlingRights.whiteQueensideRookFile?.let { sb.append('A' + it) }
            castlingRights.blackKingsideRookFile?.let { sb.append('a' + it) }
            castlingRights.blackQueensideRookFile?.let { sb.append('a' + it) }
        }
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    fun toFen(): String {
        val stm = if (sideToMove == PieceColor.WHITE) "w" else "b"
        val ep = enPassantTarget?.toAlgebraic() ?: "-"
        return "${piecePlacementFen()} $stm ${castlingFenToken()} $ep $halfMoveClock $fullMoveNumber"
    }

    fun perft(depth: Int): Long {
        if (depth <= 0) return 1L
        val moves = generateLegalMoves()
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (mv in moves) {
            nodes += applyUnchecked(mv).perft(depth - 1)
        }
        return nodes
    }

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun standardStartingBoard(): ChessBoard = fromFen(START_FEN, isChess960 = false)

        fun handicapBoard(handicap: HandicapType): ChessBoard {
            val fen = when (handicap) {
                HandicapType.NONE -> START_FEN
                HandicapType.WHITE_ODDS_QUEEN -> "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNB1KBNR w KQkq - 0 1"
                HandicapType.WHITE_ODDS_ROOK -> "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/1NBQKBNR w Kkq - 0 1"
                HandicapType.WHITE_ODDS_KNIGHT -> "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/R1BQKBNR w KQkq - 0 1"
                HandicapType.WHITE_ODDS_BISHOP -> "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RN1QKBNR w KQkq - 0 1"
                HandicapType.BLACK_ODDS_QUEEN -> "rnb1kbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
                HandicapType.BLACK_ODDS_ROOK -> "1nbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQk - 0 1"
                HandicapType.BLACK_ODDS_KNIGHT -> "r1bqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
            }
            return fromFen(fen)
        }

        /**
         * Generates any of the 960 official Fischer Random (Scharnagl index 0..959) positions!
         * Note: Scharnagl ID 518 equals the classical chess starting position.
         */
        fun chess960Board(scharnaglId: Int): ChessBoard {
            val id = scharnaglId.mod(960)
            val backRank = arrayOfNulls<PieceType>(8)

            // 1. Light-square bishop (files 1, 3, 5, 7)
            var n = id
            val b1 = n % 4
            n /= 4
            backRank[2 * b1 + 1] = PieceType.BISHOP

            // 2. Dark-square bishop (files 0, 2, 4, 6)
            val b2 = n % 4
            n /= 4
            backRank[2 * b2] = PieceType.BISHOP

            // 3. Queen on one of the 6 remaining empty squares
            val qIdx = n % 6
            n /= 6
            var emptySeen = 0
            for (f in 0..7) {
                if (backRank[f] == null) {
                    if (emptySeen == qIdx) {
                        backRank[f] = PieceType.QUEEN
                        break
                    }
                    emptySeen++
                }
            }

            // 4. Two Knights placed in the 5 remaining squares (C(5,2) = 10 combinations)
            val knightPairs = arrayOf(
                0 to 1, 0 to 2, 0 to 3, 0 to 4,
                1 to 2, 1 to 3, 1 to 4,
                2 to 3, 2 to 4,
                3 to 4
            )
            val (k1, k2) = knightPairs[n % 10]
            val remFive = (0..7).filter { backRank[it] == null }
            backRank[remFive[k1]] = PieceType.KNIGHT
            backRank[remFive[k2]] = PieceType.KNIGHT

            // 5. Remaining 3 squares MUST be Rook - King - Rook so King is between both Rooks!
            val remThree = (0..7).filter { backRank[it] == null }
            val qRookFile = remThree[0]
            val kingFile = remThree[1]
            val kRookFile = remThree[2]
            backRank[qRookFile] = PieceType.ROOK
            backRank[kingFile] = PieceType.KING
            backRank[kRookFile] = PieceType.ROOK

            val sqs = MutableList<Piece?>(64) { null }
            for (f in 0..7) {
                sqs[Square.of(f, 0).index] = Piece(PieceColor.WHITE, backRank[f]!!)
                sqs[Square.of(f, 1).index] = Piece(PieceColor.WHITE, PieceType.PAWN)
                sqs[Square.of(f, 6).index] = Piece(PieceColor.BLACK, PieceType.PAWN)
                sqs[Square.of(f, 7).index] = Piece(PieceColor.BLACK, backRank[f]!!)
            }

            val rights = CastlingRights(
                whiteKingsideRookFile = kRookFile,
                whiteQueensideRookFile = qRookFile,
                blackKingsideRookFile = kRookFile,
                blackQueensideRookFile = qRookFile
            )
            val initial = ChessBoard(
                squares = sqs,
                sideToMove = PieceColor.WHITE,
                castlingRights = rights,
                isChess960 = true
            )
            return initial.copy(positionCounts = mapOf(initial.repetitionKey() to 1))
        }

        fun fromFen(fen: String, isChess960: Boolean = false): ChessBoard {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 2) { "Malformed FEN: $fen" }

            val ranks = parts[0].split('/')
            require(ranks.size == 8) { "FEN must have 8 ranks: $fen" }

            val sqs = MutableList<Piece?>(64) { null }
            for ((rIdx, rankStr) in ranks.withIndex()) {
                val rank = 7 - rIdx
                var file = 0
                for (ch in rankStr) {
                    if (ch.isDigit()) {
                        file += ch.digitToInt()
                    } else {
                        require(file in 0..7) { "FEN rank overflow in $fen" }
                        val piece = Piece.fromFenChar(ch)
                            ?: throw IllegalArgumentException("Invalid FEN piece '$ch' in $fen")
                        sqs[Square.of(file, rank).index] = piece
                        file++
                    }
                }
                require(file == 8) { "Incomplete FEN rank in $fen" }
            }

            val stm = if (parts[1].lowercase() == "b") PieceColor.BLACK else PieceColor.WHITE
            val castleToken = parts.getOrElse(2) { "-" }

            var wkFile: Int? = null
            var wqFile: Int? = null
            var bkFile: Int? = null
            var bqFile: Int? = null
            var detected960 = isChess960

            val wKingFile = (0..7).firstOrNull { sqs[Square.of(it, 0).index] == Piece(PieceColor.WHITE, PieceType.KING) } ?: 4
            val bKingFile = (0..7).firstOrNull { sqs[Square.of(it, 7).index] == Piece(PieceColor.BLACK, PieceType.KING) } ?: 4

            if (castleToken != "-") {
                for (c in castleToken) {
                    when (c) {
                        'K' -> wkFile = (7 downTo (wKingFile + 1)).firstOrNull {
                            sqs[Square.of(it, 0).index] == Piece(PieceColor.WHITE, PieceType.ROOK)
                        } ?: 7
                        'Q' -> wqFile = (0 until wKingFile).firstOrNull {
                            sqs[Square.of(it, 0).index] == Piece(PieceColor.WHITE, PieceType.ROOK)
                        } ?: 0
                        'k' -> bkFile = (7 downTo (bKingFile + 1)).firstOrNull {
                            sqs[Square.of(it, 7).index] == Piece(PieceColor.BLACK, PieceType.ROOK)
                        } ?: 7
                        'q' -> bqFile = (0 until bKingFile).firstOrNull {
                            sqs[Square.of(it, 7).index] == Piece(PieceColor.BLACK, PieceType.ROOK)
                        } ?: 0
                        in 'A'..'H' -> {
                            detected960 = true
                            val rf = c - 'A'
                            if (rf > wKingFile) wkFile = rf else wqFile = rf
                        }
                        in 'a'..'h' -> {
                            detected960 = true
                            val rf = c - 'a'
                            if (rf > bKingFile) bkFile = rf else bqFile = rf
                        }
                    }
                }
            }

            val epSq = parts.getOrNull(3)?.takeIf { it != "-" }?.let { Square.fromAlgebraic(it) }
            val halfMove = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val fullMove = parts.getOrNull(5)?.toIntOrNull() ?: 1

            val board = ChessBoard(
                squares = sqs,
                sideToMove = stm,
                castlingRights = CastlingRights(wkFile, wqFile, bkFile, bqFile),
                enPassantTarget = epSq,
                halfMoveClock = halfMove,
                fullMoveNumber = fullMove,
                isChess960 = detected960
            )
            return board.copy(positionCounts = mapOf(board.repetitionKey() to 1))
        }
    }
}
