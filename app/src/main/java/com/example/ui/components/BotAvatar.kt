package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.parseHexColor

val BOT_AVATAR_SYMBOL_OPTIONS = listOf(
    "smart_toy",
    "auto_awesome",
    "bolt",
    "psychology",
    "rocket_launch",
    "sports_esports",
    "music_note",
    "terminal",
    "biotech",
    "palette",
    "security",
    "public"
)

fun iconForAvatarSymbol(symbol: String): ImageVector = when (symbol) {
    "memory" -> Icons.Rounded.Memory
    "bolt" -> Icons.Rounded.Bolt
    "music_note" -> Icons.Rounded.MusicNote
    "biotech" -> Icons.Rounded.Biotech
    "sports_esports" -> Icons.Rounded.SportsEsports
    "psychology" -> Icons.Rounded.Psychology
    "security" -> Icons.Rounded.Security
    "restaurant" -> Icons.Rounded.Restaurant
    "military_tech" -> Icons.Rounded.MilitaryTech
    "public" -> Icons.Rounded.Public
    "trending_up" -> Icons.Rounded.TrendingUp
    "theater_comedy" -> Icons.Rounded.TheaterComedy
    "self_improvement" -> Icons.Rounded.SelfImprovement
    "movie" -> Icons.Rounded.Movie
    "hub" -> Icons.Rounded.Hub
    "eco" -> Icons.Rounded.Eco
    "extension" -> Icons.Rounded.Extension
    "auto_stories" -> Icons.Rounded.AutoStories
    "pets" -> Icons.Rounded.Pets
    "palette" -> Icons.Rounded.Brush
    "terminal" -> Icons.Rounded.Terminal
    "terrain" -> Icons.Rounded.Terrain
    "gavel" -> Icons.Rounded.Gavel
    "speed" -> Icons.Rounded.Speed
    "rocket_launch" -> Icons.Rounded.RocketLaunch
    "sentiment_very_satisfied" -> Icons.Rounded.SentimentVerySatisfied
    "history_edu" -> Icons.Rounded.HistoryEdu
    "graphic_eq" -> Icons.Rounded.GraphicEq
    "cloud" -> Icons.Rounded.Cloud
    "neurology" -> Icons.Rounded.Psychology
    "diamond" -> Icons.Rounded.Diamond
    "monitoring" -> Icons.Rounded.Analytics
    "mood" -> Icons.Rounded.Mood
    "calculate" -> Icons.Rounded.Calculate
    "brush" -> Icons.Rounded.Brush
    "smartphone" -> Icons.Rounded.Smartphone
    "visibility" -> Icons.Rounded.Visibility
    "fitness_center" -> Icons.Rounded.FitnessCenter
    "view_in_ar" -> Icons.Rounded.ViewInAr
    "balance" -> Icons.Rounded.Balance
    "yard" -> Icons.Rounded.Yard
    "theaters" -> Icons.Rounded.Theaters
    "precision_manufacturing" -> Icons.Rounded.PrecisionManufacturing
    "campaign" -> Icons.Rounded.Campaign
    "casino" -> Icons.Rounded.Casino
    "savings" -> Icons.Rounded.Savings
    "translate" -> Icons.Rounded.Translate
    "wb_sunny" -> Icons.Rounded.WbSunny
    "code" -> Icons.Rounded.Code
    "auto_awesome" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.SmartToy
}

@Composable
fun BotAvatar(
    accentHex: String,
    symbol: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isSpeaking: Boolean = false
) {
    val accent = parseHexColor(accentHex)
    val pulseScale = if (isSpeaking) {
        val transition = rememberInfiniteTransition(label = "speaking_pulse")
        val scale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        scale
    } else {
        1f
    }

    Box(
        modifier = modifier
            .size(size)
            .scale(pulseScale)
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        accent.copy(alpha = 0.08f)
                    )
                )
            )
            .border(
                width = if (isSpeaking) 2.dp else 1.2.dp,
                color = if (isSpeaking) accent else accent.copy(alpha = 0.65f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = iconForAvatarSymbol(symbol),
            contentDescription = contentDescription,
            tint = accent,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun SpecialtyBadge(
    text: String,
    accentHex: String,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(accentHex)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1
        )
    }
}
