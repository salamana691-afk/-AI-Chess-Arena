package com.example.chess

enum class PieceColor {
    WHITE, BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
    fun fenChar(): Char = if (this == WHITE) 'w' else 'b'
}

enum class PieceType(val fenLetter: Char, val sanLetter: String, val materialValue: Int) {
    PAWN('p', "", 100),
    KNIGHT('n', "N", 320),
    BISHOP('b', "B", 330),
    ROOK('r', "R", 500),
    QUEEN('q', "Q", 900),
    KING('k', "K", 20000);

    companion object {
        fun fromUciPromotion(ch: Char?): PieceType? = when (ch?.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }
    }
}

data class ChessPiece(
    val color: PieceColor,
    val type: PieceType
) {
    fun toFenChar(): Char = if (color == PieceColor.WHITE) {
        type.fenLetter.uppercaseChar()
    } else {
        type.fenLetter.lowercaseChar()
    }

    companion object {
        fun fromFenChar(ch: Char): ChessPiece? {
            val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            val type = when (ch.lowercaseChar()) {
                'p' -> PieceType.PAWN
                'n' -> PieceType.KNIGHT
                'b' -> PieceType.BISHOP
                'r' -> PieceType.ROOK
                'q' -> PieceType.QUEEN
                'k' -> PieceType.KING
                else -> return null
            }
            return ChessPiece(color, type)
        }
    }
}

/**
 * file: 0 (a) .. 7 (h)
 * rank: 0 (1) .. 7 (8)
 */
data class Square(val file: Int, val rank: Int) {
    val index: Int get() = rank * 8 + file
    val isValid: Boolean get() = file in 0..7 && rank in 0..7

    fun toAlgebraic(): String = "${('a' + file)}${rank + 1}"

    companion object {
        fun fromIndex(idx: Int): Square = Square(idx % 8, idx / 8)

        fun fromAlgebraic(str: String): Square? {
            if (str.length != 2) return null
            val f = str[0].lowercaseChar() - 'a'
            val r = str[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return Square(f, r)
        }
    }
}

data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
) {
    fun toFen(): String {
        val sb = StringBuilder()
        if (whiteKingSide) sb.append('K')
        if (whiteQueenSide) sb.append('Q')
        if (blackKingSide) sb.append('k')
        if (blackQueenSide) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        fun fromFen(str: String): CastlingRights {
            if (str == "-") return CastlingRights(false, false, false, false)
            return CastlingRights(
                whiteKingSide = 'K' in str,
                whiteQueenSide = 'Q' in str,
                blackKingSide = 'k' in str,
                blackQueenSide = 'q' in str
            )
        }
    }
}

enum class GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    STALEMATE,
    DRAW_FIFTY_MOVE,
    DRAW_INSUFFICIENT_MATERIAL,
    DRAW_THREEFOLD_REPETITION;

    val isGameOver: Boolean
        get() = this != IN_PROGRESS && this != CHECK
}

data class ChessMove(
    val from: Square,
    val to: Square,
    val piece: ChessPiece,
    val capturedPiece: ChessPiece? = null,
    val promotion: PieceType? = null,
    val isCastlingKingSide: Boolean = false,
    val isCastlingQueenSide: Boolean = false,
    val isEnPassant: Boolean = false,
    val san: String = "",
    val evalAfterCp: Int = 0,
    val isCheck: Boolean = false,
    val isCheckmate: Boolean = false,
    val isBlunder: Boolean = false
) {
    val uci: String
        get() = buildString {
            append(from.toAlgebraic())
            append(to.toAlgebraic())
            if (promotion != null) append(promotion.fenLetter)
        }
}

data class ChessPosition(
    val board: List<ChessPiece?>,
    val sideToMove: PieceColor = PieceColor.WHITE,
    val castlingRights: CastlingRights = CastlingRights(),
    val enPassantSquare: Square? = null,
    val halfmoveClock: Int = 0,
    val fullmoveNumber: Int = 1
) {
    fun pieceAt(square: Square): ChessPiece? = board[square.index]
    fun pieceAt(file: Int, rank: Int): ChessPiece? =
        if (file in 0..7 && rank in 0..7) board[rank * 8 + file] else null

    fun positionKey(): String {
        val sb = StringBuilder(80)
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val p = pieceAt(file, rank)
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
            if (rank > 0) sb.append('/')
        }
        sb.append(' ').append(sideToMove.fenChar())
        sb.append(' ').append(castlingRights.toFen())
        sb.append(' ').append(enPassantSquare?.toAlgebraic() ?: "-")
        return sb.toString()
    }

    fun toFen(): String = "${positionKey()} $halfmoveClock $fullmoveNumber"

    companion object {
        const val STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun initial(): ChessPosition = fromFen(STARTING_FEN)

        fun fromFen(fen: String): ChessPosition {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "Invalid FEN: $fen" }

            val ranks = parts[0].split('/')
            require(ranks.size == 8) { "Invalid FEN board ranks: $fen" }

            val squares = MutableList<ChessPiece?>(64) { null }
            for (fenRankIdx in 0..7) {
                val rank = 7 - fenRankIdx
                var file = 0
                for (ch in ranks[fenRankIdx]) {
                    if (ch.isDigit()) {
                        file += ch.digitToInt()
                    } else {
                        val piece = ChessPiece.fromFenChar(ch)
                            ?: throw IllegalArgumentException("Invalid FEN piece char: $ch")
                        require(file in 0..7) { "FEN rank overflow" }
                        squares[rank * 8 + file] = piece
                        file++
                    }
                }
                require(file == 8) { "FEN rank underflow at rank $rank" }
            }

            val side = when (parts[1]) {
                "w" -> PieceColor.WHITE
                "b" -> PieceColor.BLACK
                else -> throw IllegalArgumentException("Invalid FEN side: ${parts[1]}")
            }
            val castling = CastlingRights.fromFen(parts[2])
            val ep = if (parts[3] == "-") null else Square.fromAlgebraic(parts[3])
            val halfmove = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val fullmove = parts.getOrNull(5)?.toIntOrNull() ?: 1

            return ChessPosition(
                board = squares,
                sideToMove = side,
                castlingRights = castling,
                enPassantSquare = ep,
                halfmoveClock = halfmove,
                fullmoveNumber = fullmove
            )
        }
    }
}

sealed class MoveApplicationResult {
    data class Success(
        val newPosition: ChessPosition,
        val move: ChessMove,
        val status: GameStatus
    ) : MoveApplicationResult()

    data class Illegal(val reason: String) : MoveApplicationResult()
}
