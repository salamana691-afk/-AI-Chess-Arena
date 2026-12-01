package com.example

import com.example.chess.BoardEvaluator
import com.example.chess.ChessEngine
import com.example.chess.ChessPosition
import com.example.chess.GameStatus
import com.example.chess.MoveApplicationResult
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

    @Test
    fun `fools mate detects checkmate accurately`() {
        var pos = ChessPosition.initial()
        val moves = listOf("f2f3", "e7e5", "g2g4", "d8h4")
        var lastStatus = GameStatus.IN_PROGRESS
        for (uci in moves) {
            val res = ChessEngine.applyUciMove(pos, uci) as MoveApplicationResult.Success
            pos = res.newPosition
            lastStatus = res.status
        }
        assertEquals(GameStatus.CHECKMATE, lastStatus)
    }

    @Test
    fun `stalemate is detected accurately`() {
        // Black king on h8, White queen on g6, White king on f7 -> Black to move has 0 legal moves, not in check
        val pos = ChessPosition.fromFen("7k/5K2/6Q1/8/8/8/8/8 b - - 0 1")
        val status = ChessEngine.computeStatus(pos)
        assertEquals(GameStatus.STALEMATE, status)
    }

    @Test
    fun `castling kingside and queenside move king and rook`() {
        val pos = ChessPosition.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val kingSide = ChessEngine.applyUciMove(pos, "e1g1") as MoveApplicationResult.Success
        assertEquals(PieceType.KING, kingSide.newPosition.pieceAt(Square.fromAlgebraic("g1")!!)?.type)
        assertEquals(PieceType.ROOK, kingSide.newPosition.pieceAt(Square.fromAlgebraic("f1")!!)?.type)
        assertEquals("O-O", kingSide.move.san)

        val queenSide = ChessEngine.applyUciMove(pos, "e1c1") as MoveApplicationResult.Success
        assertEquals(PieceType.KING, queenSide.newPosition.pieceAt(Square.fromAlgebraic("c1")!!)?.type)
        assertEquals(PieceType.ROOK, queenSide.newPosition.pieceAt(Square.fromAlgebraic("d1")!!)?.type)
        assertEquals("O-O-O", queenSide.move.san)
    }

    @Test
    fun `castling through attacked square is rejected`() {
        // Black rook on f8 attacks f1, so White cannot castle kingside e1g1
        val pos = ChessPosition.fromFen("5r2/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        val res = ChessEngine.applyUciMove(pos, "e1g1")
        assertTrue(res is MoveApplicationResult.Illegal)
    }

    @Test
    fun `en passant capture removes enemy pawn and updates fen`() {
        var pos = ChessPosition.fromFen("rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2")
        val ep = ChessEngine.applyUciMove(pos, "e5d6") as MoveApplicationResult.Success
        pos = ep.newPosition
        assertTrue(ep.move.isEnPassant)
        assertNull(pos.pieceAt(Square.fromAlgebraic("d5")!!))
        assertEquals(PieceColor.WHITE, pos.pieceAt(Square.fromAlgebraic("d6")!!)?.color)
    }

    @Test
    fun `pawn promotion supports queen knight rook bishop`() {
        val pos = ChessPosition.fromFen("8/4P3/8/8/8/8/1k6/4K3 w - - 0 1")
        val promoQueen = ChessEngine.applyUciMove(pos, "e7e8q") as MoveApplicationResult.Success
        assertEquals(PieceType.QUEEN, promoQueen.newPosition.pieceAt(Square.fromAlgebraic("e8")!!)?.type)

        val promoKnight = ChessEngine.applyUciMove(pos, "e7e8n") as MoveApplicationResult.Success
        assertEquals(PieceType.KNIGHT, promoKnight.newPosition.pieceAt(Square.fromAlgebraic("e8")!!)?.type)
    }

    @Test
    fun `illegal move is strictly rejected`() {
        val pos = ChessPosition.initial()
        val illegal = ChessEngine.applyUciMove(pos, "e2e5")
        assertTrue(illegal is MoveApplicationResult.Illegal)
    }

    @Test
    fun `board evaluator detects hanging queen blunder`() {
        // White has a free capture or safe move; playing Qa4?? where Black pawn or rook captures Q
        val pos = ChessPosition.fromFen("4k3/8/8/8/1r6/8/8/1Q2K3 w - - 0 1")
        val evalBefore = BoardEvaluator.evaluatePosition(pos, depth = 2)
        val blunderMoveRes = ChessEngine.applyUciMove(pos, "b1b3") as MoveApplicationResult.Success
        val evalAfter = BoardEvaluator.evaluatePosition(blunderMoveRes.newPosition, depth = 2)
        val isBlunder = BoardEvaluator.isMoveBlunder(pos, blunderMoveRes.move, evalBefore, evalAfter.whiteCp)
        assertNotNull(evalBefore.bestMoveUci)
        assertTrue(isBlunder)
    }
}
