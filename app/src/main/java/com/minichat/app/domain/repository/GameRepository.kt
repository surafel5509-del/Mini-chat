package com.minichat.app.domain.repository

import com.minichat.app.core.util.AppResult
import com.minichat.app.domain.model.GameDetail
import com.minichat.app.domain.model.GameInvite
import com.minichat.app.domain.model.GameStats
import com.minichat.app.domain.model.GameSummary
import com.minichat.app.domain.model.GameType
import com.minichat.app.domain.model.GameVoiceToken
import kotlinx.coroutines.flow.Flow

/**
 * The multiplayer arena. Every mutation is an RPC that re-validates the caller on the server:
 * the client never writes game tables directly and never decides the outcome of a match.
 */
interface GameRepository {

    /** Sessions of one group (lobby, running and finished), newest first. */
    suspend fun games(groupId: String): AppResult<List<GameSummary>>

    /** Authoritative snapshot used by the lobby, the chess board and the Ludo board. */
    suspend fun detail(gameId: String): AppResult<GameDetail>

    suspend fun create(
        groupId: String,
        type: GameType,
        minutes: Int = 10,
        increment: Int = 3,
        ludoPlayers: Int = 4,
        title: String? = null,
        inviteIds: List<String> = emptyList(),
    ): AppResult<String>

    suspend fun invite(gameId: String, userIds: List<String>): AppResult<Unit>

    /** Host withdraws a pending invite before the guest answers. */
    suspend fun cancelInvite(gameId: String, userId: String): AppResult<Unit>

    /** Accept or decline an invitation; accepting lands the user in the exact game invited to. */
    suspend fun respond(invitationId: String, accept: Boolean): AppResult<Unit>

    suspend fun join(gameId: String): AppResult<Unit>
    suspend fun leave(gameId: String): AppResult<Unit>
    suspend fun ready(gameId: String, ready: Boolean): AppResult<Unit>
    suspend fun start(gameId: String): AppResult<Unit>
    suspend fun cancel(gameId: String): AppResult<Unit>
    suspend fun rematch(gameId: String): AppResult<Unit>

    /** Heartbeat: expires dead lobbies and enforces chess clocks server-side. */
    suspend fun tick(gameId: String): AppResult<Unit>

    // Chess ------------------------------------------------------------------
    suspend fun chessMove(
        gameId: String,
        from: String,
        to: String,
        promotion: String? = null,
    ): AppResult<Unit>

    suspend fun resign(gameId: String): AppResult<Unit>
    suspend fun offerDraw(gameId: String): AppResult<Unit>
    suspend fun respondDraw(gameId: String, accept: Boolean): AppResult<Unit>

    // Ludo -------------------------------------------------------------------
    suspend fun ludoRoll(gameId: String): AppResult<Unit>
    suspend fun ludoMove(gameId: String, token: Int): AppResult<Unit>
    suspend fun ludoPass(gameId: String): AppResult<Unit>

    // Social -----------------------------------------------------------------
    suspend fun sendChat(gameId: String, body: String): AppResult<Unit>
    suspend fun invitations(): AppResult<List<GameInvite>>
    suspend fun stats(userId: String? = null): AppResult<GameStats>

    /** Server-issued LiveKit token scoped to `game_<gameId>` only. */
    suspend fun voiceToken(gameId: String): AppResult<GameVoiceToken>

    /** Emits whenever anything about this session changes (RLS-scoped Realtime). */
    fun changes(gameId: String): Flow<Unit>

    /** Emits when a new invite for me arrives. */
    fun invitationSignals(): Flow<Unit>
}
