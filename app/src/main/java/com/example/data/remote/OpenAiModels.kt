package com.example.data.remote

import com.squareup.moshi.FromJson
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

sealed interface OpenAiContent {
    data class Text(val value: String) : OpenAiContent
    data class Parts(val parts: List<OpenAiContentPart>) : OpenAiContent
}

@JsonClass(generateAdapter = true)
data class OpenAiContentPart(
    val type: String,
    val text: String? = null,
    @Json(name = "image_url") val imageUrl: OpenAiImageUrl? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiImageUrl(
    val url: String,
    val detail: String = "auto"
)

@JsonClass(generateAdapter = true)
data class OpenAiRequestMessage(
    val role: String,
    val content: OpenAiContent
)

@JsonClass(generateAdapter = true)
data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiRequestMessage>,
    @Json(name = "max_tokens") val maxTokens: Int = 1200,
    val temperature: Double = 0.7
)

@JsonClass(generateAdapter = true)
data class OpenAiChatResponse(
    val id: String? = null,
    val model: String? = null,
    val choices: List<OpenAiChoice> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenAiChoice(
    val index: Int = 0,
    val message: OpenAiResponseMessage? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiResponseMessage(
    val role: String? = null,
    val content: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiErrorEnvelope(
    val error: OpenAiErrorDetail? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiErrorDetail(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null
)

class OpenAiContentAdapter(
    private val partAdapter: com.squareup.moshi.JsonAdapter<OpenAiContentPart>
) {
    @ToJson
    fun toJson(writer: JsonWriter, value: OpenAiContent?) {
        when (value) {
            is OpenAiContent.Text -> writer.value(value.value)
            is OpenAiContent.Parts -> {
                writer.beginArray()
                value.parts.forEach { partAdapter.toJson(writer, it) }
                writer.endArray()
            }
            null -> writer.nullValue()
        }
    }

    @FromJson
    fun fromJson(reader: JsonReader): OpenAiContent {
        return if (reader.peek() == JsonReader.Token.STRING) {
            OpenAiContent.Text(reader.nextString())
        } else {
            val list = mutableListOf<OpenAiContentPart>()
            reader.beginArray()
            while (reader.hasNext()) {
                partAdapter.fromJson(reader)?.let { list.add(it) }
            }
            reader.endArray()
            OpenAiContent.Parts(list)
        }
    }
}
