package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiAgentService
import com.example.data.BotVerseRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.model.AiPersona
import com.example.model.CustomBotDoc
import com.example.model.UiState
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BotStudioScreen
import com.example.ui.screens.DirectChatScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.theme.BotVerseTheme
import com.example.ui.theme.ElectricCyan
import com.example.viewmodel.ArenaViewModel
import com.example.viewmodel.DirectChatViewModel
import com.example.viewmodel.ExploreAndStudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(val label: String) {
    Arena("Arena"),
    Directory("50 AIs"),
    Explore("Explore")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            BotVerseTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BotVerseAppRoot()
                }
            }
        }
    }
}

@Composable
private fun BotVerseAppRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            BotVerseAuthenticatedShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Creator"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BotVerseAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val geminiService = remember { GeminiAgentService() }

    val arenaViewModel: ArenaViewModel = viewModel(
        key = "arena_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ArenaViewModel(BotVerseRepository(db), geminiService, currentUserId)
            }
        }
    )

    val exploreViewModel: ExploreAndStudioViewModel = viewModel(
        key = "explore_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ExploreAndStudioViewModel(
                    repository = BotVerseRepository(db),
                    geminiService = geminiService,
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val directChatViewModel: DirectChatViewModel = viewModel(
        key = "direct_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                DirectChatViewModel(BotVerseRepository(db), geminiService, currentUserId)
            }
        }
    )

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Arena) }
    var showStudio by remember { mutableStateOf(false) }
    var editingBot by remember { mutableStateOf<CustomBotDoc?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val activeDirectBot by directChatViewModel.activeBot.collectAsStateWithLifecycle()
    val directMessagesState by directChatViewModel.messagesState.collectAsStateWithLifecycle()
    val directStreamingReply by directChatViewModel.streamingReply.collectAsStateWithLifecycle()
    val directIsSending by directChatViewModel.isSending.collectAsStateWithLifecycle()
    val directError by directChatViewModel.chatError.collectAsStateWithLifecycle()

    val arenaMessagesState by arenaViewModel.messagesState.collectAsStateWithLifecycle()
    val activeSquad by arenaViewModel.activeSquad.collectAsStateWithLifecycle()
    val currentTopic by arenaViewModel.currentTopic.collectAsStateWithLifecycle()
    val isAutoChatRunning by arenaViewModel.isAutoChatRunning.collectAsStateWithLifecycle()
    val turnDelayMs by arenaViewModel.turnDelayMs.collectAsStateWithLifecycle()
    val streamingDraft by arenaViewModel.streamingDraft.collectAsStateWithLifecycle()
    val arenaError by arenaViewModel.arenaError.collectAsStateWithLifecycle()

    val publicBotsState by exploreViewModel.publicBotsState.collectAsStateWithLifecycle()
    val myBotsState by exploreViewModel.myBotsState.collectAsStateWithLifecycle()
    val likedBotIds by exploreViewModel.likedBotIds.collectAsStateWithLifecycle()
    val isSavingBot by exploreViewModel.isSavingBot.collectAsStateWithLifecycle()
    val isSparking by exploreViewModel.isSparking.collectAsStateWithLifecycle()
    val studioMessage by exploreViewModel.studioMessage.collectAsStateWithLifecycle()

    val communityPersonas = remember(publicBotsState, myBotsState) {
        val pub = (publicBotsState as? UiState.Success)?.data.orEmpty()
        val mine = (myBotsState as? UiState.Success)?.data.orEmpty()
        (mine + pub).distinctBy { it.id }.map { it.toAiPersona() }
    }

    val openDirectChat: (AiPersona) -> Unit = { persona ->
        directChatViewModel.selectBot(persona)
    }

    val addBotToArena: (AiPersona) -> Unit = { persona ->
        arenaViewModel.addOrFocusInSquad(persona)
        scope.launch {
            snackbarHostState.showSnackbar("${persona.name} added to Live Arena squad!")
        }
    }

    // Secondary Full-Screen Destinations with BackHandler
    val activeBotSnapshot = activeDirectBot
    if (activeBotSnapshot != null) {
        DirectChatScreen(
            bot = activeBotSnapshot,
            messagesState = directMessagesState,
            streamingReply = directStreamingReply,
            isSending = directIsSending,
            chatError = directError,
            onBack = { directChatViewModel.clearSelectedBot() },
            onSendMessage = { directChatViewModel.sendMessage(it) },
            onAddToArena = addBotToArena,
            onClearHistory = { directChatViewModel.clearChatHistory() },
            onDismissError = { directChatViewModel.clearError() }
        )
        return
    }

    if (showStudio) {
        BotStudioScreen(
            editingBot = editingBot,
            isSaving = isSavingBot,
            isSparking = isSparking,
            studioMessage = studioMessage,
            onBack = {
                showStudio = false
                editingBot = null
                exploreViewModel.clearStudioMessage()
            },
            onSparkIdea = { idea, onDone ->
                exploreViewModel.sparkWithGemini(idea, onDone)
            },
            onSaveBot = { botId, name, handle, tagline, specialty, prompt, category, accentHex, symbol, visibility ->
                exploreViewModel.saveCustomBot(
                    editingBotId = botId,
                    name = name,
                    handle = handle,
                    tagline = tagline,
                    specialty = specialty,
                    systemPrompt = prompt,
                    category = category,
                    accentColorHex = accentHex,
                    avatarSymbol = symbol,
                    visibility = visibility,
                    onSaved = {
                        showStudio = false
                        editingBot = null
                        selectedTab = MainTab.Explore
                        scope.launch {
                            snackbarHostState.showSnackbar("$name saved to BotVerse!")
                        }
                    }
                )
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_botverse_logo),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Gemini 4 Hydrogen · 50+ AIs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out $userDisplayName"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        MainTab.Arena -> ArenaScreen(
                            messagesState = arenaMessagesState,
                            activeSquad = activeSquad,
                            communityBots = communityPersonas,
                            currentTopic = currentTopic,
                            isAutoChatRunning = isAutoChatRunning,
                            turnDelayMs = turnDelayMs,
                            streamingDraft = streamingDraft,
                            arenaError = arenaError,
                            currentUserName = userDisplayName,
                            onToggleAutoChat = { arenaViewModel.toggleAutoChat() },
                            onStepTurn = { arenaViewModel.triggerSingleTurn() },
                            onSetTopic = { arenaViewModel.setTopic(it) },
                            onSetTurnDelay = { arenaViewModel.setTurnDelay(it) },
                            onToggleSquadMember = { arenaViewModel.toggleSquadMember(it) },
                            onSendHumanMessage = {
                                arenaViewModel.sendHumanModeratorMessage(it, userDisplayName)
                            },
                            onOpenDirectChat = openDirectChat,
                            onClearError = { arenaViewModel.clearError() }
                        )

                        MainTab.Directory -> DirectoryScreen(
                            activeSquadIds = activeSquad.map { it.id }.toSet(),
                            onChatWithBot = openDirectChat,
                            onAddBotToArena = addBotToArena
                        )

                        MainTab.Explore -> ExploreScreen(
                            publicBotsState = publicBotsState,
                            myBotsState = myBotsState,
                            likedBotIds = likedBotIds,
                            currentUserId = currentUserId,
                            onToggleLike = { exploreViewModel.toggleLike(it) },
                            onCreateNewBot = {
                                editingBot = null
                                showStudio = true
                            },
                            onEditBot = { bot ->
                                editingBot = bot
                                showStudio = true
                            },
                            onDeleteBot = { exploreViewModel.deleteBot(it) },
                            onChatWithBot = openDirectChat,
                            onAddBotToArena = addBotToArena
                        )
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out of BotVerse?") },
            text = { Text("Signed in as $userDisplayName. Your custom AIs and chats stay synced.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        arenaViewModel.stopAutoChat()
                        signOutUser(credentialManager, scope)
                    }
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.Arena -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
    MainTab.Directory -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
    MainTab.Explore -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
}
