package com.minichat.app.data.dto

import com.minichat.app.core.util.TimeFormat
import com.minichat.app.domain.model.ChessSquares
import com.minichat.app.domain.model.GameChatLine
import com.minichat.app.domain.model.GameDetail
import com.minichat.app.domain.model.GameEventLine
import com.minichat.app.domain.model.GameInvite
import com.minichat.app.domain.model.GameMove
import com.minichat.app.domain.model.GamePlayer
import com.minichat.app.domain.model.GameResultRow
import com.minichat.app.domain.model.GameSession
import com.minichat.app.domain.model.GameState
import com.minichat.app.domain.model.GameStats
import com.minichat.app.domain.model.GameSummary
import com.minichat.app.domain.model.GameType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// ---------------------------------------------------------------------------
// Wire models for the `game_*` RPCs. Everything is defaulted so a missing
// column can never crash the app.
// ---------------------------------------------------------------------------

@Serializable
data class GameSessionDto(
    val id: String = "",
    @SerialName("group_id") val groupId: String = "",
    @SerialName("game_type") val gameType: String = "chess",
    val title: String = "",
    val status: String = "lobby",
    @SerialName("host_user_id") val hostUserId: String = "",
    val settings: JsonObject? = null,
    val state: JsonObject? = null,
    val version: Long = 1,
    @SerialName("match_no") val matchNo: Int = 1,
    val result: String? = null,
    @SerialName("winner_user_id") val winnerUserId: String? = null,
    @SerialName("current_turn_user_id") val currentTurnUserId: String? = null,
    @SerialName("last_move_at") val lastMoveAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
)

@Serializable
data class GamePlayerDto(
    @SerialName("user_id") val userId: String = "",
    val role: String = "spectator",
    val seat: String? = null,
    val status: String = "joined",
    val ready: Boolean = false,
    @SerialName("joined_at") val joinedAt: String? = null,
    @SerialName("display_name") val displayName: String = "",
    val username: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("queue_position") val queuePosition: Int? = null,
)

@Serializable
data class GameMoveDto(
    @SerialName("move_no") val moveNo: Int = 0,
    @SerialName("match_no") val matchNo: Int = 0,
    @SerialName("from_sq") val fromSquare: String? = null,
    @SerialName("to_sq") val toSquare: String? = null,
    val promotion: String? = null,
    val notation: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class GameEventDto(
    val id: Long = 0,
    val kind: String = "system",
    val body: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class GameChatDto(
    val id: Long = 0,
    @SerialName("user_id") val userId: String = "",
    val body: String = "",
    @SerialName("display_name") val displayName: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class GameResultDto(
    @SerialName("match_no") val matchNo: Int = 0,
    val result: String = "",
    @SerialName("winner_user_id") val winnerUserId: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
)

@Serializable
data class GameDetailDto(
    val game: GameSessionDto = GameSessionDto(),
    @SerialName("my_user_id") val myUserId: String = "",
    @SerialName("my_role") val myRole: String = "none",
    @SerialName("my_status") val myStatus: String = "none",
    @SerialName("group_title") val groupTitle: String = "",
    val host: GamePlayerDto? = null,
    val participants: List<GamePlayerDto> = emptyList(),
    val moves: List<GameMoveDto> = emptyList(),
    val events: List<GameEventDto> = emptyList(),
    val chat: List<GameChatDto> = emptyList(),
    val results: List<GameResultDto> = emptyList(),
)

@Serializable
data class GameSummaryDto(
    val id: String = "",
    @SerialName("game_type") val gameType: String = "chess",
    val title: String = "",
    val status: String = "lobby",
    @SerialName("host_user_id") val hostUserId: String = "",
    val settings: JsonObject? = null,
    @SerialName("match_no") val matchNo: Int = 1,
    val result: String? = null,
    @SerialName("winner_user_id") val winnerUserId: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("joined_count") val joinedCount: Int = 0,
    @SerialName("player_count") val playerCount: Int = 0,
    @SerialName("queue_count") val queueCount: Int = 0,
    val seats: List<GamePlayerDto> = emptyList(),
    @SerialName("my_status") val myStatus: String? = null,
    @SerialName("my_role") val myRole: String? = null,
)

@Serializable
data class GameInviteDto(
    @SerialName("invitation_id") val invitationId: String = "",
    @SerialName("game_id") val gameId: String = "",
    val status: String = "pending",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("game_type") val gameType: String = "chess",
    val title: String = "",
    @SerialName("game_status") val gameStatus: String = "lobby",
    @SerialName("group_id") val groupId: String = "",
    @SerialName("group_title") val groupTitle: String = "",
    @SerialName("host_name") val hostName: String = "",
    @SerialName("host_avatar") val hostAvatar: String? = null,
    @SerialName("host_id") val hostId: String? = null,
    @SerialName("joined_count") val joinedCount: Int = 0,
)

@Serializable
data class GameStatsDto(
    val played: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    @SerialName("chess_played") val chessPlayed: Int = 0,
    @SerialName("chess_wins") val chessWins: Int = 0,
    @SerialName("ludo_played") val ludoPlayed: Int = 0,
    @SerialName("ludo_wins") val ludoWins: Int = 0,
    val recent: List<GameResultDto> = emptyList(),
)

@Serializable
data class GameVoiceTokenDto(
    val url: String = "",
    val token: String = "",
    val room: String = "",
    val error: String? = null,
    val message: String? = null,
)

// ---------------------------------------------------------------------------
// Mapping
// ---------------------------------------------------------------------------

private fun JsonObject?.text(key: String): String? =
    this?.get(key)?.let { element ->
        if (element is JsonNull) null else element.asPrimitiveContent()
    }

private fun kotlinx.serialization.json.JsonElement.asPrimitiveContent(): String? =
    (this as? JsonPrimitive)?.contentOrNull

private fun JsonObject?.int(key: String): Int? = text(key)?.toDoubleOrNull()?.toInt()

private fun JsonObject?.long(key: String): Long? = text(key)?.toDoubleOrNull()?.toLong()

private fun JsonObject?.bool(key: String): Boolean? = text(key)?.toBooleanStrictOrNull()

private fun JsonObject?.strings(key: String): List<String> =
    (this?.get(key) as? JsonArray)?.mapNotNull { it.asPrimitiveContent() } ?: emptyList()

/** Parses the `state` jsonb into the shared [GameState]. Never throws. */
fun parseGameState(raw: JsonObject?): GameState {
    if (raw == null) return GameState()

    val board = raw.strings("board")
    val clocks = raw["clocks"] as? JsonObject
    val tokens = raw["tokens"] as? JsonObject
    val lastMove = raw["last_move"] as? JsonObject

    return GameState(
        board = board,
        turn = raw.text("turn") ?: "w",
        castling = raw.text("castling").orEmpty(),
        enPassant = raw.text("ep"),
        halfmove = raw.int("halfmove") ?: 0,
        fullmove = raw.int("fullmove") ?: 1,
        clocks = clocks?.mapValues { (_, value) -> value.asPrimitiveContent()?.toDoubleOrNull() ?: 0.0 }
            ?: emptyMap(),
        lastFrom = lastMove.text("from"),
        lastTo = lastMove.text("to"),
        drawOffer = raw.text("draw_offer"),
        seats = raw.strings("seats"),
        tokens = tokens?.mapValues { (_, value) ->
            (value as? JsonArray)?.mapNotNull { it.asPrimitiveContent()?.toIntOrNull() } ?: emptyList()
        } ?: emptyMap(),
        dice = raw.int("dice"),
        sixes = raw.int("sixes") ?: 0,
        winner = raw.text("winner"),
    )
}

fun GameSessionDto.toDomain(): GameSession {
    val settings = this.settings
    return GameSession(
        id = id,
        groupId = groupId,
        gameType = GameType.from(gameType),
        title = title.ifBlank { GameType.from(gameType).label },
        status = status,
        hostUserId = hostUserId,
        minutes = settings.int("minutes") ?: 10,
        increment = settings.int("increment") ?: 0,
        ludoPlayers = settings.int("players") ?: 4,
        version = version,
        matchNo = matchNo,
        result = result,
        winnerUserId = winnerUserId,
        currentTurnUserId = currentTurnUserId,
        lastMoveAt = TimeFormat.parse(lastMoveAt),
        createdAt = TimeFormat.parse(createdAt),
        startedAt = TimeFormat.parse(startedAt),
        endedAt = TimeFormat.parse(endedAt),
        state = parseGameState(state),
    )
}

fun GamePlayerDto.toDomain(): GamePlayer = GamePlayer(
    userId = userId,
    displayName = displayName.ifBlank { username.ifBlank { "Player" } },
    username = username,
    avatarUrl = avatarUrl,
    role = role,
    seat = seat,
    status = status,
    ready = ready,
    queuePosition = queuePosition,
    joinedAt = TimeFormat.parse(joinedAt),
)

fun GameMoveDto.toDomain(): GameMove = GameMove(
    moveNo = moveNo,
    matchNo = matchNo,
    fromSquare = fromSquare,
    toSquare = toSquare,
    promotion = promotion,
    notation = notation.ifBlank {
        val from = fromSquare.orEmpty()
        val to = toSquare.orEmpty()
        if (from.isNotBlank() && to.isNotBlank()) from + to else ""
    },
    userId = userId,
    createdAt = TimeFormat.parse(createdAt),
)

fun GameEventDto.toDomain(): GameEventLine = GameEventLine(
    id = id,
    kind = kind,
    body = body,
    createdAt = TimeFormat.parse(createdAt),
)

fun GameChatDto.toDomain(): GameChatLine = GameChatLine(
    id = id,
    userId = userId,
    body = body,
    displayName = displayName.ifBlank { "Player" },
    avatarUrl = avatarUrl,
    createdAt = TimeFormat.parse(createdAt),
)

fun GameResultDto.toDomain(): GameResultRow = GameResultRow(
    matchNo = matchNo,
    result = result,
    winnerUserId = winnerUserId,
    endedAt = TimeFormat.parse(endedAt),
)

fun GameDetailDto.toDomain(): GameDetail = GameDetail(
    session = game.toDomain(),
    groupTitle = groupTitle.ifBlank { "Group" },
    host = host?.toDomain(),
    participants = participants.map { it.toDomain() },
    moves = moves.map { it.toDomain() },
    events = events.map { it.toDomain() },
    chat = chat.map { it.toDomain() },
    results = results.map { it.toDomain() },
    myUserId = myUserId,
    myRole = myRole,
    myStatus = myStatus,
)

fun GameSummaryDto.toDomain(): GameSummary = GameSummary(
    id = id,
    gameType = GameType.from(gameType),
    title = title.ifBlank { GameType.from(gameType).label },
    status = status,
    hostUserId = hostUserId,
    joinedCount = joinedCount,
    playerCount = playerCount,
    queueCount = queueCount,
    seats = seats.map { it.toDomain() },
    myStatus = myStatus,
    myRole = myRole,
    matchNo = matchNo,
    result = result,
    winnerUserId = winnerUserId,
    createdAt = TimeFormat.parse(createdAt),
    startedAt = TimeFormat.parse(startedAt),
    endedAt = TimeFormat.parse(endedAt),
    minutes = settings.int("minutes") ?: 10,
)

fun GameInviteDto.toDomain(): GameInvite = GameInvite(
    invitationId = invitationId,
    gameId = gameId,
    gameType = GameType.from(gameType),
    title = title.ifBlank { GameType.from(gameType).label },
    gameStatus = gameStatus,
    groupId = groupId,
    groupTitle = groupTitle.ifBlank { "Group" },
    hostId = hostId,
    hostName = hostName.ifBlank { "Someone" },
    hostAvatarUrl = hostAvatar,
    joinedCount = joinedCount,
)

fun GameStatsDto.toDomain(): GameStats = GameStats(
    played = played,
    wins = wins,
    losses = losses,
    draws = draws,
    chessPlayed = chessPlayed,
    chessWins = chessWins,
    ludoPlayed = ludoPlayed,
    ludoWins = ludoWins,
    recent = recent.map { it.toDomain() },
)

/** Client-side helper used by the chess board to translate taps into wire moves. */
fun squarePair(fromIndex: Int, toIndex: Int): Pair<String, String> =
    ChessSquares.nameOf(fromIndex) to ChessSquares.nameOf(toIndex)
