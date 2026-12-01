package com.example.chess

import kotlin.math.max
import kotlin.math.min

data class PositionEval(
    /** Centipawn score from White's perspective (+ favors White, - favors Black). */
    val whiteCp: Int,
    val bestMoveUci: String? = null
) {
    fun formattedScore(): String {
        val pawns = whiteCp / 100.0
        return if (whiteCp >= 10000) "M+"
        else if (whiteCp <= -10000) "M-"
        else if (whiteCp >= 0) String.format("+%.2f", pawns)
        else String.format("%.2f", pawns)
    }
}

/**
 * Real alpha-beta pruning chess evaluator using material values, piece-square tables,
 * mobility hints, and tactical capture ordering.
 * Provides genuine centipawn evaluation and blunder detection.
 */
object BoardEvaluator {

    private const val INF = 1_000_000
    private const val MATE_SCORE = 100_000
    private const val BLUNDER_THRESHOLD_CP = 200

    private val pawnPst = intArrayOf(
         0,  0,  0,  0,  0,  0,  0,  0,
         5, 10, 10,-20,-20, 10, 10,  5,
         5, -5,-10,  0,  0,-10, -5,  5,
         0,  0,  0, 20, 20,  0,  0,  0,
         5,  5, 10, 25, 25, 10,  5,  5,
        10, 10, 20, 30, 30, 20, 10, 10,
        50, 50, 50, 50, 50, 50, 50, 50,
         0,  0,  0,  0,  0,  0,  0,  0
    )

    private val knightPst = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -30,  5, 10, 15, 15, 10,  5,-30,
        -30,  0, 15, 20, 20, 15,  0,-30,
        -30,  5, 15, 20, 20, 15,  5,-30,
        -30,  0, 10, 15, 15, 10,  0,-30,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )

    private val bishopPst = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  5,  0,  0,  0,  0,  5,-10,
        -10, 10, 10, 10, 10, 10, 10,-10,
        -10,  0, 10, 10, 10, 10,  0,-10,
        -10,  5,  5, 10, 10,  5,  5,-10,
        -10,  0,  5, 10, 10,  5,  0,-10,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )

    private val rookPst = intArrayOf(
         0,  0,  0,  5,  5,  0,  0,  0,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
         5, 10, 10, 10, 10, 10, 10,  5,
         0,  0,  0,  0,  0,  0,  0,  0
    )

    private val queenPst = intArrayOf(
        -20,-10,-10, -5, -5,-10,-10,-20,
        -10,  0,  5,  0,  0,  0,  0,-10,
        -10,  5,  5,  5,  5,  5,  0,-10,
          0,  0,  5,  5,  5,  5,  0, -5,
         -5,  0,  5,  5,  5,  5,  0, -5,
        -10,  0,  5,  5,  5,  5,  0,-10,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -20,-10,-10, -5, -5,-10,-10,-20
    )

    private val kingMidPst = intArrayOf(
         20, 30, 10,  0,  0, 10, 30, 20,
         20, 20,  0,  0,  0,  0, 20, 20,
        -10,-20,-20,-20,-20,-20,-20,-10,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30
    )

    fun evaluateStaticWhiteCp(position: ChessPosition): Int {
        var score = 0
        for (i in 0..63) {
            val piece = position.board[i] ?: continue
            val sq = Square.fromIndex(i)
            val pstRank = if (piece.color == PieceColor.WHITE) sq.rank else (7 - sq.rank)
            val pstIdx = pstRank * 8 + sq.file
            val positional = when (piece.type) {
                PieceType.PAWN -> pawnPst[pstIdx]
                PieceType.KNIGHT -> knightPst[pstIdx]
                PieceType.BISHOP -> bishopPst[pstIdx]
                PieceType.ROOK -> rookPst[pstIdx]
                PieceType.QUEEN -> queenPst[pstIdx]
                PieceType.KING -> kingMidPst[pstIdx]
            }
            val totalPieceScore = piece.type.materialValue + positional
            if (piece.color == PieceColor.WHITE) score += totalPieceScore else score -= totalPieceScore
        }
        return score
    }

    /**
     * Searches to [depth] plies and returns the evaluation from White's perspective + best move.
     */
    fun evaluatePosition(position: ChessPosition, depth: Int = 2): PositionEval {
        val legalMoves = orderMoves(ChessEngine.generateLegalMoves(position))
        if (legalMoves.isEmpty()) {
            val score = if (ChessEngine.isInCheck(position, position.sideToMove)) {
                if (position.sideToMove == PieceColor.WHITE) -MATE_SCORE else MATE_SCORE
            } else {
                0
            }
            return PositionEval(whiteCp = score, bestMoveUci = null)
        }

        val maximizing = position.sideToMove == PieceColor.WHITE
        var bestMove = legalMoves.first()
        var bestScore = if (maximizing) -INF else INF
        var alpha = -INF
        var beta = INF

        for (move in legalMoves) {
            val next = ChessEngine.applyMoveUnchecked(position, move)
            val score = alphaBeta(next, depth - 1, alpha, beta, !maximizing, ply = 1)
            if (maximizing) {
                if (score > bestScore) {
                    bestScore = score
                    bestMove = move
                }
                alpha = max(alpha, bestScore)
            } else {
                if (score < bestScore) {
                    bestScore = score
                    bestMove = move
                }
                beta = min(beta, bestScore)
            }
        }

        return PositionEval(whiteCp = bestScore, bestMoveUci = bestMove.uci)
    }

    /**
     * Calculates genuine blunder detection:
     * Compares the centipawn evaluation of the best available move vs the played move.
     * If the mover lost >= 200 cp (and was not already down > 900 cp), flags as a blunder.
     */
    fun isMoveBlunder(
        positionBefore: ChessPosition,
        playedMove: ChessMove,
        evalBefore: PositionEval,
        evalAfterWhiteCp: Int
    ): Boolean {
        val mover = positionBefore.sideToMove
        if (evalBefore.bestMoveUci == playedMove.uci) return false

        val bestForMover = if (mover == PieceColor.WHITE) evalBefore.whiteCp else -evalBefore.whiteCp
        val actualForMover = if (mover == PieceColor.WHITE) evalAfterWhiteCp else -evalAfterWhiteCp

        // If already hopelessly lost (< -9.0 pawns), don't inflate blunder counts for forced losses
        if (bestForMover < -900) return false

        val cpLoss = bestForMover - actualForMover
        return cpLoss >= BLUNDER_THRESHOLD_CP
    }

    private fun alphaBeta(
        position: ChessPosition,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        maximizing: Boolean,
        ply: Int
    ): Int {
        if (depth <= 0) {
            return evaluateStaticWhiteCp(position)
        }

        val legalMoves = orderMoves(ChessEngine.generateLegalMoves(position))
        if (legalMoves.isEmpty()) {
            return if (ChessEngine.isInCheck(position, position.sideToMove)) {
                if (position.sideToMove == PieceColor.WHITE) -MATE_SCORE + ply else MATE_SCORE - ply
            } else {
                0
            }
        }

        var alpha = alphaInit
        var beta = betaInit

        if (maximizing) {
            var value = -INF
            for (move in legalMoves) {
                val next = ChessEngine.applyMoveUnchecked(position, move)
                value = max(value, alphaBeta(next, depth - 1, alpha, beta, false, ply + 1))
                alpha = max(alpha, value)
                if (alpha >= beta) break
            }
            return value
        } else {
            var value = INF
            for (move in legalMoves) {
                val next = ChessEngine.applyMoveUnchecked(position, move)
                value = min(value, alphaBeta(next, depth - 1, alpha, beta, true, ply + 1))
                beta = min(beta, value)
                if (alpha >= beta) break
            }
            return value
        }
    }

    private fun orderMoves(moves: List<ChessMove>): List<ChessMove> {
        return moves.sortedByDescending { move ->
            var priority = 0
            if (move.capturedPiece != null) {
                priority += move.capturedPiece.type.materialValue * 10 - move.piece.type.materialValue
            }
            if (move.promotion != null) {
                priority += move.promotion.materialValue * 8
            }
            if (move.isCastlingKingSide || move.isCastlingQueenSide) {
                priority += 60
            }
            priority
        }
    }
}
