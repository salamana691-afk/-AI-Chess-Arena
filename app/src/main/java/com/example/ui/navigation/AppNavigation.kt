package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.GameMode
import com.example.data.PlayerConfig
import com.example.data.PlayerType
import com.example.ui.screens.AiConversationPanelScreen
import com.example.ui.screens.ApiConfigScreen
import com.example.ui.screens.ChessArenaScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MatchHistoryScreen
import com.example.ui.screens.MatchStatisticsScreen
import com.example.ui.screens.MatchStatsSnapshot
import com.example.ui.screens.ModeSelectionScreen
import com.example.ui.screens.PlayerConfigScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.viewmodel.ChessArenaViewModel
import com.example.viewmodel.MainViewModel
import kotlinx.serialization.Serializable

@Serializable
object SplashRoute

@Serializable
object MainMenuRoute

@Serializable
object ModeSelectionRoute

@Serializable
object PlayerConfigRoute

@Serializable
object ApiConfigRoute

@Serializable
object ChessArenaRoute

@Serializable
object AiConversationPanelRoute

@Serializable
data class MatchStatisticsRoute(val matchId: String? = null)

@Serializable
object MatchHistoryRoute

@Serializable
object SettingsRoute

@Composable
fun AppNavigation(
    mainViewModel: MainViewModel = viewModel()
) {
    val navController = rememberNavController()
    val arenaViewModel: ChessArenaViewModel = viewModel(
        factory = ChessArenaViewModel.Factory(mainViewModel)
    )

    val apiConfig by mainViewModel.apiConfig.collectAsStateWithLifecycle()
    val appSettings by mainViewModel.appSettings.collectAsStateWithLifecycle()
    val matchHistory by mainViewModel.matchHistory.collectAsStateWithLifecycle()
    val recoverableMatch by mainViewModel.recoverableMatch.collectAsStateWithLifecycle()
    val draftConfig by mainViewModel.draftMatchConfig.collectAsStateWithLifecycle()
    val openAiStatus by mainViewModel.openAiStatus.collectAsStateWithLifecycle()
    val geminiStatus by mainViewModel.geminiStatus.collectAsStateWithLifecycle()
    val arenaUiState by arenaViewModel.uiState.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = SplashRoute
    ) {
        composable<SplashRoute> {
            SplashScreen(
                onSplashFinished = {
                    mainViewModel.refreshRecoverableMatch()
                    navController.navigate(MainMenuRoute) {
                        popUpTo(SplashRoute) { inclusive = true }
                    }
                }
            )
        }

        composable<MainMenuRoute> {
            MainMenuScreen(
                apiConfig = apiConfig,
                recoverableMatch = recoverableMatch,
                onSelectModeScreen = {
                    navController.navigate(ModeSelectionRoute)
                },
                onQuickStartMode = { mode ->
                    mainViewModel.prepareConfigForMode(mode)
                    navController.navigate(PlayerConfigRoute)
                },
                onResumeSavedMatch = { matchId ->
                    arenaViewModel.loadSavedMatch(matchId)
                    navController.navigate(ChessArenaRoute)
                },
                onOpenApiConfig = {
                    navController.navigate(ApiConfigRoute)
                },
                onOpenHistory = {
                    navController.navigate(MatchHistoryRoute)
                },
                onOpenSettings = {
                    navController.navigate(SettingsRoute)
                }
            )
        }

        composable<ModeSelectionRoute> {
            ModeSelectionScreen(
                onBack = { navController.popBackStack() },
                onSelectMode = { mode ->
                    mainViewModel.prepareConfigForMode(mode)
                    navController.navigate(PlayerConfigRoute)
                },
                onSelectAiMatchupPreset = { whiteType, blackType ->
                    mainViewModel.prepareConfigForMode(GameMode.AI_VS_AI)
                    mainViewModel.updateDraftConfig { current ->
                        val wModel = if (whiteType == PlayerType.GPT) apiConfig.defaultOpenAiModel else apiConfig.defaultGeminiModel
                        val bModel = if (blackType == PlayerType.GPT) apiConfig.defaultOpenAiModel else apiConfig.defaultGeminiModel
                        val wName = if (whiteType == PlayerType.GPT) "GPT White" else "Gemini White"
                        val bName = if (blackType == PlayerType.GPT) "GPT Black" else "Gemini Black"
                        current.copy(
                            mode = GameMode.AI_VS_AI,
                            whitePlayer = PlayerConfig(whiteType, wName, modelId = wModel),
                            blackPlayer = PlayerConfig(blackType, bName, modelId = bModel)
                        )
                    }
                    navController.navigate(PlayerConfigRoute)
                }
            )
        }

        composable<PlayerConfigRoute> {
            PlayerConfigScreen(
                config = draftConfig,
                apiConfig = apiConfig,
                onUpdateConfig = { mainViewModel.updateDraftConfig(it) },
                onOpenApiConfig = { navController.navigate(ApiConfigRoute) },
                onStartMatch = { cfg ->
                    arenaViewModel.startNewMatch(cfg)
                    navController.navigate(ChessArenaRoute)
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<ApiConfigRoute> {
            ApiConfigScreen(
                apiConfig = apiConfig,
                openAiStatus = openAiStatus,
                geminiStatus = geminiStatus,
                onSaveOpenAiKey = { mainViewModel.saveOpenAiKey(it) },
                onSaveGeminiKey = { mainViewModel.saveGeminiKey(it) },
                onSaveDefaultModel = { provider, model -> mainViewModel.saveDefaultModel(provider, model) },
                onTestConnection = { provider, key -> mainViewModel.testConnection(provider, key) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<ChessArenaRoute> {
            ChessArenaScreen(
                uiState = arenaUiState,
                showCoordinates = appSettings.showBoardCoordinates,
                onBack = {
                    arenaViewModel.pauseMatch()
                    mainViewModel.refreshRecoverableMatch()
                    navController.popBackStack()
                },
                onSquareTap = { arenaViewModel.onSquareTapped(it) },
                onConfirmPromotion = { arenaViewModel.confirmPromotion(it) },
                onCancelPromotion = { arenaViewModel.cancelPromotion() },
                onStartOrResume = { arenaViewModel.startOrResumeMatch() },
                onPause = { arenaViewModel.pauseMatch() },
                onNextAiStep = { arenaViewModel.triggerNextAiStep() },
                onUndo = { arenaViewModel.undoLastMove() },
                onRestart = { arenaViewModel.restartMatch() },
                onRetryError = { arenaViewModel.retryAfterError() },
                onFlipBoard = { arenaViewModel.flipBoard() },
                onToggleComments = { arenaViewModel.toggleCommentsPanel() },
                onOpenFullConversation = {
                    navController.navigate(AiConversationPanelRoute)
                },
                onOpenStatistics = {
                    navController.navigate(MatchStatisticsRoute(matchId = null))
                },
                onOpenApiConfig = {
                    navController.navigate(ApiConfigRoute)
                }
            )
        }

        composable<AiConversationPanelRoute> {
            AiConversationPanelScreen(
                uiState = arenaUiState,
                onChangeRoastLevel = { arenaViewModel.updateLiveRoastConfig(it) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<MatchStatisticsRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<MatchStatisticsRoute>()
            var loadedStats by remember(route.matchId, arenaUiState) {
                mutableStateOf<MatchStatsSnapshot?>(
                    if (route.matchId == null) {
                        MatchStatsSnapshot(
                            config = arenaUiState.config,
                            winner = arenaUiState.winner,
                            gameStatus = arenaUiState.gameStatus,
                            totalMoves = arenaUiState.moves.size,
                            durationMs = arenaUiState.elapsedMs,
                            whiteBlunders = arenaUiState.whiteBlunders,
                            blackBlunders = arenaUiState.blackBlunders,
                            whiteChecks = arenaUiState.whiteChecks,
                            blackChecks = arenaUiState.blackChecks,
                            currentEvalCp = arenaUiState.currentEval.whiteCp,
                            moves = arenaUiState.moves
                        )
                    } else null
                )
            }

            LaunchedEffect(route.matchId) {
                val id = route.matchId
                if (id != null) {
                    val saved = mainViewModel.matchRepository.loadMatchById(id)
                    if (saved != null) {
                        loadedStats = MatchStatsSnapshot(
                            config = saved.config,
                            winner = saved.winner,
                            gameStatus = saved.gameStatus,
                            totalMoves = saved.totalMoves,
                            durationMs = saved.durationMs,
                            whiteBlunders = saved.whiteBlunders,
                            blackBlunders = saved.blackBlunders,
                            whiteChecks = saved.whiteChecks,
                            blackChecks = saved.blackChecks,
                            currentEvalCp = saved.currentEvalCp,
                            moves = saved.moves
                        )
                    }
                }
            }

            val snapshot = loadedStats ?: MatchStatsSnapshot(
                config = arenaUiState.config,
                winner = arenaUiState.winner,
                gameStatus = arenaUiState.gameStatus,
                totalMoves = arenaUiState.moves.size,
                durationMs = arenaUiState.elapsedMs,
                whiteBlunders = arenaUiState.whiteBlunders,
                blackBlunders = arenaUiState.blackBlunders,
                whiteChecks = arenaUiState.whiteChecks,
                blackChecks = arenaUiState.blackChecks,
                currentEvalCp = arenaUiState.currentEval.whiteCp,
                moves = arenaUiState.moves
            )

            MatchStatisticsScreen(
                stats = snapshot,
                onBack = { navController.popBackStack() }
            )
        }

        composable<MatchHistoryRoute> {
            MatchHistoryScreen(
                matches = matchHistory,
                onResumeMatch = { matchId ->
                    arenaViewModel.loadSavedMatch(matchId)
                    navController.navigate(ChessArenaRoute)
                },
                onViewStats = { matchId ->
                    navController.navigate(MatchStatisticsRoute(matchId = matchId))
                },
                onDeleteMatch = { mainViewModel.deleteMatch(it) },
                onClearAll = { mainViewModel.clearAllHistory() },
                onBack = { navController.popBackStack() }
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                settings = appSettings,
                onUpdateSettings = { mainViewModel.updateSettings(it) },
                onOpenApiConfig = { navController.navigate(ApiConfigRoute) },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
