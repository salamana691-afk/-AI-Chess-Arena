package com.example.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AiMovePayload(
    val move: String,
    val comment: String = "",
    val emotion: String = "focused"
)

sealed class AiParseResult {
    data class Success(val payload: AiMovePayload) : AiParseResult()
    data class Failure(val reason: String) : AiParseResult()
}

object AiResponseParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val uciRegex = Regex("""\b([a-h][1-8][a-h][1-8][qrbn]?)\b""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String?): AiParseResult {
        if (rawText.isNullOrBlank()) {
            return AiParseResult.Failure("Respons AI kosong.")
        }

        val cleaned = stripMarkdownCodeFences(rawText).trim()
        val jsonSlice = extractJsonObject(cleaned) ?: cleaned

        return try {
            val parsed = json.decodeFromString<AiMovePayload>(jsonSlice)
            val normalizedMove = normalizeUci(parsed.move)
            if (normalizedMove == null) {
                AiParseResult.Failure("Field 'move' tidak berformat UCI valid: '${parsed.move}'")
            } else {
                AiParseResult.Success(
                    parsed.copy(
                        move = normalizedMove,
                        comment = parsed.comment.trim(),
                        emotion = parsed.emotion.trim().ifBlank { "focused" }
                    )
                )
            }
        } catch (e: Exception) {
            // Secondary fallback: if JSON had minor formatting glitch, see if a strict UCI token is inside "move"
            val moveMatch = Regex(""""move"\s*:\s*"([^"]+)"""").find(cleaned)
            val extractedMove = moveMatch?.groupValues?.getOrNull(1)?.let { normalizeUci(it) }
            if (extractedMove != null) {
                val commentMatch = Regex(""""comment"\s*:\s*"([^"]*)"""").find(cleaned)
                val emotionMatch = Regex(""""emotion"\s*:\s*"([^"]*)"""").find(cleaned)
                AiParseResult.Success(
                    AiMovePayload(
                        move = extractedMove,
                        comment = commentMatch?.groupValues?.getOrNull(1)?.trim().orEmpty(),
                        emotion = emotionMatch?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { "focused" }
                    )
                )
            } else {
                AiParseResult.Failure("Gagal mem-parsing JSON respons AI: ${e.message ?: "format tidak sesuai"}")
            }
        }
    }

    private fun stripMarkdownCodeFences(text: String): String {
        var result = text.trim()
        if (result.startsWith("```")) {
            val firstNewline = result.indexOf('\n')
            if (firstNewline != -1) {
                result = result.substring(firstNewline + 1)
            }
        }
        if (result.endsWith("```")) {
            result = result.substring(0, result.length - 3)
        }
        return result.trim()
    }

    private fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start != -1 && end > start) {
            text.substring(start, end + 1)
        } else null
    }

    private fun normalizeUci(raw: String): String? {
        val trimmed = raw.trim().lowercase().replace("-", "").replace(" ", "")
        return if (uciRegex.matches(trimmed)) trimmed else null
    }
}
