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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiProvider
import com.example.data.ApiConfigState
import com.example.ui.components.ArenaTopBar
import com.example.ui.components.PlayerAvatar
import com.example.data.PlayerType
import com.example.ui.theme.ArenaBg
import com.example.ui.theme.ArenaBgDeep
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GeminiAccent
import com.example.ui.theme.GptAccent
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ConnectionStatus

@Composable
fun ApiConfigScreen(
    apiConfig: ApiConfigState,
    openAiStatus: ConnectionStatus,
    geminiStatus: ConnectionStatus,
    onSaveOpenAiKey: (String) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onSaveDefaultModel: (AiProvider, String) -> Unit,
    onTestConnection: (AiProvider, String) -> Unit,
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
                title = "Konfigurasi API AI",
                subtitle = "Terenkripsi aman via Android Keystore",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProviderApiCard(
                    title = "OpenAI GPT API",
                    endpointNote = "Endpoint resmi: api.openai.com/v1/chat/completions",
                    playerType = PlayerType.GPT,
                    accent = GptAccent,
                    initialKey = apiConfig.openAiApiKey,
                    defaultModel = apiConfig.defaultOpenAiModel,
                    availableModels = apiConfig.openAiModels,
                    connectionStatus = openAiStatus,
                    testTagPrefix = "openai",
                    onSaveKey = onSaveOpenAiKey,
                    onSaveModel = { onSaveDefaultModel(AiProvider.OPENAI, it) },
                    onTest = { key -> onTestConnection(AiProvider.OPENAI, key) }
                )

                ProviderApiCard(
                    title = "Google Gemini API",
                    endpointNote = "Endpoint resmi: generativelanguage.googleapis.com/v1beta",
                    playerType = PlayerType.GEMINI,
                    accent = GeminiAccent,
                    initialKey = apiConfig.geminiApiKey,
                    defaultModel = apiConfig.defaultGeminiModel,
                    availableModels = apiConfig.geminiModels,
                    connectionStatus = geminiStatus,
                    testTagPrefix = "gemini",
                    onSaveKey = onSaveGeminiKey,
                    onSaveModel = { onSaveDefaultModel(AiProvider.GEMINI, it) },
                    onTest = { key -> onTestConnection(AiProvider.GEMINI, key) }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderApiCard(
    title: String,
    endpointNote: String,
    playerType: PlayerType,
    accent: Color,
    initialKey: String,
    defaultModel: String,
    availableModels: List<String>,
    connectionStatus: ConnectionStatus,
    testTagPrefix: String,
    onSaveKey: (String) -> Unit,
    onSaveModel: (String) -> Unit,
    onTest: (String) -> Unit
) {
    var keyText by remember(initialKey) { mutableStateOf(initialKey) }
    var modelText by remember(defaultModel) { mutableStateOf(defaultModel) }
    var showKey by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurface
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerAvatar(type = playerType, modifier = Modifier.size(42.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleLarge, color = accent)
                    Text(text = endpointNote, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }

            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it },
                label = { Text("API Key") },
                placeholder = { Text("Masukkan API Key...") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { showKey = !showKey },
                        modifier = Modifier.testTag("${testTagPrefix}_toggle_visibility")
                    ) {
                        Icon(
                            imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKey) "Sembunyikan API Key" else "Tampilkan API Key",
                            tint = TextSecondary
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_api_key_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = ArenaBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSaveKey(keyText) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${testTagPrefix}_save_key_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, tint = NeonCyan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Key", color = NeonCyan)
                }

                Button(
                    onClick = { onTest(keyText) },
                    enabled = connectionStatus !is ConnectionStatus.Testing,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ArenaBgDeep),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${testTagPrefix}_test_connection_button")
                ) {
                    if (connectionStatus is ConnectionStatus.Testing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ArenaBgDeep
                        )
                    } else {
                        Icon(Icons.Filled.WifiTethering, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tes Koneksi")
                }
            }

            when (connectionStatus) {
                is ConnectionStatus.Success -> {
                    StatusBanner(
                        text = connectionStatus.message,
                        isError = false
                    )
                }
                is ConnectionStatus.Error -> {
                    StatusBanner(
                        text = connectionStatus.message,
                        isError = true
                    )
                }
                else -> Unit
            }

            Text(
                text = "Model Default & Daftar Model Tersedia:",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                availableModels.take(10).forEach { model ->
                    FilterChip(
                        selected = modelText == model,
                        onClick = {
                            modelText = model
                            onSaveModel(model)
                        },
                        label = { Text(model, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = modelText,
                    onValueChange = { modelText = it },
                    label = { Text("Custom Model ID") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_custom_model_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = ArenaBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedButton(
                    onClick = { onSaveModel(modelText) },
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Set", color = accent)
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(text: String, isError: Boolean) {
    val color = if (isError) DangerRed else SuccessGreen
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.Error else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
        }
    }
}
