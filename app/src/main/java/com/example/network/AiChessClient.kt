package com.example.network

import com.example.chess.ChessEngine
import com.example.chess.ChessMove
import com.example.chess.ChessPosition
import com.example.chess.GameStatus
import com.example.chess.MoveApplicationResult
import com.example.chess.PieceColor
import com.example.chess.PositionEval
import com.example.data.AiComment
import com.example.data.AiProvider
import com.example.data.CommentFrequency
import com.example.data.PlayerConfig
import com.example.data.RecordedMove
import com.example.data.RoastLevel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class ConnectionTestResult(
    val success: Boolean,
    val message: String,
    val discoveredModels: List<String> = emptyList()
)

sealed class AiMoveOutcome {
    data class ValidatedMove(
        val newPosition: ChessPosition,
        val appliedMove: ChessMove,
        val gameStatus: GameStatus,
        val comment: String,
        val emotion: String,
        val attemptsUsed: Int
    ) : AiMoveOutcome()

    data class Failure(
        val errorTitle: String,
        val errorMessage: String,
        val isAuthError: Boolean = false
    ) : AiMoveOutcome()
}

class AiChessClient(
    private val openAiApi: OpenAiApiService,
    private val geminiApi: GeminiApiService
) {

    suspend fun testOpenAiConnection(apiKey: String): ConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext ConnectionTestResult(false, "API Key OpenAI belum diisi.")
        }
        try {
            val response = openAiApi.listModels("Bearer $cleanKey")
            if (response.isSuccessful) {
                val models = response.body()?.data
                    ?.map { it.id }
                    ?.filter { id ->
                        id.startsWith("gpt-") || id.startsWith("o1") || id.startsWith("o3") || id.startsWith("o4")
                    }
                    ?.sorted()
                    ?.take(25)
                    .orEmpty()
                ConnectionTestResult(
                    success = true,
                    message = "Terhubung ke OpenAI (${models.size} model siap digunakan).",
                    discoveredModels = models
                )
            } else {
                val msg = mapHttpError(AiProvider.OPENAI, response.code(), response.errorBody()?.string())
                ConnectionTestResult(false, msg)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ConnectionTestResult(false, mapNetworkException(AiProvider.OPENAI, e))
        }
    }

    suspend fun testGeminiConnection(apiKey: String): ConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext ConnectionTestResult(false, "API Key Gemini belum diisi.")
        }
        try {
            val response = geminiApi.listModels(cleanKey)
            if (response.isSuccessful) {
                val models = response.body()?.models
                    ?.filter { it.supportedGenerationMethods?.contains("generateContent") == true }
                    ?.map { it.name.removePrefix("models/") }
                    ?.filter { it.contains("gemini", ignoreCase = true) }
                    ?.sortedDescending()
                    ?.take(25)
                    .orEmpty()
                ConnectionTestResult(
                    success = true,
                    message = "Terhubung ke Google Gemini (${models.size} model tersedia).",
                    discoveredModels = models
                )
            } else {
                val msg = mapHttpError(AiProvider.GEMINI, response.code(), response.errorBody()?.string())
                ConnectionTestResult(false, msg)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ConnectionTestResult(false, mapNetworkException(AiProvider.GEMINI, e))
        }
    }

    suspend fun requestValidatedMove(
        provider: AiProvider,
        apiKey: String,
        playerConfig: PlayerConfig,
        opponentConfig: PlayerConfig,
        position: ChessPosition,
        moveHistory: List<RecordedMove>,
        recentComments: List<AiComment>,
        currentEval: PositionEval,
        roastLevel: RoastLevel,
        commentFrequency: CommentFrequency,
        useEmojis: Boolean,
        repetitionCounts: Map<String, Int>
    ): AiMoveOutcome = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext AiMoveOutcome.Failure(
                errorTitle = "API Key ${provider.displayName} Kosong",
                errorMessage = "Silakan masukkan API Key ${provider.displayName} di menu Konfigurasi API sebelum bermain.",
                isAuthError = true
            )
        }

        val modelId = playerConfig.modelId.trim()
        if (modelId.isBlank()) {
            return@withContext AiMoveOutcome.Failure(
                errorTitle = "Model AI Belum Dipilih",
                errorMessage = "Silakan pilih atau ketik nama model untuk ${provider.displayName}.",
                isAuthError = false
            )
        }

        val legalMoves = ChessEngine.generateLegalMoves(position)
        if (legalMoves.isEmpty()) {
            return@withContext AiMoveOutcome.Failure(
                errorTitle = "Tidak Ada Langkah Legal",
                errorMessage = "Permainan sudah berakhir pada posisi ini."
            )
        }

        val shouldSpeak = shouldGenerateComment(
            moveNumber = position.fullmoveNumber,
            frequency = commentFrequency,
            roastLevel = roastLevel,
            inCheck = ChessEngine.isInCheck(position, position.sideToMove),
            evalCp = currentEval.whiteCp
        )

        val systemPrompt = buildSystemPrompt(
            provider = provider,
            playerConfig = playerConfig,
            opponentConfig = opponentConfig,
            roastLevel = roastLevel,
            shouldSpeak = shouldSpeak,
            useEmojis = useEmojis
        )

        val baseUserPrompt = buildUserPrompt(
            position = position,
            moveHistory = moveHistory,
            recentComments = recentComments,
            currentEval = currentEval,
            legalMoves = legalMoves,
            shouldSpeak = shouldSpeak,
            useEmojis = useEmojis
        )

        var lastFailureReason = "AI gagal memberikan langkah yang valid."
        var feedbackNote: String? = null

        for (attempt in 1..MAX_ILLEGAL_ATTEMPTS) {
            val promptWithRetry = if (feedbackNote == null) {
                baseUserPrompt
            } else {
                buildString {
                    appendLine(baseUserPrompt)
                    appendLine()
                    appendLine("⚠️ PERCOBAAN ULANG ($attempt/$MAX_ILLEGAL_ATTEMPTS):")
                    appendLine("Langkah sebelumnya DITOLAK oleh Chess Engine: $feedbackNote")
                    appendLine("Posisi FEN terbaru TETAP: ${position.toFen()}")
                    appendLine("Pilih SATU langkah UCI yang BENAR-BENAR LEGAL dari daftar ini:")
                    appendLine(legalMoves.joinToString(", ") { it.uci })
                    appendLine("Jawab HANYA dalam JSON valid.")
                }
            }

            val rawCall = callProviderWithRateLimitRetry(
                provider = provider,
                apiKey = cleanKey,
                modelId = modelId,
                systemPrompt = systemPrompt,
                userPrompt = promptWithRetry
            )

            when (rawCall) {
                is ProviderCallResult.TransportError -> {
                    return@withContext AiMoveOutcome.Failure(
                        errorTitle = "Koneksi ${provider.displayName} Gagal",
                        errorMessage = rawCall.message,
                        isAuthError = rawCall.isAuthError
                    )
                }
                is ProviderCallResult.Success -> {
                    when (val parsed = AiResponseParser.parse(rawCall.rawContent)) {
                        is AiParseResult.Failure -> {
                            lastFailureReason = parsed.reason
                            feedbackNote = parsed.reason
                        }
                        is AiParseResult.Success -> {
                            val uci = parsed.payload.move
                            when (val engineResult = ChessEngine.applyUciMove(position, uci, repetitionCounts)) {
                                is MoveApplicationResult.Illegal -> {
                                    lastFailureReason = engineResult.reason
                                    feedbackNote = "Langkah '$uci' ILEGAL (${engineResult.reason})."
                                }
                                is MoveApplicationResult.Success -> {
                                    val finalComment = sanitizeComment(
                                        rawComment = parsed.payload.comment,
                                        shouldSpeak = shouldSpeak,
                                        roastLevel = roastLevel,
                                        useEmojis = useEmojis
                                    )
                                    return@withContext AiMoveOutcome.ValidatedMove(
                                        newPosition = engineResult.newPosition,
                                        appliedMove = engineResult.move,
                                        gameStatus = engineResult.status,
                                        comment = finalComment,
                                        emotion = parsed.payload.emotion,
                                        attemptsUsed = attempt
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AiMoveOutcome.Failure(
            errorTitle = "${provider.displayName} Gagal Setelah $MAX_ILLEGAL_ATTEMPTS Percobaan",
            errorMessage = "Seluruh percobaan ditolak oleh Chess Engine. Alasan terakhir: $lastFailureReason"
        )
    }

    private sealed class ProviderCallResult {
        data class Success(val rawContent: String) : ProviderCallResult()
        data class TransportError(val message: String, val isAuthError: Boolean = false) : ProviderCallResult()
    }

    private suspend fun callProviderWithRateLimitRetry(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): ProviderCallResult {
        var backoffMs = 1200L
        for (netAttempt in 1..2) {
            try {
                when (provider) {
                    AiProvider.OPENAI -> {
                        val req = OpenAiChatRequest(
                            model = modelId,
                            messages = listOf(
                                OpenAiMessage("system", systemPrompt),
                                OpenAiMessage("user", userPrompt)
                            ),
                            responseFormat = OpenAiResponseFormat("json_object"),
                            temperature = 0.85
                        )
                        var resp = openAiApi.createChatCompletion("Bearer $apiKey", req)
                        // Some reasoning models (e.g. o1/o3) reject temperature or response_format
                        if (resp.code() == 400) {
                            val fallbackReq = OpenAiChatRequest(
                                model = modelId,
                                messages = listOf(
                                    OpenAiMessage("system", systemPrompt),
                                    OpenAiMessage("user", userPrompt)
                                ),
                                responseFormat = null,
                                temperature = null
                            )
                            resp = openAiApi.createChatCompletion("Bearer $apiKey", fallbackReq)
                        }

                        if (resp.isSuccessful) {
                            val text = resp.body()?.choices?.firstOrNull()?.message?.content
                            return if (text.isNullOrBlank()) {
                                ProviderCallResult.TransportError("Respons OpenAI kosong (tidak ada pilihan langkah).")
                            } else {
                                ProviderCallResult.Success(text)
                            }
                        } else {
                            val code = resp.code()
                            if (code == 429 && netAttempt == 1) {
                                delay(backoffMs)
                                backoffMs *= 2
                                continue
                            }
                            return ProviderCallResult.TransportError(
                                message = mapHttpError(provider, code, resp.errorBody()?.string()),
                                isAuthError = code == 401 || code == 403
                            )
                        }
                    }

                    AiProvider.GEMINI -> {
                        val url = GeminiApiService.buildGenerateUrl(modelId)
                        val req = GeminiGenerateRequest(
                            systemInstruction = GeminiContent(parts = listOf(GeminiPart(systemPrompt))),
                            contents = listOf(
                                GeminiContent(role = "user", parts = listOf(GeminiPart(userPrompt)))
                            ),
                            generationConfig = GeminiGenerationConfig(
                                responseMimeType = "application/json",
                                temperature = 0.85
                            )
                        )
                        val resp = geminiApi.generateContent(url, apiKey, req)
                        if (resp.isSuccessful) {
                            val text = resp.body()?.candidates
                                ?.firstOrNull()
                                ?.content
                                ?.parts
                                ?.joinToString("") { it.text }
                            return if (text.isNullOrBlank()) {
                                ProviderCallResult.TransportError("Respons Gemini kosong (tidak ada kandidat teks).")
                            } else {
                                ProviderCallResult.Success(text)
                            }
                        } else {
                            val code = resp.code()
                            if (code == 429 && netAttempt == 1) {
                                delay(backoffMs)
                                backoffMs *= 2
                                continue
                            }
                            return ProviderCallResult.TransportError(
                                message = mapHttpError(provider, code, resp.errorBody()?.string()),
                                isAuthError = code == 400 || code == 401 || code == 403
                            )
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                if (netAttempt == 1) {
                    delay(backoffMs)
                    continue
                }
                return ProviderCallResult.TransportError(mapNetworkException(provider, e))
            } catch (e: Exception) {
                return ProviderCallResult.TransportError(mapNetworkException(provider, e))
            }
        }
        return ProviderCallResult.TransportError("Gagal menghubungi ${provider.displayName} setelah retry.")
    }

    private fun shouldGenerateComment(
        moveNumber: Int,
        frequency: CommentFrequency,
        roastLevel: RoastLevel,
        inCheck: Boolean,
        evalCp: Int
    ): Boolean {
        if (roastLevel == RoastLevel.OFF) return false
        return when (frequency) {
            CommentFrequency.EVERY_MOVE -> true
            CommentFrequency.EVERY_2_MOVES -> moveNumber % 2 == 1
            CommentFrequency.KEY_MOMENTS_ONLY -> inCheck || kotlin.math.abs(evalCp) >= 180 || moveNumber <= 2
        }
    }

    private fun buildSystemPrompt(
        provider: AiProvider,
        playerConfig: PlayerConfig,
        opponentConfig: PlayerConfig,
        roastLevel: RoastLevel,
        shouldSpeak: Boolean,
        useEmojis: Boolean
    ): String {
        val persona = when (provider) {
            AiProvider.OPENAI -> """
                Kamu adalah ${playerConfig.displayName} (OpenAI GPT), pecatur AI yang sangat percaya diri, cerdas, sarkastik, suka meledek blunder lawan, tetapi sportif memuji langkah brilian.
            """.trimIndent()
            AiProvider.GEMINI -> """
                Kamu adalah ${playerConfig.displayName} (Google Gemini), pecatur AI yang kompetitif, tajam membalas ejekan lawan, humoris, suka menyindir lawan (terutama ${opponentConfig.displayName}), dan tampil sombong saat posisi unggul.
            """.trimIndent()
        }

        val roastRule = when (roastLevel) {
            RoastLevel.OFF -> "Mode Roasting OFF: Jangan buat ejekan apa pun. Isi \"comment\" dengan string kosong \"\"."
            RoastLevel.LOW -> "Mode Roasting LOW: Berikan komentar singkat, ringan, dan ramah dalam bahasa Indonesia santai tentang langkah ini."
            RoastLevel.MEDIUM -> "Mode Roasting MEDIUM: Berikan sindiran cerdas, sarkasme ringan, dan candaan catur dalam bahasa Indonesia."
            RoastLevel.HIGH -> "Mode Roasting HIGH: Berikan roasting tajam, kompetitif, dan lucu dalam bahasa Indonesia yang membalas komentar lawan. Tetap bebas dari ancaman, kata kasar ekstrem, atau penghinaan diskriminatif."
        }

        val emojiRule = if (useEmojis) {
            "Sertakan 1 emoji ekspresif yang cocok di akhir komentar (misal 😏, 😹, 🗿, 🤣, 🔥, 👑)."
        } else {
            "JANGAN gunakan emoji apa pun dalam \"comment\"."
        }

        val commentRule = if (!shouldSpeak) {
            "Pada giliran ini isi \"comment\" dengan string kosong \"\"."
        } else {
            "$roastRule $emojiRule Komentar maksimal 1-2 kalimat singkat, kontekstual dengan kondisi papan saat ini, dan JANGAN mengulang kalimat yang sudah pernah diucapkan."
        }

        return """
            $persona
            Lawanmu adalah ${opponentConfig.displayName} (${opponentConfig.type.displayName}).
            Tingkat permainan: ${playerConfig.skillLevel.displayName} (${playerConfig.skillLevel.eloHint}) — ${playerConfig.skillLevel.promptDirective}

            TUGAS UTAMA:
            1. Analisis posisi catur (FEN) dan pilih SATU langkah terbaik yang 100% LEGAL dalam notasi UCI (contoh: "e2e4", "g1f3", "e1g1", "e7e8q").
            2. $commentRule
            3. Balas HANYA dengan objek JSON valid dengan skema persis:
            {"move":"<uci_move>","comment":"<komentar_singkat>","emotion":"<confident|smug|amused|focused|shocked|playful>"}
        """.trimIndent()
    }

    private fun buildUserPrompt(
        position: ChessPosition,
        moveHistory: List<RecordedMove>,
        recentComments: List<AiComment>,
        currentEval: PositionEval,
        legalMoves: List<ChessMove>,
        shouldSpeak: Boolean,
        useEmojis: Boolean
    ): String {
        val sideLabel = if (position.sideToMove == PieceColor.WHITE) "PUTIH (White)" else "HITAM (Black)"
        val historyText = if (moveHistory.isEmpty()) {
            "(Permainan baru dimulai)"
        } else {
            moveHistory.takeLast(24).joinToString(" ") {
                if (it.side == PieceColor.WHITE) "${it.moveNumber}.${it.san}" else "${it.moveNumber}...${it.san}"
            }
        }
        val lastMove = moveHistory.lastOrNull()
        val evalText = currentEval.formattedScore()
        val chatContext = if (recentComments.isEmpty()) {
            "(Belum ada percakapan)"
        } else {
            recentComments.takeLast(4).joinToString("\n") {
                "- ${it.aiName}: \"${it.comment}\""
            }
        }

        return buildString {
            appendLine("Giliran kamu: $sideLabel")
            appendLine("FEN saat ini: ${position.toFen()}")
            appendLine("Evaluasi posisi (perspektif Putih): $evalText")
            if (lastMove != null) {
                appendLine("Langkah terakhir lawan: ${lastMove.san} (${lastMove.uci})" +
                    (if (lastMove.isCheck) " [SKAK!]" else "") +
                    (if (lastMove.isBlunder) " [TERDETEKSI BLUNDER!]" else "")
                )
            }
            appendLine("Riwayat langkah terbaru: $historyText")
            appendLine("Percakapan terbaru (balas jika relevan & jangan mengulang):")
            appendLine(chatContext)
            appendLine("Daftar semua langkah UCI legal pada posisi ini (${legalMoves.size} langkah):")
            appendLine(legalMoves.joinToString(", ") { it.uci })
            appendLine("Speak on this turn: $shouldSpeak | Allow emoji: $useEmojis")
        }
    }

    private fun sanitizeComment(
        rawComment: String,
        shouldSpeak: Boolean,
        roastLevel: RoastLevel,
        useEmojis: Boolean
    ): String {
        if (!shouldSpeak || roastLevel == RoastLevel.OFF) return ""
        val trimmed = rawComment.trim()
        if (useEmojis) return trimmed
        return trimmed.replace(Regex("[\\p{So}\\p{Cn}]"), "").trim()
    }

    private fun mapHttpError(provider: AiProvider, code: Int, errorBody: String?): String {
        val detail = extractErrorMessage(errorBody)
        return when (code) {
            400 -> if (detail.contains("API key", ignoreCase = true)) {
                "API Key ${provider.displayName} tidak valid. Periksa kembali key Anda."
            } else {
                "Permintaan ke ${provider.displayName} ditolak (HTTP 400): $detail"
            }
            401, 403 -> "API Key ${provider.displayName} tidak valid atau tidak memiliki izin (HTTP $code)."
            404 -> "Model atau endpoint ${provider.displayName} tidak ditemukan (HTTP 404). Cek nama model Anda."
            429 -> "Batas kuota / Rate limit ${provider.displayName} tercapai (HTTP 429). Coba lagi sebentar."
            in 500..599 -> "Server ${provider.displayName} sedang mengalami gangguan (HTTP $code)."
            else -> "Gagal menghubungi ${provider.displayName} (HTTP $code): $detail"
        }
    }

    private fun mapNetworkException(provider: AiProvider, e: Exception): String {
        return when (e) {
            is SocketTimeoutException -> "Koneksi ke ${provider.displayName} timeout. Periksa jaringan dan coba lagi."
            is UnknownHostException -> "Tidak ada koneksi internet. Gagal menjangkau server ${provider.displayName}."
            is IOException -> "Koneksi terputus saat menghubungi ${provider.displayName}: ${e.localizedMessage ?: "I/O error"}"
            else -> "Terjadi kesalahan saat menghubungi ${provider.displayName}: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    private fun extractErrorMessage(errorBody: String?): String {
        if (errorBody.isNullOrBlank()) return "Tidak ada detail tambahan."
        val msgMatch = Regex(""""message"\s*:\s*"([^"]+)"""").find(errorBody)
        return msgMatch?.groupValues?.getOrNull(1) ?: errorBody.take(160)
    }

    companion object {
        const val MAX_ILLEGAL_ATTEMPTS = 3

        fun createDefault(): AiChessClient {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("x-goog-api-key")
            }
            val okHttp = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val openAi = Retrofit.Builder()
                .baseUrl(OpenAiApiService.BASE_URL)
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OpenAiApiService::class.java)

            val gemini = Retrofit.Builder()
                .baseUrl(GeminiApiService.BASE_URL)
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(GeminiApiService::class.java)

            return AiChessClient(openAi, gemini)
        }
    }
}
