package com.shahmat.chess.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class BoardArrow(
    val from: Square,
    val to: Square,
    val color: Color = Color(0xCC4CAF50)
)

enum class BlindfoldVisibility {
    VISIBLE,
    OWN_PIECES_ONLY,
    SILHOUETTES_ONLY,
    FULL_BLINDFOLD
}

/**
 * Pure geometry helper (testable on JVM) for Move Classification Badge placement:
 * Computes the exact unclipped badge center anchored at the top-right shoulder of the
 * moved piece's destination square, dynamically scaled to square size across all orientations.
 */
object BoardBadgeAnchorCalculator {

    fun resolveBadgeTargetSquare(boardAfter: ChessBoard, move: Move): Square {
        if (!move.isCastling) return move.to
        val rank = move.from.rank
        val kingside = move.to.file > move.from.file
        return Square.of(if (kingside) 6 else 2, rank)
    }

    fun computeAnchoredBadgeCenter(
        squareCenterX: Float,
        squareCenterY: Float,
        cellPx: Float,
        boardSizePx: Float,
        badgeDiameterPx: Float
    ): Pair<Float, Float> {
        val radius = badgeDiameterPx * 0.5f
        val rawX = squareCenterX + cellPx * 0.31f
        val rawY = squareCenterY - cellPx * 0.31f
        val margin = (radius + 2.5f).coerceAtMost(boardSizePx * 0.25f)
        val clampedX = rawX.coerceIn(margin, (boardSizePx - margin).coerceAtLeast(margin))
        val clampedY = rawY.coerceIn(margin, (boardSizePx - margin).coerceAtLeast(margin))
        return clampedX to clampedY
    }
}

/**
 * High-Precision Interactive 2D/3D Canvas Chessboard:
 * - Tap-to-move & long-press drag-and-drop with finger-offset magnification
 * - Smooth 180° upright board rotation (`flipDegrees` 0° <-> 180°): squares rotate smoothly,
 *   pieces glide along circular arcs while staying 100% upright, and touch input locks until settled
 * - Realistic animations for normal moves, captures (including en passant fade+shrink),
 *   simultaneous dual-piece castling (standard & Chess960), subtle check pulse, and promotion sheet
 * - Precision-anchored, scaled, unclipped, tappable Move Classification Badge directly above-right
 *   of the moved piece across all 11 categories
 */
@Composable
fun InteractiveChessboard(
    board: ChessBoard,
    onMoveSelected: (Move) -> Unit,
    modifier: Modifier = Modifier,
    previousBoard: ChessBoard? = null,
    isFlipped: Boolean = false,
    interactionEnabled: Boolean = true,
    lockedPlayerColor: PieceColor? = null,
    lastMove: Move? = null,
    latestClassification: ClassifiedMove? = null,
    onClassificationBadgeTap: ((ClassifiedMove) -> Unit)? = null,
    arrows: List<BoardArrow> = emptyList(),
    userHighlightedSquares: Set<Square> = emptySet(),
    onSquareSecondaryToggle: ((Square) -> Unit)? = null,
    showLegalMoves: Boolean = true,
    highlightLastMove: Boolean = true,
    showArrows: Boolean = true,
    showThreatSquares: Boolean = false,
    coordinateStyle: String = "INSIDE",
    boardTheme: BoardThemePreset = BoardThemePreset.ROYAL,
    customLightSquare: Color? = null,
    customDarkSquare: Color? = null,
    customWhitePiece: Color = Color(0xFFFDFBF7),
    customBlackPiece: Color = Color(0xFF1E2229),
    pieceSetStyle: PieceSetStyle = PieceSetStyle.CLASSIC_STAUNTON,
    pieceScale: Float = 0.88f,
    borderDp: Float = 6f,
    animationSpeedFactor: Float = 1.0f,
    lowEffectsMode: Boolean = false,
    colorBlindSafe: Boolean = false,
    blindfoldMode: BlindfoldVisibility = BlindfoldVisibility.VISIBLE,
    isArabic: Boolean = false
) {
    val legalMoves = remember(board) { board.generateLegalMoves() }
    var selectedSquare by remember(board) { mutableStateOf<Square?>(null) }
    var draggingFrom by remember(board) { mutableStateOf<Square?>(null) }
    var dragCurrentOffset by remember(board) { mutableStateOf(Offset.Zero) }
    var pendingPromotionMoves by remember(board) { mutableStateOf<List<Move>?>(null) }

    val animationsEnabled = !lowEffectsMode && animationSpeedFactor > 0.05f

    // 1. Smooth Upright 180° Board Rotation (0f = White bottom, 180f = Black bottom)
    val targetFlipDegrees = if (isFlipped) 180f else 0f
    val flipDegrees by animateFloatAsState(
        targetValue = targetFlipDegrees,
        animationSpec = if (animationsEnabled) {
            tween(
                durationMillis = (360f / animationSpeedFactor.coerceIn(0.5f, 2.0f)).toInt(),
                easing = FastOutSlowInEasing
            )
        } else {
            tween(durationMillis = 0)
        },
        label = "boardFlipDegrees"
    )
    val isBoardMidFlip = abs(flipDegrees - targetFlipDegrees) > 1.5f
    val effectiveInteractive = interactionEnabled && !isBoardMidFlip && pendingPromotionMoves == null

    // 2. Smooth Move / Capture / En Passant / Castling Slide Progress
    val moveAnimProgress = remember { Animatable(1f) }
    LaunchedEffect(lastMove, board) {
        if (lastMove != null && animationsEnabled) {
            moveAnimProgress.snapTo(0f)
            val durationMs = (195f / animationSpeedFactor.coerceIn(0.4f, 2.0f)).toInt()
            moveAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
        } else {
            moveAnimProgress.snapTo(1f)
        }
    }

    // 3. Move Classification Badge Pop-In Spring
    val badgePopScale = remember { Animatable(1f) }
    LaunchedEffect(latestClassification?.plyIndex, latestClassification?.category) {
        if (latestClassification != null && animationsEnabled) {
            badgePopScale.snapTo(0.32f)
            badgePopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else {
            badgePopScale.snapTo(1f)
        }
    }

    // 4. Subtle Check Pulse Halo
    val inCheckNow = remember(board) { board.isInCheck(board.sideToMove) }
    val checkPulseAlpha = if (inCheckNow && animationsEnabled) {
        val inf = rememberInfiniteTransition(label = "checkPulse")
        val a by inf.animateFloat(
            initialValue = 0.55f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(780, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "checkAlpha"
        )
        a
    } else 0.72f

    val castlingAnimSpec = remember(lastMove, previousBoard) {
        if (lastMove != null && lastMove.isCastling) {
            val rank = lastMove.from.rank
            val kingside = lastMove.to.file > lastMove.from.file
            val kingDest = Square.of(if (kingside) 6 else 2, rank)
            val rookDest = Square.of(if (kingside) 5 else 3, rank)
            val rookFrom = if (previousBoard != null && previousBoard.pieceAt(lastMove.to)?.type == PieceType.ROOK) {
                lastMove.to
            } else {
                Square.of(if (kingside) 7 else 0, rank)
            }
            CastlingVisualSpec(
                kingFrom = lastMove.from,
                kingTo = kingDest,
                rookFrom = rookFrom,
                rookTo = rookDest
            )
        } else null
    }

    val capturedVisualSpec = remember(lastMove, previousBoard) {
        if (lastMove != null && previousBoard != null && !lastMove.isCastling) {
            if (lastMove.isEnPassant) {
                val epCapSq = Square.of(lastMove.to.file, lastMove.from.rank)
                previousBoard.pieceAt(epCapSq)?.let { CapturedVisualSpec(it, epCapSq) }
            } else {
                previousBoard.pieceAt(lastMove.to)
                    ?.takeIf { it.color != previousBoard.sideToMove }
                    ?.let { CapturedVisualSpec(it, lastMove.to) }
            }
        } else null
    }

    val lightSqColor = if (boardTheme == BoardThemePreset.CUSTOM_COLORS && customLightSquare != null) {
        customLightSquare
    } else Color(boardTheme.lightSquareArgb)

    val darkSqColor = if (boardTheme == BoardThemePreset.CUSTOM_COLORS && customDarkSquare != null) {
        customDarkSquare
    } else Color(boardTheme.darkSquareArgb)

    val frameColor = Color(boardTheme.frameArgb)
    val lastMoveHighlightColor = Color(boardTheme.lastMoveHighlightArgb)

    val selectedDestinations = remember(selectedSquare, draggingFrom, legalMoves) {
        val activeFrom = draggingFrom ?: selectedSquare
        if (activeFrom == null) emptyList()
        else legalMoves.filter { it.from == activeFrom }
    }

    val checkedKingSquare = remember(board, inCheckNow) {
        if (inCheckNow) board.findKing(board.sideToMove) else null
    }

    val threatSquares = remember(board, showThreatSquares) {
        if (!showThreatSquares) emptySet()
        else {
            val side = board.sideToMove
            buildSet {
                for (i in 0..63) {
                    val sq = Square(i)
                    val p = board.pieceAt(sq)
                    if (p != null && p.color == side && p.type != PieceType.KING) {
                        if (board.isSquareAttacked(sq, side.opposite) && !board.isSquareAttacked(sq, side)) {
                            add(sq)
                        }
                    }
                }
            }
        }
    }

    val a11ySummary = remember(board, lastMove, latestClassification, isArabic) {
        if (isArabic) {
            buildString {
                append("رقعة الشطرنج التفاعلية، الدور على ${if (board.sideToMove == PieceColor.WHITE) "الأبيض" else "الأسود"}.")
                if (lastMove != null) append(" آخر نقلة من ${lastMove.from.toAlgebraic()} إلى ${lastMove.to.toAlgebraic()}.")
                if (latestClassification != null) append(" تصنيف النقلة: ${latestClassification.category.titleAr}.")
            }
        } else {
            buildString {
                append("Interactive chessboard, ${board.sideToMove.name.lowercase()} to move.")
                if (lastMove != null) append(" Last move ${lastMove.from.toAlgebraic()} to ${lastMove.to.toAlgebraic()}.")
                if (latestClassification != null) append(" Move rated ${latestClassification.category.titleEn}.")
            }
        }
    }

    val outerFrameDp: Dp = (if (coordinateStyle == "OUTSIDE") (borderDp + 10f) else borderDp).coerceAtLeast(0f).dp

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(10.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(frameColor)
            .border(1.dp, RoyalGold.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(outerFrameDp)
            .semantics { contentDescription = a11ySummary }
    ) {
        val boardSizePx = with(LocalDensity.current) { maxWidth.toPx() }
        val cellPx = boardSizePx / 8f
        val boardCenter = Offset(boardSizePx * 0.5f, boardSizePx * 0.5f)
        val rad = (flipDegrees * PI / 180.0).toFloat()
        val cosA = cos(rad)
        val sinA = sin(rad)

        fun unflippedSquareTopLeft(sq: Square): Offset {
            val col = sq.file
            val row = 7 - sq.rank
            return Offset(col * cellPx, row * cellPx)
        }

        fun unflippedSquareCenter(sq: Square): Offset {
            val tl = unflippedSquareTopLeft(sq)
            return Offset(tl.x + cellPx * 0.5f, tl.y + cellPx * 0.5f)
        }

        fun rotatedSquareCenter(sq: Square): Offset {
            val u = unflippedSquareCenter(sq)
            val dx = u.x - boardCenter.x
            val dy = u.y - boardCenter.y
            return Offset(
                x = boardCenter.x + dx * cosA - dy * sinA,
                y = boardCenter.y + dx * sinA + dy * cosA
            )
        }

        fun rotatePointAroundBoard(pt: Offset): Offset {
            val dx = pt.x - boardCenter.x
            val dy = pt.y - boardCenter.y
            return Offset(
                x = boardCenter.x + dx * cosA - dy * sinA,
                y = boardCenter.y + dx * sinA + dy * cosA
            )
        }

        fun offsetToSquare(offset: Offset): Square? {
            if (offset.x < 0f || offset.y < 0f || offset.x >= boardSizePx || offset.y >= boardSizePx) return null
            val dx = offset.x - boardCenter.x
            val dy = offset.y - boardCenter.y
            val ux = boardCenter.x + dx * cosA + dy * sinA
            val uy = boardCenter.y - dx * sinA + dy * cosA
            val col = (ux / cellPx).toInt().coerceIn(0, 7)
            val row = (uy / cellPx).toInt().coerceIn(0, 7)
            return Square.of(col, 7 - row)
        }

        val density = LocalDensity.current
        val minBadgePx = with(density) { 18.dp.toPx() }
        val maxBadgePx = with(density) { 30.dp.toPx() }
        val badgeDiameterPx = (cellPx * 0.36f).coerceIn(minBadgePx, maxBadgePx)

        // Support badge display even when `lastMove` wasn't passed explicitly (e.g. reconstructed review ply!)
        val effectiveBadgeMove: Move? = remember(lastMove, latestClassification) {
            lastMove ?: latestClassification?.moveUci?.let { uci ->
                if (uci.length >= 4) {
                    val f = Square.fromAlgebraic(uci.substring(0, 2))
                    val t = Square.fromAlgebraic(uci.substring(2, 4))
                    if (f != null && t != null) Move(f, t) else null
                } else null
            }
        }

        val badgeScreenCenter: Offset? = if (latestClassification != null && effectiveBadgeMove != null) {
            val targetSq = BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, effectiveBadgeMove)
            val fromCenter = rotatedSquareCenter(effectiveBadgeMove.from)
            val toCenter = rotatedSquareCenter(targetSq)
            val t = if (lastMove != null) moveAnimProgress.value else 1f
            val livePieceCenter = Offset(
                x = fromCenter.x + (toCenter.x - fromCenter.x) * t,
                y = fromCenter.y + (toCenter.y - fromCenter.y) * t
            )
            val (bx, by) = BoardBadgeAnchorCalculator.computeAnchoredBadgeCenter(
                squareCenterX = livePieceCenter.x,
                squareCenterY = livePieceCenter.y,
                cellPx = cellPx,
                boardSizePx = boardSizePx,
                badgeDiameterPx = badgeDiameterPx
            )
            Offset(bx, by)
        } else null

        fun dispatchOrPromptMove(from: Square, to: Square) {
            val matching = legalMoves.filter {
                it.from == from && (it.to == to || (it.isCastling && BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, it) == to))
            }
            if (matching.isEmpty()) return
            if (matching.size > 1 && matching.any { it.promotion != null }) {
                pendingPromotionMoves = matching
            } else {
                selectedSquare = null
                draggingFrom = null
                onMoveSelected(matching.first())
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(6.dp))
                .pointerInput(board, isFlipped, effectiveInteractive, lockedPlayerColor, badgeScreenCenter, latestClassification) {
                    detectTapGestures(
                        onLongPress = { tapOffset ->
                            if (onSquareSecondaryToggle != null) {
                                offsetToSquare(tapOffset)?.let(onSquareSecondaryToggle)
                            }
                        },
                        onTap = { tapOffset ->
                            if (latestClassification != null && badgeScreenCenter != null && onClassificationBadgeTap != null) {
                                val dist = hypot(tapOffset.x - badgeScreenCenter.x, tapOffset.y - badgeScreenCenter.y)
                                if (dist <= badgeDiameterPx * 0.80f) {
                                    onClassificationBadgeTap(latestClassification)
                                    return@detectTapGestures
                                }
                            }

                            if (!effectiveInteractive) return@detectTapGestures
                            if (lockedPlayerColor != null && board.sideToMove != lockedPlayerColor) return@detectTapGestures

                            val tapped = offsetToSquare(tapOffset) ?: return@detectTapGestures
                            val currentSel = selectedSquare

                            if (currentSel != null) {
                                val canMoveHere = legalMoves.any {
                                    it.from == currentSel &&
                                        (it.to == tapped || (it.isCastling && BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, it) == tapped))
                                }
                                if (canMoveHere) {
                                    dispatchOrPromptMove(currentSel, tapped)
                                    return@detectTapGestures
                                }
                            }

                            val clickedPiece = board.pieceAt(tapped)
                            selectedSquare = if (clickedPiece != null && clickedPiece.color == board.sideToMove) {
                                if (currentSel == tapped) null else tapped
                            } else {
                                null
                            }
                        }
                    )
                }
                .pointerInput(board, isFlipped, effectiveInteractive, lockedPlayerColor) {
                    if (!effectiveInteractive) return@pointerInput
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            if (lockedPlayerColor != null && board.sideToMove != lockedPlayerColor) return@detectDragGesturesAfterLongPress
                            val sq = offsetToSquare(startOffset) ?: return@detectDragGesturesAfterLongPress
                            val p = board.pieceAt(sq)
                            if (p != null && p.color == board.sideToMove) {
                                draggingFrom = sq
                                selectedSquare = sq
                                dragCurrentOffset = startOffset
                            }
                        },
                        onDrag = { change, _ ->
                            if (draggingFrom != null) {
                                change.consume()
                                dragCurrentOffset = change.position
                            }
                        },
                        onDragEnd = {
                            val from = draggingFrom
                            val to = offsetToSquare(dragCurrentOffset)
                            draggingFrom = null
                            if (from != null && to != null && from != to) {
                                dispatchOrPromptMove(from, to)
                            }
                        },
                        onDragCancel = {
                            draggingFrom = null
                        }
                    )
                }
        ) {
            // LAYER 1: Rotated Grid & Square Highlights
            withTransform({
                rotate(degrees = flipDegrees, pivot = boardCenter)
            }) {
                for (r in 0..7) {
                    for (f in 0..7) {
                        val sq = Square.of(f, r)
                        val tl = unflippedSquareTopLeft(sq)
                        val sqColor = if (sq.isLightSquare) lightSqColor else darkSqColor
                        drawRect(color = sqColor, topLeft = tl, size = Size(cellPx, cellPx))

                        if (!lowEffectsMode && !sq.isLightSquare && boardTheme in setOf(
                                BoardThemePreset.CLASSIC_WOOD, BoardThemePreset.DARK_WOOD,
                                BoardThemePreset.MARBLE, BoardThemePreset.ROYAL, BoardThemePreset.PREMIUM_GOLD
                            )
                        ) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.04f), Color.Black.copy(alpha = 0.06f)),
                                    start = tl,
                                    end = Offset(tl.x + cellPx, tl.y + cellPx)
                                ),
                                topLeft = tl,
                                size = Size(cellPx, cellPx)
                            )
                        }

                        val activeMoveHighlight = effectiveBadgeMove
                        val lastTarget = activeMoveHighlight?.let { BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, it) }
                        if (highlightLastMove && activeMoveHighlight != null &&
                            (sq == activeMoveHighlight.from || sq == lastTarget || sq == activeMoveHighlight.to)
                        ) {
                            drawRect(color = lastMoveHighlightColor, topLeft = tl, size = Size(cellPx, cellPx))
                        }

                        if (sq in userHighlightedSquares) {
                            drawRect(color = Color(0x66F59E0B), topLeft = tl, size = Size(cellPx, cellPx))
                        }

                        if (sq == selectedSquare) {
                            drawRect(color = RoyalGold.copy(alpha = 0.42f), topLeft = tl, size = Size(cellPx, cellPx))
                            drawRect(
                                color = RoyalGold.copy(alpha = 0.85f),
                                topLeft = Offset(tl.x + 1.5f, tl.y + 1.5f),
                                size = Size(cellPx - 3f, cellPx - 3f),
                                style = Stroke(width = 2.5f)
                            )
                        }

                        if (sq in threatSquares) {
                            drawRect(color = Color(0x52EF4444), topLeft = tl, size = Size(cellPx, cellPx))
                        }

                        if (sq == checkedKingSquare) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFEF4444).copy(alpha = checkPulseAlpha),
                                        Color(0x99B91C1C).copy(alpha = checkPulseAlpha * 0.7f),
                                        Color.Transparent
                                    ),
                                    center = Offset(tl.x + cellPx * 0.5f, tl.y + cellPx * 0.5f),
                                    radius = cellPx * 0.72f
                                ),
                                topLeft = tl,
                                size = Size(cellPx, cellPx)
                            )
                        }
                    }
                }

                if (showLegalMoves && selectedDestinations.isNotEmpty()) {
                    val distinctDestSquares = selectedDestinations.map {
                        if (it.isCastling) BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, it) else it.to
                    }.distinct()
                    for (destSq in distinctDestSquares) {
                        val tl = unflippedSquareTopLeft(destSq)
                        val center = Offset(tl.x + cellPx * 0.5f, tl.y + cellPx * 0.5f)
                        val isCapture = board.pieceAt(destSq) != null ||
                            selectedDestinations.any { it.to == destSq && it.isEnPassant }
                        if (isCapture) {
                            drawCircle(
                                color = Color(0xAA111827),
                                radius = cellPx * 0.41f,
                                center = center,
                                style = Stroke(width = cellPx * 0.085f)
                            )
                        } else {
                            drawCircle(
                                color = Color(0x66111827),
                                radius = cellPx * 0.155f,
                                center = center
                            )
                        }
                    }
                }
            }

            // LAYER 2: Upright Coordinates
            if (coordinateStyle != "HIDDEN" && !isBoardMidFlip) {
                val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = cellPx * 0.195f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val settledFlipped = flipDegrees >= 90f
                for (i in 0..7) {
                    val rankSq = Square.of(if (settledFlipped) 7 else 0, if (settledFlipped) i else 7 - i)
                    val fileSq = Square.of(if (settledFlipped) 7 - i else i, if (settledFlipped) 7 else 0)
                    coordPaint.color = if (coordinateStyle == "OUTSIDE") {
                        RoyalGold.copy(alpha = 0.88f).toArgb()
                    } else {
                        (if (rankSq.isLightSquare) darkSqColor else lightSqColor).toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        "${rankSq.rank + 1}",
                        cellPx * 0.07f,
                        i * cellPx + cellPx * 0.24f,
                        coordPaint
                    )
                    if (coordinateStyle == "INSIDE") {
                        coordPaint.color = (if (fileSq.isLightSquare) darkSqColor else lightSqColor).toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        "${'a' + fileSq.file}",
                        i * cellPx + cellPx * 0.80f,
                        7 * cellPx + cellPx * 0.93f,
                        coordPaint
                    )
                }
            }

            // LAYER 3: Captured Dissolve + Upright Pieces
            fun shouldDrawPiece(piece: Piece): Boolean = when (blindfoldMode) {
                BlindfoldVisibility.VISIBLE, BlindfoldVisibility.SILHOUETTES_ONLY -> true
                BlindfoldVisibility.OWN_PIECES_ONLY -> piece.color == (lockedPlayerColor ?: PieceColor.WHITE)
                BlindfoldVisibility.FULL_BLINDFOLD -> false
            }

            fun renderUprightPieceAtCenter(piece: Piece, center: Offset, scaleMul: Float = 1f, alphaMul: Float = 1f) {
                if (!shouldDrawPiece(piece) || alphaMul <= 0.02f) return
                val effectiveSize = cellPx * scaleMul
                val topLeft = Offset(center.x - effectiveSize * 0.5f, center.y - effectiveSize * 0.5f)
                drawChessPiece(
                    piece = piece,
                    style = pieceSetStyle,
                    topLeft = topLeft,
                    cellSize = effectiveSize,
                    scaleFactor = pieceScale,
                    whiteFillOverride = customWhitePiece.copy(alpha = alphaMul),
                    blackFillOverride = customBlackPiece.copy(alpha = alphaMul),
                    silhouetteOnly = (blindfoldMode == BlindfoldVisibility.SILHOUETTES_ONLY)
                )
            }

            val slideT = moveAnimProgress.value

            if (capturedVisualSpec != null && slideT < 0.96f) {
                val capCenter = rotatedSquareCenter(capturedVisualSpec.square)
                val fadeAlpha = (1f - slideT * 1.15f).coerceIn(0f, 1f)
                val shrinkScale = 1f - 0.38f * slideT
                renderUprightPieceAtCenter(
                    piece = capturedVisualSpec.piece,
                    center = capCenter,
                    scaleMul = shrinkScale,
                    alphaMul = fadeAlpha
                )
            }

            for (idx in 0..63) {
                val sq = Square(idx)
                if (sq == draggingFrom) continue
                val p = board.pieceAt(sq) ?: continue

                val drawCenter: Offset = when {
                    castlingAnimSpec != null && slideT < 1f && sq == castlingAnimSpec.kingTo -> {
                        val cFrom = rotatedSquareCenter(castlingAnimSpec.kingFrom)
                        val cTo = rotatedSquareCenter(castlingAnimSpec.kingTo)
                        Offset(cFrom.x + (cTo.x - cFrom.x) * slideT, cFrom.y + (cTo.y - cFrom.y) * slideT)
                    }
                    castlingAnimSpec != null && slideT < 1f && sq == castlingAnimSpec.rookTo -> {
                        val cFrom = rotatedSquareCenter(castlingAnimSpec.rookFrom)
                        val cTo = rotatedSquareCenter(castlingAnimSpec.rookTo)
                        Offset(cFrom.x + (cTo.x - cFrom.x) * slideT, cFrom.y + (cTo.y - cFrom.y) * slideT)
                    }
                    castlingAnimSpec == null && lastMove != null && slideT < 1f && sq == lastMove.to -> {
                        val cFrom = rotatedSquareCenter(lastMove.from)
                        val cTo = rotatedSquareCenter(lastMove.to)
                        Offset(cFrom.x + (cTo.x - cFrom.x) * slideT, cFrom.y + (cTo.y - cFrom.y) * slideT)
                    }
                    else -> rotatedSquareCenter(sq)
                }

                renderUprightPieceAtCenter(p, drawCenter)
            }

            if (showArrows) {
                for (arrow in arrows) {
                    val start = rotatePointAroundBoard(unflippedSquareCenter(arrow.from))
                    val end = rotatePointAroundBoard(unflippedSquareCenter(arrow.to))
                    val angle = atan2(end.y - start.y, end.x - start.x)
                    val headLen = cellPx * 0.34f
                    val shaftEnd = Offset(
                        end.x - headLen * 0.65f * cos(angle),
                        end.y - headLen * 0.65f * sin(angle)
                    )
                    drawLine(
                        color = arrow.color,
                        start = start,
                        end = shaftEnd,
                        strokeWidth = cellPx * 0.14f,
                        cap = StrokeCap.Round
                    )
                    val headPath = Path().apply {
                        moveTo(end.x, end.y)
                        lineTo(
                            end.x - headLen * cos(angle - 0.52f),
                            end.y - headLen * sin(angle - 0.52f)
                        )
                        lineTo(
                            end.x - headLen * cos(angle + 0.52f),
                            end.y - headLen * sin(angle + 0.52f)
                        )
                        close()
                    }
                    drawPath(headPath, color = arrow.color)
                }
            }

            val dragOrigin = draggingFrom
            if (dragOrigin != null) {
                val dragPiece = board.pieceAt(dragOrigin)
                if (dragPiece != null) {
                    val liftedCenter = Offset(dragCurrentOffset.x, dragCurrentOffset.y - cellPx * 0.36f)
                    renderUprightPieceAtCenter(dragPiece, liftedCenter, scaleMul = 1.14f)
                }
            }

            // LAYER 4: Precision-Anchored Move Classification Badge
            if (latestClassification != null && badgeScreenCenter != null) {
                val cat = latestClassification.category
                val badgeColor = moveCategoryColor(cat, colorBlindSafe)
                val scaledRadius = badgeDiameterPx * 0.5f * badgePopScale.value

                if (!lowEffectsMode && cat in setOf(MoveCategory.BRILLIANT, MoveCategory.GREAT, MoveCategory.BLUNDER)) {
                    drawCircle(
                        color = badgeColor.copy(alpha = 0.32f),
                        radius = scaledRadius * 1.32f,
                        center = badgeScreenCenter
                    )
                }

                drawCircle(
                    color = Color(0x88000000),
                    radius = scaledRadius,
                    center = Offset(badgeScreenCenter.x, badgeScreenCenter.y + 2f)
                )

                drawCircle(
                    color = badgeColor,
                    radius = scaledRadius,
                    center = badgeScreenCenter
                )

                drawCircle(
                    color = Color.White,
                    radius = scaledRadius,
                    center = badgeScreenCenter,
                    style = Stroke(width = (scaledRadius * 0.16f).coerceAtLeast(1.8f))
                )

                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (cat in setOf(MoveCategory.INACCURACY, MoveCategory.BOOK, MoveCategory.GOOD)) {
                        android.graphics.Color.rgb(16, 20, 26)
                    } else {
                        android.graphics.Color.WHITE
                    }
                    textAlign = Paint.Align.CENTER
                    textSize = scaledRadius * (if (cat.symbol.length >= 2) 0.95f else 1.10f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val fm = badgePaint.fontMetrics
                val baselineY = badgeScreenCenter.y - (fm.ascent + fm.descent) * 0.5f
                drawContext.canvas.nativeCanvas.drawText(
                    cat.symbol,
                    badgeScreenCenter.x,
                    baselineY,
                    badgePaint
                )
            }
        }

        // LAYER 5: Smooth Animated Promotion Selector
        val promoMoves = pendingPromotionMoves
        AnimatedVisibility(
            visible = promoMoves != null,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(150)) + scaleIn(tween(170), initialScale = 0.88f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.92f)
        ) {
            if (promoMoves != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    tonalElevation = 12.dp,
                    shadowElevation = 16.dp,
                    border = BorderStroke(1.5.dp, RoyalGold)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val order = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
                            for (pt in order) {
                                val chosenMove = promoMoves.firstOrNull { it.promotion == pt } ?: continue
                                Surface(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            pendingPromotionMoves = null
                                            selectedSquare = null
                                            onMoveSelected(chosenMove)
                                        },
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f))
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                        drawChessPiece(
                                            piece = Piece(board.sideToMove, pt),
                                            style = pieceSetStyle,
                                            topLeft = Offset.Zero,
                                            cellSize = size.minDimension,
                                            scaleFactor = 0.90f,
                                            whiteFillOverride = customWhitePiece,
                                            blackFillOverride = customBlackPiece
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
}

private data class CastlingVisualSpec(
    val kingFrom: Square,
    val kingTo: Square,
    val rookFrom: Square,
    val rookTo: Square
)

private data class CapturedVisualSpec(
    val piece: Piece,
    val square: Square
)

@Composable
fun VerticalEvalBar(
    evalWhitePerspective: EvalScore,
    isFlipped: Boolean = false,
    modifier: Modifier = Modifier
) {
    val targetWhiteFraction = remember(evalWhitePerspective) {
        evalWhitePerspective.winProbability().toFloat().coerceIn(0.04f, 0.96f)
    }
    val animatedWhiteFraction by animateFloatAsState(
        targetValue = targetWhiteFraction,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "evalBarAnim"
    )

    Box(
        modifier = modifier
            .width(24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF181C24))
            .border(1.dp, RoyalGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
    ) {
        val whiteOnBottom = !isFlipped
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(animatedWhiteFraction)
                .align(if (whiteOnBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .background(Color(0xFFF3EFE6))
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = RoyalGold.copy(alpha = 0.55f),
                topLeft = Offset(0f, size.height * 0.5f - 1f),
                size = Size(size.width, 2f),
                cornerRadius = CornerRadius(1f, 1f)
            )
        }
        val evalText = evalWhitePerspective.formattedString().removePrefix("+")
        val whiteAhead = (evalWhitePerspective.mateInMoves ?: evalWhitePerspective.centipawns ?: 0) >= 0
        Text(
            text = evalText,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (whiteAhead) Color(0xFF181C24) else Color(0xFFF3EFE6),
            modifier = Modifier
                .align(
                    if ((whiteAhead && whiteOnBottom) || (!whiteAhead && !whiteOnBottom)) {
                        Alignment.BottomCenter
                    } else {
                        Alignment.TopCenter
                    }
                )
                .padding(vertical = 4.dp)
        )
    }
}

/**
 * Interactive Evaluation Curve for Post-Game Review (Tap any point to jump to that ply!).
 */
@Composable
fun InteractiveEvalGraph(
    evalPawnsByPly: List<Float>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (evalPawnsByPly.isEmpty()) return
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF121720))
            .border(1.dp, RoyalGold.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .pointerInput(evalPawnsByPly) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val idx = (ratio * (evalPawnsByPly.size - 1)).roundToInt()
                    onSelectPly(idx)
                }
            }
            .padding(vertical = 8.dp, horizontal = 6.dp)
    ) {
        val midY = size.height * 0.5f
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.2f
        )

        val n = evalPawnsByPly.size
        val stepX = size.width / (n - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path().apply { moveTo(0f, midY) }

        evalPawnsByPly.forEachIndexed { idx, pawns ->
            val clamped = pawns.coerceIn(-8f, 8f)
            val x = idx * stepX
            val y = midY - (clamped / 8f) * (size.height * 0.44f)
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
        fillPath.lineTo((n - 1).coerceAtLeast(0) * stepX, midY)
        fillPath.close()

        drawPath(fillPath, color = RoyalGold.copy(alpha = 0.18f))
        drawPath(linePath, color = RoyalGold, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))

        val selIdx = selectedPly.coerceIn(0, evalPawnsByPly.lastIndex)
        val selX = selIdx * stepX
        val selY = midY - (evalPawnsByPly[selIdx].coerceIn(-8f, 8f) / 8f) * (size.height * 0.44f)
        drawLine(
            color = CyanBrilliant.copy(alpha = 0.65f),
            start = Offset(selX, 0f),
            end = Offset(selX, size.height),
            strokeWidth = 1.5f
        )
        drawCircle(color = CyanBrilliant, radius = 4.5.dp.toPx(), center = Offset(selX, selY))
    }
}

/**
 * Interactive Per-Move Time Spent Bar Chart for Post-Game Review (Part 9).
 */
@Composable
fun InteractiveMoveTimeChart(
    moveTimesMs: List<Long>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (moveTimesMs.isEmpty()) return
    val maxMs = (moveTimesMs.maxOrNull() ?: 1000L).coerceAtLeast(1000L).toFloat()
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF121720))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
            .pointerInput(moveTimesMs) {
                detectTapGestures { offset ->
                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * moveTimesMs.size)
                        .toInt()
                        .coerceIn(0, moveTimesMs.lastIndex)
                    onSelectPly(idx)
                }
            }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        val count = moveTimesMs.size
        val barSlot = size.width / count.coerceAtLeast(1)
        val barW = (barSlot * 0.72f).coerceAtLeast(2f)

        moveTimesMs.forEachIndexed { idx, ms ->
            val h = ((ms / maxMs).coerceIn(0.06f, 1f)) * size.height
            val isWhite = idx % 2 == 0
            val barColor = when {
                idx == selectedPly -> CyanBrilliant
                isWhite -> Color(0xFFE5DFD2)
                else -> RoyalGoldMuted
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(idx * barSlot + (barSlot - barW) * 0.5f, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}
