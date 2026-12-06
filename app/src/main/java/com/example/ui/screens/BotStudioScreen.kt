package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.SparkedPersonaDraft
import com.example.model.BotCategory
import com.example.model.CustomBotDoc
import com.example.ui.components.BOT_AVATAR_SYMBOL_OPTIONS
import com.example.ui.components.BotAvatar
import com.example.ui.components.iconForAvatarSymbol
import com.example.ui.theme.BotAccentPalette
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.parseHexColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BotStudioScreen(
    editingBot: CustomBotDoc?,
    isSaving: Boolean,
    isSparking: Boolean,
    studioMessage: String?,
    onBack: () -> Unit,
    onSparkIdea: (String, (SparkedPersonaDraft) -> Unit) -> Unit,
    onSaveBot: (
        editingBotId: String?,
        name: String,
        handle: String,
        tagline: String,
        specialty: String,
        systemPrompt: String,
        category: BotCategory,
        accentColorHex: String,
        avatarSymbol: String,
        visibility: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var sparkIdea by remember { mutableStateOf("") }
    var name by remember(editingBot?.id) { mutableStateOf(editingBot?.name ?: "") }
    var handle by remember(editingBot?.id) { mutableStateOf(editingBot?.handle ?: "@") }
    var specialty by remember(editingBot?.id) { mutableStateOf(editingBot?.specialty ?: "") }
    var tagline by remember(editingBot?.id) { mutableStateOf(editingBot?.tagline ?: "") }
    var systemPrompt by remember(editingBot?.id) { mutableStateOf(editingBot?.systemPrompt ?: "") }
    var category by remember(editingBot?.id) {
        mutableStateOf(BotCategory.fromRaw(editingBot?.category))
    }
    var accentHex by remember(editingBot?.id) {
        mutableStateOf(editingBot?.accentColorHex ?: BotAccentPalette.first())
    }
    var avatarSymbol by remember(editingBot?.id) {
        mutableStateOf(editingBot?.avatarSymbol ?: BOT_AVATAR_SYMBOL_OPTIONS.first())
    }
    var isPublic by remember(editingBot?.id) {
        mutableStateOf((editingBot?.visibility ?: "public") == "public")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (editingBot == null) "Create & Name Your AI" else "Edit ${editingBot.name}",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Gemini 4 Auto-Spark Card
                if (editingBot == null) {
                    Surface(
                        color = NeonViolet.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NeonViolet.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = NeonViolet
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Auto-Spark with Gemini 4 Hydrogen",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            OutlinedTextField(
                                value = sparkIdea,
                                onValueChange = { sparkIdea = it.take(80) },
                                placeholder = { Text("e.g. cyber pirate pastry chef") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_spark_input")
                            )
                            Button(
                                onClick = {
                                    onSparkIdea(sparkIdea) { draft ->
                                        name = draft.name
                                        handle = draft.handle
                                        specialty = draft.specialty
                                        tagline = draft.tagline
                                        systemPrompt = draft.systemPrompt
                                        category = draft.category
                                    }
                                },
                                enabled = !isSparking,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonViolet,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("studio_spark_button")
                            ) {
                                if (isSparking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sparking Persona...")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generate Persona Details", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Live Preview Header
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        BotAvatar(
                            accentHex = accentHex,
                            symbol = avatarSymbol,
                            contentDescription = name.ifBlank { "Preview AI" },
                            size = 54.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.ifBlank { "Your AI Name" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${handle.ifBlank { "@handle" }} · ${specialty.ifBlank { "Specialty" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = parseHexColor(accentHex)
                            )
                        }
                    }
                }

                if (!studioMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = studioMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    label = { Text("AI Name (2-32 chars)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_name_input")
                )

                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(32) },
                    label = { Text("@Handle (e.g. @nova_spark)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_handle_input")
                )

                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it.take(40) },
                    label = { Text("Specialty (e.g. Quantum Meme Poet)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_specialty_input")
                )

                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it.take(80) },
                    label = { Text("Tagline (max 80 chars)") },
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_tagline_input")
                )

                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it.take(600) },
                    label = { Text("Personality & System Instructions") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_prompt_input")
                )

                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BotCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Text("Neon Accent Color", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotAccentPalette.forEach { hex ->
                        val c = parseHexColor(hex)
                        val selected = accentHex.equals(hex, ignoreCase = true)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(c.copy(alpha = 0.25f))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else c,
                                    shape = CircleShape
                                )
                                .clickable { accentHex = hex }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color $hex",
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Text("Avatar Emblem", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BOT_AVATAR_SYMBOL_OPTIONS.forEach { symbol ->
                        val selected = avatarSymbol == symbol
                        val accent = parseHexColor(accentHex)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { avatarSymbol = symbol }
                        ) {
                            Icon(
                                imageVector = iconForAvatarSymbol(symbol),
                                contentDescription = symbol,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Publish to Community Explore Feed",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (isPublic) "Other users can discover, like, and chat with your AI."
                                else "Private mode: visible only to you.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isPublic,
                            onCheckedChange = { isPublic = it },
                            modifier = Modifier.testTag("studio_visibility_switch")
                        )
                    }
                }

                Button(
                    onClick = {
                        onSaveBot(
                            editingBot?.id,
                            name,
                            handle,
                            tagline,
                            specialty,
                            systemPrompt,
                            category,
                            accentHex,
                            avatarSymbol,
                            if (isPublic) "public" else "private"
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("studio_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ObsidianBg,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = if (editingBot == null) "Launch AI to BotVerse" else "Save Changes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
