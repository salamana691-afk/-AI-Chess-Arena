package com.example.network

import com.squareup.moshi.Json
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    @Json(name = "response_format") val responseFormat: OpenAiResponseFormat? = OpenAiResponseFormat("json_object"),
    val temperature: Double? = 0.85
)

data class OpenAiMessage(
    val role: String,
    val content: String
)

data class OpenAiResponseFormat(
    val type: String
)

data class OpenAiChatResponse(
    val id: String? = null,
    val choices: List<OpenAiChoice>? = null
)

data class OpenAiChoice(
    val index: Int? = null,
    val message: OpenAiMessage? = null,
    @Json(name = "finish_reason") val finishReason: String? = null
)

data class OpenAiModelsResponse(
    val data: List<OpenAiModelItem>? = null
)

data class OpenAiModelItem(
    val id: String,
    @Json(name = "owned_by") val ownedBy: String? = null
)

interface OpenAiApiService {
    @GET("v1/models")
    suspend fun listModels(
        @Header("Authorization") authorization: String
    ): Response<OpenAiModelsResponse>

    @POST("v1/chat/completions")
    suspend fun createChatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: OpenAiChatRequest
    ): Response<OpenAiChatResponse>

    companion object {
        const val BASE_URL = "https://api.openai.com/"
    }
}
