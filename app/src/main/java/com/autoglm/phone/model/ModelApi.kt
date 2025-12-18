package com.autoglm.phone.model

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface ModelApi {
    @POST("/v1/chat/completions")
    suspend fun chatCompletions(
        @Header("Authorization") auth: String,
        @Body request: ChatCompletionRequest
    ): ChatCompletionResponse
}

