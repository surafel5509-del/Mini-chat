package com.minichat.app.feature.games

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minichat.app.design.components.MiniChatAvatar
import com.minichat.app.design.theme.MiniChatColors
import com.minichat.app.design.theme.MiniChatTheme
import com.minichat.app.domain.model.GamePlayer

/** Bottle-green / charcoal card used for every arena surface. */
@Composable
fun ArenaCard(
    modifier: Modifier = Modifier,
    fill: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(fill)
            .border(
                width = 1.dp,
                color = MiniChatTheme.extra.divider.copy(alpha = 0.5f),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun ArenaSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MiniChatTheme.extra.textSecondary,
    )
}

/** Round avatar + name + optional sub line, used for seats, queue and spectators. */
@Composable
fun PlayerChip(
    player: GamePlayer,
    modifier: Modifier = Modifier,
    highlight: Color? = null,
    speaking: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val pulse = if (speaking) {
        val transition = rememberInfiniteTransition(label = "speaking")
        val scale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
            label = "speakingScale",
        )
        scale
    } else {
        1f
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (highlight != null) highlight.copy(alpha = 0.16f) else Color.Transparent,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (speaking) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .scale(pulse)
                        .background(MiniChatColors.AmberSecondary.copy(alpha = 0.35f), CircleShape),
                )
            }
            MiniChatAvatar(
                displayName = player.displayName,
                username = player.username,
                avatarUrl = player.avatarUrl,
                size = 34.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = player.displayName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (player.handle.isNotBlank()) {
                Text(
                    text = player.handle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
        )
    }
}

@Composable
fun SeatBadge(seat: String?, modifier: Modifier = Modifier) {
    val (label, color) = when (seat) {
        "white" -> "WHITE" to Color(0xFFE8E8E8)
        "black" -> "BLACK" to Color(0xFF303030)
        "red" -> "RED" to Color(0xFFE4572E)
        "green" -> "GREEN" to Color(0xFF2E9E5B)
        "yellow" -> "YELLOW" to Color(0xFFE8B30B)
        "blue" -> "BLUE" to Color(0xFF2F7FE0)
        else -> "SPECTATOR" to MiniChatTheme.extra.textSecondary
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = if (seat == "white") 1f else 0.9f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
            color = if (seat == "white" || seat == "yellow") MiniChatColors.OnYellow else Color.White,
        )
    }
}

/**
 * Voice dock for a game: join/leave, mic, speaker, live speaking dots.
 * Mic is never published without the explicit tap on "Join voice".
 */
@Composable
fun GameVoiceDock(
    state: GameVoiceController.State,
    participantCount: Int,
    speakingNames: List<String>,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onDismissError: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MiniChatColors.YellowPrimary.copy(alpha = 0.22f),
                            MiniChatColors.AmberSecondary.copy(alpha = 0.10f),
                        ),
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MiniChatColors.YellowPrimary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.inRoom) Icons.Rounded.Mic else Icons.Rounded.HeadsetOff,
                    contentDescription = null,
                    tint = MiniChatColors.AmberSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        state.joining -> "Joining voice…"
                        state.reconnecting -> "Reconnecting…"
                        state.connected -> "Voice live · $participantCount in room"
                        else -> "Game voice room"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (speakingNames.isEmpty()) {
                        if (state.connected) "Tap the mic to speak" else "Only people in this game can join"
                    } else {
                        speakingNames.joinToString(", ") + " speaking"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!state.inRoom) {
                ArenaSmallButton(text = "Join voice", onClick = onJoin)
            } else {
                ArenaIconToggle(
                    icon = if (state.micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    active = state.micEnabled,
                    contentDescription = "Microphone",
                    onClick = onToggleMic,
                )
                Spacer(Modifier.width(6.dp))
                ArenaIconToggle(
                    icon = if (state.speakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    active = state.speakerOn,
                    contentDescription = "Speaker",
                    onClick = onToggleSpeaker,
                )
                Spacer(Modifier.width(6.dp))
                ArenaIconToggle(
                    icon = Icons.Rounded.Close,
                    active = false,
                    contentDescription = "Leave voice",
                    onClick = onLeave,
                )
            }
        }
        AnimatedVisibility(visible = state.error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MiniChatTheme.extra.danger.copy(alpha = 0.12f))
                    .clickable(onClick = onDismissError)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.danger,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MiniChatTheme.extra.danger,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun ArenaSmallButton(
    text: String,
    onClick: () -> Unit,
    active: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                if (active) MiniChatColors.YellowPrimary else MiniChatTheme.extra.surfaceMuted,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (active) MiniChatColors.OnYellow else MiniChatTheme.extra.textSecondary,
        )
    }
}

@Composable
fun ArenaIconToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                if (active) MiniChatColors.YellowPrimary.copy(alpha = 0.9f)
                else MiniChatTheme.extra.surfaceMuted,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) MiniChatColors.OnYellow else MiniChatTheme.extra.textSecondary,
            modifier = Modifier.size(17.dp),
        )
    }
}

/** Empty state used by the hub, the queue and the chat panel. */
@Composable
fun ArenaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MiniChatTheme.extra.textSecondary,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
fun TagRow(tags: List<String>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags.forEach { tag ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MiniChatTheme.extra.surfaceMuted)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
        }
    }
}
