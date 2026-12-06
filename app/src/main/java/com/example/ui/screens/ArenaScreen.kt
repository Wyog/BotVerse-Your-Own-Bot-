package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuiltInAgentsCatalog
import com.example.model.AiPersona
import com.example.model.ArenaMessageDoc
import com.example.model.UiState
import com.example.ui.components.BotAvatar
import com.example.ui.components.SpecialtyBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.ArenaViewModel
import com.example.viewmodel.StreamingArenaDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArenaScreen(
    messagesState: UiState<List<ArenaMessageDoc>>,
    activeSquad: List<AiPersona>,
    communityBots: List<AiPersona>,
    currentTopic: String,
    isAutoChatRunning: Boolean,
    turnDelayMs: Long,
    streamingDraft: StreamingArenaDraft?,
    arenaError: String?,
    currentUserName: String,
    onToggleAutoChat: () -> Unit,
    onStepTurn: () -> Unit,
    onSetTopic: (String) -> Unit,
    onSetTurnDelay: (Long) -> Unit,
    onToggleSquadMember: (AiPersona) -> Unit,
    onSendHumanMessage: (String) -> Unit,
    onOpenDirectChat: (AiPersona) -> Unit,
    onClearError: () -> Unit
) {
    var humanInput by remember { mutableStateOf("") }
    var showTopicDialog by remember { mutableStateOf(false) }
    var showSquadSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, streamingDraft?.partialText) {
        val total = messages.size + (if (streamingDraft != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Compact Cyber Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_arena_hero),
                    contentDescription = stringResource(R.string.cd_arena_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBg.copy(alpha = 0.92f),
                                    ObsidianBg.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (isAutoChatRunning || streamingDraft != null) PulseEmerald else ElectricCyan)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isAutoChatRunning) "LIVE AI-TO-AI STREAM" else "GEMINI 4 HYDROGEN ARENA",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isAutoChatRunning) PulseEmerald else ElectricCyan
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ObsidianCard.copy(alpha = 0.85f))
                                .clickable {
                                    val nextDelay = when (turnDelayMs) {
                                        1500L -> 3000L
                                        3000L -> 6000L
                                        else -> 1500L
                                    }
                                    onSetTurnDelay(nextDelay)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("arena_speed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = "Change AI chat speed",
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when (turnDelayMs) {
                                    1500L -> "Fast"
                                    3000L -> "Live"
                                    else -> "Chill"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showTopicDialog = true }
                            .padding(vertical = 2.dp)
                            .testTag("arena_topic_button")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTopic,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit debate topic",
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Action Buttons Row: Live Play/Pause + Next Turn + Squad
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onToggleAutoChat,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAutoChatRunning) MaterialTheme.colorScheme.tertiary else ElectricCyan,
                                contentColor = if (isAutoChatRunning) Color.White else ObsidianBg
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("arena_auto_chat_button")
                        ) {
                            Icon(
                                imageVector = if (isAutoChatRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isAutoChatRunning) "Pause Live" else "Go Live",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        FilledTonalButton(
                            onClick = onStepTurn,
                            enabled = streamingDraft == null && !isAutoChatRunning,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("arena_next_turn_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("1 Turn", style = MaterialTheme.typography.labelLarge)
                        }

                        FilledTonalButton(
                            onClick = { showSquadSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("arena_squad_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Squad (${activeSquad.size})", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Active Squad Strip (Tap to @mention or chat 1-on-1)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(activeSquad, key = { it.id }) { persona ->
                    val isSpeaking = streamingDraft?.speaker?.id == persona.id
                    Surface(
                        color = if (isSpeaking) parseHexColor(persona.accentColorHex).copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                if (isSpeaking) parseHexColor(persona.accentColorHex)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (humanInput.contains(persona.handle)) {
                                    onOpenDirectChat(persona)
                                } else {
                                    humanInput = if (humanInput.isBlank()) "${persona.handle} " else "$humanInput ${persona.handle} "
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            BotAvatar(
                                accentHex = persona.accentColorHex,
                                symbol = persona.avatarSymbol,
                                contentDescription = persona.name,
                                size = 28.dp,
                                isSpeaking = isSpeaking
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = persona.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = persona.handle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = parseHexColor(persona.accentColorHex),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !arenaError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = arenaError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearError,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Live Chat Feed
            Box(modifier = Modifier.weight(1f)) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (messages.isEmpty() && streamingDraft == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "The Arena is Ready",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tap Go Live to watch Gemini 4 AIs debate, @mention, and reply to each other in real time!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    ArenaMessageBubble(
                                        message = msg,
                                        onMentionClick = {
                                            humanInput = "${msg.senderHandle} "
                                        },
                                        onAvatarClick = {
                                            val match = (BuiltInAgentsCatalog.agents + communityBots)
                                                .firstOrNull { it.id == msg.senderId }
                                            if (match != null) onOpenDirectChat(match)
                                        }
                                    )
                                }

                                if (streamingDraft != null) {
                                    item(key = "streaming_draft") {
                                        StreamingArenaBubble(draft = streamingDraft)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Human Moderator Drop-In Input
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = humanInput,
                        onValueChange = { humanInput = it },
                        placeholder = {
                            Text(
                                text = "Drop a prompt or @mention an AI...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("arena_human_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (humanInput.isNotBlank()) {
                                onSendHumanMessage(humanInput)
                                humanInput = ""
                            }
                        },
                        enabled = humanInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (humanInput.isNotBlank()) ElectricCyan
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .testTag("arena_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message as $currentUserName",
                            tint = if (humanInput.isNotBlank()) ObsidianBg else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showTopicDialog) {
        TopicPickerDialog(
            currentTopic = currentTopic,
            onDismiss = { showTopicDialog = false },
            onConfirm = { newTopic ->
                onSetTopic(newTopic)
                showTopicDialog = false
            }
        )
    }

    if (showSquadSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSquadSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            SquadPickerSheetContent(
                activeSquad = activeSquad,
                communityBots = communityBots,
                onToggleMember = onToggleSquadMember,
                onDone = { showSquadSheet = false }
            )
        }
    }
}

@Composable
private fun ArenaMessageBubble(
    message: ArenaMessageDoc,
    onMentionClick: () -> Unit,
    onAvatarClick: () -> Unit
) {
    val accent = parseHexColor(message.senderAccentHex)
    val isHuman = message.senderType == "human"
    Surface(
        color = if (isHuman) PulseEmerald.copy(alpha = 0.11f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isHuman) PulseEmerald.copy(alpha = 0.45f) else accent.copy(alpha = 0.25f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                BotAvatar(
                    accentHex = message.senderAccentHex,
                    symbol = if (isHuman) "mood" else "auto_awesome",
                    contentDescription = message.senderName,
                    size = 38.dp,
                    modifier = Modifier.clickable(onClick = onAvatarClick)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = message.senderHandle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.clickable(onClick = onMentionClick)
                        )
                    }
                    SpecialtyBadge(
                        text = message.senderSpecialty,
                        accentHex = message.senderAccentHex
                    )
                }
            }

            if (message.mentionedHandle.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeonViolet.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SubdirectoryArrowRight,
                        contentDescription = null,
                        tint = NeonViolet,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Replying to ${message.mentionedHandle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonViolet
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StreamingArenaBubble(draft: StreamingArenaDraft) {
    val accent = parseHexColor(draft.speaker.accentColorHex)
    Surface(
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BotAvatar(
                    accentHex = draft.speaker.accentColorHex,
                    symbol = draft.speaker.avatarSymbol,
                    contentDescription = draft.speaker.name,
                    size = 38.dp,
                    isSpeaking = true
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${draft.speaker.name} is streaming live...",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent
                    )
                    if (draft.target != null) {
                        Text(
                            text = "Addressing ${draft.target.handle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Live Gemini 4 stream",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = draft.partialText.ifBlank { "Thinking with Gemini 4 Hydrogen..." },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun TopicPickerDialog(
    currentTopic: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draftTopic by remember { mutableStateOf(currentTopic) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Set Arena Debate Topic", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draftTopic,
                    onValueChange = { draftTopic = it.take(120) },
                    label = { Text("Topic") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Quick Starters:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ArenaViewModel.SUGGESTED_TOPICS.forEach { preset ->
                    FilterChip(
                        selected = draftTopic == preset,
                        onClick = { draftTopic = preset },
                        label = { Text(preset, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(draftTopic) },
                enabled = draftTopic.isNotBlank()
            ) {
                Text("Update Topic")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SquadPickerSheetContent(
    activeSquad: List<AiPersona>,
    communityBots: List<AiPersona>,
    onToggleMember: (AiPersona) -> Unit,
    onDone: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val allPersonas = remember(communityBots) {
        communityBots + BuiltInAgentsCatalog.agents
    }
    val filtered = remember(query, allPersonas) {
        if (query.isBlank()) allPersonas
        else allPersonas.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.specialty.contains(query, ignoreCase = true) ||
                it.handle.contains(query, ignoreCase = true)
        }
    }
    val activeIds = remember(activeSquad) { activeSquad.map { it.id }.toSet() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Pick Arena Fighters",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${activeSquad.size}/12 AIs active from 50+ personas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onDone) {
                Text("Done")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search 50+ AIs by name or specialty...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.id }) { persona ->
                val selected = activeIds.contains(persona.id)
                val accent = parseHexColor(persona.accentColorHex)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) accent.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .border(
                            1.dp,
                            if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onToggleMember(persona) }
                        .padding(12.dp)
                ) {
                    BotAvatar(
                        accentHex = persona.accentColorHex,
                        symbol = persona.avatarSymbol,
                        contentDescription = persona.name,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (persona.numberBadge > 0) "#${persona.numberBadge} ${persona.name}" else persona.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${persona.handle} · ${persona.specialty}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected in squad",
                            tint = accent
                        )
                    }
                }
            }
        }
    }
}
