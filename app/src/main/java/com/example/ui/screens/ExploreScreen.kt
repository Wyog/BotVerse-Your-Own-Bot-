package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiPersona
import com.example.model.CustomBotDoc
import com.example.model.UiState
import com.example.ui.components.BotAvatar
import com.example.ui.components.SpecialtyBadge
import com.example.ui.theme.CyberCoral
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.parseHexColor

private enum class ExploreFilter(val label: String) {
    TopRanked("Top Ranked"),
    MostChatted("Most Chatted"),
    Newest("Newest"),
    MyAis("My AIs")
}

@Composable
fun ExploreScreen(
    publicBotsState: UiState<List<CustomBotDoc>>,
    myBotsState: UiState<List<CustomBotDoc>>,
    likedBotIds: Set<String>,
    currentUserId: String,
    onToggleLike: (String) -> Unit,
    onCreateNewBot: () -> Unit,
    onEditBot: (CustomBotDoc) -> Unit,
    onDeleteBot: (String) -> Unit,
    onChatWithBot: (AiPersona) -> Unit,
    onAddBotToArena: (AiPersona) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(ExploreFilter.TopRanked) }
    var botPendingDelete by remember { mutableStateOf<CustomBotDoc?>(null) }

    val activeState = if (selectedFilter == ExploreFilter.MyAis) myBotsState else publicBotsState

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "Explore & Leaderboard",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Discover custom AIs built by the community or craft your own.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploreFilter.entries.forEach { filter ->
                    item(key = filter.name) {
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("explore_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (activeState) {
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
                            text = activeState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is UiState.Success -> {
                    val sortedBots = remember(activeState.data, selectedFilter) {
                        when (selectedFilter) {
                            ExploreFilter.TopRanked -> activeState.data.sortedByDescending { it.likesCount }
                            ExploreFilter.MostChatted -> activeState.data.sortedByDescending { it.chatCount }
                            ExploreFilter.Newest -> activeState.data.sortedByDescending {
                                it.createdAt?.seconds ?: 0L
                            }
                            ExploreFilter.MyAis -> activeState.data.sortedByDescending {
                                it.createdAt?.seconds ?: 0L
                            }
                        }
                    }

                    if (sortedBots.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (selectedFilter == ExploreFilter.MyAis) {
                                        "You haven't created an AI yet"
                                    } else {
                                        "Be the first to publish a community AI!"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap Create AI to name, style, and launch your own Gemini 4 bot to the Explore feed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = onCreateNewBot,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricCyan,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Create Your First AI", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(sortedBots, key = { _, doc -> doc.id }) { index, bot ->
                                val persona = bot.toAiPersona()
                                val isOwned = bot.ownerId == currentUserId
                                val isLiked = likedBotIds.contains(bot.id)
                                val accent = parseHexColor(bot.accentColorHex)

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .border(
                                            1.dp,
                                            accent.copy(alpha = 0.30f),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .clickable { onChatWithBot(persona) }
                                        .testTag("explore_bot_card_${bot.id}")
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (selectedFilter == ExploreFilter.TopRanked && index < 3) {
                                                Text(
                                                    text = "#${index + 1}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = SolarAmber,
                                                    modifier = Modifier.padding(end = 8.dp)
                                                )
                                            }
                                            BotAvatar(
                                                accentHex = bot.accentColorHex,
                                                symbol = bot.avatarSymbol,
                                                contentDescription = bot.name,
                                                size = 46.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = bot.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = if (bot.visibility == "private") Icons.Rounded.Lock else Icons.Rounded.Public,
                                                        contentDescription = bot.visibility,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${bot.handle} · by ${bot.creatorName}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (isOwned) {
                                                IconButton(
                                                    onClick = { onEditBot(bot) },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("edit_bot_${bot.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = "Edit ${bot.name}",
                                                        tint = ElectricCyan
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { botPendingDelete = bot },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("delete_bot_${bot.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Delete ${bot.name}",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        SpecialtyBadge(
                                            text = "${bot.category} · ${bot.specialty}",
                                            accentHex = bot.accentColorHex
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = bot.tagline,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (bot.visibility == "public") {
                                                FilledTonalButton(
                                                    onClick = { onToggleLike(bot.id) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("like_bot_${bot.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                        contentDescription = if (isLiked) "Unlike" else "Like",
                                                        tint = if (isLiked) CyberCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("${bot.likesCount}")
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Forum,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "${bot.chatCount}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            Spacer(modifier = Modifier.weight(1f))

                                            FilledTonalButton(
                                                onClick = { onAddBotToArena(persona) },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Arena")
                                            }

                                            Button(
                                                onClick = { onChatWithBot(persona) },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = accent,
                                                    contentColor = ObsidianBg
                                                ),
                                                contentPadding = PaddingValues(horizontal = 14.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Chat", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onCreateNewBot,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Create AI", fontWeight = FontWeight.Bold) },
            containerColor = ElectricCyan,
            contentColor = ObsidianBg,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("create_ai_fab")
        )
    }

    botPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { botPendingDelete = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes ${target.name} (${target.handle}) from BotVerse permanently.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBot(target.id)
                        botPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { botPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
