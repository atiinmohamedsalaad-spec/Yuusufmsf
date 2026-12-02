package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.ChatMessage
import com.example.localization.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MissingOpenAiKeyException : IllegalStateException(
    "OPENAI_API_KEY is not configured in Secrets."
)

class OpenAiRepository(
    private val service: OpenAiService = OpenAiService.create()
) {
    private val errorAdapter = OpenAiService.createMoshi().adapter(OpenAiErrorEnvelope::class.java)

    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.OPENAI_API_KEY.trim()
        return key.isNotEmpty() && key != "YOUR_OPENAI_API_KEY"
    }

    suspend fun generateReply(
        history: List<ChatMessage>,
        userPrompt: String,
        imageDataUrl: String?,
        language: AppLanguage,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = BuildConfig.OPENAI_API_KEY.trim()
            if (apiKey.isEmpty() || apiKey == "YOUR_OPENAI_API_KEY") {
                return@withContext Result.failure(MissingOpenAiKeyException())
            }

            val languageInstruction = when (language) {
                AppLanguage.SOMALI ->
                    "You are Yuusuf AI, a helpful, intelligent, and respectful bilingual AI assistant. " +
                        "The user currently prefers Somali (Af-Soomaali). Respond clearly in natural, fluent Somali unless the user explicitly asks for another language. " +
                        "When analyzing images, describe details accurately and helpfully in Somali."
                AppLanguage.ENGLISH ->
                    "You are Yuusuf AI, a helpful, intelligent, and respectful bilingual AI assistant fluent in both English and Somali. " +
                        "Respond clearly in English unless the user writes to you in Somali, in which case reply naturally in Somali. " +
                        "When analyzing images, provide accurate, well-structured observations."
            }

            val messages = mutableListOf<OpenAiRequestMessage>()
            messages.add(
                OpenAiRequestMessage(
                    role = "system",
                    content = OpenAiContent.Text(languageInstruction)
                )
            )

            // Include recent conversation turns for context
            history.takeLast(14).forEach { msg ->
                val textBody = if (msg.hasImage && msg.content.isBlank()) {
                    "[Uploaded an image]"
                } else {
                    msg.content
                }
                if (textBody.isNotBlank()) {
                    messages.add(
                        OpenAiRequestMessage(
                            role = if (msg.role == "assistant") "assistant" else "user",
                            content = OpenAiContent.Text(textBody)
                        )
                    )
                }
            }

            // Current user turn (text + optional vision image_url)
            val currentContent = if (!imageDataUrl.isNullOrBlank()) {
                val promptText = userPrompt.ifBlank {
                    if (language == AppLanguage.SOMALI) {
                        "Falanqee sawirkan si faahfaahsan."
                    } else {
                        "Please analyze this image in detail."
                    }
                }
                OpenAiContent.Parts(
                    listOf(
                        OpenAiContentPart(type = "text", text = promptText),
                        OpenAiContentPart(
                            type = "image_url",
                            imageUrl = OpenAiImageUrl(url = imageDataUrl, detail = "auto")
                        )
                    )
                )
            } else {
                OpenAiContent.Text(userPrompt)
            }

            messages.add(OpenAiRequestMessage(role = "user", content = currentContent))

            val safeModel = if (model in listOf("gpt-4o", "gpt-4o-mini")) model else "gpt-4o-mini"
            val response = service.createChatCompletion(
                authorization = "Bearer $apiKey",
                request = OpenAiChatRequest(
                    model = safeModel,
                    messages = messages
                )
            )

            if (response.isSuccessful) {
                val replyText = response.body()?.choices?.firstOrNull()?.message?.content?.trim()
                if (!replyText.isNullOrEmpty()) {
                    Result.success(replyText)
                } else {
                    Result.failure(IllegalStateException("OpenAI returned an empty response."))
                }
            } else {
                val rawErr = response.errorBody()?.string()
                val parsedMsg = runCatching {
                    rawErr?.let { errorAdapter.fromJson(it)?.error?.message }
                }.getOrNull()
                Result.failure(
                    IllegalStateException(
                        parsedMsg ?: "OpenAI API error (${response.code()}). Please try again."
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
