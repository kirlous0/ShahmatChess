package com.shahmat.chess.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.shahmat.chess.core.Piece
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.PieceType
import com.shahmat.chess.themes.PieceSetStyle

/**
 * Vector / Canvas Chess Piece Renderer supporting all 10 PieceSetStyles
 * (including beveled 3D Pieces, Glass specular, Royal gold trim, Minimal outline, Neo, Staunton, etc.)
 * Renders razor-sharp at any DPI with zero bitmap blur.
 */
object ChessPieceRenderer {

    fun DrawScope.drawChessPiece(
        piece: Piece,
        style: PieceSetStyle,
        topLeft: Offset,
        cellSize: Float,
        scaleFactor: Float = 0.88f,
        whiteFillOverride: Color? = null,
        blackFillOverride: Color? = null,
        silhouetteOnly: Boolean = false
    ) {
        val pad = cellSize * (1f - scaleFactor.coerceIn(0.65f, 0.98f)) * 0.5f
        val s = cellSize - 2f * pad
        val ox = topLeft.x + pad
        val oy = topLeft.y + pad

        val isWhite = piece.color == PieceColor.WHITE
        val baseFill = when {
            silhouetteOnly -> Color(0x8890A4AE)
            isWhite -> whiteFillOverride ?: when (style) {
                PieceSetStyle.WOOD -> Color(0xFFF2DEC1)
                PieceSetStyle.ROYAL -> Color(0xFFFFFBF0)
                PieceSetStyle.GLASS -> Color(0xCCF0F8FF)
                else -> Color(0xFFFDFBF7)
            }
            else -> blackFillOverride ?: when (style) {
                PieceSetStyle.WOOD -> Color(0xFF3E2412)
                PieceSetStyle.ROYAL -> Color(0xFF191B22)
                PieceSetStyle.GLASS -> Color(0xCC223344)
                else -> Color(0xFF1E222A)
            }
        }

        val outlineColor = when {
            silhouetteOnly -> Color(0xCCCFD8DC)
            style == PieceSetStyle.ROYAL -> Color(0xFFD4AF37)
            isWhite -> Color(0xFF1C1F26)
            else -> Color(0xFFE6E1D6)
        }

        val strokeWidth = when (style) {
            PieceSetStyle.MINIMAL -> s * 0.065f
            PieceSetStyle.NEO -> s * 0.055f
            PieceSetStyle.FLAT_PIECES -> s * 0.03f
            else -> s * 0.042f
        }

        // 3D Extruded Base Shadow & Bevel for PIECES_3D
        if (style == PieceSetStyle.PIECES_3D && !silhouetteOnly) {
            withTransform({
                translate(left = 0f, top = s * 0.055f)
            }) {
                val shadowPath = buildPiecePath(piece.type, style, ox, oy, s)
                drawPath(
                    path = shadowPath,
                    color = if (isWhite) Color(0x66000000) else Color(0x88000000),
                    style = Fill
                )
            }
        } else if (style != PieceSetStyle.FLAT_PIECES && style != PieceSetStyle.MINIMAL) {
            // Subtle contact shadow
            drawOval(
                color = Color(0x33000000),
                topLeft = Offset(ox + s * 0.16f, oy + s * 0.84f),
                size = Size(s * 0.68f, s * 0.11f)
            )
        }

        val mainPath = buildPiecePath(piece.type, style, ox, oy, s)

        if (style != PieceSetStyle.MINIMAL) {
            if (style == PieceSetStyle.GLASS || style == PieceSetStyle.PIECES_3D) {
                val highlight = if (isWhite) Color.White else Color(0xFF455063)
                drawPath(
                    path = mainPath,
                    brush = Brush.linearGradient(
                        colors = listOf(highlight, baseFill),
                        start = Offset(ox + s * 0.2f, oy + s * 0.1f),
                        end = Offset(ox + s * 0.8f, oy + s * 0.9f)
                    ),
                    style = Fill
                )
            } else {
                drawPath(path = mainPath, color = baseFill, style = Fill)
            }
        }

        drawPath(
            path = mainPath,
            color = outlineColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Interior Staunton / Royal / Artistic accents (collar rings, cross on King, crown pearls on Queen, Bishop miter slit)
        if (!silhouetteOnly) {
            drawPieceInteriorDetails(piece.type, style, ox, oy, s, outlineColor, strokeWidth * 0.8f)
        }
    }

    private fun buildPiecePath(
        type: PieceType,
        style: PieceSetStyle,
        ox: Float,
        oy: Float,
        s: Float
    ): Path = Path().apply {
        val geometric = style == PieceSetStyle.MODERN || style == PieceSetStyle.ARTISTIC
        when (type) {
            PieceType.PAWN -> {
                // Base pedestal + tapered stem + spherical head
                moveTo(ox + s * 0.22f, oy + s * 0.86f)
                lineTo(ox + s * 0.78f, oy + s * 0.86f)
                quadraticTo(ox + s * 0.76f, oy + s * 0.74f, ox + s * 0.63f, oy + s * 0.70f)
                quadraticTo(ox + s * 0.58f, oy + s * 0.52f, ox + s * 0.57f, oy + s * 0.43f)
                cubicTo(ox + s * 0.70f, oy + s * 0.38f, ox + s * 0.68f, oy + s * 0.16f, ox + s * 0.50f, oy + s * 0.16f)
                cubicTo(ox + s * 0.32f, oy + s * 0.16f, ox + s * 0.30f, oy + s * 0.38f, ox + s * 0.43f, oy + s * 0.43f)
                quadraticTo(ox + s * 0.42f, oy + s * 0.52f, ox + s * 0.37f, oy + s * 0.70f)
                quadraticTo(ox + s * 0.24f, oy + s * 0.74f, ox + s * 0.22f, oy + s * 0.86f)
                close()
            }

            PieceType.ROOK -> {
                // Fortress tower with three battlements
                moveTo(ox + s * 0.19f, oy + s * 0.87f)
                lineTo(ox + s * 0.81f, oy + s * 0.87f)
                lineTo(ox + s * 0.76f, oy + s * 0.75f)
                lineTo(ox + s * 0.69f, oy + s * 0.71f)
                lineTo(ox + s * 0.67f, oy + s * 0.35f)
                lineTo(ox + s * 0.75f, oy + s * 0.29f)
                lineTo(ox + s * 0.75f, oy + s * 0.16f)
                lineTo(ox + s * 0.63f, oy + s * 0.16f)
                lineTo(ox + s * 0.63f, oy + s * 0.24f)
                lineTo(ox + s * 0.56f, oy + s * 0.24f)
                lineTo(ox + s * 0.56f, oy + s * 0.16f)
                lineTo(ox + s * 0.44f, oy + s * 0.16f)
                lineTo(ox + s * 0.44f, oy + s * 0.24f)
                lineTo(ox + s * 0.37f, oy + s * 0.24f)
                lineTo(ox + s * 0.37f, oy + s * 0.16f)
                lineTo(ox + s * 0.25f, oy + s * 0.16f)
                lineTo(ox + s * 0.25f, oy + s * 0.29f)
                lineTo(ox + s * 0.33f, oy + s * 0.35f)
                lineTo(ox + s * 0.31f, oy + s * 0.71f)
                lineTo(ox + s * 0.24f, oy + s * 0.75f)
                close()
            }

            PieceType.KNIGHT -> {
                // Classic Staunton warhorse profile facing left
                moveTo(ox + s * 0.20f, oy + s * 0.87f)
                lineTo(ox + s * 0.80f, oy + s * 0.87f)
                quadraticTo(ox + s * 0.79f, oy + s * 0.74f, ox + s * 0.69f, oy + s * 0.69f)
                cubicTo(ox + s * 0.76f, oy + s * 0.50f, ox + s * 0.74f, oy + s * 0.27f, ox + s * 0.54f, oy + s * 0.17f)
                lineTo(ox + s * 0.47f, oy + s * 0.11f) // Ear tip
                lineTo(ox + s * 0.42f, oy + s * 0.19f)
                quadraticTo(ox + s * 0.26f, oy + s * 0.25f, ox + s * 0.20f, oy + s * 0.40f) // Muzzle
                quadraticTo(ox + s * 0.18f, oy + s * 0.47f, ox + s * 0.27f, oy + s * 0.48f)
                lineTo(ox + s * 0.38f, oy + s * 0.43f) // Jawline
                quadraticTo(ox + s * 0.43f, oy + s * 0.55f, ox + s * 0.31f, oy + s * 0.69f)
                quadraticTo(ox + s * 0.21f, oy + s * 0.74f, ox + s * 0.20f, oy + s * 0.87f)
                close()
            }

            PieceType.BISHOP -> {
                // Tall miter + finial orb + flared base
                moveTo(ox + s * 0.19f, oy + s * 0.87f)
                lineTo(ox + s * 0.81f, oy + s * 0.87f)
                quadraticTo(ox + s * 0.76f, oy + s * 0.75f, ox + s * 0.64f, oy + s * 0.71f)
                cubicTo(ox + s * 0.72f, oy + s * 0.54f, ox + s * 0.69f, oy + s * 0.31f, ox + s * 0.54f, oy + s * 0.21f)
                cubicTo(ox + s * 0.58f, oy + s * 0.13f, ox + s * 0.42f, oy + s * 0.13f, ox + s * 0.46f, oy + s * 0.21f)
                cubicTo(ox + s * 0.31f, oy + s * 0.31f, ox + s * 0.28f, oy + s * 0.54f, ox + s * 0.36f, oy + s * 0.71f)
                quadraticTo(ox + s * 0.24f, oy + s * 0.75f, ox + s * 0.19f, oy + s * 0.87f)
                close()
            }

            PieceType.QUEEN -> {
                // Five-pointed regal coronet
                moveTo(ox + s * 0.18f, oy + s * 0.87f)
                lineTo(ox + s * 0.82f, oy + s * 0.87f)
                lineTo(ox + s * 0.75f, oy + s * 0.73f)
                lineTo(ox + s * 0.85f, oy + s * 0.28f)
                lineTo(ox + s * 0.68f, oy + s * 0.50f)
                lineTo(ox + s * 0.62f, oy + s * 0.21f)
                lineTo(ox + s * 0.54f, oy + s * 0.47f)
                lineTo(ox + s * 0.50f, oy + s * 0.17f)
                lineTo(ox + s * 0.46f, oy + s * 0.47f)
                lineTo(ox + s * 0.38f, oy + s * 0.21f)
                lineTo(ox + s * 0.32f, oy + s * 0.50f)
                lineTo(ox + s * 0.15f, oy + s * 0.28f)
                lineTo(ox + s * 0.25f, oy + s * 0.73f)
                if (geometric) lineTo(ox + s * 0.18f, oy + s * 0.87f)
                close()
            }

            PieceType.KING -> {
                // Imperial arched crown (cross drawn cleanly on top)
                moveTo(ox + s * 0.18f, oy + s * 0.88f)
                lineTo(ox + s * 0.82f, oy + s * 0.88f)
                lineTo(ox + s * 0.76f, oy + s * 0.73f)
                cubicTo(ox + s * 0.86f, oy + s * 0.50f, ox + s * 0.76f, oy + s * 0.29f, ox + s * 0.55f, oy + s * 0.32f)
                lineTo(ox + s * 0.50f, oy + s * 0.25f)
                lineTo(ox + s * 0.45f, oy + s * 0.32f)
                cubicTo(ox + s * 0.24f, oy + s * 0.29f, ox + s * 0.14f, oy + s * 0.50f, ox + s * 0.24f, oy + s * 0.73f)
                close()
            }
        }
    }

    private fun DrawScope.drawPieceInteriorDetails(
        type: PieceType,
        style: PieceSetStyle,
        ox: Float,
        oy: Float,
        s: Float,
        detailColor: Color,
        w: Float
    ) {
        // Base collar band
        drawLine(
            color = detailColor,
            start = Offset(ox + s * 0.26f, oy + s * 0.78f),
            end = Offset(ox + s * 0.74f, oy + s * 0.78f),
            strokeWidth = w,
            cap = StrokeCap.Round
        )

        when (type) {
            PieceType.KING -> {
                // Crisp Royal Cross at apex
                drawLine(
                    color = detailColor,
                    start = Offset(ox + s * 0.50f, oy + s * 0.08f),
                    end = Offset(ox + s * 0.50f, oy + s * 0.25f),
                    strokeWidth = w * 1.35f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = detailColor,
                    start = Offset(ox + s * 0.41f, oy + s * 0.15f),
                    end = Offset(ox + s * 0.59f, oy + s * 0.15f),
                    strokeWidth = w * 1.35f,
                    cap = StrokeCap.Round
                )
            }
            PieceType.QUEEN -> {
                val r = s * 0.032f
                for ((px, py) in arrayOf(0.15f to 0.26f, 0.38f to 0.19f, 0.50f to 0.15f, 0.62f to 0.19f, 0.85f to 0.26f)) {
                    drawCircle(color = detailColor, radius = r, center = Offset(ox + s * px, oy + s * py))
                }
            }
            PieceType.BISHOP -> {
                // Diagonal miter slit
                drawLine(
                    color = detailColor,
                    start = Offset(ox + s * 0.44f, oy + s * 0.46f),
                    end = Offset(ox + s * 0.57f, oy + s * 0.34f),
                    strokeWidth = w,
                    cap = StrokeCap.Round
                )
            }
            PieceType.KNIGHT -> {
                // Expressive eye dot
                drawCircle(color = detailColor, radius = s * 0.026f, center = Offset(ox + s * 0.38f, oy + s * 0.29f))
            }
            PieceType.ROOK -> {
                if (style == PieceSetStyle.ROYAL || style == PieceSetStyle.CLASSIC_STAUNTON) {
                    drawRoundRect(
                        color = detailColor,
                        topLeft = Offset(ox + s * 0.33f, oy + s * 0.35f),
                        size = Size(s * 0.34f, s * 0.02f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }
            PieceType.PAWN -> Unit
        }
    }
}
