package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.ChessEngine
import com.example.chess.ChessPiece
import com.example.chess.ChessPosition
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.BoardCheckSquare
import com.example.ui.theme.BoardCoordDark
import com.example.ui.theme.BoardCoordLight
import com.example.ui.theme.BoardDarkSquare
import com.example.ui.theme.BoardLastMoveSquare
import com.example.ui.theme.BoardLegalDot
import com.example.ui.theme.BoardLightSquare
import com.example.ui.theme.BoardSelectedSquare
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun ChessBoardView(
    position: ChessPosition,
    selectedSquare: Square?,
    legalTargets: Set<Square>,
    lastMoveFrom: Square?,
    lastMoveTo: Square?,
    boardFlipped: Boolean,
    showCoordinates: Boolean,
    interactive: Boolean,
    onSquareTap: (Square) -> Unit,
    modifier: Modifier = Modifier
) {
    val checkedKingSquare = remember(position) {
        if (ChessEngine.isInCheck(position, position.sideToMove)) {
            ChessEngine.findKingSquare(position, position.sideToMove)
        } else null
    }

    // Track last moved piece for smooth sliding animation
    val animProgress = remember { Animatable(1f) }
    var animatingPiece by remember { mutableStateOf<ChessPiece?>(null) }
    var animFrom by remember { mutableStateOf<Square?>(null) }
    var animTo by remember { mutableStateOf<Square?>(null) }

    LaunchedEffect(lastMoveFrom, lastMoveTo, position) {
        if (lastMoveFrom != null && lastMoveTo != null) {
            val movedPiece = position.pieceAt(lastMoveTo)
            if (movedPiece != null) {
                animatingPiece = movedPiece
                animFrom = lastMoveFrom
                animTo = lastMoveTo
                animProgress.snapTo(0f)
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
                animatingPiece = null
            }
        }
    }

    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.65f), NeonPurple.copy(alpha = 0.65f))),
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("chess_board"),
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurface
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            val boardPx = constraints.maxWidth.toFloat()
            val sqPx = boardPx / 8f

            Column(modifier = Modifier.fillMaxSize()) {
                for (visualRow in 0..7) {
                    val rank = if (boardFlipped) visualRow else (7 - visualRow)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        for (visualCol in 0..7) {
                            val file = if (boardFlipped) (7 - visualCol) else visualCol
                            val square = Square(file, rank)
                            val isLight = (file + rank) % 2 == 1
                            val piece = position.pieceAt(square)
                            val isSelected = selectedSquare == square
                            val isLegal = square in legalTargets
                            val isLastMove = square == lastMoveFrom || square == lastMoveTo
                            val isCheckSquare = square == checkedKingSquare

                            val baseBg = if (isLight) BoardLightSquare else BoardDarkSquare
                            val overlayColor = when {
                                isCheckSquare -> BoardCheckSquare.copy(alpha = 0.62f)
                                isSelected -> BoardSelectedSquare.copy(alpha = 0.42f)
                                isLastMove -> BoardLastMoveSquare.copy(alpha = 0.34f)
                                else -> Color.Transparent
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(baseBg)
                                    .background(overlayColor)
                                    .clickable(enabled = interactive) { onSquareTap(square) }
                                    .semantics {
                                        contentDescription = "Square ${square.toAlgebraic()}"
                                    }
                                    .testTag("square_${square.toAlgebraic()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Legal move indicator
                                if (isLegal) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        if (piece != null) {
                                            drawCircle(
                                                color = BoardLegalDot.copy(alpha = 0.85f),
                                                radius = size.minDimension * 0.42f,
                                                style = Stroke(width = size.minDimension * 0.085f)
                                            )
                                        } else {
                                            drawCircle(
                                                color = BoardLegalDot.copy(alpha = 0.72f),
                                                radius = size.minDimension * 0.16f
                                            )
                                        }
                                    }
                                }

                                // Hide destination piece briefly while sliding animation plays
                                val hideForAnim = animatingPiece != null &&
                                    animProgress.value < 1f &&
                                    square == animTo

                                if (piece != null && !hideForAnim) {
                                    ChessPieceGraphic(
                                        piece = piece,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                    )
                                }

                                // Rank & File Coordinates
                                if (showCoordinates) {
                                    val coordColor = if (isLight) BoardCoordDark else BoardCoordLight
                                    if (visualCol == 0) {
                                        Text(
                                            text = "${rank + 1}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = coordColor,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(2.dp)
                                        )
                                    }
                                    if (visualRow == 7) {
                                        Text(
                                            text = "${'a' + file}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = coordColor,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sliding Piece Overlay
            val activeAnimPiece = animatingPiece
            val fromSq = animFrom
            val toSq = animTo
            if (activeAnimPiece != null && fromSq != null && toSq != null && animProgress.value < 1f) {
                val fromCol = if (boardFlipped) (7 - fromSq.file) else fromSq.file
                val fromRow = if (boardFlipped) fromSq.rank else (7 - fromSq.rank)
                val toCol = if (boardFlipped) (7 - toSq.file) else toSq.file
                val toRow = if (boardFlipped) toSq.rank else (7 - toSq.rank)

                val curX = (fromCol + (toCol - fromCol) * animProgress.value) * sqPx
                val curY = (fromRow + (toRow - fromRow) * animProgress.value) * sqPx
                val sqDp = with(androidx.compose.ui.platform.LocalDensity.current) { sqPx.toDp() }

                ChessPieceGraphic(
                    piece = activeAnimPiece,
                    modifier = Modifier
                        .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                        .size(sqDp)
                        .padding(3.dp)
                )
            }
        }
    }
}

@Composable
fun PawnPromotionDialog(
    color: PieceColor,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceElevated,
        titleContentColor = TextPrimary,
        title = {
            Text(
                text = "Promosi Pion",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for (type in options) {
                    Surface(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, ArenaBorder, RoundedCornerShape(12.dp))
                            .clickable { onSelect(type) }
                            .testTag("promo_${type.fenLetter}"),
                        color = ArenaSurface
                    ) {
                        ChessPieceGraphic(
                            piece = ChessPiece(color, type),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = NeonCyan)
            }
        }
    )
}
