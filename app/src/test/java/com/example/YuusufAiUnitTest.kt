package com.example

import com.example.data.remote.OpenAiChatRequest
import com.example.data.remote.OpenAiContent
import com.example.data.remote.OpenAiContentPart
import com.example.data.remote.OpenAiImageUrl
import com.example.data.remote.OpenAiRequestMessage
import com.example.data.remote.OpenAiService
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YuusufAiUnitTest {

    @Test
    fun `language mapping supports Somali and English`() {
        assertEquals(AppLanguage.SOMALI, AppLanguage.fromCode("so"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))

        val somaliCopy = AppCopy.forLanguage(AppLanguage.SOMALI)
        val englishCopy = AppCopy.forLanguage(AppLanguage.ENGLISH)
        assertTrue(somaliCopy.newChat.contains("Cusub"))
        assertEquals("New Chat", englishCopy.newChat)
    }

    @Test
    fun `OpenAiChatRequest serializes multimodal vision payload cleanly`() {
        val moshi = OpenAiService.createMoshi()
        val adapter = moshi.adapter(OpenAiChatRequest::class.java)
        val request = OpenAiChatRequest(
            model = "gpt-4o-mini",
            messages = listOf(
                OpenAiRequestMessage("system", OpenAiContent.Text("You are Yuusuf AI.")),
                OpenAiRequestMessage(
                    "user",
                    OpenAiContent.Parts(
                        listOf(
                            OpenAiContentPart(type = "text", text = "Describe this"),
                            OpenAiContentPart(
                                type = "image_url",
                                imageUrl = OpenAiImageUrl("data:image/jpeg;base64,ABC123")
                            )
                        )
                    )
                )
            )
        )
        val json = adapter.toJson(request)
        assertTrue(json.contains("\"model\":\"gpt-4o-mini\""))
        assertTrue(json.contains("\"content\":\"You are Yuusuf AI.\""))
        assertTrue(json.contains("\"type\":\"image_url\""))
        assertTrue(json.contains("data:image/jpeg;base64,ABC123"))
    }
}
