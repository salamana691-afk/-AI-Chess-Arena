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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppSettingsState
import com.example.data.CommentFrequency
import com.example.data.RoastLevel
import com.example.ui.components.ArenaTopBar
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBgDeep
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    onUpdateSettings: ((AppSettingsState) -> AppSettingsState) -> Unit,
    onOpenApiConfig: () -> Unit,
    onBack: () -> Unit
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
                title = "Pengaturan",
                subtitle = "Preferensi arena, roasting, dan papan",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurface
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Default Level Roasting", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoastLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = settings.defaultRoastLevel == level,
                                    onClick = { onUpdateSettings { it.copy(defaultRoastLevel = level) } },
                                    label = { Text(level.displayName) },
                                    modifier = Modifier.testTag("settings_roast_${level.name.lowercase()}")
                                )
                            }
                        }

                        Text("Default Frekuensi Komentar", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CommentFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = settings.defaultCommentFrequency == freq,
                                    onClick = { onUpdateSettings { it.copy(defaultCommentFrequency = freq) } },
                                    label = { Text(freq.displayName) }
                                )
                            }
                        }

                        SettingsSwitchRow(
                            title = "Gunakan Emoji di Komentar AI",
                            checked = settings.defaultUseEmojis,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(defaultUseEmojis = v) } }
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaSurface
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Papan & Tempo", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Kecepatan Default AI vs AI: ${String.format("%.1fs", settings.defaultAutoSpeedMs / 1000f)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Slider(
                            value = settings.defaultAutoSpeedMs.toFloat(),
                            onValueChange = { valMs -> onUpdateSettings { it.copy(defaultAutoSpeedMs = valMs.toLong()) } },
                            valueRange = 500f..5000f,
                            steps = 8,
                            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                        )

                        SettingsSwitchRow(
                            title = "Tampilkan Koordinat Papan (a-h, 1-8)",
                            checked = settings.showBoardCoordinates,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showBoardCoordinates = v) } }
                        )

                        SettingsSwitchRow(
                            title = "Simpan & Pulihkan Pertandingan Otomatis",
                            checked = settings.autoSaveRecovery,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(autoSaveRecovery = v) } }
                        )
                    }
                }

                Button(
                    onClick = onOpenApiConfig,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ArenaBgDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_open_api_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kelola API Key & Model AI")
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = ArenaBgDeep, checkedTrackColor = NeonCyan)
        )
    }
}
