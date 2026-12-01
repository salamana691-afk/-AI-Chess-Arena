package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiProvider
import com.example.data.ApiConfigState
import com.example.data.AppSettingsState
import com.example.data.GameMode
import com.example.data.MatchConfig
import com.example.data.PlayerConfig
import com.example.data.PlayerType
import com.example.data.local.AppDatabase
import com.example.data.local.MatchEntity
import com.example.data.local.MatchRepository
import com.example.data.local.SavedMatchRecord
import com.example.data.local.SecureKeyStorage
import com.example.network.AiChessClient
import com.example.network.ConnectionTestResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class ConnectionStatus {
    data object Idle : ConnectionStatus()
    data object Testing : ConnectionStatus()
    data class Success(val message: String) : ConnectionStatus()
    data class Error(val message: String) : ConnectionStatus()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val keyStorage = SecureKeyStorage(application)
    val matchRepository = MatchRepository(AppDatabase.getInstance(application).matchDao())
    val aiClient = AiChessClient.createDefault()

    val apiConfig: StateFlow<ApiConfigState> = keyStorage.apiConfigFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ApiConfigState())

    val appSettings: StateFlow<AppSettingsState> = keyStorage.appSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettingsState())

    val matchHistory: StateFlow<List<MatchEntity>> = matchRepository.allMatches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _openAiStatus = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Idle)
    val openAiStatus: StateFlow<ConnectionStatus> = _openAiStatus.asStateFlow()

    private val _geminiStatus = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Idle)
    val geminiStatus: StateFlow<ConnectionStatus> = _geminiStatus.asStateFlow()

    private val _recoverableMatch = MutableStateFlow<SavedMatchRecord?>(null)
    val recoverableMatch: StateFlow<SavedMatchRecord?> = _recoverableMatch.asStateFlow()

    private val _draftMatchConfig = MutableStateFlow(MatchConfig())
    val draftMatchConfig: StateFlow<MatchConfig> = _draftMatchConfig.asStateFlow()

    init {
        refreshRecoverableMatch()
    }

    fun refreshRecoverableMatch() {
        viewModelScope.launch {
            _recoverableMatch.value = matchRepository.loadLatestActiveMatch()
        }
    }

    fun prepareConfigForMode(mode: GameMode) {
        val api = apiConfig.value
        val settings = appSettings.value
        val base = when (mode) {
            GameMode.HUMAN_VS_AI -> MatchConfig(
                mode = GameMode.HUMAN_VS_AI,
                whitePlayer = PlayerConfig(PlayerType.HUMAN, "You"),
                blackPlayer = PlayerConfig(
                    PlayerType.GEMINI,
                    "Gemini",
                    modelId = api.defaultGeminiModel
                ),
                autoPlaySpeedMs = settings.defaultAutoSpeedMs,
                manualStepMode = false,
                roastLevel = settings.defaultRoastLevel,
                commentFrequency = settings.defaultCommentFrequency,
                useEmojis = settings.defaultUseEmojis
            )
            GameMode.AI_VS_AI -> MatchConfig(
                mode = GameMode.AI_VS_AI,
                whitePlayer = PlayerConfig(
                    PlayerType.GPT,
                    "GPT White",
                    modelId = api.defaultOpenAiModel
                ),
                blackPlayer = PlayerConfig(
                    PlayerType.GEMINI,
                    "Gemini Black",
                    modelId = api.defaultGeminiModel
                ),
                autoPlaySpeedMs = settings.defaultAutoSpeedMs,
                manualStepMode = false,
                roastLevel = settings.defaultRoastLevel,
                commentFrequency = settings.defaultCommentFrequency,
                useEmojis = settings.defaultUseEmojis
            )
            GameMode.CUSTOM_BATTLE -> MatchConfig(
                mode = GameMode.CUSTOM_BATTLE,
                whitePlayer = PlayerConfig(
                    PlayerType.GPT,
                    "GPT Alpha",
                    modelId = api.defaultOpenAiModel
                ),
                blackPlayer = PlayerConfig(
                    PlayerType.GPT,
                    "GPT Omega",
                    modelId = api.defaultOpenAiModel
                ),
                autoPlaySpeedMs = settings.defaultAutoSpeedMs,
                manualStepMode = false,
                roastLevel = settings.defaultRoastLevel,
                commentFrequency = settings.defaultCommentFrequency,
                useEmojis = settings.defaultUseEmojis
            )
        }
        _draftMatchConfig.value = base
    }

    fun updateDraftConfig(transform: (MatchConfig) -> MatchConfig) {
        _draftMatchConfig.value = transform(_draftMatchConfig.value)
    }

    fun saveOpenAiKey(key: String) {
        viewModelScope.launch {
            keyStorage.saveOpenAiKey(key)
            _openAiStatus.value = ConnectionStatus.Idle
        }
    }

    fun saveGeminiKey(key: String) {
        viewModelScope.launch {
            keyStorage.saveGeminiKey(key)
            _geminiStatus.value = ConnectionStatus.Idle
        }
    }

    fun saveDefaultModel(provider: AiProvider, modelId: String) {
        viewModelScope.launch {
            when (provider) {
                AiProvider.OPENAI -> keyStorage.saveDefaultOpenAiModel(modelId)
                AiProvider.GEMINI -> keyStorage.saveDefaultGeminiModel(modelId)
            }
        }
    }

    fun testConnection(provider: AiProvider, keyOverride: String? = null) {
        viewModelScope.launch {
            val statusFlow = when (provider) {
                AiProvider.OPENAI -> _openAiStatus
                AiProvider.GEMINI -> _geminiStatus
            }
            statusFlow.value = ConnectionStatus.Testing

            val key = (keyOverride ?: when (provider) {
                AiProvider.OPENAI -> apiConfig.value.openAiApiKey
                AiProvider.GEMINI -> apiConfig.value.geminiApiKey
            }).trim()

            // Persist trimmed key right away so user doesn't lose what they tested
            when (provider) {
                AiProvider.OPENAI -> keyStorage.saveOpenAiKey(key)
                AiProvider.GEMINI -> keyStorage.saveGeminiKey(key)
            }

            val result: ConnectionTestResult = when (provider) {
                AiProvider.OPENAI -> aiClient.testOpenAiConnection(key)
                AiProvider.GEMINI -> aiClient.testGeminiConnection(key)
            }

            if (result.success) {
                if (result.discoveredModels.isNotEmpty()) {
                    when (provider) {
                        AiProvider.OPENAI -> keyStorage.saveAvailableOpenAiModels(result.discoveredModels)
                        AiProvider.GEMINI -> keyStorage.saveAvailableGeminiModels(result.discoveredModels)
                    }
                }
                statusFlow.value = ConnectionStatus.Success(result.message)
            } else {
                statusFlow.value = ConnectionStatus.Error(result.message)
            }
        }
    }

    fun updateSettings(transform: (AppSettingsState) -> AppSettingsState) {
        viewModelScope.launch {
            keyStorage.updateSettings(transform(appSettings.value))
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            matchRepository.deleteMatch(matchId)
            refreshRecoverableMatch()
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            matchRepository.clearAllMatches()
            keyStorage.setActiveMatchId(null)
            _recoverableMatch.value = null
        }
    }
}
