package com.minichat.app.domain.model

import java.time.Instant

/** The multiplayer games the arena knows about. Adding a game means adding a value here. */
enum class GameType(val wire: String, val label: String) {
    CHESS("chess", "Chess arena"),
    LUDO("ludo", "Ludo arena"),
    ;

    companion object {
        fun from(wire: String?): GameType = entries.firstOrNull { it.wire == wire } ?: CHESS
    }
}

/** Lifecycle of a session. `active` can host several back-to-back matches. */
object GameStatus {
    const val LOBBY = "lobby"
    const val ACTIVE = "active"
    const val FINISHED = "finished"
    const val CANCELLED = "cancelled"
}

object GameRole {
    const val HOST = "host"
    const val PLAYER = "player"
    const val SPECTATOR = "spectator"
}

object GameMemberStatus {
    const val INVITED = "invited"
    const val JOINED = "joined"
    const val READY = "ready"
    const val PLAYING = "playing"
    const val QUEUED = "queued"
    const val DECLINED = "declined"
    const val LEFT = "left"
}

/** Seat colours used by both games (chess uses white/black, Ludo uses the four colours). */
object SeatColors {
    const val WHITE = "white"
    const val BLACK = "black"
    const val RED = "red"
    const val GREEN = "green"
    const val YELLOW = "yellow"
    const val BLUE = "blue"

    val ludoOrder = listOf(RED, GREEN, YELLOW, BLUE)
}

/**
 * Everything the game screens need about one session, already joined with profiles.
 * Nothing here is authoritative for rules — the server owns the board and the queue.
 */
data class GameSession(
    val id: String,
    val groupId: String,
    val gameType: GameType,
    val title: String,
    val status: String,
    val hostUserId: String,
    val minutes: Int = 10,
    val increment: Int = 0,
    val ludoPlayers: Int = 4,
    val version: Long = 0,
    val matchNo: Int = 1,
    val result: String? = null,
    val winnerUserId: String? = null,
    val currentTurnUserId: String? = null,
    val lastMoveAt: Instant? = null,
    val createdAt: Instant? = null,
    val startedAt: Instant? = null,
    val endedAt: Instant? = null,
    val state: GameState = GameState(),
) {
    val isLobby: Boolean get() = status == GameStatus.LOBBY
    val isActive: Boolean get() = status == GameStatus.ACTIVE
    val isOver: Boolean get() = status == GameStatus.FINISHED || status == GameStatus.CANCELLED
}

/** Parsed `state` jsonb. Chess and Ludo fill different halves of this object. */
data class GameState(
    // chess
    val board: List<String> = emptyList(),
    val turn: String = "w",
    val castling: String = "",
    val enPassant: String? = null,
    val halfmove: Int = 0,
    val fullmove: Int = 1,
    val clocks: Map<String, Double> = emptyMap(),
    val lastFrom: String? = null,
    val lastTo: String? = null,
    val drawOffer: String? = null,
    // ludo
    val seats: List<String> = emptyList(),
    val tokens: Map<String, List<Int>> = emptyMap(),
    val dice: Int? = null,
    val sixes: Int = 0,
    val winner: String? = null,
) {
    val chessReady: Boolean get() = board.size == 64
    val whiteToMove: Boolean get() = turn == "w"

    fun clockFor(white: Boolean): Double =
        clocks[if (white) "w" else "b"] ?: 0.0

    fun tokensOf(color: String): List<Int> =
        tokens[color] ?: List(4) { -1 }

    fun tokenAt(color: String, index: Int): Int = tokensOf(color).getOrElse(index) { -1 }

    fun tokensHome(color: String): Int = tokensOf(color).count { it == 56 }
}

/** One row of `game_participants` joined with the member's profile. */
data class GamePlayer(
    val userId: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String?,
    val role: String,
    val seat: String?,
    val status: String,
    val ready: Boolean = false,
    val queuePosition: Int? = null,
    val joinedAt: Instant? = null,
) {
    val isHost: Boolean get() = role == GameRole.HOST
    val isActivePlayer: Boolean get() = role == GameRole.PLAYER && status == GameMemberStatus.PLAYING
    val isQueued: Boolean get() = status == GameMemberStatus.QUEUED
    val isInvited: Boolean get() = status == GameMemberStatus.INVITED
    val handle: String get() = if (username.isBlank()) "" else "@$username"
}

data class GameMove(
    val moveNo: Int,
    val matchNo: Int,
    val fromSquare: String?,
    val toSquare: String?,
    val promotion: String?,
    val notation: String,
    val userId: String,
    val createdAt: Instant? = null,
)

data class GameEventLine(
    val id: Long,
    val kind: String,
    val body: String,
    val createdAt: Instant? = null,
)

data class GameChatLine(
    val id: Long,
    val userId: String,
    val body: String,
    val displayName: String,
    val avatarUrl: String?,
    val createdAt: Instant? = null,
)

data class GameResultRow(
    val matchNo: Int,
    val result: String,
    val winnerUserId: String?,
    val endedAt: Instant? = null,
)

/** The full payload of `game_detail(p_game_id)`. */
data class GameDetail(
    val session: GameSession,
    val groupTitle: String,
    val host: GamePlayer?,
    val participants: List<GamePlayer>,
    val moves: List<GameMove>,
    val events: List<GameEventLine>,
    val chat: List<GameChatLine>,
    val results: List<GameResultRow>,
    val myUserId: String,
    val myRole: String,
    val myStatus: String,
) {
    val activePlayers: List<GamePlayer> get() = participants.filter { it.isActivePlayer }
        .sortedBy { seatOrder(it.seat) }

    val queue: List<GamePlayer> get() = participants.filter { it.isQueued }
        .sortedBy { it.queuePosition ?: Int.MAX_VALUE }

    val spectators: List<GamePlayer> get() = participants.filter {
        it.role == GameRole.SPECTATOR && !it.isQueued && !it.isInvited
    }

    val invited: List<GamePlayer> get() = participants.filter { it.isInvited }

    fun playerBySeat(seat: String): GamePlayer? = participants.firstOrNull { it.seat == seat && it.isActivePlayer }

    val whitePlayer: GamePlayer? get() = playerBySeat(SeatColors.WHITE)
    val blackPlayer: GamePlayer? get() = playerBySeat(SeatColors.BLACK)

    val currentTurnPlayer: GamePlayer?
        get() = participants.firstOrNull { it.userId == session.currentTurnUserId }

    val me: GamePlayer? get() = participants.firstOrNull { it.userId == myUserId }

    val amSeatedPlayer: Boolean get() = me?.isActivePlayer == true

    val amNextChallenger: Boolean get() = queue.firstOrNull()?.userId == myUserId

    val iAmHost: Boolean get() = session.hostUserId == myUserId

    val canStart: Boolean
        get() = iAmHost && session.isLobby &&
            participants.count { !it.isInvited && it.status != GameMemberStatus.LEFT } >= 2

    private fun seatOrder(seat: String?): Int = when (seat) {
        SeatColors.WHITE, SeatColors.RED -> 0
        SeatColors.BLACK, SeatColors.GREEN -> 1
        SeatColors.YELLOW -> 2
        SeatColors.BLUE -> 3
        else -> 9
    }
}

/** A row of `game_list(group_id)` — cheap enough to render in a list. */
data class GameSummary(
    val id: String,
    val gameType: GameType,
    val title: String,
    val status: String,
    val hostUserId: String,
    val joinedCount: Int,
    val playerCount: Int,
    val queueCount: Int,
    val seats: List<GamePlayer>,
    val myStatus: String?,
    val myRole: String?,
    val matchNo: Int,
    val result: String?,
    val winnerUserId: String?,
    val createdAt: Instant?,
    val startedAt: Instant? = null,
    val endedAt: Instant? = null,
    val minutes: Int = 10,
) {
    val isLobby: Boolean get() = status == GameStatus.LOBBY
    val isActive: Boolean get() = status == GameStatus.ACTIVE
    val isOver: Boolean get() = status == GameStatus.FINISHED || status == GameStatus.CANCELLED
    val iAmIn: Boolean get() = myStatus != null && myStatus != GameMemberStatus.LEFT &&
        myStatus != GameMemberStatus.DECLINED

    /** Real elapsed time of the finished match, in whole minutes. */
    val durationMinutes: Int?
        get() {
            val start = startedAt ?: return null
            val end = endedAt ?: return null
            val seconds = java.time.Duration.between(start, end).seconds
            return if (seconds <= 0) null else (seconds / 60).toInt().coerceAtLeast(1)
        }
}

/** Pending invite for the signed-in user. */
data class GameInvite(
    val invitationId: String,
    val gameId: String,
    val gameType: GameType,
    val title: String,
    val gameStatus: String,
    val groupId: String,
    val groupTitle: String,
    val hostId: String?,
    val hostName: String,
    val hostAvatarUrl: String?,
    val joinedCount: Int,
)

data class GameStats(
    val played: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val chessPlayed: Int = 0,
    val chessWins: Int = 0,
    val ludoPlayed: Int = 0,
    val ludoWins: Int = 0,
    val recent: List<GameResultRow> = emptyList(),
) {
    val winRate: Int get() = if (played == 0) 0 else (wins * 100) / played
    val chessWinRate: Int get() = if (chessPlayed == 0) 0 else (chessWins * 100) / chessPlayed
}

/** Short-lived LiveKit token for a game's isolated voice room (`game_<id>`). */
data class GameVoiceToken(
    val url: String,
    val token: String,
    val room: String,
)

/** A parsed square ("e4") paired with its zero-based index on the board jsonb array. */
object ChessSquares {
    fun indexOf(square: String?): Int? {
        if (square == null || square.length < 2) return null
        val file = square[0].lowercaseChar()
        val rank = square[1]
        if (file !in 'a'..'h' || rank !in '1'..'8') return null
        return (8 - rank.digitToInt()) * 8 + (file - 'a')
    }

    fun nameOf(index: Int): String {
        val file = 'a' + (index % 8)
        val rank = 8 - (index / 8)
        return "$file$rank"
    }

    val files = listOf("a", "b", "c", "d", "e", "f", "g", "h")
    val ranks = listOf("8", "7", "6", "5", "4", "3", "2", "1")
}
