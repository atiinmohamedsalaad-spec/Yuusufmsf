package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val hasImage: Boolean = false,
    val imagePreviewData: String? = null,
    val modelUsed: String? = null,
    val language: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null
)
