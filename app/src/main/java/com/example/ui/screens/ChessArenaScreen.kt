package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.GameStatus
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.data.MatchStatus
import com.example.data.PlayerType
import com.example.ui.components.AiCommentCard
import com.example.ui.components.ChessBoardView
import com.example.ui.components.EvaluationBar
import com.example.ui.components.PawnPromotionDialog
import com.example.ui.components.PlayerHudCard
import com.example.ui.components.formatDuration
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBgDeep
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.DangerRed
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.ChessArenaUiState

@Composable
fun ChessArenaScreen(
    uiState: ChessArenaUiState,
    showCoordinates: Boolean,
    onBack: () -> Unit,
    onSquareTap: (Square) -> Unit,
    onConfirmPromotion: (PieceType) -> Unit,
    onCancelPromotion: () -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onNextAiStep: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onRetryError: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleComments: () -> Unit,
    onOpenFullConversation: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenApiConfig: () -> Unit
) {
    val pendingPromo = uiState.pendingPromotion
    if (pendingPromo != null) {
        PawnPromotionDialog(
            color = uiState.position.sideToMove,
            onSelect = onConfirmPromotion,
            onDismiss = onCancelPromotion
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Arena Bar
            ArenaMatchHeader(
                uiState = uiState,
                onBack = onBack,
                onFlipBoard = onFlipBoard,
                onOpenStatistics = onOpenStatistics
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWide = maxWidth >= 700.dp

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BoardSection(
                                uiState = uiState,
                                showCoordinates = showCoordinates,
                                onSquareTap = onSquareTap,
                                boardMaxWidth = 460.dp
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.9f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusAndErrorSection(
                                uiState = uiState,
                                onRetryError = onRetryError,
                                onOpenApiConfig = onOpenApiConfig,
                                onOpenStatistics = onOpenStatistics
                            )
                            ArenaControlBar(
                                uiState = uiState,
                                onStartOrResume = onStartOrResume,
                                onPause = onPause,
                                onNextAiStep = onNextAiStep,
                                onUndo = onUndo,
                                onRestart = onRestart,
                                onToggleComments = onToggleComments
                            )
                            if (uiState.showCommentsPanel) {
                                InlineConversationPanel(
                                    uiState = uiState,
                                    onOpenFullConversation = onOpenFullConversation,
                                    onToggleComments = onToggleComments,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusAndErrorSection(
                            uiState = uiState,
                            onRetryError = onRetryError,
                            onOpenApiConfig = onOpenApiConfig,
                            onOpenStatistics = onOpenStatistics
                        )

                        BoardSection(
                            uiState = uiState,
                            showCoordinates = showCoordinates,
                            onSquareTap = onSquareTap,
                            boardMaxWidth = 520.dp
                        )

                        ArenaControlBar(
                            uiState = uiState,
                            onStartOrResume = onStartOrResume,
                            onPause = onPause,
                            onNextAiStep = onNextAiStep,
                            onUndo = onUndo,
                            onRestart = onRestart,
                            onToggleComments = onToggleComments
                        )

                        AnimatedVisibility(visible = uiState.showCommentsPanel) {
                            InlineConversationPanel(
                                uiState = uiState,
                                onOpenFullConversation = onOpenFullConversation,
                                onToggleComments = onToggleComments,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 280.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArenaMatchHeader(
    uiState: ChessArenaUiState,
    onBack: () -> Unit,
    onFlipBoard: () -> Unit,
    onOpenStatistics: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("arena_back_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = uiState.config.mode.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatDuration(uiState.elapsedMs)} • Langkah ${uiState.moves.size} • Eval ${uiState.currentEval.formattedScore()}",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onFlipBoard,
            modifier = Modifier
                .size(48.dp)
                .testTag("arena_flip_board_button")
        ) {
            Icon(Icons.Filled.FlipCameraAndroid, contentDescription = "Putar Papan", tint = TextSecondary)
        }
        IconButton(
            onClick = onOpenStatistics,
            modifier = Modifier
                .size(48.dp)
                .testTag("arena_stats_button")
        ) {
            Icon(Icons.Filled.BarChart, contentDescription = "Statistik Pertandingan", tint = NeonCyan)
        }
    }
}

@Composable
private fun BoardSection(
    uiState: ChessArenaUiState,
    showCoordinates: Boolean,
    onSquareTap: (Square) -> Unit,
    boardMaxWidth: androidx.compose.ui.unit.Dp
) {
    val topSide = if (uiState.boardFlipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomSide = if (uiState.boardFlipped) PieceColor.BLACK else PieceColor.WHITE

    val topPlayer = if (topSide == PieceColor.WHITE) uiState.config.whitePlayer else uiState.config.blackPlayer
    val bottomPlayer = if (bottomSide == PieceColor.WHITE) uiState.config.whitePlayer else uiState.config.blackPlayer

    PlayerHudCard(
        player = topPlayer,
        side = topSide,
        isActiveTurn = uiState.position.sideToMove == topSide && !uiState.gameStatus.isGameOver,
        isThinking = uiState.isAiThinking && uiState.position.sideToMove == topSide,
        capturedPieces = if (topSide == PieceColor.WHITE) uiState.capturedByWhite else uiState.capturedByBlack,
        blunders = if (topSide == PieceColor.WHITE) uiState.whiteBlunders else uiState.blackBlunders,
        checks = if (topSide == PieceColor.WHITE) uiState.whiteChecks else uiState.blackChecks
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EvaluationBar(
            eval = uiState.currentEval,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ArenaSurfaceElevated,
            modifier = Modifier.border(1.dp, ArenaBorder, RoundedCornerShape(8.dp))
        ) {
            Text(
                text = uiState.currentEval.formattedScore(),
                style = MaterialTheme.typography.labelMedium,
                color = NeonCyan,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }

    ChessBoardView(
        position = uiState.position,
        selectedSquare = uiState.selectedSquare,
        legalTargets = uiState.legalTargets,
        lastMoveFrom = uiState.lastMoveFrom,
        lastMoveTo = uiState.lastMoveTo,
        boardFlipped = uiState.boardFlipped,
        showCoordinates = showCoordinates,
        interactive = uiState.isHumanTurn,
        onSquareTap = onSquareTap,
        modifier = Modifier
            .fillMaxWidth()
            .then(Modifier.heightIn(max = boardMaxWidth))
    )

    PlayerHudCard(
        player = bottomPlayer,
        side = bottomSide,
        isActiveTurn = uiState.position.sideToMove == bottomSide && !uiState.gameStatus.isGameOver,
        isThinking = uiState.isAiThinking && uiState.position.sideToMove == bottomSide,
        capturedPieces = if (bottomSide == PieceColor.WHITE) uiState.capturedByWhite else uiState.capturedByBlack,
        blunders = if (bottomSide == PieceColor.WHITE) uiState.whiteBlunders else uiState.blackBlunders,
        checks = if (bottomSide == PieceColor.WHITE) uiState.whiteChecks else uiState.blackChecks
    )
}

@Composable
private fun StatusAndErrorSection(
    uiState: ChessArenaUiState,
    onRetryError: () -> Unit,
    onOpenApiConfig: () -> Unit,
    onOpenStatistics: () -> Unit
) {
    if (uiState.gameStatus == GameStatus.CHECK) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, DangerRed, RoundedCornerShape(10.dp)),
            shape = RoundedCornerShape(10.dp),
            color = DangerRed.copy(alpha = 0.18f)
        ) {
            Text(
                text = "SKAK! Raja ${if (uiState.position.sideToMove == PieceColor.WHITE) "Putih" else "Hitam"} dalam ancaman!",
                style = MaterialTheme.typography.labelLarge,
                color = DangerRed,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (uiState.gameStatus.isGameOver) {
        val statusText = when (uiState.gameStatus) {
            GameStatus.CHECKMATE -> "SKAKMAT! ${uiState.winner.label}"
            GameStatus.STALEMATE -> "REMIS — Stalemate"
            GameStatus.DRAW_FIFTY_MOVE -> "REMIS — Aturan 50 Langkah"
            GameStatus.DRAW_INSUFFICIENT_MATERIAL -> "REMIS — Materi Tidak Cukup"
            GameStatus.DRAW_THREEFOLD_REPETITION -> "REMIS — Pengulangan 3 Kali"
            else -> uiState.winner.label
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, SuccessGreen, RoundedCornerShape(14.dp))
                .testTag("game_over_banner"),
            shape = RoundedCornerShape(14.dp),
            color = SuccessGreen.copy(alpha = 0.16f)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = SuccessGreen
                    )
                    Text(
                        text = "${uiState.moves.size} langkah • ${formatDuration(uiState.elapsedMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
                Button(
                    onClick = onOpenStatistics,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = ArenaBgDeep)
                ) {
                    Text("Statistik")
                }
            }
        }
    }

    if (!uiState.errorBanner.isNullOrBlank()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, DangerRed, RoundedCornerShape(12.dp))
                .testTag("arena_error_banner"),
            shape = RoundedCornerShape(12.dp),
            color = DangerRed.copy(alpha = 0.14f)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = DangerRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.errorBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRetryError,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ArenaBgDeep),
                        modifier = Modifier.testTag("arena_retry_button")
                    ) {
                        Text("Coba Lagi")
                    }
                    if (uiState.isAuthError) {
                        OutlinedButton(onClick = onOpenApiConfig) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = WarningAmber)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Setup API Key", color = WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArenaControlBar(
    uiState: ChessArenaUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onNextAiStep: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onToggleComments: () -> Unit
) {
    val isRunning = uiState.matchStatus == MatchStatus.RUNNING
    val isAiTurn = uiState.activePlayer.type != PlayerType.HUMAN && !uiState.gameStatus.isGameOver

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ArenaBorder, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurface
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!uiState.gameStatus.isGameOver) {
                if (isRunning) {
                    OutlinedButton(
                        onClick = onPause,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.height(48.dp).testTag("arena_pause_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = null, tint = WarningAmber)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pause", color = WarningAmber)
                    }
                } else {
                    Button(
                        onClick = onStartOrResume,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ArenaBgDeep),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(48.dp).testTag("arena_resume_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (uiState.moves.isEmpty()) "Start" else "Resume")
                    }
                }
            }

            if (isAiTurn) {
                OutlinedButton(
                    onClick = onNextAiStep,
                    enabled = !uiState.isAiThinking,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp).testTag("arena_next_move_button")
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = null, tint = NeonPurple)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Next Move", color = NeonPurple)
                }
            }

            OutlinedButton(
                onClick = onUndo,
                enabled = uiState.moves.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(48.dp).testTag("arena_undo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = TextPrimary)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Undo", color = TextPrimary)
            }

            OutlinedButton(
                onClick = onRestart,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(48.dp).testTag("arena_restart_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = TextPrimary)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Restart", color = TextPrimary)
            }

            OutlinedButton(
                onClick = onToggleComments,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(48.dp).testTag("arena_toggle_chat_button")
            ) {
                Icon(
                    imageVector = if (uiState.showCommentsPanel) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = NeonCyan
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (uiState.showCommentsPanel) "Sembunyikan Chat" else "Tampilkan Chat", color = NeonCyan)
            }
        }
    }
}

@Composable
private fun InlineConversationPanel(
    uiState: ChessArenaUiState,
    onOpenFullConversation: () -> Unit,
    onToggleComments: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(uiState.comments.size) {
        if (uiState.comments.isNotEmpty()) {
            listState.animateScrollToItem(uiState.comments.lastIndex)
        }
    }

    Surface(
        modifier = modifier
            .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp))
            .testTag("inline_ai_conversation_panel"),
        shape = RoundedCornerShape(16.dp),
        color = ArenaSurface
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AI Trash Talk & Commentary (${uiState.comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenFullConversation) {
                    Icon(Icons.Filled.OpenInFull, contentDescription = "Buka Panel Penuh", tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Penuh", color = NeonCyan)
                }
            }

            if (uiState.comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (uiState.config.roastLevel == com.example.data.RoastLevel.OFF) {
                            "Roasting mode OFF — tidak ada komentar AI."
                        } else {
                            "Belum ada komentar AI. Mulai pertandingan untuk mendengar ejekan & analisis mereka!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.comments, key = { it.id }) { comment ->
                        AiCommentCard(comment = comment)
                    }
                }
            }
        }
    }
}
