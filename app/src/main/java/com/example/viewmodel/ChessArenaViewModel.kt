package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.chess.BoardEvaluator
import com.example.chess.ChessEngine
import com.example.chess.ChessMove
import com.example.chess.ChessPiece
import com.example.chess.ChessPosition
import com.example.chess.GameStatus
import com.example.chess.MoveApplicationResult
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.PositionEval
import com.example.chess.Square
import com.example.data.AiComment
import com.example.data.AiProvider
import com.example.data.ApiConfigState
import com.example.data.AppSettingsState
import com.example.data.MatchConfig
import com.example.data.MatchStatus
import com.example.data.MatchWinner
import com.example.data.PlayerConfig
import com.example.data.PlayerType
import com.example.data.RecordedMove
import com.example.data.local.ActiveMatchStore
import com.example.data.local.MatchStore
import com.example.data.local.SavedMatchRecord
import com.example.data.toWinner
import com.example.network.AiChessClient
import com.example.network.AiMoveOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class ChessArenaUiState(
    val matchId: String = "",
    val config: MatchConfig = MatchConfig(),
    val position: ChessPosition = ChessPosition.initial(),
    val gameStatus: GameStatus = GameStatus.IN_PROGRESS,
    val matchStatus: MatchStatus = MatchStatus.NOT_STARTED,
    val winner: MatchWinner = MatchWinner.NONE,
    val selectedSquare: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val pendingPromotion: Pair<Square, Square>? = null,
    val lastMoveFrom: Square? = null,
    val lastMoveTo: Square? = null,
    val moves: List<RecordedMove> = emptyList(),
    val comments: List<AiComment> = emptyList(),
    val currentEval: PositionEval = PositionEval(0),
    val elapsedMs: Long = 0L,
    val whiteBlunders: Int = 0,
    val blackBlunders: Int = 0,
    val whiteChecks: Int = 0,
    val blackChecks: Int = 0,
    val isAiThinking: Boolean = false,
    val thinkingPlayerName: String? = null,
    val errorBanner: String? = null,
    val isAuthError: Boolean = false,
    val showCommentsPanel: Boolean = true,
    val boardFlipped: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val activePlayer: PlayerConfig
        get() = if (position.sideToMove == PieceColor.WHITE) config.whitePlayer else config.blackPlayer

    val isHumanTurn: Boolean
        get() = activePlayer.type == PlayerType.HUMAN &&
            matchStatus == MatchStatus.RUNNING &&
            !gameStatus.isGameOver &&
            !isAiThinking

    val capturedByWhite: List<ChessPiece>
        get() = computeCapturedPieces(PieceColor.BLACK)

    val capturedByBlack: List<ChessPiece>
        get() = computeCapturedPieces(PieceColor.WHITE)

    private fun computeCapturedPieces(color: PieceColor): List<ChessPiece> {
        val starting = mapOf(
            PieceType.QUEEN to 1,
            PieceType.ROOK to 2,
            PieceType.BISHOP to 2,
            PieceType.KNIGHT to 2,
            PieceType.PAWN to 8
        )
        val present = mutableMapOf<PieceType, Int>()
        for (p in position.board) {
            if (p != null && p.color == color && p.type != PieceType.KING) {
                present[p.type] = (present[p.type] ?: 0) + 1
            }
        }
        val result = mutableListOf<ChessPiece>()
        for ((type, startCount) in starting) {
            val missing = (startCount - (present[type] ?: 0)).coerceAtLeast(0)
            repeat(missing) {
                result.add(ChessPiece(color, type))
            }
        }
        return result
    }
}

class ChessArenaViewModel(
    private val aiClient: AiChessClient,
    private val matchRepository: MatchStore,
    private val keyStorage: ActiveMatchStore,
    private val apiConfigFlow: StateFlow<ApiConfigState>,
    private val settingsFlow: StateFlow<AppSettingsState>,
    enableTimer: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChessArenaUiState())
    val uiState: StateFlow<ChessArenaUiState> = _uiState.asStateFlow()

    private val repetitionCounts = mutableMapOf<String, Int>()
    private var aiTurnJob: Job? = null
    private var timerJob: Job? = null

    init {
        if (enableTimer) {
            startTimerLoop()
        }
    }

    fun startNewMatch(config: MatchConfig) {
        cancelAiTurn()
        val initialPos = ChessPosition.initial()
        repetitionCounts.clear()
        repetitionCounts[initialPos.positionKey()] = 1

        val shouldFlip = config.whitePlayer.type != PlayerType.HUMAN && config.blackPlayer.type == PlayerType.HUMAN
        val startStatus = if (config.manualStepMode && config.whitePlayer.type != PlayerType.HUMAN) {
            MatchStatus.PAUSED
        } else {
            MatchStatus.RUNNING
        }

        val now = System.currentTimeMillis()
        _uiState.value = ChessArenaUiState(
            matchId = UUID.randomUUID().toString(),
            config = config,
            position = initialPos,
            gameStatus = GameStatus.IN_PROGRESS,
            matchStatus = startStatus,
            winner = MatchWinner.NONE,
            currentEval = PositionEval(0),
            elapsedMs = 0L,
            boardFlipped = shouldFlip,
            createdAtMs = now
        )
        persistCurrentMatch()

        if (startStatus == MatchStatus.RUNNING && config.whitePlayer.type != PlayerType.HUMAN) {
            scheduleAiMove()
        }
    }

    fun loadSavedMatch(matchId: String) {
        cancelAiTurn()
        viewModelScope.launch {
            val saved = matchRepository.loadMatchById(matchId) ?: return@launch
            val pos = runCatching { ChessPosition.fromFen(saved.currentFen) }
                .getOrElse { ChessPosition.initial() }

            repetitionCounts.clear()
            repetitionCounts[ChessPosition.initial().positionKey()] = 1
            for (m in saved.moves) {
                val p = runCatching { ChessPosition.fromFen(m.fenAfter) }.getOrNull()
                if (p != null) {
                    val key = p.positionKey()
                    repetitionCounts[key] = (repetitionCounts[key] ?: 0) + 1
                }
            }

            val lastMove = saved.moves.lastOrNull()
            val lastFrom = lastMove?.uci?.take(2)?.let { Square.fromAlgebraic(it) }
            val lastTo = lastMove?.uci?.drop(2)?.take(2)?.let { Square.fromAlgebraic(it) }
            val restoredStatus = when {
                saved.gameStatus.isGameOver -> MatchStatus.FINISHED
                saved.matchStatus == MatchStatus.RUNNING -> MatchStatus.PAUSED // Resume gracefully so AI doesn't ambush user on load
                else -> saved.matchStatus
            }

            val shouldFlip = saved.config.whitePlayer.type != PlayerType.HUMAN &&
                saved.config.blackPlayer.type == PlayerType.HUMAN

            _uiState.value = ChessArenaUiState(
                matchId = saved.id,
                config = saved.config,
                position = pos,
                gameStatus = saved.gameStatus,
                matchStatus = restoredStatus,
                winner = saved.winner,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo,
                moves = saved.moves,
                comments = saved.comments,
                currentEval = PositionEval(saved.currentEvalCp),
                elapsedMs = saved.durationMs,
                whiteBlunders = saved.whiteBlunders,
                blackBlunders = saved.blackBlunders,
                whiteChecks = saved.whiteChecks,
                blackChecks = saved.blackChecks,
                boardFlipped = shouldFlip,
                createdAtMs = saved.createdAtMs
            )
        }
    }

    fun onSquareTapped(square: Square) {
        val state = _uiState.value
        if (!state.isHumanTurn) return

        val selected = state.selectedSquare
        if (selected == null) {
            val piece = state.position.pieceAt(square) ?: return
            if (piece.color != state.position.sideToMove) return
            val targets = ChessEngine.legalMovesFrom(state.position, square).map { it.to }.toSet()
            _uiState.update { it.copy(selectedSquare = square, legalTargets = targets) }
            return
        }

        if (square == selected) {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
            return
        }

        if (square in state.legalTargets) {
            val matchingMoves = ChessEngine.legalMovesFrom(state.position, selected)
                .filter { it.to == square }
            if (matchingMoves.any { it.promotion != null }) {
                _uiState.update { it.copy(pendingPromotion = selected to square) }
            } else {
                applyHumanMove(selected, square, null)
            }
            return
        }

        val tappedPiece = state.position.pieceAt(square)
        if (tappedPiece != null && tappedPiece.color == state.position.sideToMove) {
            val targets = ChessEngine.legalMovesFrom(state.position, square).map { it.to }.toSet()
            _uiState.update { it.copy(selectedSquare = square, legalTargets = targets) }
        } else {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
        }
    }

    fun confirmPromotion(pieceType: PieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        _uiState.update { it.copy(pendingPromotion = null) }
        applyHumanMove(pending.first, pending.second, pieceType)
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null) }
    }

    private fun applyHumanMove(from: Square, to: Square, promotion: PieceType?) {
        val state = _uiState.value
        val posBefore = state.position
        val result = ChessEngine.applyMove(posBefore, from, to, promotion, repetitionCounts)
        if (result !is MoveApplicationResult.Success) {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
            return
        }

        viewModelScope.launch {
            val evalBefore = state.currentEval
            val evalAfter = withContext(Dispatchers.Default) {
                BoardEvaluator.evaluatePosition(result.newPosition, depth = 2)
            }
            val blunder = withContext(Dispatchers.Default) {
                BoardEvaluator.isMoveBlunder(posBefore, result.move, evalBefore, evalAfter.whiteCp)
            }

            commitValidatedMove(
                posBefore = posBefore,
                newPos = result.newPosition,
                move = result.move,
                newStatus = result.status,
                evalAfter = evalAfter,
                isBlunder = blunder,
                aiCommentText = null,
                aiEmotion = null
            )

            val updated = _uiState.value
            if (!updated.gameStatus.isGameOver &&
                updated.matchStatus == MatchStatus.RUNNING &&
                updated.activePlayer.type != PlayerType.HUMAN
            ) {
                scheduleAiMove()
            }
        }
    }

    fun startOrResumeMatch() {
        val state = _uiState.value
        if (state.gameStatus.isGameOver) return

        _uiState.update {
            it.copy(
                matchStatus = MatchStatus.RUNNING,
                errorBanner = null,
                isAuthError = false
            )
        }
        persistCurrentMatch()

        val updated = _uiState.value
        if (updated.activePlayer.type != PlayerType.HUMAN && !updated.isAiThinking) {
            scheduleAiMove()
        }
    }

    fun pauseMatch() {
        cancelAiTurn()
        _uiState.update {
            if (it.gameStatus.isGameOver) it
            else it.copy(matchStatus = MatchStatus.PAUSED, isAiThinking = false, thinkingPlayerName = null)
        }
        persistCurrentMatch()
    }

    fun restartMatch() {
        startNewMatch(_uiState.value.config)
    }

    fun triggerNextAiStep() {
        val state = _uiState.value
        if (state.gameStatus.isGameOver || state.isAiThinking) return
        if (state.activePlayer.type == PlayerType.HUMAN) return
        _uiState.update { it.copy(errorBanner = null, isAuthError = false) }
        scheduleAiMove(singleStepOverride = true)
    }

    fun retryAfterError() {
        startOrResumeMatch()
    }

    fun undoLastMove() {
        val state = _uiState.value
        if (state.moves.isEmpty()) return
        cancelAiTurn()

        // In Human vs AI, undo back to the human's turn when possible
        val pliesToUndo = if (
            state.config.whitePlayer.type == PlayerType.HUMAN &&
            state.config.blackPlayer.type != PlayerType.HUMAN &&
            state.position.sideToMove == PieceColor.WHITE &&
            state.moves.size >= 2
        ) 2 else if (
            state.config.blackPlayer.type == PlayerType.HUMAN &&
            state.config.whitePlayer.type != PlayerType.HUMAN &&
            state.position.sideToMove == PieceColor.BLACK &&
            state.moves.size >= 2
        ) 2 else 1

        val remainingMoves = state.moves.dropLast(pliesToUndo)
        val restoredFen = remainingMoves.lastOrNull()?.fenAfter ?: ChessPosition.STARTING_FEN
        val restoredPos = ChessPosition.fromFen(restoredFen)

        repetitionCounts.clear()
        repetitionCounts[ChessPosition.initial().positionKey()] = 1
        for (m in remainingMoves) {
            val p = ChessPosition.fromFen(m.fenAfter)
            val k = p.positionKey()
            repetitionCounts[k] = (repetitionCounts[k] ?: 0) + 1
        }

        val newGameStatus = ChessEngine.computeStatus(restoredPos, repetitionCounts)
        val maxRemainingMoveNum = remainingMoves.lastOrNull()?.moveNumber ?: 0
        val remainingComments = state.comments.filter { it.moveNumber <= maxRemainingMoveNum }

        var wBlunders = 0
        var bBlunders = 0
        var wChecks = 0
        var bChecks = 0
        for (m in remainingMoves) {
            if (m.side == PieceColor.WHITE) {
                if (m.isBlunder) wBlunders++
                if (m.isCheck) wChecks++
            } else {
                if (m.isBlunder) bBlunders++
                if (m.isCheck) bChecks++
            }
        }

        val lastMove = remainingMoves.lastOrNull()
        val lastFrom = lastMove?.uci?.take(2)?.let { Square.fromAlgebraic(it) }
        val lastTo = lastMove?.uci?.drop(2)?.take(2)?.let { Square.fromAlgebraic(it) }
        val evalCp = lastMove?.evalAfterCp ?: 0

        _uiState.update {
            it.copy(
                position = restoredPos,
                gameStatus = newGameStatus,
                matchStatus = if (it.activePlayer.type == PlayerType.HUMAN) MatchStatus.RUNNING else MatchStatus.PAUSED,
                winner = MatchWinner.NONE,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo,
                moves = remainingMoves,
                comments = remainingComments,
                currentEval = PositionEval(evalCp),
                whiteBlunders = wBlunders,
                blackBlunders = bBlunders,
                whiteChecks = wChecks,
                blackChecks = bChecks,
                isAiThinking = false,
                thinkingPlayerName = null,
                errorBanner = null,
                isAuthError = false
            )
        }
        persistCurrentMatch()
    }

    fun toggleCommentsPanel() {
        _uiState.update { it.copy(showCommentsPanel = !it.showCommentsPanel) }
    }

    fun flipBoard() {
        _uiState.update { it.copy(boardFlipped = !it.boardFlipped) }
    }

    fun updateLiveRoastConfig(roastLevel: com.example.data.RoastLevel) {
        _uiState.update { it.copy(config = it.config.copy(roastLevel = roastLevel)) }
        persistCurrentMatch()
    }

    fun updateLiveSpeed(speedMs: Long) {
        _uiState.update { it.copy(config = it.config.copy(autoPlaySpeedMs = speedMs)) }
        persistCurrentMatch()
    }

    fun toggleManualStepMode() {
        _uiState.update {
            it.copy(config = it.config.copy(manualStepMode = !it.config.manualStepMode))
        }
        persistCurrentMatch()
    }

    private fun scheduleAiMove(singleStepOverride: Boolean = false) {
        cancelAiTurn()
        aiTurnJob = viewModelScope.launch {
            try {
                val state = _uiState.value
                if (state.gameStatus.isGameOver) return@launch
                if (!singleStepOverride && state.matchStatus != MatchStatus.RUNNING) return@launch

                val activePlayer = state.activePlayer
                val provider = activePlayer.type.toAiProvider() ?: return@launch
                val opponentPlayer = if (state.position.sideToMove == PieceColor.WHITE) {
                    state.config.blackPlayer
                } else {
                    state.config.whitePlayer
                }

                // Delay slightly in AI vs AI auto mode so user can follow moves visually
                if (!singleStepOverride && state.moves.isNotEmpty() &&
                    state.config.whitePlayer.type != PlayerType.HUMAN &&
                    state.config.blackPlayer.type != PlayerType.HUMAN
                ) {
                    delay(state.config.autoPlaySpeedMs.coerceIn(400L, 6000L))
                }

                val freshState = _uiState.value
                if (!singleStepOverride && freshState.matchStatus != MatchStatus.RUNNING) return@launch

                _uiState.update {
                    it.copy(
                        isAiThinking = true,
                        thinkingPlayerName = activePlayer.displayName,
                        errorBanner = null,
                        isAuthError = false
                    )
                }

                val apiCfg = apiConfigFlow.value
                val apiKey = when (provider) {
                    AiProvider.OPENAI -> apiCfg.openAiApiKey
                    AiProvider.GEMINI -> apiCfg.geminiApiKey
                }

                val evalBefore = withContext(Dispatchers.Default) {
                    BoardEvaluator.evaluatePosition(freshState.position, depth = 2)
                }

                val outcome = aiClient.requestValidatedMove(
                    provider = provider,
                    apiKey = apiKey,
                    playerConfig = activePlayer,
                    opponentConfig = opponentPlayer,
                    position = freshState.position,
                    moveHistory = freshState.moves,
                    recentComments = freshState.comments,
                    currentEval = evalBefore,
                    roastLevel = freshState.config.roastLevel,
                    commentFrequency = freshState.config.commentFrequency,
                    useEmojis = freshState.config.useEmojis,
                    repetitionCounts = repetitionCounts
                )

                when (outcome) {
                    is AiMoveOutcome.Failure -> {
                        _uiState.update {
                            it.copy(
                                isAiThinking = false,
                                thinkingPlayerName = null,
                                matchStatus = MatchStatus.PAUSED_ERROR,
                                errorBanner = "${outcome.errorTitle}: ${outcome.errorMessage}",
                                isAuthError = outcome.isAuthError
                            )
                        }
                        persistCurrentMatch()
                    }
                    is AiMoveOutcome.ValidatedMove -> {
                        val evalAfter = withContext(Dispatchers.Default) {
                            BoardEvaluator.evaluatePosition(outcome.newPosition, depth = 2)
                        }
                        val blunder = withContext(Dispatchers.Default) {
                            BoardEvaluator.isMoveBlunder(
                                positionBefore = freshState.position,
                                playedMove = outcome.appliedMove,
                                evalBefore = evalBefore,
                                evalAfterWhiteCp = evalAfter.whiteCp
                            )
                        }

                        commitValidatedMove(
                            posBefore = freshState.position,
                            newPos = outcome.newPosition,
                            move = outcome.appliedMove,
                            newStatus = outcome.gameStatus,
                            evalAfter = evalAfter,
                            isBlunder = blunder,
                            aiCommentText = outcome.comment,
                            aiEmotion = outcome.emotion,
                            provider = provider,
                            playerConfig = activePlayer
                        )

                        val afterCommit = _uiState.value
                        if (!afterCommit.gameStatus.isGameOver &&
                            !singleStepOverride &&
                            !afterCommit.config.manualStepMode &&
                            afterCommit.matchStatus == MatchStatus.RUNNING &&
                            afterCommit.activePlayer.type != PlayerType.HUMAN
                        ) {
                            scheduleAiMove(singleStepOverride = false)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isAiThinking = false, thinkingPlayerName = null) }
                throw ce
            }
        }
    }

    private fun commitValidatedMove(
        posBefore: ChessPosition,
        newPos: ChessPosition,
        move: ChessMove,
        newStatus: GameStatus,
        evalAfter: PositionEval,
        isBlunder: Boolean,
        aiCommentText: String?,
        aiEmotion: String?,
        provider: AiProvider? = null,
        playerConfig: PlayerConfig? = null
    ) {
        val key = newPos.positionKey()
        repetitionCounts[key] = (repetitionCounts[key] ?: 0) + 1

        val moverSide = posBefore.sideToMove
        val moveNumber = posBefore.fullmoveNumber
        val recorded = RecordedMove(
            ply = _uiState.value.moves.size + 1,
            moveNumber = moveNumber,
            side = moverSide,
            uci = move.uci,
            san = move.san,
            fenAfter = newPos.toFen(),
            evalAfterCp = evalAfter.whiteCp,
            isCheck = move.isCheck,
            isCheckmate = move.isCheckmate,
            isBlunder = isBlunder
        )

        val newComments = _uiState.value.comments.toMutableList()
        if (!aiCommentText.isNullOrBlank() && provider != null && playerConfig != null) {
            val emoji = extractTrailingEmoji(aiCommentText)
            newComments.add(
                AiComment(
                    id = UUID.randomUUID().toString(),
                    aiName = playerConfig.displayName,
                    provider = provider,
                    modelId = playerConfig.modelId,
                    comment = aiCommentText,
                    emoji = emoji,
                    emotion = aiEmotion ?: "focused",
                    timestampMs = System.currentTimeMillis(),
                    moveNumber = moveNumber,
                    side = moverSide
                )
            )
        }

        val winner = newStatus.toWinner(newPos.sideToMove)
        val nextMatchStatus = if (newStatus.isGameOver) {
            MatchStatus.FINISHED
        } else {
            _uiState.value.matchStatus
        }

        _uiState.update { state ->
            state.copy(
                position = newPos,
                gameStatus = newStatus,
                matchStatus = nextMatchStatus,
                winner = winner,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null,
                lastMoveFrom = move.from,
                lastMoveTo = move.to,
                moves = state.moves + recorded,
                comments = newComments,
                currentEval = evalAfter,
                whiteBlunders = state.whiteBlunders + if (moverSide == PieceColor.WHITE && isBlunder) 1 else 0,
                blackBlunders = state.blackBlunders + if (moverSide == PieceColor.BLACK && isBlunder) 1 else 0,
                whiteChecks = state.whiteChecks + if (moverSide == PieceColor.WHITE && move.isCheck) 1 else 0,
                blackChecks = state.blackChecks + if (moverSide == PieceColor.BLACK && move.isCheck) 1 else 0,
                isAiThinking = false,
                thinkingPlayerName = null,
                errorBanner = null,
                isAuthError = false
            )
        }
        persistCurrentMatch()
    }

    private fun extractTrailingEmoji(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        val lastCodePoint = trimmed.codePointBefore(trimmed.length)
        val type = Character.getType(lastCodePoint)
        return if (type == Character.OTHER_SYMBOL.toInt() || lastCodePoint >= 0x1F300) {
            String(Character.toChars(lastCodePoint))
        } else ""
    }

    private fun persistCurrentMatch() {
        if (!settingsFlow.value.autoSaveRecovery) return
        val state = _uiState.value
        if (state.matchId.isBlank()) return
        viewModelScope.launch {
            val record = SavedMatchRecord(
                id = state.matchId,
                config = state.config,
                matchStatus = state.matchStatus,
                gameStatus = state.gameStatus,
                winner = state.winner,
                currentFen = state.position.toFen(),
                totalMoves = state.moves.size,
                durationMs = state.elapsedMs,
                whiteBlunders = state.whiteBlunders,
                blackBlunders = state.blackBlunders,
                whiteChecks = state.whiteChecks,
                blackChecks = state.blackChecks,
                currentEvalCp = state.currentEval.whiteCp,
                moves = state.moves,
                comments = state.comments,
                createdAtMs = state.createdAtMs,
                updatedAtMs = System.currentTimeMillis()
            )
            matchRepository.saveMatch(record)
            keyStorage.setActiveMatchId(
                if (state.gameStatus.isGameOver) null else state.matchId
            )
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (state.matchStatus == MatchStatus.RUNNING && !state.gameStatus.isGameOver) {
                    _uiState.update { it.copy(elapsedMs = it.elapsedMs + 1000L) }
                }
            }
        }
    }

    private fun cancelAiTurn() {
        aiTurnJob?.cancel()
        aiTurnJob = null
    }

    internal fun disposeForTest() {
        cancelAiTurn()
        timerJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        cancelAiTurn()
        timerJob?.cancel()
        persistCurrentMatch()
    }

    class Factory(
        private val mainViewModel: MainViewModel
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChessArenaViewModel(
                aiClient = mainViewModel.aiClient,
                matchRepository = mainViewModel.matchRepository,
                keyStorage = mainViewModel.keyStorage,
                apiConfigFlow = mainViewModel.apiConfig,
                settingsFlow = mainViewModel.appSettings
            ) as T
        }
    }
}
