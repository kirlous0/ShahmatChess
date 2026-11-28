package com.shahmat.chess.core

/**
 * Full Standard Algebraic Notation (SAN) & PGN parser/exporter.
 */
object SanPgnCodec {

    fun moveToSan(board: ChessBoard, move: Move): String {
        val legals = board.generateLegalMoves()
        val canonical = legals.firstOrNull {
            if (it.isCastling) it.from == move.from && (it.to == move.to || it.castlingRookFrom == move.to)
            else it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: move

        val after = board.makeMove(canonical)
        val suffix = when {
            after.generateLegalMoves().isEmpty() && after.isInCheck() -> "#"
            after.isInCheck() -> "+"
            else -> ""
        }

        if (canonical.isCastling) {
            return (if (canonical.isKingsideCastling) "O-O" else "O-O-O") + suffix
        }

        val piece = board.pieceAt(canonical.from) ?: return canonical.toUci()
        val isCapture = board.pieceAt(canonical.to) != null || canonical.isEnPassant
        val sb = StringBuilder()

        if (piece.type == PieceType.PAWN) {
            if (isCapture) {
                sb.append('a' + canonical.from.file).append('x')
            }
            sb.append(canonical.to.toAlgebraic())
            if (canonical.promotion != null) {
                sb.append('=').append(canonical.promotion.sanChar)
            }
        } else {
            sb.append(piece.type.sanChar)
            val ambiguous = legals.filter {
                !it.isCastling &&
                    it.from != canonical.from &&
                    it.to == canonical.to &&
                    board.pieceAt(it.from)?.type == piece.type
            }
            if (ambiguous.isNotEmpty()) {
                val sameFile = ambiguous.any { it.from.file == canonical.from.file }
                val sameRank = ambiguous.any { it.from.rank == canonical.from.rank }
                when {
                    !sameFile -> sb.append('a' + canonical.from.file)
                    !sameRank -> sb.append('1' + canonical.from.rank)
                    else -> sb.append(canonical.from.toAlgebraic())
                }
            }
            if (isCapture) sb.append('x')
            sb.append(canonical.to.toAlgebraic())
        }
        sb.append(suffix)
        return sb.toString()
    }

    fun parseSan(board: ChessBoard, rawSan: String): Move? {
        var token = rawSan.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
            .trimEnd('+', '#', '!', '?')

        if (token.isEmpty()) return null
        val legals = board.generateLegalMoves()

        if (token == "O-O") {
            return legals.firstOrNull { it.isCastling && it.isKingsideCastling }
        }
        if (token == "O-O-O") {
            return legals.firstOrNull { it.isCastling && !it.isKingsideCastling }
        }

        // Fast exact match against formatted SAN of legal moves
        for (mv in legals) {
            val formatted = moveToSan(board, mv).trimEnd('+', '#')
            if (formatted == token) return mv
        }

        // Fallback tolerant parser (e.g. redundant disambiguation or missing 'x')
        var promotion: PieceType? = null
        if ('=' in token) {
            val parts = token.split('=')
            token = parts[0]
            promotion = parts.getOrNull(1)?.firstOrNull()?.let { PieceType.fromPromotionChar(it) }
        }
        token = token.replace("x", "")
        if (token.length < 2) return null

        val dest = Square.fromAlgebraic(token.takeLast(2)) ?: return null
        val prefix = token.dropLast(2)

        val pieceType = if (prefix.isNotEmpty() && prefix[0].isUpperCase()) {
            when (prefix[0]) {
                'N' -> PieceType.KNIGHT
                'B' -> PieceType.BISHOP
                'R' -> PieceType.ROOK
                'Q' -> PieceType.QUEEN
                'K' -> PieceType.KING
                else -> PieceType.PAWN
            }
        } else {
            PieceType.PAWN
        }
        val disambig = if (prefix.isNotEmpty() && prefix[0].isUpperCase()) prefix.drop(1) else prefix

        return legals.firstOrNull { mv ->
            val p = board.pieceAt(mv.from) ?: return@firstOrNull false
            if (p.type != pieceType || mv.to != dest || mv.promotion != promotion) return@firstOrNull false
            disambig.all { ch ->
                when {
                    ch in 'a'..'h' -> mv.from.file == (ch - 'a')
                    ch in '1'..'8' -> mv.from.rank == (ch - '1')
                    else -> true
                }
            }
        }
    }

    data class ParsedPgn(
        val headers: Map<String, String>,
        val initialFen: String,
        val moves: List<Move>,
        val sanMoves: List<String>
    )

    fun parsePgn(pgn: String): ParsedPgn {
        val headers = LinkedHashMap<String, String>()
        val headerRegex = Regex("""^\s*\[(\w+)\s+"([^"]*)"\]\s*$""")
        val moveBodyBuilder = StringBuilder()

        for (line in pgn.lines()) {
            val match = headerRegex.matchEntire(line)
            if (match != null) {
                headers[match.groupValues[1]] = match.groupValues[2]
            } else {
                moveBodyBuilder.append(line).append(' ')
            }
        }

        // Strip {comments}, ;line comments, and (variations) iteratively
        var body = moveBodyBuilder.toString()
        body = body.replace(Regex("""\{[^}]*\}"""), " ")
        while (body.contains('(')) {
            val cleaned = body.replace(Regex("""\([^()]*\)"""), " ")
            if (cleaned == body) break
            body = cleaned
        }

        val startFen = headers["FEN"] ?: ChessBoard.START_FEN
        val is960 = headers["Variant"]?.contains("960") == true
        var board = ChessBoard.fromFen(startFen, isChess960 = is960)
        val moves = mutableListOf<Move>()
        val sans = mutableListOf<String>()

        val rawTokens = body.split(Regex("\\s+")).filter { it.isNotBlank() }
        for (raw in rawTokens) {
            if (raw in setOf("1-0", "0-1", "1/2-1/2", "*")) break
            if (raw.startsWith("$")) continue
            val stripped = raw.substringAfterLast('.')
            if (stripped.isBlank() || stripped.all { it.isDigit() }) continue
            val mv = parseSan(board, stripped) ?: board.findLegalMoveFromUci(stripped) ?: break
            val san = moveToSan(board, mv)
            moves.add(mv)
            sans.add(san)
            board = board.makeMove(mv)
        }

        return ParsedPgn(
            headers = headers,
            initialFen = startFen,
            moves = moves,
            sanMoves = sans
        )
    }

    fun exportPgn(
        white: String,
        black: String,
        date: String,
        event: String = "SHAHMAT Offline Match",
        initialFen: String = ChessBoard.START_FEN,
        isChess960: Boolean = false,
        moves: List<Move>,
        termination: GameTermination
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""[Event "$event"]""")
        sb.appendLine("""[Site "SHAHMAT Offline Android"]""")
        sb.appendLine("""[Date "$date"]""")
        sb.appendLine("""[White "$white"]""")
        sb.appendLine("""[Black "$black"]""")
        sb.appendLine("""[Result "${termination.pgnResult()}"]""")
        if (isChess960) {
            sb.appendLine("""[Variant "Chess960"]""")
        }
        if (initialFen != ChessBoard.START_FEN || isChess960) {
            sb.appendLine("""[SetUp "1"]""")
            sb.appendLine("""[FEN "$initialFen"]""")
        }
        sb.appendLine()

        var board = ChessBoard.fromFen(initialFen, isChess960 = isChess960)
        val tokens = mutableListOf<String>()
        for ((idx, mv) in moves.withIndex()) {
            val san = moveToSan(board, mv)
            if (board.sideToMove == PieceColor.WHITE) {
                tokens.add("${board.fullMoveNumber}. $san")
            } else if (idx == 0) {
                tokens.add("${board.fullMoveNumber}... $san")
            } else {
                tokens.add(san)
            }
            board = board.makeMove(mv)
        }
        tokens.add(termination.pgnResult())
        sb.append(tokens.joinToString(" "))
        return sb.toString()
    }
}
