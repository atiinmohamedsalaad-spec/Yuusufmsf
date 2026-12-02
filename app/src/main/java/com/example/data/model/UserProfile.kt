package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val preferredLanguage: String = "en",
    val preferredModel: String = "gpt-4o-mini",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "userId" to userId,
            "displayName" to displayName.take(80).ifBlank { "Yuusuf User" },
            "email" to email.take(160).ifBlank { null },
            "avatarUrl" to avatarUrl?.take(1000)?.ifBlank { null },
            "preferredLanguage" to if (preferredLanguage in listOf("en", "so")) preferredLanguage else "en",
            "preferredModel" to if (preferredModel in listOf("gpt-4o-mini", "gpt-4o")) preferredModel else "gpt-4o-mini",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}
