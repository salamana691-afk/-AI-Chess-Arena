package com.example.chess

import kotlin.math.abs

object ChessEngine {

    private val knightOffsets = listOf(
        -2 to -1, -2 to 1, -1 to -2, -1 to 2,
        1 to -2, 1 to 2, 2 to -1, 2 to 1
    )
    private val bishopDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    private val rookDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val queenDirs = bishopDirs + rookDirs
    private val promotionPieces = listOf(
        PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT
    )

    fun generateLegalMoves(position: ChessPosition): List<ChessMove> {
        val pseudoMoves = generatePseudoLegalMoves(position)
        return pseudoMoves.filter { move ->
            val afterPos = applyMoveUnchecked(position, move)
            !isInCheck(afterPos, position.sideToMove)
        }
    }

    fun legalMovesFrom(position: ChessPosition, from: Square): List<ChessMove> {
        return generateLegalMoves(position).filter { it.from == from }
    }

    fun applyUciMove(
        position: ChessPosition,
        uciInput: String,
        repetitionCounts: Map<String, Int> = emptyMap()
    ): MoveApplicationResult {
        val normalized = uciInput.trim().lowercase()
        if (normalized.length !in 4..5) {
            return MoveApplicationResult.Illegal("Format langkah UCI tidak valid: '$uciInput'")
        }
        val from = Square.fromAlgebraic(normalized.substring(0, 2))
            ?: return MoveApplicationResult.Illegal("Petak asal tidak valid pada '$uciInput'")
        val to = Square.fromAlgebraic(normalized.substring(2, 4))
            ?: return MoveApplicationResult.Illegal("Petak tujuan tidak valid pada '$uciInput'")
        val promo = if (normalized.length == 5) {
            PieceType.fromUciPromotion(normalized[4])
                ?: return MoveApplicationResult.Illegal("Bidak promosi tidak valid pada '$uciInput'")
        } else null

        val legalMoves = generateLegalMoves(position)
        val matched = legalMoves.firstOrNull { move ->
            move.from == from && move.to == to && move.promotion == promo
        } ?: run {
            // If AI omitted promotion char on a promoting pawn move, reject rather than guessing,
            // or give clear hint if promotion was missing.
            val missingPromo = promo == null && legalMoves.any { it.from == from && it.to == to && it.promotion != null }
            return if (missingPromo) {
                MoveApplicationResult.Illegal("Langkah '$uciInput' memerlukan sufiks promosi (mis. '${uciInput}q').")
            } else {
                MoveApplicationResult.Illegal("Langkah '$uciInput' ilegal pada posisi FEN ${position.toFen()}")
            }
        }

        return finalizeMove(position, matched, legalMoves, repetitionCounts)
    }

    fun applyMove(
        position: ChessPosition,
        from: Square,
        to: Square,
        promotion: PieceType? = null,
        repetitionCounts: Map<String, Int> = emptyMap()
    ): MoveApplicationResult {
        val legalMoves = generateLegalMoves(position)
        val matched = legalMoves.firstOrNull {
            it.from == from && it.to == to && it.promotion == promotion
        } ?: return MoveApplicationResult.Illegal("Langkah ${from.toAlgebraic()}${to.toAlgebraic()} tidak legal.")

        return finalizeMove(position, matched, legalMoves, repetitionCounts)
    }

    private fun finalizeMove(
        position: ChessPosition,
        matched: ChessMove,
        allLegalMovesBefore: List<ChessMove>,
        repetitionCounts: Map<String, Int>
    ): MoveApplicationResult.Success {
        val nextPosition = applyMoveUnchecked(position, matched)
        val newCounts = repetitionCounts.toMutableMap()
        val key = nextPosition.positionKey()
        newCounts[key] = (newCounts[key] ?: 0) + 1

        val status = computeStatus(nextPosition, newCounts)
        val isCheck = status == GameStatus.CHECK || status == GameStatus.CHECKMATE
        val isCheckmate = status == GameStatus.CHECKMATE
        val san = computeSan(position, matched, allLegalMovesBefore, isCheck, isCheckmate)

        return MoveApplicationResult.Success(
            newPosition = nextPosition,
            move = matched.copy(
                san = san,
                isCheck = isCheck,
                isCheckmate = isCheckmate
            ),
            status = status
        )
    }

    fun computeStatus(
        position: ChessPosition,
        repetitionCounts: Map<String, Int> = emptyMap()
    ): GameStatus {
        val inCheck = isInCheck(position, position.sideToMove)
        val hasLegalMoves = generateLegalMoves(position).isNotEmpty()

        if (!hasLegalMoves) {
            return if (inCheck) GameStatus.CHECKMATE else GameStatus.STALEMATE
        }
        if (position.halfmoveClock >= 100) {
            return GameStatus.DRAW_FIFTY_MOVE
        }
        if ((repetitionCounts[position.positionKey()] ?: 0) >= 3) {
            return GameStatus.DRAW_THREEFOLD_REPETITION
        }
        if (isInsufficientMaterial(position)) {
            return GameStatus.DRAW_INSUFFICIENT_MATERIAL
        }
        return if (inCheck) GameStatus.CHECK else GameStatus.IN_PROGRESS
    }

    fun isInCheck(position: ChessPosition, color: PieceColor): Boolean {
        val kingSq = findKingSquare(position, color) ?: return false
        return isSquareAttacked(position, kingSq, color.opposite())
    }

    fun findKingSquare(position: ChessPosition, color: PieceColor): Square? {
        for (i in 0..63) {
            val p = position.board[i]
            if (p != null && p.color == color && p.type == PieceType.KING) {
                return Square.fromIndex(i)
            }
        }
        return null
    }

    fun isSquareAttacked(position: ChessPosition, target: Square, byColor: PieceColor): Boolean {
        // Pawn attacks
        val pawnDir = if (byColor == PieceColor.WHITE) -1 else 1
        val pawnRank = target.rank + pawnDir
        if (pawnRank in 0..7) {
            for (df in listOf(-1, 1)) {
                val pf = target.file + df
                if (pf in 0..7) {
                    val p = position.pieceAt(pf, pawnRank)
                    if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for ((df, dr) in knightOffsets) {
            val nf = target.file + df
            val nr = target.rank + dr
            if (nf in 0..7 && nr in 0..7) {
                val p = position.pieceAt(nf, nr)
                if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val kf = target.file + df
                val kr = target.rank + dr
                if (kf in 0..7 && kr in 0..7) {
                    val p = position.pieceAt(kf, kr)
                    if (p != null && p.color == byColor && p.type == PieceType.KING) return true
                }
            }
        }

        // Sliding bishop/queen
        for ((df, dr) in bishopDirs) {
            var f = target.file + df
            var r = target.rank + dr
            while (f in 0..7 && r in 0..7) {
                val p = position.pieceAt(f, r)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                f += df
                r += dr
            }
        }

        // Sliding rook/queen
        for ((df, dr) in rookDirs) {
            var f = target.file + df
            var r = target.rank + dr
            while (f in 0..7 && r in 0..7) {
                val p = position.pieceAt(f, r)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                f += df
                r += dr
            }
        }

        return false
    }

    internal fun applyMoveUnchecked(position: ChessPosition, move: ChessMove): ChessPosition {
        val mutableBoard = position.board.toMutableList()
        val movingPiece = move.piece
        mutableBoard[move.from.index] = null

        if (move.isEnPassant) {
            val capturedPawnRank = move.from.rank
            mutableBoard[Square(move.to.file, capturedPawnRank).index] = null
        }

        if (move.isCastlingKingSide) {
            val rookFrom = Square(7, move.from.rank)
            val rookTo = Square(5, move.from.rank)
            mutableBoard[rookTo.index] = mutableBoard[rookFrom.index]
            mutableBoard[rookFrom.index] = null
        } else if (move.isCastlingQueenSide) {
            val rookFrom = Square(0, move.from.rank)
            val rookTo = Square(3, move.from.rank)
            mutableBoard[rookTo.index] = mutableBoard[rookFrom.index]
            mutableBoard[rookFrom.index] = null
        }

        val placedPiece = if (move.promotion != null) {
            ChessPiece(movingPiece.color, move.promotion)
        } else {
            movingPiece
        }
        mutableBoard[move.to.index] = placedPiece

        // Update castling rights
        var cr = position.castlingRights
        if (movingPiece.type == PieceType.KING) {
            cr = if (movingPiece.color == PieceColor.WHITE) {
                cr.copy(whiteKingSide = false, whiteQueenSide = false)
            } else {
                cr.copy(blackKingSide = false, blackQueenSide = false)
            }
        }
        if (movingPiece.type == PieceType.ROOK) {
            cr = revokeRookCastling(cr, move.from)
        }
        if (move.capturedPiece?.type == PieceType.ROOK) {
            cr = revokeRookCastling(cr, move.to)
        }

        // Update en passant target square
        val newEp = if (movingPiece.type == PieceType.PAWN && abs(move.to.rank - move.from.rank) == 2) {
            Square(move.from.file, (move.from.rank + move.to.rank) / 2)
        } else {
            null
        }

        val newHalfmove = if (movingPiece.type == PieceType.PAWN || move.capturedPiece != null || move.isEnPassant) {
            0
        } else {
            position.halfmoveClock + 1
        }
        val newFullmove = if (position.sideToMove == PieceColor.BLACK) {
            position.fullmoveNumber + 1
        } else {
            position.fullmoveNumber
        }

        return ChessPosition(
            board = mutableBoard,
            sideToMove = position.sideToMove.opposite(),
            castlingRights = cr,
            enPassantSquare = newEp,
            halfmoveClock = newHalfmove,
            fullmoveNumber = newFullmove
        )
    }

    private fun revokeRookCastling(cr: CastlingRights, square: Square): CastlingRights {
        return when (square) {
            Square(0, 0) -> cr.copy(whiteQueenSide = false)
            Square(7, 0) -> cr.copy(whiteKingSide = false)
            Square(0, 7) -> cr.copy(blackQueenSide = false)
            Square(7, 7) -> cr.copy(blackKingSide = false)
            else -> cr
        }
    }

    private fun generatePseudoLegalMoves(position: ChessPosition): List<ChessMove> {
        val moves = ArrayList<ChessMove>(48)
        val side = position.sideToMove

        for (i in 0..63) {
            val piece = position.board[i] ?: continue
            if (piece.color != side) continue
            val from = Square.fromIndex(i)

            when (piece.type) {
                PieceType.PAWN -> addPawnMoves(position, from, piece, moves)
                PieceType.KNIGHT -> addStepMoves(position, from, piece, knightOffsets, moves)
                PieceType.BISHOP -> addSlidingMoves(position, from, piece, bishopDirs, moves)
                PieceType.ROOK -> addSlidingMoves(position, from, piece, rookDirs, moves)
                PieceType.QUEEN -> addSlidingMoves(position, from, piece, queenDirs, moves)
                PieceType.KING -> addKingMoves(position, from, piece, moves)
            }
        }
        return moves
    }

    private fun addPawnMoves(
        position: ChessPosition,
        from: Square,
        piece: ChessPiece,
        out: MutableList<ChessMove>
    ) {
        val dir = if (piece.color == PieceColor.WHITE) 1 else -1
        val startRank = if (piece.color == PieceColor.WHITE) 1 else 6
        val promoRank = if (piece.color == PieceColor.WHITE) 7 else 0

        val oneStepRank = from.rank + dir
        if (oneStepRank in 0..7) {
            val oneStepSq = Square(from.file, oneStepRank)
            if (position.pieceAt(oneStepSq) == null) {
                if (oneStepRank == promoRank) {
                    for (promo in promotionPieces) {
                        out.add(ChessMove(from, oneStepSq, piece, promotion = promo))
                    }
                } else {
                    out.add(ChessMove(from, oneStepSq, piece))
                    if (from.rank == startRank) {
                        val twoStepSq = Square(from.file, from.rank + 2 * dir)
                        if (position.pieceAt(twoStepSq) == null) {
                            out.add(ChessMove(from, twoStepSq, piece))
                        }
                    }
                }
            }

            // Captures + En Passant
            for (df in listOf(-1, 1)) {
                val cf = from.file + df
                if (cf !in 0..7) continue
                val targetSq = Square(cf, oneStepRank)
                val targetPiece = position.pieceAt(targetSq)
                if (targetPiece != null && targetPiece.color != piece.color) {
                    if (oneStepRank == promoRank) {
                        for (promo in promotionPieces) {
                            out.add(ChessMove(from, targetSq, piece, capturedPiece = targetPiece, promotion = promo))
                        }
                    } else {
                        out.add(ChessMove(from, targetSq, piece, capturedPiece = targetPiece))
                    }
                } else if (position.enPassantSquare == targetSq) {
                    val epCaptured = position.pieceAt(cf, from.rank)
                    if (epCaptured != null && epCaptured.color != piece.color && epCaptured.type == PieceType.PAWN) {
                        out.add(
                            ChessMove(
                                from = from,
                                to = targetSq,
                                piece = piece,
                                capturedPiece = epCaptured,
                                isEnPassant = true
                            )
                        )
                    }
                }
            }
        }
    }

    private fun addStepMoves(
        position: ChessPosition,
        from: Square,
        piece: ChessPiece,
        offsets: List<Pair<Int, Int>>,
        out: MutableList<ChessMove>
    ) {
        for ((df, dr) in offsets) {
            val tf = from.file + df
            val tr = from.rank + dr
            if (tf !in 0..7 || tr !in 0..7) continue
            val to = Square(tf, tr)
            val target = position.pieceAt(to)
            if (target == null || target.color != piece.color) {
                out.add(ChessMove(from, to, piece, capturedPiece = target))
            }
        }
    }

    private fun addSlidingMoves(
        position: ChessPosition,
        from: Square,
        piece: ChessPiece,
        dirs: List<Pair<Int, Int>>,
        out: MutableList<ChessMove>
    ) {
        for ((df, dr) in dirs) {
            var f = from.file + df
            var r = from.rank + dr
            while (f in 0..7 && r in 0..7) {
                val to = Square(f, r)
                val target = position.pieceAt(to)
                if (target == null) {
                    out.add(ChessMove(from, to, piece))
                } else {
                    if (target.color != piece.color) {
                        out.add(ChessMove(from, to, piece, capturedPiece = target))
                    }
                    break
                }
                f += df
                r += dr
            }
        }
    }

    private fun addKingMoves(
        position: ChessPosition,
        from: Square,
        piece: ChessPiece,
        out: MutableList<ChessMove>
    ) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val tf = from.file + df
                val tr = from.rank + dr
                if (tf !in 0..7 || tr !in 0..7) continue
                val to = Square(tf, tr)
                val target = position.pieceAt(to)
                if (target == null || target.color != piece.color) {
                    out.add(ChessMove(from, to, piece, capturedPiece = target))
                }
            }
        }

        // Castling
        val homeRank = if (piece.color == PieceColor.WHITE) 0 else 7
        if (from != Square(4, homeRank)) return
        if (isSquareAttacked(position, from, piece.color.opposite())) return

        val cr = position.castlingRights
        val canKingSide = if (piece.color == PieceColor.WHITE) cr.whiteKingSide else cr.blackKingSide
        val canQueenSide = if (piece.color == PieceColor.WHITE) cr.whiteQueenSide else cr.blackQueenSide

        if (canKingSide) {
            val rook = position.pieceAt(7, homeRank)
            if (rook != null && rook.color == piece.color && rook.type == PieceType.ROOK &&
                position.pieceAt(5, homeRank) == null &&
                position.pieceAt(6, homeRank) == null &&
                !isSquareAttacked(position, Square(5, homeRank), piece.color.opposite()) &&
                !isSquareAttacked(position, Square(6, homeRank), piece.color.opposite())
            ) {
                out.add(ChessMove(from, Square(6, homeRank), piece, isCastlingKingSide = true))
            }
        }

        if (canQueenSide) {
            val rook = position.pieceAt(0, homeRank)
            if (rook != null && rook.color == piece.color && rook.type == PieceType.ROOK &&
                position.pieceAt(3, homeRank) == null &&
                position.pieceAt(2, homeRank) == null &&
                position.pieceAt(1, homeRank) == null &&
                !isSquareAttacked(position, Square(3, homeRank), piece.color.opposite()) &&
                !isSquareAttacked(position, Square(2, homeRank), piece.color.opposite())
            ) {
                out.add(ChessMove(from, Square(2, homeRank), piece, isCastlingQueenSide = true))
            }
        }
    }

    private fun isInsufficientMaterial(position: ChessPosition): Boolean {
        val minorWhite = mutableListOf<Pair<PieceType, Square>>()
        val minorBlack = mutableListOf<Pair<PieceType, Square>>()
        for (i in 0..63) {
            val p = position.board[i] ?: continue
            when (p.type) {
                PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
                PieceType.KNIGHT, PieceType.BISHOP -> {
                    val sq = Square.fromIndex(i)
                    if (p.color == PieceColor.WHITE) minorWhite.add(p.type to sq)
                    else minorBlack.add(p.type to sq)
                }
                PieceType.KING -> Unit
            }
        }
        val totalMinors = minorWhite.size + minorBlack.size
        if (totalMinors <= 1) return true
        if (minorWhite.size == 1 && minorBlack.size == 1 &&
            minorWhite[0].first == PieceType.BISHOP && minorBlack[0].first == PieceType.BISHOP
        ) {
            val wColor = (minorWhite[0].second.file + minorWhite[0].second.rank) % 2
            val bColor = (minorBlack[0].second.file + minorBlack[0].second.rank) % 2
            return wColor == bColor
        }
        return false
    }

    private fun computeSan(
        positionBefore: ChessPosition,
        move: ChessMove,
        legalMovesBefore: List<ChessMove>,
        isCheck: Boolean,
        isCheckmate: Boolean
    ): String {
        val base = when {
            move.isCastlingKingSide -> "O-O"
            move.isCastlingQueenSide -> "O-O-O"
            move.piece.type == PieceType.PAWN -> buildString {
                if (move.capturedPiece != null || move.isEnPassant) {
                    append(('a' + move.from.file))
                    append('x')
                }
                append(move.to.toAlgebraic())
                if (move.promotion != null) {
                    append('=')
                    append(move.promotion.sanLetter)
                }
            }
            else -> buildString {
                append(move.piece.type.sanLetter)
                val samePieceSameDest = legalMovesBefore.filter {
                    it.from != move.from &&
                        it.to == move.to &&
                        it.piece.type == move.piece.type
                }
                if (samePieceSameDest.isNotEmpty()) {
                    val fileUnique = samePieceSameDest.none { it.from.file == move.from.file }
                    val rankUnique = samePieceSameDest.none { it.from.rank == move.from.rank }
                    when {
                        fileUnique -> append('a' + move.from.file)
                        rankUnique -> append(move.from.rank + 1)
                        else -> append(move.from.toAlgebraic())
                    }
                }
                if (move.capturedPiece != null) append('x')
                append(move.to.toAlgebraic())
            }
        }

        val suffix = when {
            isCheckmate -> "#"
            isCheck -> "+"
            else -> ""
        }
        return base + suffix
    }
}
