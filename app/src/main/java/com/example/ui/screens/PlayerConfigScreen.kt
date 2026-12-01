package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.PieceColor
import com.example.data.ApiConfigState
import com.example.data.CommentFrequency
import com.example.data.GameMode
import com.example.data.MatchConfig
import com.example.data.PlayerConfig
import com.example.data.PlayerType
import com.example.data.RoastLevel
import com.example.data.SkillLevel
import com.example.ui.components.ArenaTopBar
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBgDeep
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.GeminiAccent
import com.example.ui.theme.GptAccent
import com.example.ui.theme.HumanAccent
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerConfigScreen(
    config: MatchConfig,
    apiConfig: ApiConfigState,
    onUpdateConfig: ((MatchConfig) -> MatchConfig) -> Unit,
    onOpenApiConfig: () -> Unit,
    onStartMatch: (MatchConfig) -> Unit,
    onBack: () -> Unit
) {
    val needsOpenAi = config.whitePlayer.type == PlayerType.GPT || config.blackPlayer.type == PlayerType.GPT
    val needsGemini = config.whitePlayer.type == PlayerType.GEMINI || config.blackPlayer.type == PlayerType.GEMINI
    val missingKeys = buildList {
        if (needsOpenAi && apiConfig.openAiApiKey.isBlank()) add("OpenAI GPT")
        if (needsGemini && apiConfig.geminiApiKey.isBlank()) add("Google Gemini")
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
                title = "Konfigurasi Pemain",
                subtitle = config.mode.title,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (missingKeys.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, WarningAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        color = WarningAmber.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = WarningAmber)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "API Key belum diisi: ${missingKeys.joinToString(" & ")}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WarningAmber
                                )
                                Text(
                                    text = "Masukkan API key agar AI dapat berjalan saat pertandingan dimulai.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenApiConfig,
                                modifier = Modifier.testTag("config_open_api_button")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, tint = NeonCyan)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Setup", color = NeonCyan)
                            }
                        }
                    }
                }

                // Mode A quick Human Color Switch
                if (config.mode == GameMode.HUMAN_VS_AI) {
                    val humanIsWhite = config.whitePlayer.type == PlayerType.HUMAN
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        color = ArenaSurface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Warna Bidak Anda", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (humanIsWhite) "Anda: Putih (Jalan Pertama)" else "Anda: Hitam",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeonCyan
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateConfig { cur ->
                                        cur.copy(
                                            whitePlayer = cur.blackPlayer,
                                            blackPlayer = cur.whitePlayer
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("swap_sides_button")
                            ) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = NeonCyan)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tukar Sisi", color = NeonCyan)
                            }
                        }
                    }
                }

                // White Player Config
                PlayerSideEditor(
                    side = PieceColor.WHITE,
                    player = config.whitePlayer,
                    allowedTypes = when (config.mode) {
                        GameMode.HUMAN_VS_AI -> if (config.whitePlayer.type == PlayerType.HUMAN) {
                            listOf(PlayerType.HUMAN)
                        } else {
                            listOf(PlayerType.GPT, PlayerType.GEMINI)
                        }
                        GameMode.AI_VS_AI -> listOf(PlayerType.GPT, PlayerType.GEMINI)
                        GameMode.CUSTOM_BATTLE -> listOf(PlayerType.HUMAN, PlayerType.GPT, PlayerType.GEMINI)
                    },
                    apiConfig = apiConfig,
                    onChange = { updated -> onUpdateConfig { it.copy(whitePlayer = updated) } }
                )

                // Black Player Config
                PlayerSideEditor(
                    side = PieceColor.BLACK,
                    player = config.blackPlayer,
                    allowedTypes = when (config.mode) {
                        GameMode.HUMAN_VS_AI -> if (config.blackPlayer.type == PlayerType.HUMAN) {
                            listOf(PlayerType.HUMAN)
                        } else {
                            listOf(PlayerType.GPT, PlayerType.GEMINI)
                        }
                        GameMode.AI_VS_AI -> listOf(PlayerType.GPT, PlayerType.GEMINI)
                        GameMode.CUSTOM_BATTLE -> listOf(PlayerType.HUMAN, PlayerType.GPT, PlayerType.GEMINI)
                    },
                    apiConfig = apiConfig,
                    onChange = { updated -> onUpdateConfig { it.copy(blackPlayer = updated) } }
                )

                // Match Tempo & AI vs AI Controls
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurface
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Tempo & Kontrol Langkah", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

                        Text(
                            text = "Kecepatan Jeda AI: ${String.format("%.1fs", config.autoPlaySpeedMs / 1000f)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Slider(
                            value = config.autoPlaySpeedMs.toFloat(),
                            onValueChange = { valMs ->
                                onUpdateConfig { it.copy(autoPlaySpeedMs = valMs.toLong()) }
                            },
                            valueRange = 500f..5000f,
                            steps = 8,
                            colors = SliderDefaults.colors(
                                thumbColor = NeonCyan,
                                activeTrackColor = NeonCyan
                            )
                        )

                        if (config.whitePlayer.type != PlayerType.HUMAN && config.blackPlayer.type != PlayerType.HUMAN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Mode Langkah Manual", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = "Tekan 'Next Move' untuk memicu setiap langkah AI satu per satu",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                Switch(
                                    checked = config.manualStepMode,
                                    onCheckedChange = { manual ->
                                        onUpdateConfig { it.copy(manualStepMode = manual) }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = ArenaBgDeep, checkedTrackColor = NeonCyan)
                                )
                            }
                        }
                    }
                }

                // Roasting & Personality Controls
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurface
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("AI Personality & Roasting", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoastLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = config.roastLevel == level,
                                    onClick = { onUpdateConfig { it.copy(roastLevel = level) } },
                                    label = { Text(level.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonPurple.copy(alpha = 0.25f),
                                        selectedLabelColor = TextPrimary
                                    ),
                                    modifier = Modifier.testTag("roast_chip_${level.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = config.roastLevel.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        Text("Frekuensi Komentar", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CommentFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = config.commentFrequency == freq,
                                    onClick = { onUpdateConfig { it.copy(commentFrequency = freq) } },
                                    label = { Text(freq.displayName) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Gunakan Emoji Ekspresif", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            Switch(
                                checked = config.useEmojis,
                                onCheckedChange = { onUpdateConfig { cur -> cur.copy(useEmojis = it) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = ArenaBgDeep, checkedTrackColor = NeonCyan)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Bottom Start Match CTA
            Surface(
                color = ArenaSurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onStartMatch(config) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(54.dp)
                        .testTag("start_arena_match_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = ArenaBgDeep
                    )
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MASUK CHESS ARENA",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSideEditor(
    side: PieceColor,
    player: PlayerConfig,
    allowedTypes: List<PlayerType>,
    apiConfig: ApiConfigState,
    onChange: (PlayerConfig) -> Unit
) {
    val sideTitle = if (side == PieceColor.WHITE) "PEMAIN PUTIH (White)" else "PEMAIN HITAM (Black)"
    val accent: Color = when (player.type) {
        PlayerType.GPT -> GptAccent
        PlayerType.GEMINI -> GeminiAccent
        PlayerType.HUMAN -> HumanAccent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = ArenaSurface
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(sideTitle, style = MaterialTheme.typography.labelLarge, color = accent)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                allowedTypes.forEach { type ->
                    FilterChip(
                        selected = player.type == type,
                        onClick = {
                            val defaultModel = when (type) {
                                PlayerType.GPT -> apiConfig.defaultOpenAiModel
                                PlayerType.GEMINI -> apiConfig.defaultGeminiModel
                                PlayerType.HUMAN -> ""
                            }
                            val defaultName = when (type) {
                                PlayerType.HUMAN -> if (side == PieceColor.WHITE) "You (White)" else "You (Black)"
                                PlayerType.GPT -> if (side == PieceColor.WHITE) "GPT White" else "GPT Black"
                                PlayerType.GEMINI -> if (side == PieceColor.WHITE) "Gemini White" else "Gemini Black"
                            }
                            onChange(
                                player.copy(
                                    type = type,
                                    displayName = defaultName,
                                    modelId = defaultModel
                                )
                            )
                        },
                        label = { Text(type.displayName) },
                        modifier = Modifier.testTag("player_${side.name.lowercase()}_${type.name.lowercase()}")
                    )
                }
            }

            if (player.type != PlayerType.HUMAN) {
                val suggestions = if (player.type == PlayerType.GPT) {
                    apiConfig.openAiModels
                } else {
                    apiConfig.geminiModels
                }

                Text("Pilih / Ketik Model ID:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestions.take(6).forEach { model ->
                        FilterChip(
                            selected = player.modelId == model,
                            onClick = { onChange(player.copy(modelId = model)) },
                            label = { Text(model, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = player.modelId,
                    onValueChange = { onChange(player.copy(modelId = it)) },
                    label = { Text("Custom Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = ArenaBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Text("Tingkat Kemampuan:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkillLevel.entries.forEach { skill ->
                        FilterChip(
                            selected = player.skillLevel == skill,
                            onClick = { onChange(player.copy(skillLevel = skill)) },
                            label = { Text("${skill.displayName} (${skill.eloHint})") }
                        )
                    }
                }
            }
        }
    }
}
