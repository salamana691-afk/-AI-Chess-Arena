package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.chess.ChessPiece
import com.example.chess.PieceColor
import com.example.chess.PieceType

@Composable
fun ChessPieceGraphic(
    piece: ChessPiece,
    modifier: Modifier = Modifier
) {
    val label = "${if (piece.color == PieceColor.WHITE) "White" else "Black"} ${piece.type.name.lowercase()}"
    Box(
        modifier = modifier.semantics { contentDescription = label }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val isWhite = piece.color == PieceColor.WHITE
            val fillBrush = if (isWhite) {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFD6E6FF))
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF282B44), Color(0xFF0E101D))
                )
            }
            val strokeColor = if (isWhite) Color(0xFF14243E) else Color(0xFFC77DFF)
            val detailColor = if (isWhite) Color(0xFF14243E) else Color(0xFF00E5FF)
            val strokeWidth = size.minDimension * 0.055f

            when (piece.type) {
                PieceType.PAWN -> drawPawn(fillBrush, strokeColor, strokeWidth)
                PieceType.ROOK -> drawRook(fillBrush, strokeColor, detailColor, strokeWidth)
                PieceType.KNIGHT -> drawKnight(fillBrush, strokeColor, detailColor, strokeWidth)
                PieceType.BISHOP -> drawBishop(fillBrush, strokeColor, detailColor, strokeWidth)
                PieceType.QUEEN -> drawQueen(fillBrush, strokeColor, detailColor, strokeWidth)
                PieceType.KING -> drawKing(fillBrush, strokeColor, detailColor, strokeWidth)
            }
        }
    }
}

private fun DrawScope.drawBase(
    fill: Brush,
    stroke: Color,
    strokeW: Float,
    topY: Float = 0.78f,
    bottomY: Float = 0.90f,
    halfWidth: Float = 0.31f
) {
    val w = size.width
    val h = size.height
    val rect = Rect(
        left = w * (0.5f - halfWidth),
        top = h * topY,
        right = w * (0.5f + halfWidth),
        bottom = h * bottomY
    )
    drawRoundRect(
        brush = fill,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        style = Fill
    )
    drawRoundRect(
        color = stroke,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        style = Stroke(width = strokeW, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawPawn(fill: Brush, stroke: Color, strokeW: Float) {
    val w = size.width
    val h = size.height
    val body = Path().apply {
        moveTo(w * 0.28f, h * 0.78f)
        cubicTo(w * 0.33f, h * 0.60f, w * 0.40f, h * 0.48f, w * 0.41f, h * 0.42f)
        lineTo(w * 0.59f, h * 0.42f)
        cubicTo(w * 0.60f, h * 0.48f, w * 0.67f, h * 0.60f, w * 0.72f, h * 0.78f)
        close()
    }
    drawPath(body, fill)
    drawPath(body, stroke, style = Stroke(strokeW, join = StrokeJoin.Round))

    // Collar
    drawRoundRect(
        brush = fill,
        topLeft = Offset(w * 0.34f, h * 0.37f),
        size = Size(w * 0.32f, h * 0.08f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    drawRoundRect(
        color = stroke,
        topLeft = Offset(w * 0.34f, h * 0.37f),
        size = Size(w * 0.32f, h * 0.08f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        style = Stroke(strokeW)
    )

    // Head
    drawCircle(brush = fill, radius = w * 0.145f, center = Offset(w * 0.5f, h * 0.25f))
    drawCircle(color = stroke, radius = w * 0.145f, center = Offset(w * 0.5f, h * 0.25f), style = Stroke(strokeW))

    drawBase(fill, stroke, strokeW, halfWidth = 0.27f)
}

private fun DrawScope.drawRook(fill: Brush, stroke: Color, detail: Color, strokeW: Float) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.24f, h * 0.16f)
        lineTo(w * 0.34f, h * 0.16f)
        lineTo(w * 0.34f, h * 0.25f)
        lineTo(w * 0.44f, h * 0.25f)
        lineTo(w * 0.44f, h * 0.16f)
        lineTo(w * 0.56f, h * 0.16f)
        lineTo(w * 0.56f, h * 0.25f)
        lineTo(w * 0.66f, h * 0.25f)
        lineTo(w * 0.66f, h * 0.16f)
        lineTo(w * 0.76f, h * 0.16f)
        lineTo(w * 0.76f, h * 0.36f)
        lineTo(w * 0.68f, h * 0.42f)
        lineTo(w * 0.70f, h * 0.78f)
        lineTo(w * 0.30f, h * 0.78f)
        lineTo(w * 0.32f, h * 0.42f)
        lineTo(w * 0.24f, h * 0.36f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, stroke, style = Stroke(strokeW, join = StrokeJoin.Round))
    drawLine(
        color = detail,
        start = Offset(w * 0.33f, h * 0.43f),
        end = Offset(w * 0.67f, h * 0.43f),
        strokeWidth = strokeW * 0.7f,
        cap = StrokeCap.Round
    )
    drawBase(fill, stroke, strokeW, halfWidth = 0.29f)
}

private fun DrawScope.drawKnight(fill: Brush, stroke: Color, detail: Color, strokeW: Float) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.27f, h * 0.78f)
        cubicTo(w * 0.26f, h * 0.58f, w * 0.30f, h * 0.35f, w * 0.43f, h * 0.20f)
        lineTo(w * 0.42f, h * 0.12f)
        lineTo(w * 0.54f, h * 0.19f)
        cubicTo(w * 0.68f, h * 0.22f, w * 0.78f, h * 0.34f, w * 0.78f, h * 0.43f)
        cubicTo(w * 0.75f, h * 0.48f, w * 0.66f, h * 0.49f, w * 0.58f, h * 0.45f)
        cubicTo(w * 0.56f, h * 0.52f, w * 0.64f, h * 0.62f, w * 0.72f, h * 0.78f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, stroke, style = Stroke(strokeW, join = StrokeJoin.Round))
    // Eye
    drawCircle(color = detail, radius = w * 0.035f, center = Offset(w * 0.56f, h * 0.30f))
    drawBase(fill, stroke, strokeW, halfWidth = 0.30f)
}

private fun DrawScope.drawBishop(fill: Brush, stroke: Color, detail: Color, strokeW: Float) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.28f, h * 0.78f)
        cubicTo(w * 0.28f, h * 0.55f, w * 0.34f, h * 0.32f, w * 0.50f, h * 0.18f)
        cubicTo(w * 0.66f, h * 0.32f, w * 0.72f, h * 0.55f, w * 0.72f, h * 0.78f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, stroke, style = Stroke(strokeW, join = StrokeJoin.Round))

    // Mitre finial
    drawCircle(brush = fill, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.13f))
    drawCircle(color = stroke, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.13f), style = Stroke(strokeW))

    // Diagonal slash
    drawLine(
        color = detail,
        start = Offset(w * 0.43f, h * 0.36f),
        end = Offset(w * 0.58f, h * 0.51f),
        strokeWidth = strokeW * 0.85f,
        cap = StrokeCap.Round
    )
    drawBase(fill, stroke, strokeW, halfWidth = 0.29f)
}

private fun DrawScope.drawQueen(fill: Brush, stroke: Color, detail: Color, strokeW: Float) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.27f, h * 0.78f)
        lineTo(w * 0.17f, h * 0.30f)
        lineTo(w * 0.35f, h * 0.46f)
        lineTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.65f, h * 0.46f)
        lineTo(w * 0.83f, h * 0.30f)
        lineTo(w * 0.73f, h * 0.78f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, stroke, style = Stroke(strokeW, join = StrokeJoin.Round))

    // Crown jewels
    val tips = listOf(
        Offset(w * 0.17f, h * 0.27f),
        Offset(w * 0.50f, h * 0.18f),
        Offset(w * 0.83f, h * 0.27f)
    )
    for (tip in tips) {
        drawCircle(color = detail, radius = w * 0.048f, center = tip)
        drawCircle(color = stroke, radius = w * 0.048f, center = tip, style = Stroke(strokeW * 0.65f))
    }
    drawBase(fill, stroke, strokeW, halfWidth = 0.31f)
}

private fun DrawScope.drawKing(fill: Brush, stroke: Color, detail: Color, strokeW: Float) {
    val w = size.width
    val h = size.height
    // Cross
    drawLine(
        color = detail,
        start = Offset(w * 0.50f, h * 0.08f),
        end = Offset(w * 0.50f, h * 0.27f),
        strokeWidth = strokeW * 1.15f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = detail,
        start = Offset(w * 0.40f, h * 0.15f),
        end = Offset(w * 0.60f, h * 0.15f),
        strokeWidth = strokeW * 1.15f,
        cap = StrokeCap.Round
    )

    val path = Path().apply {
        moveTo(w * 0.27f, h * 0.78f)
        cubicTo(w * 0.18f, h * 0.48f, w * 0.23f, h * 0.28f, w * 0.40f, h * 0.31f)
        lineTo(w * 0.50f, h * 0.24f)
        lineTo(w * 0.60f, h * 0.31f)
        cubicTo(w * 0.77f, h * 0.28f, w * 0.82f, h * 0.48f, w * 0.73f, h * 0.78f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, stroke, style = Stroke(strokeW, join = StrokeJoin.Round))

    drawLine(
        color = detail,
        start = Offset(w * 0.50f, h * 0.32f),
        end = Offset(w * 0.50f, h * 0.70f),
        strokeWidth = strokeW * 0.65f,
        cap = StrokeCap.Round
    )
    drawBase(fill, stroke, strokeW, halfWidth = 0.31f)
}
