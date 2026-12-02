package com.example.ui.screens

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.QuickPromptCard
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.components.UserCircularAvatar
import com.example.ui.components.YuusufCircularAvatar
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SilverText
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.ChatComposerState
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.YuusufViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@Composable
fun MainChatScreen(
    viewModel: YuusufViewModel,
    currentUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val composerState by viewModel.composerState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()

    val strings = AppCopy.forLanguage(composerState.selectedLanguage)

    val displayName = userProfile?.displayName?.ifBlank { null }
        ?: currentUser.displayName?.ifBlank { null }
        ?: "Yuusuf User"
    val email = userProfile?.email?.ifBlank { null } ?: currentUser.email.orEmpty()
    val avatarUrl = userProfile?.avatarUrl ?: currentUser.photoUrl?.toString()

    var showProfileSheet by remember { mutableStateOf(false) }
    var conversationPendingDelete by remember { mutableStateOf<Conversation?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.onImageSelected(context, uri)
            }
        }
    )

    BackHandler(enabled = showProfileSheet || drawerState.isOpen) {
        when {
            showProfileSheet -> showProfileSheet = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
        }
    }

    val drawerBody: @Composable (isPermanent: Boolean) -> Unit = { isPermanent ->
        HistorySidebarContent(
            strings = strings,
            conversationsState = conversationsState,
            activeConversationId = activeConversationId,
            displayName = displayName,
            email = email,
            avatarUrl = avatarUrl,
            onNewChat = {
                viewModel.startNewChat()
                if (!isPermanent) scope.launch { drawerState.close() }
            },
            onSelectConversation = { id ->
                viewModel.selectConversation(id)
                if (!isPermanent) scope.launch { drawerState.close() }
            },
            onRequestDelete = { conv -> conversationPendingDelete = conv },
            onOpenProfile = {
                if (!isPermanent) scope.launch { drawerState.close() }
                showProfileSheet = true
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedLayout = maxWidth >= 840.dp

        if (isExpandedLayout) {
            Row(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
                Surface(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight(),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, DividerSubtle)
                ) {
                    drawerBody(true)
                }
                ChatWorkspacePane(
                    showMenuButton = false,
                    onOpenDrawer = {},
                    strings = strings,
                    composerState = composerState,
                    messagesState = messagesState,
                    activeConversationId = activeConversationId,
                    displayName = displayName,
                    avatarUrl = avatarUrl,
                    onNewChat = { viewModel.startNewChat() },
                    onToggleLanguage = { viewModel.toggleLanguage(it) },
                    onOpenProfile = { showProfileSheet = true },
                    onInputChanged = { viewModel.onInputChanged(it) },
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClearPhoto = { viewModel.clearPendingImage() },
                    onSendMessage = { viewModel.sendMessage() },
                    onQuickPrompt = { viewModel.sendQuickPrompt(it) },
                    onDismissError = { viewModel.dismissError() },
                    onCopyMessage = { text ->
                        clipboard.setText(AnnotatedString(text))
                        Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = ObsidianSurface,
                        drawerContentColor = IvoryText,
                        modifier = Modifier.width(300.dp)
                    ) {
                        drawerBody(false)
                    }
                }
            ) {
                ChatWorkspacePane(
                    showMenuButton = true,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    strings = strings,
                    composerState = composerState,
                    messagesState = messagesState,
                    activeConversationId = activeConversationId,
                    displayName = displayName,
                    avatarUrl = avatarUrl,
                    onNewChat = { viewModel.startNewChat() },
                    onToggleLanguage = { viewModel.toggleLanguage(it) },
                    onOpenProfile = { showProfileSheet = true },
                    onInputChanged = { viewModel.onInputChanged(it) },
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClearPhoto = { viewModel.clearPendingImage() },
                    onSendMessage = { viewModel.sendMessage() },
                    onQuickPrompt = { viewModel.sendQuickPrompt(it) },
                    onDismissError = { viewModel.dismissError() },
                    onCopyMessage = { text ->
                        clipboard.setText(AnnotatedString(text))
                        Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showProfileSheet) {
        UserProfileSheet(
            displayName = displayName,
            email = email,
            avatarUrl = avatarUrl,
            selectedLanguage = composerState.selectedLanguage,
            selectedModel = composerState.selectedModel,
            isApiKeyConfigured = composerState.isApiKeyConfigured,
            strings = strings,
            onDismiss = { showProfileSheet = false },
            onSave = { name, lang, model ->
                viewModel.updateProfileSettings(name, lang, model)
            },
            onSignOut = onSignOut
        )
    }

    conversationPendingDelete?.let { conv ->
        AlertDialog(
            onDismissRequest = { conversationPendingDelete = null },
            containerColor = ObsidianCard,
            titleContentColor = IvoryText,
            textContentColor = SilverText,
            title = { Text(strings.deleteConfirmTitle) },
            text = { Text(strings.deleteConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteConversation(conv.id)
                        conversationPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { conversationPendingDelete = null }) {
                    Text(strings.cancel, color = SilverText)
                }
            }
        )
    }
}

@Composable
private fun HistorySidebarContent(
    strings: com.example.localization.LocalizedStrings,
    conversationsState: UiState<List<Conversation>>,
    activeConversationId: String?,
    displayName: String,
    email: String,
    avatarUrl: String?,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onRequestDelete: (Conversation) -> Unit,
    onOpenProfile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp)
    ) {
        // Brand Header + New Chat Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            YuusufCircularAvatar(size = 38.dp, showGlowRing = true)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = IvoryText,
                        letterSpacing = 1.2.sp
                    )
                )
                Text(
                    text = strings.conversationHistory,
                    style = MaterialTheme.typography.bodySmall.copy(color = SilverText)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onNewChat,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CrimsonPrimary,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("drawer_new_chat_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.newChat, style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = DividerSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (conversationsState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(
                        color = CrimsonBright,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = conversationsState.message,
                        style = MaterialTheme.typography.bodySmall.copy(color = CrimsonGlow),
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    val list = conversationsState.data
                    if (list.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MutedSlate,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.noHistoryYet,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.sp,
                                    color = IvoryText
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.noHistorySubtitle,
                                style = MaterialTheme.typography.bodySmall.copy(color = SilverText),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(list, key = { it.id }) { conv ->
                                val isSelected = conv.id == activeConversationId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) CrimsonSurface else Color.Transparent,
                                    border = if (isSelected) BorderStroke(1.dp, CrimsonDeep) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectConversation(conv.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = if (isSelected) CrimsonGlow else SilverText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = conv.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = IvoryText,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (conv.lastMessagePreview.isNotBlank()) {
                                                Text(
                                                    text = conv.lastMessagePreview,
                                                    style = MaterialTheme.typography.bodySmall.copy(color = MutedSlate),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onRequestDelete(conv) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = strings.deleteChat,
                                                tint = MutedSlate,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = DividerSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        // User Profile Footer in Sidebar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenProfile)
                .testTag("drawer_profile_button")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserCircularAvatar(
                    displayName = displayName,
                    avatarUrl = avatarUrl,
                    size = 38.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.labelLarge.copy(color = IvoryText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (email.isNotBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall.copy(color = SilverText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = strings.profileSettings,
                    tint = SilverText
                )
            }
        }
    }
}

@Composable
private fun ChatWorkspacePane(
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    strings: com.example.localization.LocalizedStrings,
    composerState: ChatComposerState,
    messagesState: UiState<List<ChatMessage>>,
    activeConversationId: String?,
    displayName: String,
    avatarUrl: String?,
    onNewChat: () -> Unit,
    onToggleLanguage: (AppLanguage) -> Unit,
    onOpenProfile: () -> Unit,
    onInputChanged: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onSendMessage: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onDismissError: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, composerState.isTyping) {
        if (messages.isNotEmpty()) {
            val target = if (composerState.isTyping) messages.size else messages.size - 1
            listState.animateScrollToItem(target.coerceAtLeast(0))
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.96f),
                border = BorderStroke(0.5.dp, DividerSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showMenuButton) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("menu_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = strings.conversationHistory,
                                tint = IvoryText
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        YuusufCircularAvatar(size = 38.dp, showGlowRing = true)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = IvoryText,
                                    letterSpacing = 1.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = composerState.selectedModel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = CrimsonGlow
                                )
                            )
                        }
                    }

                    LanguageTogglePill(
                        selectedLanguage = composerState.selectedLanguage,
                        onSelectLanguage = onToggleLanguage
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = strings.newChat,
                            tint = IvoryText
                        )
                    }

                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_button")
                    ) {
                        UserCircularAvatar(
                            displayName = displayName,
                            avatarUrl = avatarUrl,
                            size = 32.dp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBlack,
                            Color(0xFF0A0507),
                            ObsidianBlack
                        )
                    )
                )
        ) {
            // Missing OpenAI Key Notice or API Error Banner
            AnimatedVisibility(visible = composerState.isMissingApiKeyError || !composerState.isApiKeyConfigured) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonSurface,
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp).padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.apiKeyMissingTitle,
                                style = MaterialTheme.typography.labelLarge.copy(color = IvoryText)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.apiKeyMissingBody,
                                style = MaterialTheme.typography.bodySmall.copy(color = SilverText)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = composerState.errorBanner != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonSurface,
                    border = BorderStroke(1.dp, CrimsonBright)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = composerState.errorBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(color = IvoryText),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.retry,
                                tint = IvoryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Main Conversation Stream or Welcome Hero
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (messagesState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(color = CrimsonBright)
                    }
                    is UiState.Error -> {
                        Text(
                            text = messagesState.message,
                            style = MaterialTheme.typography.bodyMedium.copy(color = CrimsonGlow),
                            modifier = Modifier.padding(24.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    is UiState.Success -> {
                        if (messages.isEmpty() && !composerState.isTyping) {
                            WelcomeEmptyState(
                                strings = strings,
                                onQuickPrompt = onQuickPrompt,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 600.dp)
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    ChatMessageBubble(
                                        message = msg,
                                        strings = strings,
                                        onCopyMessage = onCopyMessage
                                    )
                                }
                                if (composerState.isTyping) {
                                    item(key = "typing_indicator") {
                                        TypingIndicatorBubble(strings = strings)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Composer Bar
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, DividerSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        // Attached Photo Preview Chip
                        AnimatedVisibility(visible = composerState.encodedImage != null || composerState.isEncodingImage) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianCard,
                                border = BorderStroke(1.dp, CrimsonDeep),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val bytes = composerState.encodedImage?.previewBytes
                                    val thumb = remember(bytes) {
                                        bytes?.let {
                                            BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
                                        }
                                    }
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = strings.photoAttachedLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(CrimsonSurface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                color = CrimsonBright,
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.photoAttachedLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(color = IvoryText),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onClearPhoto,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = strings.removePhotoDesc,
                                            tint = SilverText
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = onPickPhoto,
                                enabled = !composerState.isTyping,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianCard)
                                    .border(1.dp, ObsidianBorder, CircleShape)
                                    .testTag("attach_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = strings.attachPhotoDesc,
                                    tint = CrimsonGlow
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedTextField(
                                value = composerState.inputText,
                                onValueChange = onInputChanged,
                                placeholder = {
                                    Text(
                                        text = strings.inputPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = MutedSlate)
                                    )
                                },
                                maxLines = 5,
                                shape = RoundedCornerShape(24.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { onSendMessage() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = ObsidianCard,
                                    unfocusedContainerColor = ObsidianCard,
                                    focusedBorderColor = CrimsonPrimary,
                                    unfocusedBorderColor = ObsidianBorder,
                                    focusedTextColor = IvoryText,
                                    unfocusedTextColor = IvoryText,
                                    cursorColor = CrimsonBright
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_input_field")
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            val canSend = (composerState.inputText.isNotBlank() || composerState.encodedImage != null) &&
                                !composerState.isTyping &&
                                !composerState.isEncodingImage

                            IconButton(
                                onClick = onSendMessage,
                                enabled = canSend,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canSend) CrimsonPrimary else ObsidianCard
                                    )
                                    .border(
                                        1.dp,
                                        if (canSend) CrimsonBright else ObsidianBorder,
                                        CircleShape
                                    )
                                    .testTag("send_message_button")
                            ) {
                                if (composerState.isTyping) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = CrimsonBright,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = strings.sendMessageDesc,
                                        tint = if (canSend) Color.White else MutedSlate,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeEmptyState(
    strings: com.example.localization.LocalizedStrings,
    onQuickPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                YuusufCircularAvatar(size = 86.dp, showGlowRing = true)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = IvoryText,
                        letterSpacing = 2.sp
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.welcomeTitle,
                    style = MaterialTheme.typography.titleMedium.copy(color = CrimsonGlow),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.welcomeSubtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = SilverText),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        items(strings.quickPrompts) { (title, prompt) ->
            QuickPromptCard(
                title = title,
                prompt = prompt,
                onClick = { onQuickPrompt(prompt) },
                modifier = Modifier.padding(vertical = 5.dp)
            )
        }
    }
}
