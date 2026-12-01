package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApiConfigState
import com.example.data.GameMode
import com.example.data.local.SavedMatchRecord
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBgDeep
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.GeminiAccent
import com.example.ui.theme.GptAccent
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun MainMenuScreen(
    apiConfig: ApiConfigState,
    recoverableMatch: SavedMatchRecord?,
    onSelectModeScreen: () -> Unit,
    onQuickStartMode: (GameMode) -> Unit,
    onResumeSavedMatch: (String) -> Unit,
    onOpenApiConfig: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val openAiReady = apiConfig.openAiApiKey.isNotBlank()
    val geminiReady = apiConfig.geminiApiKey.isNotBlank()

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Banner Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.6f), NeonPurple.copy(alpha = 0.6f))),
                        RoundedCornerShape(22.dp)
                    ),
                shape = RoundedCornerShape(22.dp),
                color = ArenaSurface
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_arena_hero),
                        contentDescription = "Banner AI Chess Arena",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ArenaBgDeep.copy(alpha = 0.25f),
                                        ArenaBgDeep.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProviderPill("GPT", openAiReady, GptAccent)
                            ProviderPill("Gemini", geminiReady, GeminiAccent)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "AI CHESS ARENA",
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Bertanding catur melawan AI atau saksikan duel trash-talk antar model.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Recoverable Match Card
            if (recoverableMatch != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                        .clickable { onResumeSavedMatch(recoverableMatch.id) }
                        .testTag("resume_active_match_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = ArenaSurfaceElevated
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Lanjutkan Pertandingan",
                            tint = NeonCyan,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lanjutkan Pertandingan Terakhir",
                                style = MaterialTheme.typography.titleMedium,
                                color = NeonCyan
                            )
                            Text(
                                text = "${recoverableMatch.config.whitePlayer.displayName} vs ${recoverableMatch.config.blackPlayer.displayName} • ${recoverableMatch.totalMoves} langkah",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "RESUME",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan
                        )
                    }
                }
            }

            // Primary Play Button -> Mode Selection
            Button(
                onClick = onSelectModeScreen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("menu_play_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = ArenaBgDeep
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "MULAI PERTANDINGAN BARU",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = "MODE CEPAT",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )

            QuickModeCard(
                title = "Mode A — Human vs AI",
                subtitle = "Pilih Putih/Hitam dan tantang GPT atau Gemini",
                icon = Icons.Filled.Psychology,
                accent = NeonCyan,
                testTag = "quick_human_vs_ai",
                onClick = { onQuickStartMode(GameMode.HUMAN_VS_AI) }
            )

            QuickModeCard(
                title = "Mode B — AI vs AI Arena",
                subtitle = "GPT vs Gemini atau sesama model dengan kontrol otomatis/manual",
                icon = Icons.Filled.SmartToy,
                accent = NeonPurple,
                testTag = "quick_ai_vs_ai",
                onClick = { onQuickStartMode(GameMode.AI_VS_AI) }
            )

            QuickModeCard(
                title = "Mode C — Custom Battle",
                subtitle = "Atur bebas sisi Putih & Hitam (termasuk duel 2 model berbeda)",
                icon = Icons.Filled.Tune,
                accent = GptAccent,
                testTag = "quick_custom_battle",
                onClick = { onQuickStartMode(GameMode.CUSTOM_BATTLE) }
            )

            // Secondary Navigation Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MenuActionTile(
                    title = "API Keys",
                    subtitle = if (openAiReady || geminiReady) "Siap" else "Perlu Setup",
                    icon = Icons.Filled.Key,
                    accent = if (openAiReady || geminiReady) SuccessGreen else WarningAmber,
                    testTag = "menu_api_config",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenApiConfig
                )
                MenuActionTile(
                    title = "Riwayat",
                    subtitle = "Arsip Match",
                    icon = Icons.Filled.History,
                    accent = NeonCyan,
                    testTag = "menu_match_history",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHistory
                )
                MenuActionTile(
                    title = "Settings",
                    subtitle = "Roast & Board",
                    icon = Icons.Filled.Settings,
                    accent = NeonPurple,
                    testTag = "menu_settings",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSettings
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProviderPill(name: String, ready: Boolean, accent: Color) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = (if (ready) accent else WarningAmber).copy(alpha = 0.18f),
        modifier = Modifier.border(
            1.dp,
            (if (ready) accent else WarningAmber).copy(alpha = 0.6f),
            RoundedCornerShape(20.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = if (ready) accent else WarningAmber,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (ready) "$name Ready" else "$name Key Kosong",
                style = MaterialTheme.typography.labelSmall,
                color = if (ready) accent else WarningAmber
            )
        }
    }
}

@Composable
private fun QuickModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = ArenaSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MenuActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ArenaBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = ArenaSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}
