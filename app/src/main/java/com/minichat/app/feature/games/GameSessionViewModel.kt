package com.minichat.app.feature.games

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minichat.app.core.util.AppResult
import com.minichat.app.domain.model.ChessSquares
import com.minichat.app.domain.model.GameDetail
import com.minichat.app.domain.model.GameType
import com.minichat.app.domain.repository.ChatRepository
import com.minichat.app.domain.repository.GameRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One ViewModel for the lobby, the chess board and the Ludo board.
 *
 * The server is the only source of truth: every action is an RPC, and after each action (plus
 * every Realtime event and a slow heartbeat) the whole snapshot is reloaded. Nothing here tries
 * to guess the rules locally, which is what keeps spectators and out-of-turn players honest.
 */
@HiltViewModel
class GameSessionViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val chatRepository: ChatRepository,
    val voice: GameVoiceController,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val detail: GameDetail? = null,
        val error: String? = null,
        val actionError: String? = null,
        val busy: Boolean = false,
        val chatDraft: String = "",
        val sendingChat: Boolean = false,
        val chatOpen: Boolean = false,
        // chess interaction
        val selectedSquare: Int? = null,
        val pendingPromotion: Pair<String, String>? = null,
        // invite picker
        val showInvitePicker: Boolean = false,
        val inviteCandidates: List<InviteCandidate> = emptyList(),
        val selectedInvitees: Set<String> = emptySet(),
        val inviteLoading: Boolean = false,
    ) {
        val session get() = detail?.session
        val isChess: Boolean get() = session?.gameType == GameType.CHESS
        val isLudo: Boolean get() = session?.gameType == GameType.LUDO
        val myTurnForChess: Boolean
            get() {
                val d = detail ?: return false
                val seat = d.me?.seat ?: return false
                val whiteToMove = d.session.state.whiteToMove
                return d.me?.isActivePlayer == true &&
                    ((seat == "white" && whiteToMove) || (seat == "black" && !whiteToMove))
            }

        val myLudoTurn: Boolean
            get() {
                val d = detail ?: return false
                val me = d.me ?: return false
                return me.isActivePlayer && me.seat == d.session.state.turn
            }
    }

    data class InviteCandidate(
        val userId: String,
        val displayName: String,
        val username: String,
        val avatarUrl: String?,
    )

    val gameId: String = savedStateHandle.get<String>("gameId").orEmpty()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var realtimeJob: Job? = null
    private var tickerJob: Job? = null
    private var loadedAtLeastOnce = false

    init {
        refresh(showSpinner = true)
        observeRealtime()
        startTicker()
    }

    // ---------------------------------------------------------------------
    // Loading
    // ---------------------------------------------------------------------

    fun refresh(showSpinner: Boolean = false) {
        viewModelScope.launch {
            if (showSpinner || !loadedAtLeastOnce) {
                _uiState.update { it.copy(loading = true) }
            }
            when (val result = gameRepository.detail(gameId)) {
                is AppResult.Success -> {
                    loadedAtLeastOnce = true
                    _uiState.update { it.copy(loading = false, detail = result.data, error = null) }
                    if (result.data.session.isOver && voice.isInRoom(gameId)) {
                        voice.leave()
                    }
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
            }
        }
    }

    private fun observeRealtime() {
        realtimeJob?.cancel()
        realtimeJob = viewModelScope.launch {
            gameRepository.changes(gameId).collect {
                delay(180)
                refresh()
            }
        }
    }

    /**
     * Slow heartbeat. It keeps chess clocks honest even if nobody touches the board, expires dead
     * lobbies, and doubles as a safety net when Realtime drops on a flaky network.
     */
    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(TICK_MS)
                val session = _uiState.value.session
                if (session == null) {
                    refresh()
                    continue
                }
                if (session.isActive || session.isLobby) {
                    gameRepository.tick(gameId)
                    refresh()
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Lobby actions
    // ---------------------------------------------------------------------

    fun join() = runAction { gameRepository.join(gameId) }

    fun leaveGame(onLeft: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            val result = gameRepository.leave(gameId)
            if (result is AppResult.Failure) {
                _uiState.update { it.copy(busy = false, actionError = result.message) }
                return@launch
            }
            voice.leave()
            _uiState.update { it.copy(busy = false) }
            onLeft()
        }
    }

    fun toggleReady() {
        val me = _uiState.value.detail?.me ?: return
        runAction { gameRepository.ready(gameId, !me.ready) }
    }

    fun startGame() = runAction { gameRepository.start(gameId) }

    fun cancelGame() = runAction { gameRepository.cancel(gameId) }

    fun rematch() = runAction { gameRepository.rematch(gameId) }

    fun openInvitePicker() {
        viewModelScope.launch {
            _uiState.update { it.copy(showInvitePicker = true, inviteLoading = true) }
            val existing = _uiState.value.detail?.participants?.map { it.userId }?.toSet() ?: emptySet()
            when (val result = chatRepository.members(_uiState.value.detail?.session?.groupId.orEmpty())) {
                is AppResult.Success -> {
                    val me = _uiState.value.detail?.myUserId
                    val candidates = result.data
                        .filter { it.userId != me && it.userId !in existing }
                        .map {
                            InviteCandidate(
                                userId = it.userId,
                                displayName = it.displayName.ifBlank { it.username },
                                username = it.username,
                                avatarUrl = it.avatarUrl,
                            )
                        }
                        .sortedBy { it.displayName.lowercase() }
                    _uiState.update {
                        it.copy(inviteLoading = false, inviteCandidates = candidates)
                    }
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(inviteLoading = false, actionError = result.message)
                }
            }
        }
    }

    fun closeInvitePicker() {
        _uiState.update { it.copy(showInvitePicker = false, selectedInvitees = emptySet()) }
    }

    fun toggleInvitee(userId: String) {
        _uiState.update { state ->
            val selected = if (state.selectedInvitees.contains(userId)) {
                state.selectedInvitees - userId
            } else {
                state.selectedInvitees + userId
            }
            state.copy(selectedInvitees = selected)
        }
    }

    fun cancelInvite(userId: String) {
        viewModelScope.launch {
            when (val result = gameRepository.cancelInvite(gameId, userId)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _uiState.update { it.copy(actionError = result.message) }
            }
            refresh()
        }
    }

    fun sendInvites() {
        val targets = _uiState.value.selectedInvitees.toList()
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            when (val result = gameRepository.invite(gameId, targets)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(busy = false, showInvitePicker = false, selectedInvitees = emptySet())
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(busy = false, actionError = result.message)
                }
            }
            refresh()
        }
    }

    // ---------------------------------------------------------------------
    // Chess
    // ---------------------------------------------------------------------

    /** Tap-to-move: first tap selects one of my pieces, second tap submits the move. */
    fun onSquareTap(index: Int) {
        val state = _uiState.value
        val detail = state.detail ?: return
        val board = detail.session.state.board
        if (board.size != 64) return
        if (detail.session.gameType != GameType.CHESS) return
        if (!state.myTurnForChess) return
        if (state.busy) return

        val piece = board.getOrElse(index) { "" }
        val whiteToMove = detail.session.state.whiteToMove
        val isMine = piece.isNotEmpty() && (piece == piece.uppercase()) == whiteToMove

        val selected = state.selectedSquare
        if (selected != null && selected != index) {
            val from = ChessSquares.nameOf(selected)
            val to = ChessSquares.nameOf(index)
            val moving = board.getOrElse(selected) { "" }
            val isPawn = moving.equals("P", true)
            val lastRank = index / 8 == 0 || index / 8 == 7
            _uiState.update { it.copy(selectedSquare = null) }
            if (isPawn && lastRank) {
                _uiState.update { it.copy(pendingPromotion = from to to) }
            } else {
                submitMove(from, to, null)
            }
            return
        }

        _uiState.update { it.copy(selectedSquare = if (isMine) index else null) }
    }

    fun confirmPromotion(piece: String) {
        val pending = _uiState.value.pendingPromotion ?: return
        _uiState.update { it.copy(pendingPromotion = null) }
        submitMove(pending.first, pending.second, piece.lowercase())
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null) }
    }

    private fun submitMove(from: String, to: String, promotion: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            when (val result = gameRepository.chessMove(gameId, from, to, promotion)) {
                is AppResult.Success -> _uiState.update { it.copy(busy = false) }
                is AppResult.Failure -> _uiState.update {
                    it.copy(busy = false, actionError = result.message)
                }
            }
            refresh()
        }
    }

    fun resign() = runAction { gameRepository.resign(gameId) }

    fun offerDraw() = runAction { gameRepository.offerDraw(gameId) }

    fun respondDraw(accept: Boolean) = runAction { gameRepository.respondDraw(gameId, accept) }

    // ---------------------------------------------------------------------
    // Ludo
    // ---------------------------------------------------------------------

    fun rollDice() = runAction { gameRepository.ludoRoll(gameId) }

    fun moveToken(index: Int) = runAction { gameRepository.ludoMove(gameId, index) }

    fun passTurn() = runAction { gameRepository.ludoPass(gameId) }

    // ---------------------------------------------------------------------
    // Chat + voice
    // ---------------------------------------------------------------------

    fun onChatDraft(value: String) {
        _uiState.update { it.copy(chatDraft = value.take(500)) }
    }

    fun setChatOpen(open: Boolean) {
        _uiState.update { it.copy(chatOpen = open) }
    }

    fun sendChat() {
        val body = _uiState.value.chatDraft.trim()
        if (body.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(sendingChat = true) }
            when (val result = gameRepository.sendChat(gameId, body)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(sendingChat = false, chatDraft = "")
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(sendingChat = false, actionError = result.message)
                }
            }
            refresh()
        }
    }

    fun joinVoice() {
        viewModelScope.launch { voice.join(gameId) }
    }

    fun leaveVoice() {
        viewModelScope.launch { voice.leave() }
    }

    fun toggleMic() {
        viewModelScope.launch { voice.toggleMicrophone() }
    }

    fun toggleSpeaker() = voice.toggleSpeaker()

    fun dismissActionError() {
        _uiState.update { it.copy(actionError = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun runAction(block: suspend () -> AppResult<Unit>) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            when (val result = block()) {
                is AppResult.Success -> _uiState.update { it.copy(busy = false) }
                is AppResult.Failure -> _uiState.update {
                    it.copy(busy = false, actionError = result.message)
                }
            }
            refresh()
        }
    }

    override fun onCleared() {
        realtimeJob?.cancel()
        tickerJob?.cancel()
        // The nav entry is gone: never keep a hot mic behind the user's back.
        if (voice.state.value.inRoom) voice.disconnectNow()
        super.onCleared()
    }

    private companion object {
        const val TICK_MS = 2_500L
    }
}
