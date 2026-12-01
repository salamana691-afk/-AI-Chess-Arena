package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GameMode
import com.example.data.PlayerType
import com.example.ui.components.ArenaTopBar
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.GeminiAccent
import com.example.ui.theme.GptAccent
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModeSelectionScreen(
    onBack: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectAiMatchupPreset: (white: PlayerType, black: PlayerType) -> Unit
) {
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
                title = "Pilih Mode Pertandingan",
                subtitle = "Tentukan format duel catur AI",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ModeOptionCard(
                    badge = "MODE A",
                    title = GameMode.HUMAN_VS_AI.title,
                    description = "Bermain langsung melawan GPT atau Gemini. Pilih warna Putih/Hitam, tingkat skill AI, kecepatan, dan level roasting.",
                    icon = Icons.Filled.Psychology,
                    accent = NeonCyan,
                    testTag = "mode_card_human_vs_ai",
                    onClick = { onSelectMode(GameMode.HUMAN_VS_AI) }
                )

                ModeOptionCard(
                    badge = "MODE B",
                    title = GameMode.AI_VS_AI.title,
                    description = "Tonton duel dua AI secara otomatis atau langkah-demi-langkah lengkap dengan trash talk kontekstual.",
                    icon = Icons.Filled.SmartToy,
                    accent = NeonPurple,
                    testTag = "mode_card_ai_vs_ai",
                    onClick = { onSelectMode(GameMode.AI_VS_AI) }
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurfaceElevated
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Preset Duel AI vs AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PresetChip("GPT vs Gemini", GptAccent) {
                                onSelectAiMatchupPreset(PlayerType.GPT, PlayerType.GEMINI)
                            }
                            PresetChip("Gemini vs GPT", GeminiAccent) {
                                onSelectAiMatchupPreset(PlayerType.GEMINI, PlayerType.GPT)
                            }
                            PresetChip("GPT vs GPT", NeonCyan) {
                                onSelectAiMatchupPreset(PlayerType.GPT, PlayerType.GPT)
                            }
                            PresetChip("Gemini vs Gemini", NeonPurple) {
                                onSelectAiMatchupPreset(PlayerType.GEMINI, PlayerType.GEMINI)
                            }
                        }
                    }
                }

                ModeOptionCard(
                    badge = "MODE C",
                    title = GameMode.CUSTOM_BATTLE.title,
                    description = "Konfigurasi bebas untuk sisi Putih dan Hitam — Human, GPT, atau Gemini dengan model berbeda pada tiap sisi.",
                    icon = Icons.Filled.Tune,
                    accent = GptAccent,
                    testTag = "mode_card_custom_battle",
                    onClick = { onSelectMode(GameMode.CUSTOM_BATTLE) }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ModeOptionCard(
    badge: String,
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurface
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun PresetChip(label: String, accent: Color, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, color = TextPrimary) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = accent.copy(alpha = 0.14f)
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = accent.copy(alpha = 0.5f)
        )
    )
}
