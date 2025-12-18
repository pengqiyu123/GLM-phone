package com.autoglm.phone.model

import com.google.gson.Gson

object MessageBuilder {
    private val gson = Gson()

    /**
     * Create system message with text-only content.
     * Uses string format for content (not array) to match OpenAI API.
     */
    fun createSystemMessage(text: String): ChatMessage {
        return ChatMessage(
            role = "system",
            content = text  // String, not List
        )
    }

    /**
     * Create user message with optional image.
     * - If image is present: uses array format with image_url and text
     * - If no image: uses simple string format
     */
    fun createUserMessage(text: String, imageBase64: String? = null): ChatMessage {
        return if (!imageBase64.isNullOrBlank()) {
            // Multimodal: use array format
            val contents = listOf(
                MessageContent(
                    type = "image_url",
                    image_url = ImageUrl("data:image/png;base64,$imageBase64")
                ),
                MessageContent(type = "text", text = text)
            )
            ChatMessage(role = "user", content = contents)
        } else {
            // Text-only: use string format
            ChatMessage(role = "user", content = text)
        }
    }
    
    /**
     * Create assistant message with text-only content.
     * Uses string format for content (not array) to match OpenAI API.
     */
    fun createAssistantMessage(content: String): ChatMessage {
        return ChatMessage(
            role = "assistant",
            content = content  // String, not List
        )
    }
    
    /**
     * Remove image content from a message to save context space.
     * Matches Python implementation behavior.
     * 
     * If message has array content with images, extracts text and returns string content.
     * If message already has string content, returns as-is.
     */
    fun removeImagesFromMessage(message: ChatMessage): ChatMessage {
        return when (val content = message.content) {
            is List<*> -> {
                // Extract text from array content
                @Suppress("UNCHECKED_CAST")
                val contentList = content as List<MessageContent>
                val textContent = contentList
                    .filter { it.type == "text" }
                    .mapNotNull { it.text }
                    .joinToString("\n")
                message.copy(content = textContent)
            }
            else -> message  // Already string content, return as-is
        }
    }

    fun buildScreenInfo(currentApp: String, extras: Map<String, Any?> = emptyMap()): String {
        val payload = mutableMapOf<String, Any?>("current_app" to currentApp)
        payload.putAll(extras)
        return gson.toJson(payload)
    }
}

