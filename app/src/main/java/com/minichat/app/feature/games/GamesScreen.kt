package com.minichat.app.feature.games

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minichat.app.design.components.GhostButton
import com.minichat.app.design.components.InlineError
import com.minichat.app.design.components.MiniChatAvatar
import com.minichat.app.design.components.MiniChatLoader
import com.minichat.app.design.components.MiniChatSearchField
import com.minichat.app.design.components.MiniChatTextField
import com.minichat.app.design.components.MiniChatTopBar
import com.minichat.app.design.components.PrimaryButton
import com.minichat.app.design.theme.MiniChatColors
import com.minichat.app.design.theme.MiniChatTheme
import com.minichat.app.domain.model.GameStatus
import com.minichat.app.domain.model.GameType

private enum class HubTab(val label: String) {
    LIVE("Live"),
    LOBBY("Lobbies"),
    HISTORY("History"),
}

/**
 * The games hub of one group: everything running now, every open lobby, and the history.
 * Reached from the group profile's Games button.
 */
@Composable
fun GamesScreen(
    onBack: () -> Unit,
    onOpenGame: (String) -> Unit,
    viewModel: GamesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(HubTab.LIVE) }

    Column(modifier = Modifier.fillMaxSize()) {
        MiniChatTopBar(
            title = "Game arena",
            subtitle = state.groupTitle.takeIf { it.isNotBlank() },
            onBack = onBack,
            actions = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MiniChatColors.YellowPrimary.copy(alpha = 0.18f))
                        .clickable { viewModel.openCreate(GameType.CHESS) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Create game",
                        tint = MiniChatColors.AmberSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )

        if (state.loading) {
            MiniChatLoader()
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { StatsStrip(state) }

            state.error?.let { message ->
                item { InlineError(message = message) }
            }
            state.actionError?.let { message ->
                item { InlineError(message = message, modifier = Modifier.clickable { viewModel.dismissActionError() }) }
            }

            if (state.invites.isNotEmpty()) {
                item { ArenaSectionLabel("Invites for you") }
                items(state.invites, key = { it.invitationId }) { invite ->
                    InviteCard(
                        invite = invite,
                        busy = state.busyGameId == invite.gameId,
                        onAccept = { viewModel.acceptInvite(invite) { gameId -> onOpenGame(gameId) } },
                        onDecline = { viewModel.declineInvite(invite) },
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HubTab.entries.forEach { entry ->
                        TabPill(
                            text = entry.label,
                            selected = tab == entry,
                            count = when (entry) {
                                HubTab.LIVE -> state.active.size
                                HubTab.LOBBY -> state.lobbies.size
                                HubTab.HISTORY -> state.history.size
                            },
                            onClick = { tab = entry },
                        )
                    }
                }
            }

            val rows = when (tab) {
                HubTab.LIVE -> state.active
                HubTab.LOBBY -> state.lobbies
                HubTab.HISTORY -> state.history
            }

            if (rows.isEmpty()) {
                item {
                    ArenaEmptyState(
                        title = when (tab) {
                            HubTab.LIVE -> "No game running"
                            HubTab.LOBBY -> "No open lobby"
                            HubTab.HISTORY -> "Nothing played yet"
                        },
                        body = "Create a Chess or Ludo game, invite the group and the arena fills up.",
                    )
                }
            }

            items(rows, key = { it.id }) { game ->
                GameCard(
                    game = game,
                    busy = state.busyGameId == game.id,
                    onOpen = { viewModel.joinGame(game) { id -> onOpenGame(id) } },
                )
            }

            item {
                Spacer(Modifier.height(6.dp))
                PrimaryButton(
                    text = "Create a game",
                    icon = Icons.Rounded.Add,
                    onClick = { viewModel.openCreate(GameType.CHESS) },
                )
            }
        }
    }

    if (state.form.open) {
        CreateGameSheet(
            state = state,
            onDismiss = viewModel::closeCreate,
            onType = viewModel::setCreateType,
            onMinutes = viewModel::setMinutes,
            onIncrement = viewModel::setIncrement,
            onLudoPlayers = viewModel::setLudoPlayers,
            onTitle = viewModel::setTitle,
            onToggleInvitee = viewModel::toggleInvitee,
            onCreate = { viewModel.createGame { gameId -> onOpenGame(gameId) } },
        )
    }
}

@Composable
private fun StatsStrip(state: GamesViewModel.UiState) {
    ArenaCard(
        fill = MaterialTheme.colorScheme.surface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Your record",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TagRow(
                tags = listOf(
                    "${state.stats.played} played",
                    "${state.stats.wins} won",
                    "${state.stats.winRate}%",
                ),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = "Chess",
                value = "${state.stats.chessWins}/${state.stats.chessPlayed}",
                glyph = "♞",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Ludo",
                value = "${state.stats.ludoWins}/${state.stats.ludoPlayed}",
                glyph = "🎲",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, glyph: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MiniChatTheme.extra.surfaceMuted)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = glyph, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MiniChatTheme.extra.textSecondary,
            )
        }
    }
}

@Composable
private fun TabPill(text: String, selected: Boolean, count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (selected) MiniChatColors.YellowPrimary else MiniChatTheme.extra.surfaceMuted,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = if (count > 0) "$text · $count" else text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (selected) MiniChatColors.OnYellow else MiniChatTheme.extra.textSecondary,
        )
    }
}

@Composable
private fun InviteCard(
    invite: com.minichat.app.domain.model.GameInvite,
    busy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    ArenaCard(fill = MiniChatColors.YellowPrimary.copy(alpha = 0.12f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniChatAvatar(
                displayName = invite.hostName,
                username = "",
                avatarUrl = invite.hostAvatarUrl,
                size = 38.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${invite.hostName} invited you to play ${invite.gameType.label.substringBefore(" arena")}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${invite.groupTitle} · ${invite.joinedCount} joined · ${invite.gameStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = if (busy) "Joining…" else "Join game",
                loading = busy,
                onClick = onAccept,
                modifier = Modifier.weight(1f),
            )
            GhostButton(
                text = "Decline",
                onClick = onDecline,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GameCard(
    game: com.minichat.app.domain.model.GameSummary,
    busy: Boolean,
    onOpen: () -> Unit,
) {
    val statusColor = when (game.status) {
        GameStatus.ACTIVE -> MiniChatTheme.extra.success
        GameStatus.LOBBY -> MiniChatColors.AmberSecondary
        else -> MiniChatTheme.extra.textSecondary
    }
    ArenaCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MiniChatColors.YellowPrimary.copy(alpha = 0.35f),
                                MiniChatColors.AmberSecondary.copy(alpha = 0.12f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (game.gameType == GameType.CHESS) "♞" else "🎲",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(game.gameType.label.substringBefore(" arena"))
                        if (game.matchNo > 1) append(" · match ${game.matchNo}")
                        append(" · ${game.joinedCount} joined")
                        if (game.queueCount > 0) append(" · ${game.queueCount} queued")
                        game.durationMinutes?.let { append(" · ${it}m") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusPill(
                text = when (game.status) {
                    GameStatus.ACTIVE -> "LIVE"
                    GameStatus.LOBBY -> "LOBBY"
                    GameStatus.CANCELLED -> "CANCELLED"
                    else -> "ENDED"
                },
                color = statusColor,
            )
        }

        if (game.seats.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                game.seats.take(2).forEach { seat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiniChatAvatar(
                            displayName = seat.displayName,
                            username = seat.username,
                            avatarUrl = seat.avatarUrl,
                            size = 26.dp,
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(
                                text = seat.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = seat.seat.orEmpty().uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MiniChatTheme.extra.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    game.isOver && game.winnerUserId != null -> "Finished"
                    game.isOver -> "Finished"
                    game.iAmIn -> "You're in · tap to open"
                    else -> "Tap to join"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MiniChatTheme.extra.textSecondary,
                modifier = Modifier.weight(1f),
            )
            ArenaSmallButton(
                text = when {
                    busy -> "…"
                    game.isOver -> "Review"
                    game.iAmIn -> "Open"
                    else -> "Join"
                },
                onClick = onOpen,
            )
        }
    }
}

@Composable
private fun CreateGameSheet(
    state: GamesViewModel.UiState,
    onDismiss: () -> Unit,
    onType: (GameType) -> Unit,
    onMinutes: (Int) -> Unit,
    onIncrement: (Int) -> Unit,
    onLudoPlayers: (Int) -> Unit,
    onTitle: (String) -> Unit,
    onToggleInvitee: (String) -> Unit,
    onCreate: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val form = state.form
    var memberQuery by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "New game",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = MiniChatTheme.extra.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onDismiss),
                )
            }
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GameType.entries.forEach { type ->
                    val selected = form.type == type
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) MiniChatColors.YellowPrimary.copy(alpha = 0.22f)
                                else MiniChatTheme.extra.surfaceMuted,
                            )
                            .clickable { onType(type) }
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (type == GameType.CHESS) "♞" else "🎲",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (type == GameType.CHESS) "Chess" else "Ludo",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) MiniChatColors.AmberSecondary
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            MiniChatTextField(
                value = form.title,
                onValueChange = onTitle,
                label = "Session name",
                placeholder = if (form.type == GameType.CHESS) "Friday blitz" else "Ludo night",
            )

            Spacer(Modifier.height(14.dp))
            if (form.type == GameType.CHESS) {
                ArenaSectionLabel("Clock")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10, 15).forEach { minutes ->
                        OptionChip(
                            text = "${minutes}m",
                            selected = form.minutes == minutes,
                            onClick = { onMinutes(minutes) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ArenaSectionLabel("Increment")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 2, 3, 5).forEach { increment ->
                        OptionChip(
                            text = "+${increment}s",
                            selected = form.increment == increment,
                            onClick = { onIncrement(increment) },
                        )
                    }
                }
            } else {
                ArenaSectionLabel("Players")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { players ->
                        OptionChip(
                            text = "$players",
                            selected = form.ludoPlayers == players,
                            onClick = { onLudoPlayers(players) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArenaSectionLabel("Invite members", modifier = Modifier.weight(1f))
                Text(
                    text = "${form.selected.size} selected",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            MiniChatSearchField(
                value = memberQuery,
                onValueChange = { memberQuery = it },
                placeholder = "Search the group",
            )
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.height(180.dp)) {
                LazyColumn {
                    val rows = state.members.filter {
                        memberQuery.isBlank() ||
                            it.displayName.contains(memberQuery, ignoreCase = true) ||
                            it.username.contains(memberQuery, ignoreCase = true)
                    }
                    items(rows, key = { it.userId }) { member ->
                        val selected = form.selected.contains(member.userId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MiniChatColors.YellowPrimary.copy(alpha = 0.16f)
                                    else Color.Transparent,
                                )
                                .clickable { onToggleInvitee(member.userId) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MiniChatAvatar(
                                displayName = member.displayName,
                                username = member.username,
                                avatarUrl = member.avatarUrl,
                                size = 32.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "@${member.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MiniChatTheme.extra.textSecondary,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MiniChatColors.YellowPrimary
                                        else MiniChatTheme.extra.surfaceMuted,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Text(
                                        text = "✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiniChatColors.OnYellow,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = if (form.submitting) "Creating…" else "Create game",
                loading = form.submitting,
                onClick = onCreate,
            )
        }
    }
}

@Composable
private fun OptionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MiniChatColors.YellowPrimary.copy(alpha = 0.26f)
                else MiniChatTheme.extra.surfaceMuted,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (selected) MiniChatColors.AmberSecondary else MiniChatTheme.extra.textSecondary,
        )
    }
}
