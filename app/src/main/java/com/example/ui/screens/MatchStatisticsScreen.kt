package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.GameStatus
import com.example.chess.PieceColor
import com.example.chess.PositionEval
import com.example.data.MatchConfig
import com.example.data.MatchWinner
import com.example.data.RecordedMove
import com.example.ui.components.ArenaTopBar
import com.example.ui.components.formatDuration
import com.example.ui.theme.ArenaBg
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

data class MatchStatsSnapshot(
    val config: MatchConfig,
    val winner: MatchWinner,
    val gameStatus: GameStatus,
    val totalMoves: Int,
    val durationMs: Long,
    val whiteBlunders: Int,
    val blackBlunders: Int,
    val whiteChecks: Int,
    val blackChecks: Int,
    val currentEvalCp: Int,
    val moves: List<RecordedMove>
)

@Composable
fun MatchStatisticsScreen(
    stats: MatchStatsSnapshot,
    onBack: () -> Unit
) {
    val checkmatesCount = if (stats.gameStatus == GameStatus.CHECKMATE) 1 else 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            ArenaTopBar(
                title = "Statistik Pertandingan",
                subtitle = "${stats.config.whitePlayer.displayName} vs ${stats.config.blackPlayer.displayName}",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("match_statistics_screen"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Winner Banner
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurfaceElevated
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("PEMENANG / STATUS", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stats.winner.label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Status Engine: ${stats.gameStatus.name} • Evaluasi akhir: ${PositionEval(stats.currentEvalCp).formattedScore()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                // Key Metrics Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Jumlah Langkah", "${stats.totalMoves} ply", NeonCyan, Modifier.weight(1f))
                    StatTile("Total Waktu", formatDuration(stats.durationMs), NeonPurple, Modifier.weight(1f))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Skak (W / B)", "${stats.whiteChecks} / ${stats.blackChecks}", SuccessGreen, Modifier.weight(1f))
                    StatTile("Skakmat", "$checkmatesCount", DangerRed, Modifier.weight(1f))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Blunder Putih",
                        value = "${stats.whiteBlunders}",
                        accent = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Blunder Hitam",
                        value = "${stats.blackBlunders}",
                        accent = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "*Blunder dihitung oleh Chess Engine lokal (penurunan >= 2.00 pion dari langkah terbaik pada kedalaman 2-ply).",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )

                // Evaluation Graph
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurface
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Grafik Evaluasi Posisi (Centipawn)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        EvalChartCanvas(
                            moves = stats.moves,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )
                    }
                }

                // Move History List
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurface
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Riwayat Langkah (${stats.moves.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (stats.moves.isEmpty()) {
                            Text("Belum ada langkah tercatat.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        } else {
                            val pairs = stats.moves.chunked(2)
                            pairs.forEachIndexed { idx, pair ->
                                val whiteMove = pair.getOrNull(0)
                                val blackMove = pair.getOrNull(1)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextMuted,
                                        modifier = Modifier.widthIn(min = 34.dp)
                                    )
                                    MoveBadge(whiteMove, Modifier.weight(1f))
                                    MoveBadge(blackMove, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, ArenaBorder, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun EvalChartCanvas(moves: List<RecordedMove>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        drawLine(
            color = ArenaBorder,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 2f
        )

        if (moves.size < 2) return@Canvas

        val path = Path()
        val stepX = size.width / (moves.size - 1).coerceAtLeast(1)
        moves.forEachIndexed { index, move ->
            val clamped = move.evalAfterCp.coerceIn(-800, 800)
            val norm = clamped / 800f // +1 top (White), -1 bottom (Black)
            val x = index * stepX
            val y = midY - norm * (size.height * 0.44f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)

            if (move.isBlunder) {
                drawCircle(color = WarningAmber, radius = 6f, center = Offset(x, y))
            }
        }
        drawPath(
            path = path,
            color = NeonCyan,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun MoveBadge(move: RecordedMove?, modifier: Modifier = Modifier) {
    if (move == null) {
        Spacer(modifier = modifier)
        return
    }
    val color = when {
        move.isCheckmate -> DangerRed
        move.isBlunder -> WarningAmber
        move.isCheck -> NeonCyan
        else -> TextPrimary
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = move.san,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
        Text(
            text = "(${move.uci})",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        if (move.isBlunder) {
            Text(text = "??", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
        }
    }
}
