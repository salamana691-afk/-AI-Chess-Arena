package com.example.data

import com.example.chess.GameStatus
import com.example.chess.PieceColor
import kotlinx.serialization.Serializable

@Serializable
enum class AiProvider(val displayName: String) {
    OPENAI("OpenAI GPT"),
    GEMINI("Google Gemini")
}

@Serializable
enum class PlayerType(val displayName: String) {
    HUMAN("Human"),
    GPT("GPT"),
    GEMINI("Gemini");

    fun toAiProvider(): AiProvider? = when (this) {
        GPT -> AiProvider.OPENAI
        GEMINI -> AiProvider.GEMINI
        HUMAN -> null
    }
}

@Serializable
enum class GameMode(val title: String, val subtitle: String) {
    HUMAN_VS_AI("Human vs AI", "Tantang GPT atau Gemini langsung di papan"),
    AI_VS_AI("AI vs AI", "Saksikan duel taktis & roasting antar model AI"),
    CUSTOM_BATTLE("Custom Battle", "Bebas atur pemain Putih & Hitam sesuai keinginan")
}

@Serializable
enum class SkillLevel(val displayName: String, val eloHint: String, val promptDirective: String) {
    CASUAL("Casual", "~1100 Elo", "Play natural club-beginner moves; occasional minor inaccuracies are acceptable."),
    CLUB("Club", "~1500 Elo", "Play solid opening principles and spot basic 2-move tactics."),
    MASTER("Master", "~2000 Elo", "Play strong positional and tactical chess, punish opponent mistakes immediately."),
    GRANDMASTER("Grandmaster", "~2400+ Elo", "Calculate deeply, play optimal theoretical and tactical Grandmaster-level moves.")
}

@Serializable
enum class RoastLevel(val displayName: String, val description: String) {
    OFF("OFF", "Tanpa ejekan — komentar netral atau hening"),
    LOW("LOW", "Komentar ringan & ramah"),
    MEDIUM("MEDIUM", "Sarkasme cerdas & candaan kompetitif"),
    HIGH("HIGH", "Roasting intens & tajam (tetap sportif, tanpa penghinaan diskriminatif)")
}

@Serializable
enum class CommentFrequency(val displayName: String) {
    EVERY_MOVE("Setiap Langkah"),
    EVERY_2_MOVES("Setiap 2 Langkah"),
    KEY_MOMENTS_ONLY("Momen Penting Saja")
}

@Serializable
data class PlayerConfig(
    val type: PlayerType,
    val displayName: String,
    val modelId: String = "",
    val skillLevel: SkillLevel = SkillLevel.MASTER
)

@Serializable
data class MatchConfig(
    val mode: GameMode = GameMode.HUMAN_VS_AI,
    val whitePlayer: PlayerConfig = PlayerConfig(PlayerType.HUMAN, "You"),
    val blackPlayer: PlayerConfig = PlayerConfig(
        PlayerType.GEMINI,
        "Gemini",
        modelId = DefaultModels.DEFAULT_GEMINI_MODEL,
        skillLevel = SkillLevel.MASTER
    ),
    val autoPlaySpeedMs: Long = 1600L,
    val manualStepMode: Boolean = false,
    val roastLevel: RoastLevel = RoastLevel.MEDIUM,
    val commentFrequency: CommentFrequency = CommentFrequency.EVERY_MOVE,
    val useEmojis: Boolean = true
)

@Serializable
data class RecordedMove(
    val ply: Int,
    val moveNumber: Int,
    val side: PieceColor,
    val uci: String,
    val san: String,
    val fenAfter: String,
    val evalAfterCp: Int,
    val isCheck: Boolean = false,
    val isCheckmate: Boolean = false,
    val isBlunder: Boolean = false
)

@Serializable
data class AiComment(
    val id: String,
    val aiName: String,
    val provider: AiProvider,
    val modelId: String,
    val comment: String,
    val emoji: String,
    val emotion: String,
    val timestampMs: Long,
    val moveNumber: Int,
    val side: PieceColor
)

@Serializable
enum class MatchStatus {
    NOT_STARTED,
    RUNNING,
    PAUSED,
    PAUSED_ERROR,
    FINISHED
}

@Serializable
enum class MatchWinner(val label: String) {
    NONE("Berlangsung"),
    WHITE("Putih Menang"),
    BLACK("Hitam Menang"),
    DRAW("Remis")
}

data class ApiConfigState(
    val openAiApiKey: String = "",
    val geminiApiKey: String = "",
    val defaultOpenAiModel: String = DefaultModels.DEFAULT_OPENAI_MODEL,
    val defaultGeminiModel: String = DefaultModels.DEFAULT_GEMINI_MODEL,
    val openAiModels: List<String> = DefaultModels.OPENAI_SUGGESTIONS,
    val geminiModels: List<String> = DefaultModels.GEMINI_SUGGESTIONS
)

data class AppSettingsState(
    val defaultRoastLevel: RoastLevel = RoastLevel.MEDIUM,
    val defaultCommentFrequency: CommentFrequency = CommentFrequency.EVERY_MOVE,
    val defaultUseEmojis: Boolean = true,
    val defaultAutoSpeedMs: Long = 1600L,
    val showBoardCoordinates: Boolean = true,
    val autoSaveRecovery: Boolean = true
)

object DefaultModels {
    const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"

    val OPENAI_SUGGESTIONS = listOf(
        "gpt-4o-mini",
        "gpt-4o",
        "gpt-4.1-mini",
        "gpt-4.1",
        "o3-mini"
    )

    val GEMINI_SUGGESTIONS = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-2.0-flash"
    )
}

fun GameStatus.toWinner(sideToMove: PieceColor): MatchWinner = when (this) {
    GameStatus.CHECKMATE -> if (sideToMove == PieceColor.WHITE) MatchWinner.BLACK else MatchWinner.WHITE
    GameStatus.STALEMATE,
    GameStatus.DRAW_FIFTY_MOVE,
    GameStatus.DRAW_INSUFFICIENT_MATERIAL,
    GameStatus.DRAW_THREEFOLD_REPETITION -> MatchWinner.DRAW
    GameStatus.IN_PROGRESS, GameStatus.CHECK -> MatchWinner.NONE
}
