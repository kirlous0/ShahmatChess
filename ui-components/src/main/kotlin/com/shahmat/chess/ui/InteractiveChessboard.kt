package com.shahmat.chess.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shahmat.chess.classification.ClassifiedMove
import com.shahmat.chess.classification.MoveCategory
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.Piece
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.PieceType
import com.shahmat.chess.core.Square
import com.shahmat.chess.engine.EvalScore
import com.shahmat.chess.themes.BoardThemePreset
import com.shahmat.chess.themes.PieceSetStyle
import com.shahmat.chess.ui.ChessPieceRenderer.drawChessPiece
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class BlindfoldVisibility {
    VISIBLE,
    PAWNS_ONLY,
    SILHOUETTES_ONLY,
    FULL_BLINDFOLD
}

data class BoardArrow(
    val from: Square,
    val to: Square,
    val color: Color = Color(0xCC42A5F5)
)

/**
 * Full Interactive Native Compose Chessboard:
 * - Drag & Drop + Tap-to-Move
 * - Smooth piece slide animation + simultaneous Castling Rook animation
 * - Promotion selector modal (Q, R, B, N)
 * - Check radial warning pulse
 * - Floating Tappable Move Classification Badge (!!, !, Best, ??, etc.)
 * - Legal move indicators, threat squares, custom/engine arrows, Blindfold Chess modes, Color-Blind Safe palette, TalkBack!
 */
@Composable
fun InteractiveChessboard(
    board: ChessBoard,
    onMoveSelected: (Move) -> Unit,
    modifier: Modifier = Modifier,
    isFlipped: Boolean = false,
    interactionEnabled: Boolean = true,
    boardTheme: BoardThemePreset = BoardThemePreset.ROYAL,
    customLightSquare: Color? = null,
    customDarkSquare: Color? = null,
    customWhitePiece: Color? = null,
    customBlackPiece: Color? = null,
    pieceSetStyle: PieceSetStyle = PieceSetStyle.CLASSIC_STAUNTON,
    pieceScale: Float = 0.88f,
    borderDp: Float = 6f,
    animationSpeedFactor: Float = 1.0f,
    showLegalMoves: Boolean = true,
    highlightLastMove: Boolean = true,
    showArrows: Boolean = true,
    showThreatSquares: Boolean = true,
    colorBlindSafe: Boolean = false,
    lastMove: Move? = null,
    latestClassification: ClassifiedMove? = null,
    onClassificationBadgeTap: ((ClassifiedMove) -> Unit)? = null,
    arrows: List<BoardArrow> = emptyList(),
    blindfoldMode: BlindfoldVisibility = BlindfoldVisibility.VISIBLE,
    isArabic: Boolean = true
) {
    val legalMoves = remember(board) { board.generateLegalMoves() }
    var selectedSquare by remember(board) { mutableStateOf<Square?>(null) }
    var draggingSquare by remember(board) { mutableStateOf<Square?>(null) }
    var dragFingerPx by remember { mutableStateOf(Offset.Zero) }
    var pendingPromotionMoves by remember { mutableStateOf<List<Move>?>(null) }

    // Smooth sliding animation for lastMove
    val animProgress = remember(lastMove) { Animatable(if (animationSpeedFactor <= 0.05f || lastMove == null) 1f else 0f) }
    LaunchedEffect(lastMove, animationSpeedFactor) {
        if (lastMove != null && animationSpeedFactor > 0.05f) {
            val durMs = (190f / animationSpeedFactor).roundToInt().coerceIn(60, 480)
            animProgress.snapTo(0f)
            animProgress.animateTo(1f, tween(durationMillis = durMs, easing = FastOutSlowInEasing))
        } else {
            animProgress.snapTo(1f)
        }
    }

    // Pulse animation for King in check & Brilliant/Blunder badge
    val infiniteTransition = rememberInfiniteTransition(label = "board_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "check_pulse"
    )

    val badgePop = remember(latestClassification?.plyIndex, latestClassification?.category) { Animatable(0.5f) }
    LaunchedEffect(latestClassification?.plyIndex, latestClassification?.category) {
        if (latestClassification != null) {
            badgePop.snapTo(0.45f)
            badgePop.animateTo(1.0f, tween(240, easing = FastOutSlowInEasing))
        }
    }

    val lightSqColor = if (boardTheme == BoardThemePreset.CUSTOM_COLORS && customLightSquare != null) {
        customLightSquare
    } else {
        Color(boardTheme.lightSquareArgb)
    }
    val darkSqColor = if (boardTheme == BoardThemePreset.CUSTOM_COLORS && customDarkSquare != null) {
        customDarkSquare
    } else {
        Color(boardTheme.darkSquareArgb)
    }
    val frameColor = Color(boardTheme.frameArgb)
    val lastMoveColor = if (colorBlindSafe) Color(0x7756B4E9) else Color(boardTheme.lastMoveHighlightArgb)
    val threatColor = if (colorBlindSafe) Color(0x55D55E00) else Color(0x55E53935)
    val legalTargetColor = if (colorBlindSafe) Color(0xAA0072B2) else Color(0x99263238)

    val textMeasurer = rememberTextMeasurer()
    val boardAccessibilityDesc = if (isArabic) {
        "رقعة شطرنج تفاعلية، الدور على ${if (board.sideToMove == PieceColor.WHITE) "الأبيض" else "الأسود"}"
    } else {
        "Interactive chessboard, ${board.sideToMove.name.lowercase()} to move"
    }

    fun screenOffsetToSquare(offset: Offset, boardPx: Float): Square? {
        if (boardPx <= 0f) return null
        val cell = boardPx / 8f
        val col = (offset.x / cell).toInt()
        val row = (offset.y / cell).toInt()
        if (col !in 0..7 || row !in 0..7) return null
        val file = if (isFlipped) 7 - col else col
        val rank = if (isFlipped) row else 7 - row
        return Square.of(file, rank)
    }

    fun squareTopLeft(sq: Square, cell: Float): Offset {
        val col = if (isFlipped) 7 - sq.file else sq.file
        val row = if (isFlipped) sq.rank else 7 - sq.rank
        return Offset(col * cell, row * cell)
    }

    fun tryCommitFromTo(from: Square, to: Square) {
        val matching = legalMoves.filter { mv ->
            if (mv.isCastling) mv.from == from && (mv.to == to || mv.castlingRookFrom == to)
            else mv.from == from && mv.to == to
        }
        if (matching.isEmpty()) return
        if (matching.size > 1 && matching.any { it.promotion != null }) {
            pendingPromotionMoves = matching
        } else {
            selectedSquare = null
            onMoveSelected(matching.first())
        }
    }

    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = boardAccessibilityDesc },
        shape = RoundedCornerShape((borderDp + 4f).dp),
        color = frameColor,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(borderDp.dp.coerceIn(0.dp, 18.dp))
                .clip(RoundedCornerShape(4.dp))
        ) {
            val density = LocalDensity.current
            val boardPx = with(density) { maxWidth.toPx() }
            val cellPx = boardPx / 8f

            val activeOrigin = draggingSquare ?: selectedSquare
            val destinationsForSelected = remember(activeOrigin, legalMoves) {
                if (activeOrigin == null) emptyList()
                else legalMoves.filter { it.from == activeOrigin }
            }

            // Squares of friendly pieces currently hanging/attacked when showThreatSquares is enabled
            val threatenedFriendlySquares = remember(board, showThreatSquares) {
                if (!showThreatSquares) emptySet()
                else buildSet {
                    for (i in 0..63) {
                        val sq = Square(i)
                        val p = board.pieceAt(sq) ?: continue
                        if (p.color == board.sideToMove && p.type != PieceType.KING && p.type.materialCp >= 320) {
                            if (board.isSquareAttacked(sq, p.color.opposite) && !board.isSquareAttacked(sq, p.color)) {
                                add(sq)
                            }
                        }
                    }
                }
            }

            val checkedKingSquare = remember(board) {
                if (board.isInCheck(board.sideToMove)) board.findKing(board.sideToMove) else null
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(board, isFlipped, interactionEnabled) {
                        if (!interactionEnabled) return@pointerInput
                        detectTapGestures { tapOffset ->
                            val tapped = screenOffsetToSquare(tapOffset, size.width.toFloat()) ?: return@detectTapGestures
                            val currentSel = selectedSquare
                            if (currentSel != null && currentSel != tapped) {
                                val canMoveHere = legalMoves.any {
                                    if (it.isCastling) it.from == currentSel && (it.to == tapped || it.castlingRookFrom == tapped)
                                    else it.from == currentSel && it.to == tapped
                                }
                                if (canMoveHere) {
                                    tryCommitFromTo(currentSel, tapped)
                                    return@detectTapGestures
                                }
                            }
                            val piece = board.pieceAt(tapped)
                            selectedSquare = if (piece != null && piece.color == board.sideToMove) {
                                if (selectedSquare == tapped) null else tapped
                            } else {
                                null
                            }
                        }
                    }
                    .pointerInput(board, isFlipped, interactionEnabled) {
                        if (!interactionEnabled) return@pointerInput
                        detectDragGestures(
                            onDragStart = { pos ->
                                val sq = screenOffsetToSquare(pos, size.width.toFloat())
                                val p = sq?.let { board.pieceAt(it) }
                                if (sq != null && p != null && p.color == board.sideToMove) {
                                    draggingSquare = sq
                                    selectedSquare = sq
                                    dragFingerPx = pos
                                }
                            },
                            onDrag = { change, _ ->
                                if (draggingSquare != null) {
                                    change.consume()
                                    dragFingerPx = change.position
                                }
                            },
                            onDragEnd = {
                                val origin = draggingSquare
                                val target = screenOffsetToSquare(dragFingerPx, size.width.toFloat())
                                draggingSquare = null
                                if (origin != null && target != null && origin != target) {
                                    tryCommitFromTo(origin, target)
                                }
                            },
                            onDragCancel = {
                                draggingSquare = null
                            }
                        )
                    }
            ) {
                val cSize = size.width / 8f

                // 1. Draw 64 Board Squares + Coordinates
                for (r in 0..7) {
                    for (f in 0..7) {
                        val sq = Square.of(f, r)
                        val tl = squareTopLeft(sq, cSize)
                        val baseCol = if (sq.isLightSquare) lightSqColor else darkSqColor
                        drawRect(color = baseCol, topLeft = tl, size = Size(cSize, cSize))

                        if (highlightLastMove && lastMove != null && (sq == lastMove.from || sq == lastMove.to)) {
                            drawRect(color = lastMoveColor, topLeft = tl, size = Size(cSize, cSize))
                        }

                        if (activeOrigin == sq) {
                            drawRect(color = Color(0x66D4AF37), topLeft = tl, size = Size(cSize, cSize))
                        }

                        if (sq in threatenedFriendlySquares) {
                            drawRect(color = threatColor, topLeft = tl, size = Size(cSize, cSize))
                        }

                        if (checkedKingSquare == sq) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.Red.copy(alpha = pulseAlpha), Color.Transparent),
                                    center = Offset(tl.x + cSize * 0.5f, tl.y + cSize * 0.5f),
                                    radius = cSize * 0.65f
                                ),
                                topLeft = tl,
                                size = Size(cSize, cSize)
                            )
                        }
                    }
                }

                // 2. Algebraic Coordinate Labels along edges
                val coordStyle = TextStyle(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif
                )
                for (idx in 0..7) {
                    val rankSq = Square.of(if (isFlipped) 7 else 0, idx)
                    val rankTl = squareTopLeft(rankSq, cSize)
                    val rankColor = if (rankSq.isLightSquare) darkSqColor else lightSqColor
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "${idx + 1}",
                        style = coordStyle.copy(color = rankColor.copy(alpha = 0.85f)),
                        topLeft = Offset(rankTl.x + cSize * 0.06f, rankTl.y + cSize * 0.04f)
                    )

                    val fileSq = Square.of(idx, if (isFlipped) 7 else 0)
                    val fileTl = squareTopLeft(fileSq, cSize)
                    val fileColor = if (fileSq.isLightSquare) darkSqColor else lightSqColor
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "${'a' + idx}",
                        style = coordStyle.copy(color = fileColor.copy(alpha = 0.85f)),
                        topLeft = Offset(fileTl.x + cSize * 0.78f, fileTl.y + cSize * 0.72f)
                    )
                }

                // 3. Legal Move Dots & Capture Rings
                if (showLegalMoves && destinationsForSelected.isNotEmpty()) {
                    for (mv in destinationsForSelected) {
                        val destSq = if (mv.isCastling && board.isChess960 && mv.castlingRookFrom != null) mv.to else mv.to
                        val tl = squareTopLeft(destSq, cSize)
                        val center = Offset(tl.x + cSize * 0.5f, tl.y + cSize * 0.5f)
                        val isCap = board.pieceAt(destSq) != null || mv.isEnPassant
                        if (isCap) {
                            drawCircle(
                                color = legalTargetColor,
                                radius = cSize * 0.42f,
                                center = center,
                                style = Stroke(width = cSize * 0.08f)
                            )
                        } else {
                            drawCircle(
                                color = legalTargetColor,
                                radius = cSize * 0.15f,
                                center = center
                            )
                        }
                    }
                }

                // 4. Draw Pieces (with Blindfold support & smooth slide animation)
                if (blindfoldMode != BlindfoldVisibility.FULL_BLINDFOLD) {
                    val prog = animProgress.value
                    for (i in 0..63) {
                        val sq = Square(i)
                        if (sq == draggingSquare) continue
                        val p = board.pieceAt(sq) ?: continue
                        if (blindfoldMode == BlindfoldVisibility.PAWNS_ONLY && p.type != PieceType.PAWN) continue

                        val targetTl = squareTopLeft(sq, cSize)
                        val drawTl = when {
                            prog < 1f && lastMove != null && sq == lastMove.to -> {
                                val startTl = squareTopLeft(lastMove.from, cSize)
                                Offset(
                                    x = startTl.x + (targetTl.x - startTl.x) * prog,
                                    y = startTl.y + (targetTl.y - startTl.y) * prog
                                )
                            }
                            prog < 1f && lastMove != null && lastMove.isCastling &&
                                lastMove.castlingRookFrom != null && sq == lastMove.castlingRookTo -> {
                                val rookStart = squareTopLeft(lastMove.castlingRookFrom!!, cSize)
                                Offset(
                                    x = rookStart.x + (targetTl.x - rookStart.x) * prog,
                                    y = rookStart.y + (targetTl.y - rookStart.y) * prog
                                )
                            }
                            else -> targetTl
                        }

                        drawChessPiece(
                            piece = p,
                            style = pieceSetStyle,
                            topLeft = drawTl,
                            cellSize = cSize,
                            scaleFactor = pieceScale,
                            whiteFillOverride = if (boardTheme == BoardThemePreset.CUSTOM_COLORS) customWhitePiece else null,
                            blackFillOverride = if (boardTheme == BoardThemePreset.CUSTOM_COLORS) customBlackPiece else null,
                            silhouetteOnly = (blindfoldMode == BlindfoldVisibility.SILHOUETTES_ONLY)
                        )
                    }

                    // Active dragged piece floating smoothly under finger
                    val dragSq = draggingSquare
                    if (dragSq != null) {
                        val dragPiece = board.pieceAt(dragSq)
                        if (dragPiece != null) {
                            drawChessPiece(
                                piece = dragPiece,
                                style = pieceSetStyle,
                                topLeft = Offset(dragFingerPx.x - cSize * 0.5f, dragFingerPx.y - cSize * 0.65f),
                                cellSize = cSize * 1.12f,
                                scaleFactor = pieceScale,
                                whiteFillOverride = if (boardTheme == BoardThemePreset.CUSTOM_COLORS) customWhitePiece else null,
                                blackFillOverride = if (boardTheme == BoardThemePreset.CUSTOM_COLORS) customBlackPiece else null,
                                silhouetteOnly = (blindfoldMode == BlindfoldVisibility.SILHOUETTES_ONLY)
                            )
                        }
                    }
                }

                // 5. Draw Engine / Coach Arrows
                if (showArrows && arrows.isNotEmpty()) {
                    for (arrow in arrows) {
                        val startTl = squareTopLeft(arrow.from, cSize)
                        val endTl = squareTopLeft(arrow.to, cSize)
                        val p1 = Offset(startTl.x + cSize * 0.5f, startTl.y + cSize * 0.5f)
                        val p2 = Offset(endTl.x + cSize * 0.5f, endTl.y + cSize * 0.5f)
                        val angle = atan2(p2.y - p1.y, p2.x - p1.x)
                        val headLen = cSize * 0.34f
                        val shaftEnd = Offset(
                            p2.x - headLen * 0.65f * cos(angle),
                            p2.y - headLen * 0.65f * sin(angle)
                        )
                        drawLine(
                            color = arrow.color,
                            start = p1,
                            end = shaftEnd,
                            strokeWidth = cSize * 0.14f,
                            cap = StrokeCap.Round
                        )
                        val headPath = Path().apply {
                            moveTo(p2.x, p2.y)
                            lineTo(
                                p2.x - headLen * cos(angle - 0.55f),
                                p2.y - headLen * sin(angle - 0.55f)
                            )
                            lineTo(
                                p2.x - headLen * cos(angle + 0.55f),
                                p2.y - headLen * sin(angle + 0.55f)
                            )
                            close()
                        }
                        drawPath(headPath, color = arrow.color)
                    }
                }
            }

            // 6. Floating Tappable Move Classification Badge on Destination Square!
            if (latestClassification != null && lastMove != null && cellPx > 0f) {
                val destTl = squareTopLeft(lastMove.to, cellPx)
                val badgeSizeDp = 24.dp
                val badgePx = with(density) { badgeSizeDp.toPx() }
                val bx = (destTl.x + cellPx - badgePx * 0.88f).coerceIn(0f, boardPx - badgePx)
                val by = (destTl.y - badgePx * 0.12f).coerceIn(0f, boardPx - badgePx)
                val badgeColor = moveCategoryColor(latestClassification.category, colorBlindSafe)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(bx.roundToInt(), by.roundToInt()) }
                        .scale(badgePop.value)
                        .size(badgeSizeDp)
                        .clip(CircleShape)
                        .background(badgeColor)
                        .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                        .clickable(enabled = onClassificationBadgeTap != null) {
                            onClassificationBadgeTap?.invoke(latestClassification)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = latestClassification.category.symbol,
                        color = Color(0xFF0E1116),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    // 7. Pawn Promotion Chooser Dialog (Queen, Rook, Bishop, Knight)
    val promoCandidates = pendingPromotionMoves
    if (promoCandidates != null) {
        Dialog(onDismissRequest = { pendingPromotionMoves = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ShahmatPalette.RoyalGold)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isArabic) "اختر قطعة الترقية" else "Choose Promotion Piece",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (pt in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                            val chosen = promoCandidates.firstOrNull { it.promotion == pt } ?: continue
                            Surface(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clickable {
                                        pendingPromotionMoves = null
                                        selectedSquare = null
                                        onMoveSelected(chosen)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawChessPiece(
                                        piece = Piece(board.sideToMove, pt),
                                        style = pieceSetStyle,
                                        topLeft = Offset.Zero,
                                        cellSize = size.minDimension,
                                        scaleFactor = 0.85f
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun moveCategoryColor(cat: MoveCategory, colorBlindSafe: Boolean): Color {
    if (!colorBlindSafe) return Color(cat.hexColor)
    return when (cat) {
        MoveCategory.BRILLIANT, MoveCategory.GREAT -> Color(0xFF56B4E9)
        MoveCategory.BEST, MoveCategory.EXCELLENT, MoveCategory.GOOD -> Color(0xFF009E73)
        MoveCategory.BOOK, MoveCategory.FORCED -> Color(0xFFF0E442)
        MoveCategory.INACCURACY -> Color(0xFFE69F00)
        MoveCategory.MISTAKE, MoveCategory.MISS, MoveCategory.BLUNDER -> Color(0xFFD55E00)
    }
}

/**
 * Live Vertical Evaluation Bar next to the Chessboard.
 */
@Composable
fun VerticalEvalBar(
    evalWhitePerspective: EvalScore,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    val whiteFraction = evalWhitePerspective.winProbability().toFloat().coerceIn(0.04f, 0.96f)
    val topIsBlack = !isFlipped

    Column(
        modifier = modifier
            .width(16.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
    ) {
        val topWeight = if (topIsBlack) (1f - whiteFraction) else whiteFraction
        val bottomWeight = (1f - topWeight).coerceAtLeast(0.04f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(topWeight.coerceAtLeast(0.04f))
                .background(if (topIsBlack) Color(0xFF20252E) else Color(0xFFF3EFE6))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(bottomWeight)
                .background(if (topIsBlack) Color(0xFFF3EFE6) else Color(0xFF20252E))
        )
    }
}

/**
 * Interactive Post-Game Evaluation Graph (tap any point to jump directly to that move!).
 */
@Composable
fun InteractiveEvalGraph(
    evalPawnsByPly: List<Float>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(evalPawnsByPly) {
                    detectTapGestures { offset ->
                        if (evalPawnsByPly.size <= 1) return@detectTapGestures
                        val ratio = (offset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        val idx = (ratio * (evalPawnsByPly.size - 1)).roundToInt()
                        onSelectPly(idx)
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val midY = h * 0.5f

            // Midline (0.00 equality)
            drawLine(
                color = Color(0x559AA3B2),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.5f
            )

            if (evalPawnsByPly.size >= 2) {
                val stepX = w / (evalPawnsByPly.size - 1).toFloat()
                val fillPath = Path().apply {
                    moveTo(0f, midY)
                    evalPawnsByPly.forEachIndexed { idx, pawns ->
                        val x = idx * stepX
                        val norm = (pawns / 8f).coerceIn(-1f, 1f)
                        val y = midY - norm * (h * 0.44f)
                        lineTo(x, y)
                    }
                    lineTo(w, midY)
                    close()
                }
                drawPath(fillPath, color = Color(0x44D4AF37))

                val linePath = Path()
                evalPawnsByPly.forEachIndexed { idx, pawns ->
                    val x = idx * stepX
                    val norm = (pawns / 8f).coerceIn(-1f, 1f)
                    val y = midY - norm * (h * 0.44f)
                    if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }
                drawPath(linePath, color = Color(0xFFD4AF37), style = Stroke(width = 2.6f))

                val selIdx = selectedPly.coerceIn(0, evalPawnsByPly.lastIndex)
                val sx = selIdx * stepX
                val sy = midY - (evalPawnsByPly[selIdx] / 8f).coerceIn(-1f, 1f) * (h * 0.44f)
                drawLine(
                    color = Color(0xAAFFFFFF),
                    start = Offset(sx, 0f),
                    end = Offset(sx, h),
                    strokeWidth = 1.5f
                )
                drawCircle(color = Color(0xFFD4AF37), radius = 6f, center = Offset(sx, sy))
            }
        }
    }
}
