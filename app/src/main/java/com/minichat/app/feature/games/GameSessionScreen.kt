package com.minichat.app.feature.games

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minichat.app.design.components.GhostButton
import com.minichat.app.design.components.InlineError
import com.minichat.app.design.components.MiniChatAvatar
import com.minichat.app.design.components.MiniChatLoader
import com.minichat.app.design.components.MiniChatTextField
import com.minichat.app.design.components.MiniChatTopBar
import com.minichat.app.design.components.PrimaryButton
import com.minichat.app.design.theme.MiniChatColors
import com.minichat.app.design.theme.MiniChatTheme
import com.minichat.app.domain.model.GameChatLine
import com.minichat.app.domain.model.GameDetail
import com.minichat.app.domain.model.GamePlayer
import com.minichat.app.domain.model.GameState
import com.minichat.app.domain.model.GameStatus
import com.minichat.app.domain.model.GameType
import com.minichat.app.domain.model.SeatColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The whole game surface: lobby, chess board, Ludo board, queue, spectators, chat and voice.
 * The route stays the same from "lobby" to "checkmate", so a player is never thrown out of the
 * session when the host starts the match.
 */
@Composable
fun GameSessionScreen(
    onBack: () -> Unit,
    viewModel: GameSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voice.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.joinVoice()
    }

    val joinVoice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.joinVoice() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    val detail = state.detail
    val session = detail?.session

    Column(modifier = Modifier.fillMaxSize()) {
        MiniChatTopBar(
            title = session?.title ?: "Game",
            subtitle = detail?.groupTitle?.takeIf { it.isNotBlank() },
            onBack = onBack,
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MiniChatTheme.extra.surfaceMuted)
                            .clickable { viewModel.setChatOpen(true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubble,
                            contentDescription = "Game chat",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    if (detail != null && !detail.iAmHost && session?.isOver != true) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MiniChatTheme.extra.surfaceMuted)
                                .clickable { viewModel.leaveGame(onBack) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Leave game",
                                tint = MiniChatTheme.extra.danger,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            },
        )

        when {
            state.loading && detail == null -> MiniChatLoader()
            detail == null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                InlineError(message = state.error ?: "This game could not be loaded.")
                Spacer(Modifier.height(12.dp))
                PrimaryButton(text = "Try again", onClick = { viewModel.refresh(showSpinner = true) })
                Spacer(Modifier.height(8.dp))
                GhostButton(text = "Back", onClick = onBack)
            }

            else -> GameBody(
                state = state,
                detail = detail,
                voiceState = voiceState,
                viewModel = viewModel,
                onJoinVoice = joinVoice,
            )
        }
    }

    if (state.showInvitePicker) {
        InvitePickerSheet(state = state, viewModel = viewModel)
    }
    if (state.chatOpen) {
        ChatSheet(state = state, viewModel = viewModel)
    }
    if (state.pendingPromotion != null) {
        PromotionDialog(onPick = viewModel::confirmPromotion, onCancel = viewModel::cancelPromotion)
    }
}

@Composable
private fun GameBody(
    state: GameSessionViewModel.UiState,
    detail: GameDetail,
    voiceState: GameVoiceController.State,
    viewModel: GameSessionViewModel,
    onJoinVoice: () -> Unit,
) {
    val session = detail.session
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(2.dp))

        state.actionError?.let { message ->
            InlineError(
                message = message,
                modifier = Modifier.clickable { viewModel.dismissActionError() },
            )
        }

        if (session.isOver) {
            ResultCard(detail = detail, onRematch = { viewModel.rematch() }, busy = state.busy)
        }

        GameVoiceDock(
            state = voiceState,
            participantCount = voiceState.participantCount,
            speakingNames = voiceState.peers.values.filter { it.speaking }.map { it.name },
            onJoin = onJoinVoice,
            onLeave = { viewModel.leaveVoice() },
            onToggleMic = { viewModel.toggleMic() },
            onToggleSpeaker = { viewModel.toggleSpeaker() },
            onDismissError = { viewModel.dismissActionError() },
        )

        when {
            session.isLobby -> LobbyContent(state, detail, viewModel)
            session.gameType == GameType.CHESS -> ChessContent(state, detail, viewModel)
            else -> LudoContent(state, detail, viewModel)
        }

        Spacer(Modifier.height(8.dp))
    }
}

// ---------------------------------------------------------------------------
// Lobby
// ---------------------------------------------------------------------------

@Composable
private fun LobbyContent(
    state: GameSessionViewModel.UiState,
    detail: GameDetail,
    viewModel: GameSessionViewModel,
) {
    val session = detail.session
    val me = detail.me

    ArenaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MiniChatColors.YellowPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (session.gameType == GameType.CHESS) "♞" else "🎲",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(if (session.gameType == GameType.CHESS) "Chess" else "Ludo")
                        if (session.gameType == GameType.CHESS) {
                            append(" · ${session.minutes}+${session.increment}")
                        } else {
                            append(" · ${session.ludoPlayers} players")
                        }
                        append(" · match ${session.matchNo}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            StatusPill(text = "LOBBY", color = MiniChatColors.AmberSecondary)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniChatAvatar(
                displayName = detail.host?.displayName ?: "Host",
                username = detail.host?.username.orEmpty(),
                avatarUrl = detail.host?.avatarUrl,
                size = 26.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Hosted by ${detail.host?.displayName ?: "the group"}",
                style = MaterialTheme.typography.labelMedium,
                color = MiniChatTheme.extra.textSecondary,
            )
        }
    }

    ArenaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArenaSectionLabel("Players", modifier = Modifier.weight(1f))
            Text(
                text = "${detail.participants.count { !it.isInvited && !it.isQueued }} in",
                style = MaterialTheme.typography.labelSmall,
                color = MiniChatTheme.extra.textSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        detail.participants.filter { !it.isInvited && !it.isQueued }.forEach { player ->
            PlayerChip(
                player = player,
                highlight = if (player.userId == detail.myUserId) {
                    MiniChatColors.YellowPrimary
                } else {
                    null
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (player.isHost) {
                        StatusPill(text = "HOST", color = MiniChatColors.AmberSecondary)
                        Spacer(Modifier.width(6.dp))
                    }
                    StatusPill(
                        text = if (player.ready) "READY" else "WAITING",
                        color = if (player.ready) MiniChatTheme.extra.success
                        else MiniChatTheme.extra.textSecondary,
                    )
                }
            }
        }
        if (detail.invited.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ArenaSectionLabel("Invited")
            Spacer(Modifier.height(4.dp))
            detail.invited.forEach { player ->
                PlayerChip(player = player) {
                    if (detail.iAmHost) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.cancelInvite(player.userId) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MiniChatTheme.extra.danger,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    StatusPill(text = "INVITED", color = MiniChatTheme.extra.textSecondary)
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(
            text = when {
                state.busy -> "Working…"
                me == null -> "Join game"
                me.ready -> "Not ready"
                else -> "I'm ready"
            },
            enabled = !state.busy,
            onClick = { if (me == null) viewModel.join() else viewModel.toggleReady() },
            modifier = Modifier.weight(1f),
        )
        GhostButton(
            text = "Invite",
            onClick = viewModel::openInvitePicker,
            modifier = Modifier.weight(1f),
        )
    }

    if (detail.iAmHost) {
        PrimaryButton(
            text = if (session.gameType == GameType.CHESS) "Start match" else "Start game",
            onClick = viewModel::startGame,
            enabled = !state.busy && detail.canStart,
            loading = state.busy,
        )
        GhostButton(text = "Cancel game", onClick = viewModel::cancelGame)
    }

    if (detail.queue.isNotEmpty() || detail.spectators.isNotEmpty()) {
        ArenaCard {
            ArenaSectionLabel("Queue & spectators")
            Spacer(Modifier.height(6.dp))
            detail.queue.forEach { player ->
                PlayerChip(player = player) {
                    StatusPill(text = "IN LINE #${player.queuePosition ?: 0}", color = MiniChatColors.AmberSecondary)
                }
            }
            detail.spectators.forEach { player -> PlayerChip(player = player) }
        }
    }

    if (detail.events.isNotEmpty()) {
        ArenaCard {
            ArenaSectionLabel("Updates")
            Spacer(Modifier.height(6.dp))
            detail.events.take(6).forEach { event ->
                Text(
                    text = event.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiniChatTheme.extra.textSecondary,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Chess
// ---------------------------------------------------------------------------

@Composable
private fun ChessContent(
    state: GameSessionViewModel.UiState,
    detail: GameDetail,
    viewModel: GameSessionViewModel,
) {
    val session = detail.session
    val gameState = session.state
    val me = detail.me
    val mySeat = me?.seat
    val white = detail.whitePlayer
    val black = detail.blackPlayer
    val iAmWhite = mySeat == SeatColors.WHITE
    val opponent = if (iAmWhite) black else white
    val mePlayer = if (iAmWhite) white else black
    val myTurn = state.myTurnForChess

    var showSpectators by remember { mutableStateOf(false) }
    val checkSquare = remember(gameState.board, gameState.turn) {
        kingSquareInCheck(gameState)
    }

    // The server stores the remaining clock and the timestamp of the last move; the running side
    // is interpolated locally so the display ticks without an RPC per second.
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.isActive) {
        if (!session.isActive) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1_000)
        }
    }

    // Opponent on top, me at the bottom; spectators see white first.
    PlayerStrip(
        player = opponent ?: mePlayer,
        clock = displayClock(
            state = gameState,
            white = !iAmWhite,
            active = session.isActive,
            lastMoveAt = session.lastMoveAt,
            nowMs = nowMs,
        ),
        turn = !myTurn && session.isActive,
        seatLabel = if (iAmWhite) "Black" else "White",
    )

    ChessBoard(
        board = gameState.board,
        selected = state.selectedSquare,
        lastFrom = gameState.lastFrom,
        lastTo = gameState.lastTo,
        checkSquare = checkSquare,
        interactive = session.isActive && myTurn && !state.busy,
        mySideIsWhite = mySeat == null || iAmWhite,
        onSquareTap = viewModel::onSquareTap,
    )

    PlayerStrip(
        player = mePlayer ?: opponent,
        clock = displayClock(
            state = gameState,
            white = iAmWhite,
            active = session.isActive,
            lastMoveAt = session.lastMoveAt,
            nowMs = nowMs,
        ),
        turn = myTurn && session.isActive,
        seatLabel = if (iAmWhite) "White" else "Black",
    )

    ArenaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        session.isOver -> when (session.result) {
                            "white" -> "White won"
                            "black" -> "Black won"
                            "draw" -> "Draw"
                            "aborted" -> "Match aborted"
                            else -> "Match finished"
                        }

                        mySeat == null -> if (gameState.whiteToMove) "White to move" else "Black to move"
                        myTurn -> "Your move"
                        else -> "Waiting for ${opponent?.displayName ?: "the opponent"}"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = buildString {
                        if (gameState.fullmove > 0) append("Move ${gameState.fullmove}")
                        val last = detail.moves.lastOrNull()
                        if (last != null) {
                            if (isNotEmpty()) append(" · ")
                            append(last.notation)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            if (me?.isActivePlayer == true && session.isActive) {
                ArenaSmallButton(text = "Draw", onClick = viewModel::offerDraw)
                Spacer(Modifier.width(6.dp))
                ArenaSmallButton(text = "Resign", onClick = viewModel::resign)
            }
        }

        val offer = gameState.drawOffer
        if (offer != null && offer != detail.myUserId && me?.isActivePlayer == true && session.isActive) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiniChatColors.YellowPrimary.copy(alpha = 0.14f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Draw offered",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                ArenaSmallButton(text = "Accept", onClick = { viewModel.respondDraw(true) })
                Spacer(Modifier.width(6.dp))
                ArenaSmallButton(text = "Decline", onClick = { viewModel.respondDraw(false) }, active = false)
            }
        }
    }

    ArenaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArenaSectionLabel("Move history", modifier = Modifier.weight(1f))
            if (detail.moves.isNotEmpty()) {
                Text(
                    text = "${detail.moves.size} moves",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        MoveHistoryStrip(notations = detail.moves.map { it.notation })
    }

    SpectatorPanel(detail = detail, expanded = showSpectators, onToggle = { showSpectators = !showSpectators })

    if (detail.events.isNotEmpty()) {
        ArenaCard {
            ArenaSectionLabel("Table talk")
            Spacer(Modifier.height(6.dp))
            detail.events.take(8).forEach { event ->
                Text(
                    text = event.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiniChatTheme.extra.textSecondary,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }

    if (me != null && !detail.iAmHost) {
        GhostButton(text = "Leave game", onClick = { viewModel.leaveGame() })
    }
}

@Composable
private fun PlayerStrip(
    player: GamePlayer?,
    clock: Double,
    turn: Boolean,
    seatLabel: String,
    voiceState: GameVoiceController.State? = null,
) {
    val speaking = voiceState != null && player != null && voiceState.speakingIds.contains(player.userId)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (turn) MiniChatColors.YellowPrimary.copy(alpha = 0.16f)
                else MiniChatTheme.extra.surfaceMuted,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (speaking) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(MiniChatColors.AmberSecondary.copy(alpha = 0.35f), CircleShape),
                )
            }
            MiniChatAvatar(
                displayName = player?.displayName ?: "Waiting",
                username = player?.username.orEmpty(),
                avatarUrl = player?.avatarUrl,
                size = 32.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = player?.displayName ?: "Waiting for a challenger",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = seatLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MiniChatTheme.extra.textSecondary,
            )
        }
        Text(
            text = clockText(clock),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Black,
                fontFeatureSettings = "tnum",
            ),
            color = if (turn) MiniChatColors.AmberSecondary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SpectatorPanel(detail: GameDetail, expanded: Boolean, onToggle: () -> Unit) {
    ArenaCard(modifier = Modifier.clickable(onClick = onToggle)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = null,
                tint = MiniChatTheme.extra.textSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${detail.spectators.size} watching · ${detail.queue.size} in line",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (expanded) "Hide" else "Show",
                style = MaterialTheme.typography.labelSmall,
                color = MiniChatColors.AmberSecondary,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            if (detail.queue.isNotEmpty()) {
                ArenaSectionLabel("Next challengers")
                Spacer(Modifier.height(4.dp))
                detail.queue.forEach { player ->
                    PlayerChip(player = player) {
                        StatusPill(
                            text = "#${player.queuePosition ?: 0}",
                            color = MiniChatColors.AmberSecondary,
                        )
                    }
                }
            }
            if (detail.spectators.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                ArenaSectionLabel("Spectators")
                Spacer(Modifier.height(4.dp))
                detail.spectators.forEach { player -> PlayerChip(player = player) }
            }
            if (detail.queue.isEmpty() && detail.spectators.isEmpty()) {
                Text(
                    text = "Nobody is watching yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            if (detail.amNextChallenger) {
                Spacer(Modifier.height(8.dp))
                StatusPill(text = "YOU'RE NEXT UP", color = MiniChatTheme.extra.success)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Ludo
// ---------------------------------------------------------------------------

@Composable
private fun LudoContent(
    state: GameSessionViewModel.UiState,
    detail: GameDetail,
    viewModel: GameSessionViewModel,
) {
    val session = detail.session
    val gameState = session.state
    val me = detail.me
    val myColor = me?.seat
    val myTurn = state.myLudoTurn && session.isActive
    val dice = gameState.dice
    val canRoll = myTurn && dice == null && !state.busy
    val movable = if (myTurn && dice != null) {
        (0..3).toSet()
    } else {
        emptySet()
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        gameState.seats.ifEmpty { listOf(SeatColors.RED, SeatColors.GREEN) }.forEach { color ->
            val player = detail.participants.firstOrNull {
                it.seat == color && it.isActivePlayer
            }
            val isTurn = gameState.turn == color
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isTurn) ludoColor(color).copy(alpha = 0.22f)
                        else MiniChatTheme.extra.surfaceMuted,
                    )
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(ludoColor(color)),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = player?.displayName?.split(" ")?.firstOrNull() ?: color,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${gameState.tokensHome(color)}/4 home",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
        }
    }

    LudoBoard(
        seats = gameState.seats,
        tokens = gameState.tokens,
        turnColor = gameState.turn,
        myColor = myColor,
        interactive = myTurn && dice != null && !state.busy,
        movableTokens = movable,
        onTokenTap = { index -> viewModel.moveToken(index) },
    )

    ArenaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        session.isOver -> "Game over · ${gameState.winner ?: session.result ?: ""}"
                        myTurn && dice == null -> "Your turn · roll the dice"
                        myTurn && dice != null -> "Rolled ${dice ?: 0} · tap a token"
                        else -> "${gameState.turn?.replaceFirstChar { it.uppercase() }} is playing"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (gameState.sixes > 0) {
                        "Rolled ${gameState.sixes} six${if (gameState.sixes == 1) "" else "es"} in a row"
                    } else {
                        "Tap a highlighted token to move it"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiniChatColors.YellowPrimary.copy(alpha = 0.22f))
                    .clickable(enabled = canRoll) { viewModel.rollDice() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = diceGlyph(gameState.dice),
                    fontSize = 34.sp,
                    color = MiniChatColors.AmberSecondary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = when {
                    canRoll -> "Roll dice"
                    myTurn -> "Waiting for your move"
                    else -> "Not your turn"
                },
                enabled = canRoll,
                onClick = viewModel::rollDice,
                modifier = Modifier.weight(1f),
            )
            GhostButton(
                text = "Pass",
                onClick = viewModel::passTurn,
                modifier = Modifier.weight(1f),
                enabled = myTurn && dice != null && !state.busy,
            )
        }
    }

    if (detail.events.isNotEmpty()) {
        ArenaCard {
            ArenaSectionLabel("Table talk")
            Spacer(Modifier.height(6.dp))
            detail.events.take(8).forEach { event ->
                Text(
                    text = event.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiniChatTheme.extra.textSecondary,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }

    SpectatorPanel(detail = detail, expanded = false, onToggle = {})

    if (!detail.iAmHost) {
        GhostButton(text = "Leave game", onClick = { viewModel.leaveGame() })
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun ResultCard(detail: GameDetail, onRematch: () -> Unit, busy: Boolean) {
    val session = detail.session
    val winner = detail.participants.firstOrNull { it.userId == session.winnerUserId }
    val title = when {
        session.status == GameStatus.CANCELLED -> "Game cancelled"
        session.result == "draw" -> "Draw"
        winner != null -> "${winner.displayName} won"
        session.result == "aborted" -> "Match aborted"
        else -> "Match finished"
    }
    ArenaCard(fill = MiniChatColors.YellowPrimary.copy(alpha = 0.14f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MiniChatColors.AmberSecondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = buildString {
                        append("Match ${session.matchNo}")
                        session.result?.let { append(" · $it") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            ArenaSmallButton(
                text = if (busy) "…" else "Rematch",
                onClick = onRematch,
            )
        }
        if (detail.results.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            detail.results.take(3).forEach { row ->
                Text(
                    text = "Match ${row.matchNo}: ${row.result}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun InvitePickerSheet(state: GameSessionViewModel.UiState, viewModel: GameSessionViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = viewModel::closeInvitePicker,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = MiniChatColors.AmberSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Invite members",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${state.selectedInvitees.size} selected",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiniChatTheme.extra.textSecondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            if (state.inviteLoading) {
                MiniChatLoader()
            } else if (state.inviteCandidates.isEmpty()) {
                ArenaEmptyState(
                    title = "Everyone is here",
                    body = "Every other member of this group is already in the game.",
                )
            } else {
                Column(modifier = Modifier.height(260.dp)) {
                    LazyColumn {
                        items(state.inviteCandidates, key = { it.userId }) { candidate ->
                            val selected = state.selectedInvitees.contains(candidate.userId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MiniChatColors.YellowPrimary.copy(alpha = 0.16f)
                                        else Color.Transparent,
                                    )
                                    .clickable { viewModel.toggleInvitee(candidate.userId) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MiniChatAvatar(
                                    displayName = candidate.displayName,
                                    username = candidate.username,
                                    avatarUrl = candidate.avatarUrl,
                                    size = 32.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "@${candidate.username}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiniChatTheme.extra.textSecondary,
                                    )
                                }
                                StatusPill(
                                    text = if (selected) "ADDED" else "INVITE",
                                    color = if (selected) MiniChatTheme.extra.success
                                    else MiniChatTheme.extra.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Send invites",
                enabled = state.selectedInvitees.isNotEmpty(),
                loading = state.busy,
                onClick = viewModel::sendInvites,
            )
        }
    }
}

@Composable
private fun ChatSheet(state: GameSessionViewModel.UiState, viewModel: GameSessionViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val detail = state.detail
    ModalBottomSheet(
        onDismissRequest = { viewModel.setChatOpen(false) },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
        ) {
            Text(
                text = "Game chat",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.height(320.dp)) {
                LazyColumn {
                    val lines: List<GameChatLine> = detail?.chat.orEmpty()
                    if (lines.isEmpty()) {
                        item {
                            ArenaEmptyState(
                                title = "Say hello",
                                body = "Chat is separate from the group chat; only people in this game see it.",
                            )
                        }
                    }
                    items(lines, key = { it.id }) { line ->
                        val mine = line.userId == detail?.myUserId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            if (!mine) {
                                MiniChatAvatar(
                                    displayName = line.displayName,
                                    username = "",
                                    avatarUrl = line.avatarUrl,
                                    size = 28.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (mine) MiniChatColors.YellowPrimary.copy(alpha = 0.28f)
                                        else MiniChatTheme.extra.surfaceMuted,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                if (!mine) {
                                    Text(
                                        text = line.displayName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MiniChatColors.AmberSecondary,
                                    )
                                }
                                Text(
                                    text = line.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = line.createdAt?.let { timeOf(it) } ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MiniChatTheme.extra.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    MiniChatTextField(
                        value = state.chatDraft,
                        onValueChange = viewModel::onChatDraft,
                        placeholder = "Message the table",
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MiniChatColors.YellowPrimary)
                        .clickable(enabled = state.chatDraft.isNotBlank() && !state.sendingChat) {
                            viewModel.sendChat()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Send",
                        tint = MiniChatColors.OnYellow,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PromotionDialog(onPick: (String) -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Promote pawn") },
        text = {
            Column {
                listOf("q" to "Queen ♕", "r" to "Rook ♖", "b" to "Bishop ♗", "n" to "Knight ♘")
                    .forEach { (code, label) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(code) }
                                .padding(vertical = 10.dp),
                        )
                    }
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Mirrors `game_tick`: only the side to move loses time, measured from the last move.
 * Purely cosmetic — the server still decides the flag.
 */
private fun displayClock(
    state: GameState,
    white: Boolean,
    active: Boolean,
    lastMoveAt: Instant?,
    nowMs: Long,
): Double {
    val stored = state.clockFor(white)
    if (!active) return stored
    val running = if (state.whiteToMove) white else !white
    if (!running) return stored
    val last = lastMoveAt?.toEpochMilli() ?: return stored
    val elapsed = (nowMs - last).coerceAtLeast(0L) / 1000.0
    return (stored - elapsed).coerceAtLeast(0.0)
}

private fun clockText(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val minutes = total / 60
    val secs = total % 60
    return "%02d:%02d".format(minutes, secs)
}

private fun timeOf(instant: Instant): String =
    DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(instant)

/**
 * Client-side hint only: finds the king of the side to move and reports whether it is attacked.
 * Cosmetic highlight — the server decides legality and checkmate.
 */
private fun kingSquareInCheck(state: GameState): Int? {
    if (state.board.size != 64) return null
    val whiteToMove = state.whiteToMove
    val king = if (whiteToMove) "K" else "k"
    val kingIndex = state.board.indexOf(king)
    if (kingIndex < 0) return null
    return if (isAttacked(state.board, kingIndex, byWhite = !whiteToMove)) kingIndex else null
}

private fun isAttacked(board: List<String>, target: Int, byWhite: Boolean): Boolean {
    val tr = target / 8
    val tc = target % 8
    fun pieceAt(r: Int, c: Int): String? =
        if (r in 0..7 && c in 0..7) board[r * 8 + c].takeIf { it.isNotEmpty() } else null

    fun mine(p: String?): Boolean {
        if (p == null) return false
        return if (byWhite) p == p.uppercase() else p == p.lowercase()
    }

    // Knights
    listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1).forEach { (dr, dc) ->
        if (mine(pieceAt(tr + dr, tc + dc)) && pieceAt(tr + dr, tc + dc)?.lowercase() == "n") return true
    }
    // Pawns
    val pawn = if (byWhite) "P" else "p"
    val pawnRow = if (byWhite) tr + 1 else tr - 1
    listOf(tc - 1, tc + 1).forEach { c ->
        if (pieceAt(pawnRow, c) == pawn) return true
    }
    // King
    for (dr in -1..1) {
        for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val p = pieceAt(tr + dr, tc + dc)
            if (mine(p) && p?.lowercase() == "k") return true
        }
    }
    // Sliding + diagonal
    val directions = listOf(
        -1 to 0, 1 to 0, 0 to -1, 0 to 1,
    )
    directions.forEach { (dr, dc) ->
        var r = tr + dr
        var c = tc + dc
        while (r in 0..7 && c in 0..7) {
            val p = pieceAt(r, c)
            if (p != null) {
                if (mine(p) && (p.lowercase() == "r" || p.lowercase() == "q")) return true
                break
            }
            r += dr
            c += dc
        }
    }
    listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1).forEach { (dr, dc) ->
        var r = tr + dr
        var c = tc + dc
        while (r in 0..7 && c in 0..7) {
            val p = pieceAt(r, c)
            if (p != null) {
                if (mine(p) && (p.lowercase() == "b" || p.lowercase() == "q")) return true
                break
            }
            r += dr
            c += dc
        }
    }
    return false
}
