package com.example.localization

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppLanguage(val code: String, val label: String, val shortBadge: String) {
    ENGLISH("en", "English", "EN"),
    SOMALI("so", "Soomaali", "SO");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

data class LocalizedStrings(
    val appTitle: String,
    val tagline: String,
    val welcomeTitle: String,
    val welcomeSubtitle: String,
    val signInWithGoogle: String,
    val signingIn: String,
    val featureVisionTitle: String,
    val featureVisionDesc: String,
    val featureBilingualTitle: String,
    val featureBilingualDesc: String,
    val featureHistoryTitle: String,
    val featureHistoryDesc: String,
    val newChat: String,
    val conversationHistory: String,
    val noHistoryYet: String,
    val noHistorySubtitle: String,
    val inputPlaceholder: String,
    val thinkingIndicator: String,
    val sendMessageDesc: String,
    val attachPhotoDesc: String,
    val removePhotoDesc: String,
    val photoAttachedLabel: String,
    val copiedToast: String,
    val copyText: String,
    val deleteChat: String,
    val profileSettings: String,
    val displayNameLabel: String,
    val languageLabel: String,
    val modelLabel: String,
    val saveChanges: String,
    val signOut: String,
    val apiKeyMissingTitle: String,
    val apiKeyMissingBody: String,
    val apiKeyReadyLabel: String,
    val quickPrompts: List<Pair<String, String>>,
    val todayLabel: String,
    val deleteConfirmTitle: String,
    val deleteConfirmBody: String,
    val cancel: String,
    val delete: String,
    val imagePromptFallback: String,
    val retry: String
)

object AppCopy {
    private val english = LocalizedStrings(
        appTitle = "YUUSUF AI",
        tagline = "Bilingual Intelligence • Vision & Reasoning",
        welcomeTitle = "How can I assist you today?",
        welcomeSubtitle = "Ask anything in English or Somali, or upload a photo for instant AI vision analysis.",
        signInWithGoogle = "Continue with Google",
        signingIn = "Signing in...",
        featureVisionTitle = "Vision Photo Analysis",
        featureVisionDesc = "Upload photos for detailed explanations, OCR, and visual insights.",
        featureBilingualTitle = "Somali & English Fluent",
        featureBilingualDesc = "Switch seamlessly between Soomaali and English anytime.",
        featureHistoryTitle = "Synced Cloud History",
        featureHistoryDesc = "Your conversations and profile stay saved securely to your account.",
        newChat = "New Chat",
        conversationHistory = "Conversations",
        noHistoryYet = "No conversations yet",
        noHistorySubtitle = "Start a new chat or tap a prompt below to begin.",
        inputPlaceholder = "Message Yuusuf AI...",
        thinkingIndicator = "Yuusuf AI is thinking",
        sendMessageDesc = "Send message",
        attachPhotoDesc = "Attach photo",
        removePhotoDesc = "Remove attached photo",
        photoAttachedLabel = "Photo ready for vision analysis",
        copiedToast = "Copied to clipboard",
        copyText = "Copy",
        deleteChat = "Delete chat",
        profileSettings = "User Profile & Settings",
        displayNameLabel = "Display Name",
        languageLabel = "Assistant Language",
        modelLabel = "OpenAI Vision Model",
        saveChanges = "Save Profile",
        signOut = "Sign Out",
        apiKeyMissingTitle = "OpenAI API Key Required",
        apiKeyMissingBody = "Add OPENAI_API_KEY in the AI Studio Secrets panel and rebuild to enable live OpenAI responses and vision analysis.",
        apiKeyReadyLabel = "OpenAI API Connected",
        quickPrompts = listOf(
            "Analyze a Photo" to "Explain how to get the best photo analysis from Yuusuf AI.",
            "Somali Translation" to "Translate this greeting into natural Somali and explain its cultural meaning: 'Wishing you peace and success.'",
            "Code & Architecture" to "Design a clean REST API error-handling strategy for mobile apps.",
            "Daily Briefing" to "Give me 5 high-impact productivity habits for focused deep work."
        ),
        todayLabel = "Recent",
        deleteConfirmTitle = "Delete Conversation?",
        deleteConfirmBody = "This will permanently remove this chat thread and its messages from your history.",
        cancel = "Cancel",
        delete = "Delete",
        imagePromptFallback = "Please analyze this image in detail.",
        retry = "Dismiss"
    )

    private val somali = LocalizedStrings(
        appTitle = "YUUSUF AI",
        tagline = "Maskax Labo-Luqadood ah • Sawir & Falanqayn",
        welcomeTitle = "Sideen kuu caawin karaa maanta?",
        welcomeSubtitle = "Wax kasta ku weydii Soomaali ama Ingiriisi, ama soo geli sawir si Yuusuf AI u falanqeeyo.",
        signInWithGoogle = "Ku sii wad Google",
        signingIn = "Waa la galayaa...",
        featureVisionTitle = "Falanqaynta Sawirrada",
        featureVisionDesc = "Soo geli sawirro si aad u hesho sharaxaad qoto dheer iyo akhrin.",
        featureBilingualTitle = "Soomaali & Ingiriisi",
        featureBilingualDesc = "Si fudud ugu beddel luqadda Soomaali iyo Ingiriisi mar kasta.",
        featureHistoryTitle = "Kaydka Wada-Sheekaysiga",
        featureHistoryDesc = "Taariikhda sheekadaada iyo profile-kaaga si ammaan ah ayay u kaydsan yihiin.",
        newChat = "Sheeko Cusub",
        conversationHistory = "Taariikhda Sheekooyinka",
        noHistoryYet = "Weli sheeko ma jirto",
        noHistorySubtitle = "Bilow sheeko cusub ama taabo mid ka mid ah tusaalooyinka hoose.",
        inputPlaceholder = "Fariin u qor Yuusuf AI...",
        thinkingIndicator = "Yuusuf AI wuu fikirayaa",
        sendMessageDesc = "Dir fariinta",
        attachPhotoDesc = "Ku dar sawir",
        removePhotoDesc = "Ka saar sawirka",
        photoAttachedLabel = "Sawirku wuxuu diyaar u yahay falanqayn",
        copiedToast = "Waa la koobiyeeyay",
        copyText = "Koobi",
        deleteChat = "Tirtir sheekada",
        profileSettings = "Profile-ka & Dejinta",
        displayNameLabel = "Magacaaga",
        languageLabel = "Luqadda Kaaliyaha",
        modelLabel = "Moodeelka OpenAI Vision",
        saveChanges = "Kaydi Isbeddelka",
        signOut = "Ka Bax Akoonka",
        apiKeyMissingTitle = "OpenAI API Key ayaa loo baahan yahay",
        apiKeyMissingBody = "Ku dar OPENAI_API_KEY qaybta Secrets ee AI Studio si jawaabaha tooska ah ee OpenAI iyo sawir-falanqayntu u shaqeeyaan.",
        apiKeyReadyLabel = "OpenAI API wuu xiran yahay",
        quickPrompts = listOf(
            "Falanqee Sawir" to "Ii sharax sida ugu fiican ee aan Yuusuf AI sawir ula wadaago si uu u falanqeeyo.",
            "Taariikhda Soomaalida" to "Ii soo koob muhiimadda suugaanta iyo gabayada dhaqanka Soomaaliyeed.",
            "Qoritaan Xirfad leh" to "Ii qor email rasmi ah oo Soomaali ah oo aan shaqo ku codsanayo.",
            "Caafimaad & Jimicsi" to "Ii samee qorshe toddobaadle ah oo jimicsi iyo cunto caafimaad leh."
        ),
        todayLabel = "Dhawaan",
        deleteConfirmTitle = "Ma tirtirtaa sheekadan?",
        deleteConfirmBody = "Tani waxay si joogto ah uga saari doontaa sheekadan iyo fariimaheeda kaydkaaga.",
        cancel = "Jooji",
        delete = "Tirtir",
        imagePromptFallback = "Fadlan si faahfaahsan u falanqee sawirkan.",
        retry = "Xir"
    )

    fun forLanguage(language: AppLanguage): LocalizedStrings =
        when (language) {
            AppLanguage.ENGLISH -> english
            AppLanguage.SOMALI -> somali
        }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "yuusuf_ai_prefs")

class LanguagePreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("preferred_language")

    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }
}
