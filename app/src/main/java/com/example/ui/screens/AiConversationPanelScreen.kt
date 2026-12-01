package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiProvider
import com.example.data.RoastLevel
import com.example.ui.components.AiCommentCard
import com.example.ui.components.ArenaTopBar
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ChessArenaUiState

private enum class CommentFilter(val label: String) {
    ALL("Semua"),
    GPT("GPT"),
    GEMINI("Gemini")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConversationPanelScreen(
    uiState: ChessArenaUiState,
    onChangeRoastLevel: (RoastLevel) -> Unit,
    onBack: () -> Unit
) {
    var filter by remember { mutableStateOf(CommentFilter.ALL) }

    val filtered = remember(uiState.comments, filter) {
        when (filter) {
            CommentFilter.ALL -> uiState.comments
            CommentFilter.GPT -> uiState.comments.filter { it.provider == AiProvider.OPENAI }
            CommentFilter.GEMINI -> uiState.comments.filter { it.provider == AiProvider.GEMINI }
        }
    }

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
                title = "Panel Komentar AI",
                subtitle = "Live Trash Talk • ${uiState.comments.size} komentar",
                onBack = onBack
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(1.dp, ArenaBorder, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                color = ArenaSurface
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Filter Provider & Level Roasting", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CommentFilter.entries.forEach { f ->
                            FilterChip(
                                selected = filter == f,
                                onClick = { filter = f },
                                label = { Text(f.label) },
                                modifier = Modifier.testTag("comment_filter_${f.name.lowercase()}")
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoastLevel.entries.forEach { level ->
                            FilterChip(
                                selected = uiState.config.roastLevel == level,
                                onClick = { onChangeRoastLevel(level) },
                                label = { Text("Roast: ${level.displayName}") }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada komentar yang cocok dengan filter ini.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { comment ->
                        AiCommentCard(comment = comment)
                    }
                }
            }
        }
    }
}
