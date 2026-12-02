package com.minichat.app.feature.games

import com.minichat.app.core.di.ApplicationScope
import com.minichat.app.core.util.AppResult
import com.minichat.app.data.livekit.LiveKitRoomManager
import com.minichat.app.domain.repository.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Game voice rooms on top of the *existing* LiveKit stack.
 *
 * One room per game (`game_<game_id>`), minted by the same `livekit-token` function the calls use,
 * so there is no second backend and no duplicated credentials. The controller keeps the room alive
 * while the user moves between the lobby, the board and the chat panel, and only disconnects when
 * they leave the game or the game itself ends.
 */
@Singleton
class GameVoiceController @Inject constructor(
    private val repository: GameRepository,
    private val roomManager: LiveKitRoomManager,
    @ApplicationScope private val appScope: CoroutineScope,
) {

    data class State(
        val gameId: String? = null,
        val joining: Boolean = false,
        val connected: Boolean = false,
        val connecting: Boolean = false,
        val reconnecting: Boolean = false,
        val micEnabled: Boolean = false,
        val speakerOn: Boolean = true,
        val error: String? = null,
        val peers: Map<String, LiveKitRoomManager.RemotePeer> = emptyMap(),
    ) {
        val participantCount: Int get() = peers.size + if (connected) 1 else 0
        val speakingIds: Set<String> get() = peers.filterValues { it.speaking }.keys
        val inRoom: Boolean get() = joining || connected || connecting
    }

    private data class Meta(
        val gameId: String? = null,
        val joining: Boolean = false,
        val error: String? = null,
    )

    private val meta = MutableStateFlow(Meta())

    val state: StateFlow<State> = combine(meta, roomManager.state) { local, room ->
        State(
            gameId = local.gameId,
            joining = local.joining,
            connected = room.connection == LiveKitRoomManager.Connection.Connected,
            connecting = room.connection == LiveKitRoomManager.Connection.Connecting || local.joining,
            reconnecting = room.connection == LiveKitRoomManager.Connection.Reconnecting,
            micEnabled = room.microphoneEnabled,
            speakerOn = room.speakerOn,
            error = local.error ?: room.error,
            peers = room.peers,
        )
    }.stateIn(appScope, SharingStarted.Eagerly, State())

    /** Explicit user consent happens in the UI (permission + "Join voice"), never automatically. */
    suspend fun join(gameId: String) {
        val room = roomManager.state.value
        if (room.connection == LiveKitRoomManager.Connection.Connected && room.roomName == "game_$gameId") {
            meta.update { it.copy(gameId = gameId, joining = false, error = null) }
            runCatching { roomManager.setMicrophoneEnabled(true) }
            return
        }

        meta.update { it.copy(gameId = gameId, joining = true, error = null) }
        when (val result = repository.voiceToken(gameId)) {
            is AppResult.Success -> {
                roomManager.connect(
                    url = result.data.url,
                    token = result.data.token,
                    roomName = result.data.room,
                    video = false,
                )
                val connected = roomManager.state.value.connection == LiveKitRoomManager.Connection.Connected
                meta.update {
                    it.copy(
                        joining = false,
                        error = if (connected) null else roomManager.state.value.error,
                    )
                }
                if (connected) {
                    runCatching { roomManager.setMicrophoneEnabled(true) }
                }
            }

            is AppResult.Failure -> meta.update { it.copy(joining = false, error = result.message) }
        }
    }

    /** Used when the game screen is really gone (nav back / app closing the session). */
    fun disconnectNow() {
        appScope.launch { leave() }
    }

    suspend fun leave() {
        runCatching { roomManager.disconnect() }
        meta.update { it.copy(gameId = null, joining = false, error = null) }
    }

    suspend fun toggleMicrophone() {
        val enabled = roomManager.state.value.microphoneEnabled
        runCatching { roomManager.setMicrophoneEnabled(!enabled) }
    }

    /** Re-publishes the mic after a permission prompt or an activity resume. */
    suspend fun enableMicrophone() {
        runCatching { roomManager.setMicrophoneEnabled(true) }
    }

    fun toggleSpeaker() {
        val on = roomManager.state.value.speakerOn
        roomManager.setSpeakerOn(!on)
    }

    fun dismissError() {
        meta.update { it.copy(error = null) }
    }

    fun isInRoom(gameId: String): Boolean {
        val room = roomManager.state.value
        return room.connection == LiveKitRoomManager.Connection.Connected && room.roomName == "game_$gameId"
    }
}
