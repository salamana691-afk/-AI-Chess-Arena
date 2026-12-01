package com.example

import com.example.chess.ChessPosition
import com.example.chess.PositionEval
import com.example.chess.Square
import com.example.data.AiProvider
import com.example.data.ApiConfigState
import com.example.data.AppSettingsState
import com.example.data.CommentFrequency
import com.example.data.GameMode
import com.example.data.MatchConfig
import com.example.data.MatchStatus
import com.example.data.PlayerConfig
import com.example.data.PlayerType
import com.example.data.RoastLevel
import com.example.data.local.ActiveMatchStore
import com.example.data.local.MatchStore
import com.example.data.local.SavedMatchRecord
import com.example.network.AiChessClient
import com.example.network.AiMoveOutcome
import com.example.network.AiParseResult
import com.example.network.AiResponseParser
import com.example.network.GeminiApiService
import com.example.network.GeminiCandidate
import com.example.network.GeminiContent
import com.example.network.GeminiGenerateRequest
import com.example.network.GeminiGenerateResponse
import com.example.network.GeminiModelsResponse
import com.example.network.GeminiPart
import com.example.network.OpenAiApiService
import com.example.network.OpenAiChatRequest
import com.example.network.OpenAiChatResponse
import com.example.network.OpenAiChoice
import com.example.network.OpenAiMessage
import com.example.network.OpenAiModelItem
import com.example.network.OpenAiModelsResponse
import com.example.viewmodel.ChessArenaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.net.UnknownHostException

private class FakeOpenAiService(
    private val responder: (OpenAiChatRequest) -> Response<OpenAiChatResponse>,
    private val modelsResponse: Response<OpenAiModelsResponse> = Response.success(
        OpenAiModelsResponse(listOf(OpenAiModelItem("gpt-4o-mini"), OpenAiModelItem("gpt-4o")))
    )
) : OpenAiApiService {
    var callCount = 0
    val requestedModels = mutableListOf<String>()

    override suspend fun listModels(authorization: String): Response<OpenAiModelsResponse> = modelsResponse

    override suspend fun createChatCompletion(
        authorization: String,
        request: OpenAiChatRequest
    ): Response<OpenAiChatResponse> {
        callCount++
        requestedModels.add(request.model)
        return responder(request)
    }
}

private class FakeGeminiService(
    private val responder: (String, GeminiGenerateRequest) -> Response<GeminiGenerateResponse>,
    private val modelsResponse: Response<GeminiModelsResponse> = Response.success(
        GeminiModelsResponse(emptyList())
    )
) : GeminiApiService {
    var callCount = 0
    val requestedUrls = mutableListOf<String>()

    override suspend fun listModels(apiKey: String): Response<GeminiModelsResponse> = modelsResponse

    override suspend fun generateContent(
        url: String,
        apiKey: String,
        request: GeminiGenerateRequest
    ): Response<GeminiGenerateResponse> {
        callCount++
        requestedUrls.add(url)
        return responder(url, request)
    }
}

private class InMemoryMatchStore : MatchStore {
    val saved = linkedMapOf<String, SavedMatchRecord>()
    override suspend fun saveMatch(record: SavedMatchRecord) {
        saved[record.id] = record
    }

    override suspend fun loadMatchById(id: String): SavedMatchRecord? = saved[id]
}

private class InMemoryActiveMatchStore : ActiveMatchStore {
    var activeId: String? = null
    override suspend fun setActiveMatchId(matchId: String?) {
        activeId = matchId
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AiChessClientAndArenaTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setupDispatcher() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDownDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `json parser strips markdown fences and extracts valid move`() {
        val raw = """
            ```json
            {"move": "E2E4", "comment": "pembukaan yang bagus 😏", "emotion": "confident"}
            ```
        """.trimIndent()
        val parsed = AiResponseParser.parse(raw) as AiParseResult.Success
        assertEquals("e2e4", parsed.payload.move)
        assertEquals("confident", parsed.payload.emotion)
        assertTrue(parsed.payload.comment.contains("pembukaan"))
    }

    @Test
    fun `illegal move triggers retry and succeeds on valid alternative`() = runTest {
        var attempt = 0
        val fakeOpenAi = FakeOpenAiService(responder = {
            attempt++
            val moveJson = if (attempt == 1) {
                """{"move":"e2e5","comment":"coba ilegal","emotion":"smug"}"""
            } else {
                """{"move":"e2e4","comment":"oke sekarang serius 😏","emotion":"confident"}"""
            }
            Response.success(
                OpenAiChatResponse(choices = listOf(OpenAiChoice(message = OpenAiMessage("assistant", moveJson))))
            )
        })
        val fakeGemini = FakeGeminiService(responder = { _, _ -> error("Not called") })
        val client = AiChessClient(fakeOpenAi, fakeGemini)

        val outcome = client.requestValidatedMove(
            provider = AiProvider.OPENAI,
            apiKey = "sk-test-123",
            playerConfig = PlayerConfig(PlayerType.GPT, "GPT", modelId = "gpt-4o-mini"),
            opponentConfig = PlayerConfig(PlayerType.HUMAN, "You"),
            position = ChessPosition.initial(),
            moveHistory = emptyList(),
            recentComments = emptyList(),
            currentEval = PositionEval(0),
            roastLevel = RoastLevel.MEDIUM,
            commentFrequency = CommentFrequency.EVERY_MOVE,
            useEmojis = true,
            repetitionCounts = emptyMap()
        )

        assertTrue(outcome is AiMoveOutcome.ValidatedMove)
        val ok = outcome as AiMoveOutcome.ValidatedMove
        assertEquals("e2e4", ok.appliedMove.uci)
        assertEquals(2, ok.attemptsUsed)
        assertEquals(2, fakeOpenAi.callCount)
    }

    @Test
    fun `three consecutive illegal moves fail safely without applying move`() = runTest {
        val fakeGemini = FakeGeminiService(responder = { _, _ ->
            Response.success(
                GeminiGenerateResponse(
                    candidates = listOf(
                        GeminiCandidate(
                            content = GeminiContent(
                                parts = listOf(GeminiPart("""{"move":"e1e8","comment":"ilegal terus","emotion":"smug"}"""))
                            )
                        )
                    )
                )
            )
        })
        val fakeOpenAi = FakeOpenAiService(responder = { error("Not called") })
        val client = AiChessClient(fakeOpenAi, fakeGemini)

        val outcome = client.requestValidatedMove(
            provider = AiProvider.GEMINI,
            apiKey = "gm-test-123",
            playerConfig = PlayerConfig(PlayerType.GEMINI, "Gemini", modelId = "gemini-2.5-flash"),
            opponentConfig = PlayerConfig(PlayerType.GPT, "GPT"),
            position = ChessPosition.initial(),
            moveHistory = emptyList(),
            recentComments = emptyList(),
            currentEval = PositionEval(0),
            roastLevel = RoastLevel.HIGH,
            commentFrequency = CommentFrequency.EVERY_MOVE,
            useEmojis = true,
            repetitionCounts = emptyMap()
        )

        assertTrue(outcome is AiMoveOutcome.Failure)
        assertEquals(3, fakeGemini.callCount)
    }

    @Test
    fun `roasting off suppresses ai comment while roasting on keeps comment`() = runTest {
        val fakeOpenAi = FakeOpenAiService(responder = {
            Response.success(
                OpenAiChatResponse(
                    choices = listOf(
                        OpenAiChoice(
                            message = OpenAiMessage(
                                "assistant",
                                """{"move":"d2d4","comment":"serius itu langkah terbaikmu? 😹","emotion":"amused"}"""
                            )
                        )
                    )
                )
            )
        })
        val fakeGemini = FakeGeminiService(responder = { _, _ -> error("Not called") })
        val client = AiChessClient(fakeOpenAi, fakeGemini)

        val offOutcome = client.requestValidatedMove(
            provider = AiProvider.OPENAI,
            apiKey = "sk-test",
            playerConfig = PlayerConfig(PlayerType.GPT, "GPT", modelId = "gpt-4o"),
            opponentConfig = PlayerConfig(PlayerType.GEMINI, "Gemini"),
            position = ChessPosition.initial(),
            moveHistory = emptyList(),
            recentComments = emptyList(),
            currentEval = PositionEval(0),
            roastLevel = RoastLevel.OFF,
            commentFrequency = CommentFrequency.EVERY_MOVE,
            useEmojis = true,
            repetitionCounts = emptyMap()
        ) as AiMoveOutcome.ValidatedMove
        assertEquals("", offOutcome.comment)

        val onOutcome = client.requestValidatedMove(
            provider = AiProvider.OPENAI,
            apiKey = "sk-test",
            playerConfig = PlayerConfig(PlayerType.GPT, "GPT", modelId = "gpt-4o"),
            opponentConfig = PlayerConfig(PlayerType.GEMINI, "Gemini"),
            position = ChessPosition.initial(),
            moveHistory = emptyList(),
            recentComments = emptyList(),
            currentEval = PositionEval(0),
            roastLevel = RoastLevel.HIGH,
            commentFrequency = CommentFrequency.EVERY_MOVE,
            useEmojis = true,
            repetitionCounts = emptyMap()
        ) as AiMoveOutcome.ValidatedMove
        assertTrue(onOutcome.comment.isNotBlank())
    }

    @Test
    fun `invalid api key and disconnected internet return clear error`() = runTest {
        val unauthorizedOpenAi = FakeOpenAiService(
            responder = {
                Response.error(401, """{"error":{"message":"Incorrect API key provided"}}""".toResponseBody("application/json".toMediaType()))
            },
            modelsResponse = Response.error(
                401,
                """{"error":{"message":"Incorrect API key provided"}}""".toResponseBody("application/json".toMediaType())
            )
        )
        val offlineGemini = FakeGeminiService(
            responder = { _, _ -> throw UnknownHostException("Unable to resolve host") }
        )
        val client = AiChessClient(unauthorizedOpenAi, offlineGemini)

        val testAuth = client.testOpenAiConnection("bad-key")
        assertFalse(testAuth.success)
        assertTrue(testAuth.message.contains("tidak valid", ignoreCase = true))

        val offlineOutcome = client.requestValidatedMove(
            provider = AiProvider.GEMINI,
            apiKey = "gm-key",
            playerConfig = PlayerConfig(PlayerType.GEMINI, "Gemini", modelId = "gemini-2.5-flash"),
            opponentConfig = PlayerConfig(PlayerType.HUMAN, "You"),
            position = ChessPosition.initial(),
            moveHistory = emptyList(),
            recentComments = emptyList(),
            currentEval = PositionEval(0),
            roastLevel = RoastLevel.LOW,
            commentFrequency = CommentFrequency.EVERY_MOVE,
            useEmojis = true,
            repetitionCounts = emptyMap()
        )
        assertTrue(offlineOutcome is AiMoveOutcome.Failure)
        assertTrue((offlineOutcome as AiMoveOutcome.Failure).errorMessage.contains("internet", ignoreCase = true))
    }

    @Test
    fun `view model supports modes, model switching, pause resume, manual step, undo, and restart`() = kotlinx.coroutines.runBlocking {
        val store = InMemoryMatchStore()
        val activeStore = InMemoryActiveMatchStore()

        val fakeOpenAi = FakeOpenAiService(responder = {
            Response.success(
                OpenAiChatResponse(
                    choices = listOf(OpenAiChoice(message = OpenAiMessage("assistant", """{"move":"e2e4","comment":"mulai!","emotion":"confident"}""")))
                )
            )
        })
        val fakeGemini = FakeGeminiService(responder = { _, _ ->
            Response.success(
                GeminiGenerateResponse(
                    candidates = listOf(
                        GeminiCandidate(content = GeminiContent(parts = listOf(GeminiPart("""{"move":"e7e5","comment":"balas!","emotion":"smug"}"""))))
                    )
                )
            )
        })

        val client = AiChessClient(fakeOpenAi, fakeGemini)
        val apiFlow = MutableStateFlow(ApiConfigState(openAiApiKey = "sk-1", geminiApiKey = "gm-1"))
        val settingsFlow = MutableStateFlow(AppSettingsState(autoSaveRecovery = true))

        val vm = ChessArenaViewModel(client, store, activeStore, apiFlow, settingsFlow, enableTimer = false)

        // Custom Battle: GPT vs GPT with two different models in manual step mode
        val customConfig = MatchConfig(
            mode = GameMode.CUSTOM_BATTLE,
            whitePlayer = PlayerConfig(PlayerType.GPT, "GPT Alpha", modelId = "gpt-4o"),
            blackPlayer = PlayerConfig(PlayerType.GPT, "GPT Omega", modelId = "gpt-4o-mini"),
            manualStepMode = true
        )
        vm.startNewMatch(customConfig)
        assertEquals(MatchStatus.PAUSED, vm.uiState.value.matchStatus)
        assertEquals("gpt-4o", vm.uiState.value.config.whitePlayer.modelId)
        assertEquals("gpt-4o-mini", vm.uiState.value.config.blackPlayer.modelId)

        // Trigger manual step -> GPT Alpha plays e2e4 using gpt-4o
        vm.triggerNextAiStep()
        Thread.sleep(250)
        assertEquals(1, vm.uiState.value.moves.size)
        assertEquals("gpt-4o", fakeOpenAi.requestedModels.first())

        // Pause & Resume
        vm.pauseMatch()
        assertEquals(MatchStatus.PAUSED, vm.uiState.value.matchStatus)

        // Human vs Gemini: play e2e4 -> Gemini responds e7e5 -> Undo -> Restart
        val humanVsGemini = MatchConfig(
            mode = GameMode.HUMAN_VS_AI,
            whitePlayer = PlayerConfig(PlayerType.HUMAN, "You"),
            blackPlayer = PlayerConfig(PlayerType.GEMINI, "Gemini", modelId = "gemini-2.5-flash")
        )
        vm.startNewMatch(humanVsGemini)
        vm.onSquareTapped(Square.fromAlgebraic("e2")!!)
        assertTrue(Square.fromAlgebraic("e4")!! in vm.uiState.value.legalTargets)
        vm.onSquareTapped(Square.fromAlgebraic("e4")!!)
        Thread.sleep(350)
        assertEquals(2, vm.uiState.value.moves.size)
        assertEquals(1, vm.uiState.value.comments.size)
        assertTrue(store.saved.containsKey(vm.uiState.value.matchId))

        vm.undoLastMove()
        assertEquals(0, vm.uiState.value.moves.size)
        assertEquals(0, vm.uiState.value.comments.size)

        vm.restartMatch()
        assertEquals(ChessPosition.STARTING_FEN, vm.uiState.value.position.toFen())
        vm.disposeForTest()
    }
}
