package com.minichat.app.data.repository

import android.util.Log
import com.minichat.app.core.util.AppResult
import com.minichat.app.core.util.safeCall
import com.minichat.app.data.dto.GameDetailDto
import com.minichat.app.data.dto.GameInviteDto
import com.minichat.app.data.dto.GameSessionDto
import com.minichat.app.data.dto.GameStatsDto
import com.minichat.app.data.dto.GameSummaryDto
import com.minichat.app.data.dto.GameVoiceTokenDto
import com.minichat.app.data.dto.toDomain
import com.minichat.app.domain.model.GameDetail
import com.minichat.app.domain.model.GameInvite
import com.minichat.app.domain.model.GameStats
import com.minichat.app.domain.model.GameSummary
import com.minichat.app.domain.model.GameType
import com.minichat.app.domain.model.GameVoiceToken
import com.minichat.app.domain.repository.GameRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameRepositoryImpl @Inject constructor(
    private val client: SupabaseClient,
    private val json: Json,
) : GameRepository {

    // ---------------------------------------------------------------------
    // Reads
    // ---------------------------------------------------------------------

    override suspend fun games(groupId: String): AppResult<List<GameSummary>> = safeCall {
        val raw = client.postgrest.rpc(
            function = "game_list",
            parameters = buildJsonObject { put("p_group_id", groupId) },
        ).data
        json.decodeFromString<List<GameSummaryDto>>(raw.trim()).map { it.toDomain() }
    }

    override suspend fun detail(gameId: String): AppResult<GameDetail> = safeCall {
        val raw = client.postgrest.rpc(
            function = "game_detail",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        ).data
        val dto = json.decodeFromString<GameDetailDto>(raw.trim())
        if (dto.game.id.isBlank()) error("This game is no longer available.")
        dto.toDomain()
    }

    override suspend fun invitations(): AppResult<List<GameInvite>> = safeCall {
        val raw = client.postgrest.rpc(
            function = "game_invitations_for_me",
            parameters = buildJsonObject { },
        ).data
        json.decodeFromString<List<GameInviteDto>>(raw.trim()).map { it.toDomain() }
    }

    override suspend fun stats(userId: String?): AppResult<GameStats> = safeCall {
        val raw = client.postgrest.rpc(
            function = "game_stats",
            parameters = buildJsonObject {
                if (userId != null) put("p_user_id", userId)
            },
        ).data
        json.decodeFromString<GameStatsDto>(raw.trim()).toDomain()
    }

    // ---------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------

    override suspend fun create(
        groupId: String,
        type: GameType,
        minutes: Int,
        increment: Int,
        ludoPlayers: Int,
        title: String?,
        inviteIds: List<String>,
    ): AppResult<String> = safeCall {
        val raw = client.postgrest.rpc(
            function = "game_create",
            parameters = buildJsonObject {
                put("p_group_id", groupId)
                put("p_game_type", type.wire)
                put("p_settings", buildJsonObject {
                    if (type == GameType.CHESS) {
                        put("minutes", minutes)
                        put("increment", increment)
                    } else {
                        put("players", ludoPlayers)
                    }
                })
                title?.trim()?.takeIf { it.isNotEmpty() }?.let { put("p_title", it) }
                put("p_invite_ids", buildJsonArray {
                    inviteIds.distinct().forEach { add(JsonPrimitive(it)) }
                })
            },
        ).data
        val session = json.decodeFromString<GameSessionDto>(raw.trim())
        if (session.id.isBlank()) error("The game couldn't be created.")
        session.id
    }

    override suspend fun invite(gameId: String, userIds: List<String>): AppResult<Unit> = safeCall {
        if (userIds.isEmpty()) return@safeCall
        client.postgrest.rpc(
            function = "game_invite",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_user_ids", buildJsonArray { userIds.distinct().forEach { add(JsonPrimitive(it)) } })
            },
        )
        Unit
    }

    override suspend fun cancelInvite(gameId: String, userId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_invite_cancel",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_user_id", userId)
            },
        )
        Unit
    }

    override suspend fun respond(invitationId: String, accept: Boolean): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_respond",
            parameters = buildJsonObject {
                put("p_invitation_id", invitationId)
                put("p_accept", accept)
            },
        )
        Unit
    }

    override suspend fun join(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_join",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun leave(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_leave",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun ready(gameId: String, ready: Boolean): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_ready",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_ready", ready)
            },
        )
        Unit
    }

    override suspend fun start(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_start",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun cancel(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_cancel",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun rematch(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_rematch",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun tick(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_tick",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    // ---------------------------------------------------------------------
    // Chess
    // ---------------------------------------------------------------------

    override suspend fun chessMove(
        gameId: String,
        from: String,
        to: String,
        promotion: String?,
    ): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "chess_move",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_from", from)
                put("p_to", to)
                put("p_promotion", promotion ?: "q")
            },
        )
        Unit
    }

    override suspend fun resign(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "chess_resign",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun offerDraw(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "chess_offer_draw",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun respondDraw(gameId: String, accept: Boolean): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "chess_respond_draw",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_accept", accept)
            },
        )
        Unit
    }

    // ---------------------------------------------------------------------
    // Ludo
    // ---------------------------------------------------------------------

    override suspend fun ludoRoll(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "ludo_roll",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    override suspend fun ludoMove(gameId: String, token: Int): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "ludo_move",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_token", token)
            },
        )
        Unit
    }

    override suspend fun ludoPass(gameId: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "ludo_pass",
            parameters = buildJsonObject { put("p_game_id", gameId) },
        )
        Unit
    }

    // ---------------------------------------------------------------------
    // Social + voice
    // ---------------------------------------------------------------------

    override suspend fun sendChat(gameId: String, body: String): AppResult<Unit> = safeCall {
        client.postgrest.rpc(
            function = "game_chat_send",
            parameters = buildJsonObject {
                put("p_game_id", gameId)
                put("p_body", body)
            },
        )
        Unit
    }

    override suspend fun voiceToken(gameId: String): AppResult<GameVoiceToken> = safeCall {
        val response = client.functions.invoke(
            function = LIVEKIT_FUNCTION,
            body = buildJsonObject { put("game_id", gameId) },
        )
        val payload = response.bodyAsText()
        if (response.status.value !in 200..299) {
            val message = runCatching {
                val dto = json.decodeFromString<GameVoiceTokenDto>(payload)
                dto.message ?: dto.error
            }.getOrNull()
            error(
                when (message) {
                    "game_finished" -> "This game is over, the voice room is closed."
                    "forbidden" -> "You need to be in this game to join its voice room."
                    "calling_not_configured" -> "Voice isn't configured for this project yet."
                    else -> message ?: "We couldn't open the game voice room."
                },
            )
        }
        val dto = json.decodeFromString<GameVoiceTokenDto>(payload)
        if (dto.token.isBlank() || dto.url.isBlank()) error("We couldn't open the game voice room.")
        GameVoiceToken(url = dto.url, token = dto.token, room = dto.room)
    }

    // ---------------------------------------------------------------------
    // Realtime
    // ---------------------------------------------------------------------

    override fun changes(gameId: String): Flow<Unit> = channelFlow {
        val channel = client.channel("game:$gameId")
        val tables = listOf(
            "game_sessions",
            "game_participants",
            "game_queue",
            "game_moves",
            "game_events",
            "game_chat_messages",
        )
        for (table in tables) {
            channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") { this.table = table }
                .catch { Log.w(TAG, "game realtime update failed", it) }
                .onEach { trySend(Unit) }
                .launchIn(this)
            channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") { this.table = table }
                .catch { Log.w(TAG, "game realtime insert failed", it) }
                .onEach { trySend(Unit) }
                .launchIn(this)
            channel.postgresChangeFlow<PostgresAction.Delete>(schema = "public") { this.table = table }
                .catch { Log.w(TAG, "game realtime delete failed", it) }
                .onEach { trySend(Unit) }
                .launchIn(this)
        }
        try {
            channel.subscribe()
        } catch (error: Throwable) {
            Log.w(TAG, "could not subscribe to game channel", error)
        }
        try {
            awaitClose { }
        } finally {
            withContext(NonCancellable) {
                runCatching { client.realtime.removeChannel(channel) }
            }
        }
    }

    override fun invitationSignals(): Flow<Unit> = channelFlow {
        val channel = client.channel("game-invites")
        channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") { table = "game_invitations" }
            .catch { Log.w(TAG, "invite stream failed", it) }
            .onEach { trySend(Unit) }
            .launchIn(this)
        channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") { table = "game_invitations" }
            .catch { Log.w(TAG, "invite stream failed", it) }
            .onEach { trySend(Unit) }
            .launchIn(this)
        try {
            channel.subscribe()
        } catch (error: Throwable) {
            Log.w(TAG, "could not subscribe to invite channel", error)
        }
        try {
            awaitClose { }
        } finally {
            withContext(NonCancellable) {
                runCatching { client.realtime.removeChannel(channel) }
            }
        }
    }

    private companion object {
        const val TAG = "GameRepository"
        const val LIVEKIT_FUNCTION = "livekit-token"
    }
}
