package com.shahmat.chess.core

import kotlinx.serialization.Serializable

@Serializable
enum class PieceColor {
    WHITE, BLACK;

    val opposite: PieceColor
        get() = if (this == WHITE) BLACK else WHITE
}

@Serializable
enum class PieceType(val materialCp: Int, val sanChar: Char, val fenUpper: Char) {
    PAWN(100, 'P', 'P'),
    KNIGHT(320, 'N', 'N'),
    BISHOP(330, 'B', 'B'),
    ROOK(500, 'R', 'R'),
    QUEEN(900, 'Q', 'Q'),
    KING(20000, 'K', 'K');

    companion object {
        fun fromPromotionChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }
    }
}

@Serializable
data class Piece(
    val color: PieceColor,
    val type: PieceType
) {
    fun toFenChar(): Char =
        if (color == PieceColor.WHITE) type.fenUpper else type.fenUpper.lowercaseChar()

    companion object {
        fun fromFenChar(c: Char): Piece? {
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            val type = when (c.uppercaseChar()) {
                'P' -> PieceType.PAWN
                'N' -> PieceType.KNIGHT
                'B' -> PieceType.BISHOP
                'R' -> PieceType.ROOK
                'Q' -> PieceType.QUEEN
                'K' -> PieceType.KING
                else -> return null
            }
            return Piece(color, type)
        }
    }
}

@JvmInline
@Serializable
value class Square(val index: Int) {
    init {
        require(index in 0..63) { "Invalid square index: $index" }
    }

    val file: Int get() = index and 7
    val rank: Int get() = index ushr 3
    val isLightSquare: Boolean get() = ((file + rank) and 1) == 1

    fun toAlgebraic(): String = "${('a' + file)}${('1' + rank)}"

    companion object {
        fun of(file: Int, rank: Int): Square = Square((rank shl 3) or file)

        fun fromAlgebraic(str: String): Square? {
            if (str.length != 2) return null
            val f = str[0].lowercaseChar() - 'a'
            val r = str[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return of(f, r)
        }
    }
}

@Serializable
data class CastlingRights(
    val whiteKingsideRookFile: Int? = 7,
    val whiteQueensideRookFile: Int? = 0,
    val blackKingsideRookFile: Int? = 7,
    val blackQueensideRookFile: Int? = 0
) {
    fun kingsideFile(color: PieceColor): Int? =
        if (color == PieceColor.WHITE) whiteKingsideRookFile else blackKingsideRookFile

    fun queensideFile(color: PieceColor): Int? =
        if (color == PieceColor.WHITE) whiteQueensideRookFile else blackQueensideRookFile

    fun withoutAll(color: PieceColor): CastlingRights =
        if (color == PieceColor.WHITE) copy(whiteKingsideRookFile = null, whiteQueensideRookFile = null)
        else copy(blackKingsideRookFile = null, blackQueensideRookFile = null)

    fun withoutRookAt(color: PieceColor, file: Int): CastlingRights =
        if (color == PieceColor.WHITE) {
            copy(
                whiteKingsideRookFile = whiteKingsideRookFile?.takeIf { it != file },
                whiteQueensideRookFile = whiteQueensideRookFile?.takeIf { it != file }
            )
        } else {
            copy(
                blackKingsideRookFile = blackKingsideRookFile?.takeIf { it != file },
                blackQueensideRookFile = blackQueensideRookFile?.takeIf { it != file }
            )
        }

    fun isEmpty(): Boolean =
        whiteKingsideRookFile == null && whiteQueensideRookFile == null &&
            blackKingsideRookFile == null && blackQueensideRookFile == null
}

@Serializable
data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null,
    val isCastling: Boolean = false,
    val isKingsideCastling: Boolean = false,
    val castlingRookFrom: Square? = null,
    val castlingRookTo: Square? = null,
    val isEnPassant: Boolean = false
) {
    fun toUci(chess960: Boolean = false): String {
        if (isCastling && chess960 && castlingRookFrom != null) {
            return "${from.toAlgebraic()}${castlingRookFrom.toAlgebraic()}"
        }
        val promoSuffix = promotion?.fenUpper?.lowercaseChar()?.toString() ?: ""
        return "${from.toAlgebraic()}${to.toAlgebraic()}$promoSuffix"
    }
}

@Serializable
enum class GameTermination {
    ONGOING,
    CHECKMATE_WHITE_WINS,
    CHECKMATE_BLACK_WINS,
    STALEMATE,
    DRAW_THREEFOLD_REPETITION,
    DRAW_FIFTY_MOVE_RULE,
    DRAW_INSUFFICIENT_MATERIAL,
    DRAW_AGREEMENT,
    TIMEOUT_WHITE_WINS,
    TIMEOUT_BLACK_WINS,
    RESIGNATION_WHITE_WINS,
    RESIGNATION_BLACK_WINS;

    val isGameOver: Boolean get() = this != ONGOING

    fun pgnResult(): String = when (this) {
        CHECKMATE_WHITE_WINS, TIMEOUT_WHITE_WINS, RESIGNATION_WHITE_WINS -> "1-0"
        CHECKMATE_BLACK_WINS, TIMEOUT_BLACK_WINS, RESIGNATION_BLACK_WINS -> "0-1"
        ONGOING -> "*"
        else -> "1/2-1/2"
    }
}

@Serializable
enum class HandicapType {
    NONE,
    WHITE_ODDS_QUEEN,
    WHITE_ODDS_ROOK,
    WHITE_ODDS_KNIGHT,
    WHITE_ODDS_BISHOP,
    BLACK_ODDS_QUEEN,
    BLACK_ODDS_ROOK,
    BLACK_ODDS_KNIGHT
}
