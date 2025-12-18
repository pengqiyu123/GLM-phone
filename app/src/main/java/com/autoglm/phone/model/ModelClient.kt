package com.autoglm.phone.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

// --- DTOs ---
data class MessageContent(
    val type: String = "text",
    val text: String? = null,
    val image_url: ImageUrl? = null
)

data class ImageUrl(val url: String)

/**
 * ChatMessage with flexible content type.
 * Content can be either:
 * - String (for text-only messages like system/assistant)
 * - List<MessageContent> (for multimodal messages with images)
 * 
 * This matches OpenAI API format where:
 * - Text-only: {"role": "user", "content": "text"}
 * - Multimodal: {"role": "user", "content": [{"type": "text", "text": "..."}, {"type": "image_url", "image_url": {...}}]}
 */
data class ChatMessage(
    val role: String,
    val content: Any  // Can be String or List<MessageContent>
)

data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double? = null,
    val max_tokens: Int? = null,
    val top_p: Double? = null,
    val frequency_penalty: Double? = null,
    val stream: Boolean = false
)

data class ChatCompletionResponse(
    val choices: List<ChatChoice> = emptyList()
)

data class ChatChoice(
    val message: ChoiceMessage? = null
)

data class ChoiceMessage(
    val role: String? = null,
    val content: String? = null
)

data class ModelConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val temperature: Double = 0.0,
    val maxTokens: Int = 3000,
    val topP: Double = 0.85,
    val frequencyPenalty: Double = 0.2
)

data class ModelResponse(
    val thinking: String,
    val action: String,
    val rawContent: String
)

/**
 * Minimal model client skeleton with sync and stream placeholders.
 */
class ModelClient(
    private val config: ModelConfig,
    private val api: ModelApi = defaultApi(config.baseUrl)
)
{
    companion object {
        private fun defaultApi(baseUrl: String): ModelApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()
            
            // 确保 baseUrl 以 / 结尾
            val normalizedBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            
            val retrofit = Retrofit.Builder()
                .baseUrl(normalizedBaseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .client(client)
                .build()
            return retrofit.create(ModelApi::class.java)
        }
    }

    suspend fun request(messages: List<ChatMessage>): ModelResponse {
        var lastException: Exception? = null
        var retryDelay = 1000L // Start with 1 second
        
        // Retry up to 3 times with exponential backoff
        repeat(3) { attempt ->
            try {
                val request = ChatCompletionRequest(
                    model = config.model,
                    messages = messages,
                    temperature = config.temperature,
                    max_tokens = config.maxTokens,
                    top_p = config.topP,
                    frequency_penalty = config.frequencyPenalty,
                    stream = false
                )
                val resp = api.chatCompletions("Bearer ${config.apiKey}", request)
                val content = resp.choices.firstOrNull()?.message?.content.orEmpty()
                
                // Parse thinking and action from response
                val (thinking, action) = parseResponse(content)
                
                return ModelResponse(
                    thinking = thinking,
                    action = action,
                    rawContent = content
                )
            } catch (e: Exception) {
                lastException = e
                if (attempt < 2) { // Don't delay after last attempt
                    kotlinx.coroutines.delay(retryDelay)
                    retryDelay *= 2 // Exponential backoff
                }
            }
        }
        
        // All retries failed
        val errorMsg = parseError(lastException!!)
        throw Exception(errorMsg)
    }

    /**
     * Streaming placeholder: currently returns a single chunk flow.
     * 后续可改为真正的流式解析。
     */
    suspend fun requestStream(messages: List<ChatMessage>): Flow<ModelChunk> = flow {
        val result = request(messages)
        emit(ModelChunk(thinking = result.thinking, action = result.action))
    }
    
    /**
     * Parse model response into thinking and action parts.
     * 
     * Parsing rules (matching Python implementation):
     * 1. If content contains 'finish(message=', everything before is thinking,
     *    everything from 'finish(message=' onwards is action.
     * 2. If rule 1 doesn't apply but content contains 'do(action=',
     *    everything before is thinking, everything from 'do(action=' onwards is action.
     * 3. Fallback: If content contains '<answer>', use legacy parsing with XML tags.
     * 4. Otherwise, return empty thinking and full content as action.
     */
    private fun parseResponse(content: String): Pair<String, String> {
        // Rule 1: Check for finish(message=
        if ("finish(message=" in content) {
            val parts = content.split("finish(message=", limit = 2)
            val thinking = parts[0].trim()
            val action = "finish(message=" + parts[1]
            return Pair(thinking, action)
        }
        
        // Rule 2: Check for do(action=
        if ("do(action=" in content) {
            val parts = content.split("do(action=", limit = 2)
            val thinking = parts[0].trim()
            val action = "do(action=" + parts[1]
            return Pair(thinking, action)
        }
        
        // Rule 3: Fallback to legacy XML tag parsing
        if ("<answer>" in content) {
            val parts = content.split("<answer>", limit = 2)
            val thinking = parts[0].replace("<think>", "").replace("</think>", "").trim()
            val action = parts[1].replace("</answer>", "").trim()
            return Pair(thinking, action)
        }
        
        // Rule 4: No markers found, return content as action
        return Pair("", content)
    }
    
    /**
     * Parse error exception and return formatted error message.
     */
    private fun parseError(error: Exception): String {
        val errorType = error.javaClass.simpleName
        val errorStr = error.message ?: error.toString()
        
        // For HTTP errors (500, 502, 503, etc.)
        if ("500" in errorStr || "502" in errorStr || "503" in errorStr || "504" in errorStr) {
            return """
                服务器错误: 模型服务暂时不可用
                详细信息: $errorStr
                
                可能原因:
                1. ModelScope 服务暂时过载或维护中
                2. API Key 配额已用完
                3. 请求格式不被服务器接受
                
                建议:
                1. 稍后重试
                2. 检查 API Key 是否有效
                3. 确认 Model 名称是否正确: ZhipuAI/AutoGLM-Phone-9B
                """.trimIndent()
        }
        
        // For connection errors, provide more helpful message
        if ("Connection" in errorType || "connect" in errorStr.lowercase()) {
            return if ("127.0.0.1" in errorStr || "localhost" in errorStr.lowercase()) {
                """
                连接错误: 无法连接到本地服务
                详细信息: $errorStr
                
                请检查:
                1. Base URL 是否正确（应使用 ModelScope 的地址）
                2. 如果确实需要本地服务，请确保服务正在运行
                """.trimIndent()
            } else {
                """
                连接错误: 无法连接到模型服务
                详细信息: $errorStr
                
                请检查:
                1. Base URL 是否正确
                2. 网络连接是否正常
                3. 模型服务是否正在运行
                """.trimIndent()
            }
        }
        
        // For authentication errors
        if ("401" in errorStr || "unauthorized" in errorStr.lowercase() || "authentication" in errorStr.lowercase()) {
            return """
                认证错误: API Key 无效或已过期
                详细信息: $errorStr
                
                请检查:
                1. API Key 是否正确
                2. API Key 是否已过期
                3. 请参考使用说明重新获取 API Key
                """.trimIndent()
        }
        
        // Default error format
        return "$errorType: $errorStr"
    }
}

data class ModelChunk(
    val thinking: String? = null,
    val action: String? = null
)

