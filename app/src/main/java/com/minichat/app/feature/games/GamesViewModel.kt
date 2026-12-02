package com.minichat.app.feature.games

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minichat.app.core.util.AppResult
import com.minichat.app.domain.model.GameInvite
import com.minichat.app.domain.model.GameMemberStatus
import com.minichat.app.domain.model.GameStats
import com.minichat.app.domain.model.GameStatus
import com.minichat.app.domain.model.GameSummary
import com.minichat.app.domain.model.GameType
import com.minichat.app.domain.repository.AuthRepository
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

/** The games hub of one group: running sessions, lobbies, history, invites and the create sheet. */
@HiltViewModel
class GamesViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    data class Member(
        val userId: String,
        val displayName: String,
        val username: String,
        val avatarUrl: String?,
    )

    data class CreateForm(
        val open: Boolean = false,
        val type: GameType = GameType.CHESS,
        val minutes: Int = 10,
        val increment: Int = 3,
        val ludoPlayers: Int = 4,
        val title: String = "",
        val selected: Set<String> = emptySet(),
        val submitting: Boolean = false,
    )

    data class UiState(
        val loading: Boolean = true,
        val groupTitle: String = "",
        val games: List<GameSummary> = emptyList(),
        val invites: List<GameInvite> = emptyList(),
        val stats: GameStats = GameStats(),
        val error: String? = null,
        val actionError: String? = null,
        val members: List<Member> = emptyList(),
        val form: CreateForm = CreateForm(),
        val busyGameId: String? = null,
    ) {
        val active: List<GameSummary> get() = games.filter { it.status == GameStatus.ACTIVE }
        val lobbies: List<GameSummary> get() = games.filter { it.status == GameStatus.LOBBY }
        val history: List<GameSummary>
            get() = games.filter { it.status == GameStatus.FINISHED || it.status == GameStatus.CANCELLED }
        val isEmpty: Boolean get() = !loading && games.isEmpty() && invites.isEmpty()
    }

    val groupId: String = savedStateHandle.get<String>("groupId").orEmpty()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null

    init {
        refresh(showSpinner = true)
        loadStats()
        observeInvites()
        startPolling()
    }

    fun refresh(showSpinner: Boolean = false) {
        viewModelScope.launch {
            if (showSpinner) _uiState.update { it.copy(loading = true) }
            when (val result = gameRepository.games(groupId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(loading = false, games = result.data, error = null)
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(loading = false, error = result.message)
                }
            }
            if (_uiState.value.groupTitle.isBlank()) {
                when (val conversation = chatRepository.loadConversation(groupId)) {
                    is AppResult.Success -> conversation.data?.let { summary ->
                        _uiState.update { it.copy(groupTitle = summary.displayName) }
                    }

                    is AppResult.Failure -> Unit
                }
            }
            loadInvites()
        }
    }

    private fun loadInvites() {
        viewModelScope.launch {
            when (val result = gameRepository.invitations()) {
                is AppResult.Success -> _uiState.update { state ->
                    state.copy(
                        invites = result.data.filter { invite ->
                            invite.gameStatus == GameStatus.LOBBY || invite.gameStatus == GameStatus.ACTIVE
                        },
                    )
                }

                is AppResult.Failure -> Unit
            }
        }
    }

    private fun loadStats() {
        viewModelScope.launch {
            when (val result = gameRepository.stats()) {
                is AppResult.Success -> _uiState.update { it.copy(stats = result.data) }
                is AppResult.Failure -> Unit
            }
        }
    }

    fun loadMembers() {
        if (_uiState.value.members.isNotEmpty()) return
        viewModelScope.launch {
            when (val result = chatRepository.members(groupId)) {
                is AppResult.Success -> {
                    val me = authRepository.currentUserId()
                    val members = result.data
                        .filter { it.userId != me }
                        .map {
                        Member(
                            userId = it.userId,
                            displayName = it.displayName.ifBlank { it.username },
                            username = it.username,
                            avatarUrl = it.avatarUrl,
                        )
                    }.sortedBy { it.displayName.lowercase() }
                    _uiState.update { it.copy(members = members) }
                }

                is AppResult.Failure -> Unit
            }
        }
    }

    private fun observeInvites() {
        viewModelScope.launch {
            gameRepository.invitationSignals().collect {
                delay(150)
                loadInvites()
                refresh()
            }
        }
    }

    /** Invites and lobbies change from other devices; a slow poll keeps the list honest. */
    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                delay(8_000)
                refresh()
            }
        }
    }

    // ---------------------------------------------------------------------
    // Create sheet
    // ---------------------------------------------------------------------

    fun openCreate(type: GameType = GameType.CHESS) {
        loadMembers()
        _uiState.update { it.copy(form = it.form.copy(open = true, type = type)) }
    }

    fun closeCreate() {
        _uiState.update { it.copy(form = it.form.copy(open = false)) }
    }

    fun setCreateType(type: GameType) {
        _uiState.update { it.copy(form = it.form.copy(type = type)) }
    }

    fun setMinutes(minutes: Int) {
        _uiState.update { it.copy(form = it.form.copy(minutes = minutes)) }
    }

    fun setIncrement(increment: Int) {
        _uiState.update { it.copy(form = it.form.copy(increment = increment)) }
    }

    fun setLudoPlayers(players: Int) {
        _uiState.update { it.copy(form = it.form.copy(ludoPlayers = players)) }
    }

    fun setTitle(title: String) {
        _uiState.update { it.copy(form = it.form.copy(title = title.take(60))) }
    }

    fun toggleInvitee(userId: String) {
        _uiState.update { state ->
            val selected = if (state.form.selected.contains(userId)) {
                state.form.selected - userId
            } else {
                state.form.selected + userId
            }
            state.copy(form = state.form.copy(selected = selected))
        }
    }

    fun createGame(onCreated: (String) -> Unit) {
        val form = _uiState.value.form
        if (form.submitting) return
        _uiState.update { it.copy(form = it.form.copy(submitting = true)) }
        viewModelScope.launch {
            val result = gameRepository.create(
                groupId = groupId,
                type = form.type,
                minutes = form.minutes,
                increment = form.increment,
                ludoPlayers = form.ludoPlayers,
                title = form.title.ifBlank { null },
                inviteIds = form.selected.toList(),
            )
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            form = CreateForm(),
                            actionError = null,
                        )
                    }
                    refresh()
                    onCreated(result.data)
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(
                        form = it.form.copy(submitting = false),
                        actionError = result.message,
                    )
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Invites + join
    // ---------------------------------------------------------------------

    fun acceptInvite(invite: GameInvite, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyGameId = invite.gameId) }
            when (val result = gameRepository.respond(invite.invitationId, true)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busyGameId = null) }
                    loadInvites()
                    refresh()
                    onJoined(invite.gameId)
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(busyGameId = null, actionError = result.message)
                }
            }
        }
    }

    fun declineInvite(invite: GameInvite) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyGameId = invite.gameId) }
            gameRepository.respond(invite.invitationId, false)
            _uiState.update { it.copy(busyGameId = null) }
            loadInvites()
            refresh()
        }
    }

    fun joinGame(game: GameSummary, onJoined: (String) -> Unit) {
        if (game.myStatus != null && game.myStatus != GameMemberStatus.LEFT &&
            game.myStatus != GameMemberStatus.DECLINED
        ) {
            onJoined(game.id)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyGameId = game.id) }
            when (val result = gameRepository.join(game.id)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busyGameId = null) }
                    refresh()
                    onJoined(game.id)
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(busyGameId = null, actionError = result.message)
                }
            }
        }
    }

    fun dismissActionError() {
        _uiState.update { it.copy(actionError = null) }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }
}
