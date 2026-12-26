package com.cherryblossomdev.greywire.ui.screens

import com.cherryblossomdev.greywire.data.PushNotifications
import androidx.compose.runtime.DisposableEffect
import com.cherryblossomdev.greywire.network.ChatSocketEvent
import com.cherryblossomdev.greywire.network.SocketState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import com.cherryblossomdev.greywire.data.ModerationRepository
import com.cherryblossomdev.greywire.data.FriendsRepository
import com.cherryblossomdev.greywire.network.FriendUser
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.platform.LocalContext
import com.cherryblossomdev.greywire.data.ChatMediaException
import com.cherryblossomdev.greywire.data.prepareChatMedia
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.cherryblossomdev.greywire.ui.components.ChatImage
import com.cherryblossomdev.greywire.ui.components.ChatVideoTile
import com.cherryblossomdev.greywire.ui.components.ImageViewerDialog
import com.cherryblossomdev.greywire.ui.components.VideoPlayerDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.ChatRepository
import com.cherryblossomdev.greywire.network.ChatMessage
import com.cherryblossomdev.greywire.network.ChatRoom
import com.cherryblossomdev.greywire.network.RoomInvite
import com.cherryblossomdev.greywire.ui.components.CountBadge
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireSectionPicker
import com.cherryblossomdev.greywire.ui.components.GreywireTabFrame
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.InitialAvatar
import com.cherryblossomdev.greywire.ui.components.LoadingFill
import com.cherryblossomdev.greywire.ui.components.SectionOption
import com.cherryblossomdev.greywire.ui.components.countLabel
import com.cherryblossomdev.greywire.ui.components.readableWidth
import com.cherryblossomdev.greywire.ui.components.formatTime
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// The Chat tab (roadmap 2.7): the Greywire community's rooms and the user's
// direct messages. A room opens inside the tab (the bottom bar stays), as on
// iOS. Messages load and send over REST; while a room is open, new, edited
// and deleted messages arrive live over Socket.IO (SocketManager).

enum class ChatSection { Rooms, Messages }

data class ChatUiState(
    val rooms: List<ChatRoom> = emptyList(),
    val dms: List<ChatRoom> = emptyList(),
    val section: ChatSection = ChatSection.Rooms,
    /** The room or conversation being shown, if any. */
    val openRoom: ChatRoom? = null,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false,
    /** Rooms the user has been invited to. */
    val invites: List<RoomInvite> = emptyList(),
    /** Whether the user may create rooms (the create_room permission, as on the web). */
    val canCreateRoom: Boolean = false,
    /** The "Add a room" list is open: discoverable rooms, and default rooms the user left. */
    val showAddRoom: Boolean = false,
    val discoverable: List<ChatRoom>? = null,
    /** A room or invite being joined, accepted or declined (its buttons wait). */
    val busyRoomId: Int? = null,
    val roomsError: String? = null,
    /** The create-a-room dialog is open. */
    val creatingRoom: Boolean = false,
    val roomFormBusy: Boolean = false,
    val roomFormError: String? = null
)

class ChatViewModel(private val repository: ChatRepository) : ViewModel() {

    private var checkedCreatePermission = false

    fun toggleAddRoom() {
        val open = !_uiState.value.showAddRoom
        _uiState.value = _uiState.value.copy(showAddRoom = open, roomsError = null)
        if (open) loadDiscoverable()
    }

    private fun loadDiscoverable() {
        viewModelScope.launch {
            when (val result = repository.getDiscoverable()) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(discoverable = result.data)
                is AuthResult.Error -> roomsFailed(result)
            }
        }
    }

    /** Runs a join, accept or decline for [roomId]; on success [onDone], then the lists reload. */
    private fun <T> roomCall(roomId: Int, call: suspend () -> AuthResult<T>, onDone: (T) -> Unit = {}) {
        if (_uiState.value.busyRoomId != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyRoomId = roomId, roomsError = null)
            when (val result = call()) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(busyRoomId = null)
                    onDone(result.data)
                    load(quiet = true)
                }
                is AuthResult.Error -> roomsFailed(result)
            }
        }
    }

    private fun roomsFailed(error: AuthResult.Error) {
        _uiState.value = _uiState.value.copy(
            busyRoomId = null,
            roomsError = error.message,
            sessionExpired = error.unauthorized
        )
    }

    /** Adds a room from the "Add a room" list and opens it. */
    fun join(room: ChatRoom) = roomCall(room.id, { repository.joinRoom(room.id) }) { joined ->
        _uiState.value = _uiState.value.copy(
            discoverable = _uiState.value.discoverable?.filterNot { it.id == room.id },
            showAddRoom = false
        )
        open(joined)
    }

    fun acceptInvite(invite: RoomInvite) = roomCall(invite.roomId, { repository.acceptInvite(invite.roomId) }) { room ->
        _uiState.value = _uiState.value.copy(invites = _uiState.value.invites.filterNot { it.roomId == invite.roomId })
        open(room)
    }

    fun declineInvite(invite: RoomInvite) = roomCall(invite.roomId, { repository.declineInvite(invite.roomId) }) {
        _uiState.value = _uiState.value.copy(invites = _uiState.value.invites.filterNot { it.roomId == invite.roomId })
    }

    fun startCreateRoom() {
        _uiState.value = _uiState.value.copy(creatingRoom = true, roomFormBusy = false, roomFormError = null)
    }

    fun dismissCreateRoom() {
        if (_uiState.value.roomFormBusy) return
        _uiState.value = _uiState.value.copy(creatingRoom = false, roomFormError = null)
    }

    /** Creates a room (the creator is its owner and first member) and opens it. */
    fun createRoom(name: String, description: String) {
        if (_uiState.value.roomFormBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(roomFormBusy = true, roomFormError = null)
            when (val result = repository.createRoom(name, description)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(creatingRoom = false, roomFormBusy = false)
                    open(result.data)
                }
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    roomFormBusy = false,
                    roomFormError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState

    fun selectSection(section: ChatSection) {
        _uiState.value = _uiState.value.copy(section = section)
    }

    fun open(room: ChatRoom) {
        _uiState.value = _uiState.value.copy(openRoom = room)
    }

    /** Back from a room: reload, so unread counts and last messages are current. */
    fun close() {
        _uiState.value = _uiState.value.copy(openRoom = null)
        load()
    }

    private var liveJob: Job? = null
    private var refreshJob: Job? = null

    /**
     * While the Chat tab is on screen: connects the socket, and when a new
     * message arrives in any of the user's rooms or DMs (chat_badge_update),
     * quietly reloads the lists so unread counts and last messages stay current.
     */
    fun startLive() {
        if (liveJob != null) return
        repository.socket.connect()
        liveJob = viewModelScope.launch {
            repository.socket.events.filter { it is ChatSocketEvent.BadgeUpdate }.collect {
                // An open room keeps itself current; the list reloads on Back
                if (_uiState.value.openRoom != null) return@collect
                refreshJob?.cancel()
                refreshJob = viewModelScope.launch {
                    delay(500) // several messages at once reload once
                    load(quiet = true)
                }
            }
        }
    }

    fun stopLive() {
        liveJob?.cancel()
        liveJob = null
        refreshJob?.cancel()
    }

    fun onSessionExpired() {
        _uiState.value = _uiState.value.copy(sessionExpired = true)
    }

    /** [quiet] reloads without the refresh spinner (for live updates). */
    fun load(quiet: Boolean = false) {
        viewModelScope.launch {
            if (!quiet) _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val rooms = async { repository.getRooms() }
            val dms = async { repository.getDms() }
            val unread = async { repository.getUnreadSummary() }
            val invites = async { repository.getInvites() }
            if (!checkedCreatePermission) {
                checkedCreatePermission = true
                launch {
                    // Ask first, then copy: copying first would write back a stale state
                    val canCreate = repository.canCreateRoom()
                    _uiState.value = _uiState.value.copy(canCreateRoom = canCreate)
                }
            }
            val results = listOf(rooms.await(), dms.await())
            // Unread counts are extra: if they fail, the rooms still show
            val unreadByRoom = (unread.await() as? AuthResult.Success)?.data
                ?.associate { it.id to it.unreadCount }
            // Awaited before the state is read below: the permission check can
            // finish meanwhile, and its update mustn't be overwritten
            val invitesResult = invites.await()

            if (results.any { it is AuthResult.Error && it.unauthorized }) {
                _uiState.value = _uiState.value.copy(isLoading = false, sessionExpired = true)
                return@launch
            }
            val state = _uiState.value
            _uiState.value = state.copy(
                rooms = (rooms.await() as? AuthResult.Success)?.data?.rooms
                    ?.map { room -> unreadByRoom?.let { room.copy(unreadCount = it[room.id] ?: 0) } ?: room }
                    ?: state.rooms,
                dms = (dms.await() as? AuthResult.Success)?.data?.dms ?: state.dms,
                // Invites are extra too
                invites = (invitesResult as? AuthResult.Success)?.data ?: state.invites,
                isLoading = false,
                hasLoaded = true,
                errorMessage = results.filterIsInstance<AuthResult.Error>().firstOrNull()?.message
            )
        }
    }
}

data class ChatRoomUiState(
    /** Oldest first, as the backend sends them. */
    val messages: List<ChatMessage> = emptyList(),
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isSending: Boolean = false,
    val draft: String = "",
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false,
    /** Handles of others typing in the room right now. */
    val typing: List<String> = emptyList(),
    /** A photo or video being sent: "Sending photo…" or "Sending video…". */
    val uploading: String? = null,
    /** The message being edited, deleted or reported (its dialog is open). */
    val action: MessageAction? = null,
    val actionBusy: Boolean = false,
    val actionError: String? = null,
    /** A short note after an action, such as a report sent. */
    val notice: String? = null,
    /** The room as last loaded or saved (its name changes after an edit). */
    val room: ChatRoom? = null,
    /** A room dialog from the top bar's menu. */
    val roomDialog: RoomDialog? = null,
    val roomDialogBusy: Boolean = false,
    val roomDialogError: String? = null,
    /** The user left or deleted the room: the screen goes back to the list. */
    val closed: Boolean = false,
    /** Inviting: the user's friends, people found by a search, and who's been invited just now. */
    val friends: List<FriendUser>? = null,
    val inviteQuery: String = "",
    val found: List<FriendUser> = emptyList(),
    val invitedIds: Set<Int> = emptySet(),
    val inviteMessage: String? = null
)

enum class RoomDialog { Edit, Delete, Leave, Invite }

/** Something done to one message from its long-press menu. */
sealed interface MessageAction {
    val message: ChatMessage
    data class Edit(override val message: ChatMessage) : MessageAction
    data class Delete(override val message: ChatMessage) : MessageAction
    data class Report(override val message: ChatMessage) : MessageAction
}

class ChatRoomViewModel(
    private val repository: ChatRepository,
    private val moderation: ModerationRepository,
    private val friendsRepository: FriendsRepository,
    val room: ChatRoom
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatRoomUiState(room = room))

    /** Group rooms get the top bar's menu; direct messages don't. */
    val isGroupRoom: Boolean get() = !room.isDirectMessage

    /** The owner invites, edits and deletes; others (and the owner can't) leave. */
    val isOwner: Boolean get() = repository.isOwner(room)

    fun openRoomDialog(dialog: RoomDialog) {
        _uiState.value = _uiState.value.copy(
            roomDialog = dialog,
            roomDialogBusy = false,
            roomDialogError = null,
            inviteQuery = "",
            found = emptyList(),
            inviteMessage = null
        )
        if (dialog == RoomDialog.Invite && _uiState.value.friends == null) loadFriends()
    }

    fun dismissRoomDialog() {
        if (_uiState.value.roomDialogBusy) return
        _uiState.value = _uiState.value.copy(roomDialog = null, roomDialogError = null)
    }

    private fun <T> roomDialogCall(call: suspend () -> AuthResult<T>, onDone: (T) -> Unit) {
        if (_uiState.value.roomDialogBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(roomDialogBusy = true, roomDialogError = null)
            when (val result = call()) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(roomDialogBusy = false)
                    onDone(result.data)
                }
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    roomDialogBusy = false,
                    roomDialogError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    fun saveRoom(name: String, description: String) = roomDialogCall({ repository.updateRoom(room.id, name, description) }) { saved ->
        // Keep what the list knew that the answer might not repeat
        _uiState.value = _uiState.value.copy(room = (_uiState.value.room ?: room).copy(name = saved.name, description = saved.description), roomDialog = null)
    }

    fun confirmDeleteRoom() = roomDialogCall({ repository.deleteRoom(room.id) }) {
        _uiState.value = _uiState.value.copy(roomDialog = null, closed = true)
    }

    fun confirmLeaveRoom() = roomDialogCall({ repository.leaveRoom(room.id) }) {
        _uiState.value = _uiState.value.copy(roomDialog = null, closed = true)
    }

    /**
     * The people to offer first: friends, then anyone with a friend request
     * either way (Find leaves all of these out, so they'd be unreachable).
     */
    private fun loadFriends() {
        viewModelScope.launch {
            val friends = async { friendsRepository.getFriends() }
            val requests = async { friendsRepository.getRequests() }
            val sent = async { friendsRepository.getSent() }
            val friendsResult = friends.await()
            val people = buildList {
                (friendsResult as? AuthResult.Success)?.data?.friends?.let(::addAll)
                (requests.await() as? AuthResult.Success)?.data?.requests?.let(::addAll)
                (sent.await() as? AuthResult.Success)?.data?.sent?.let(::addAll)
            }.distinctBy { it.id }
            val error = friendsResult as? AuthResult.Error
            _uiState.value = _uiState.value.copy(
                friends = people,
                roomDialogError = error?.message,
                sessionExpired = error?.unauthorized == true
            )
        }
    }

    private var findJob: Job? = null

    /**
     * Filters the friends list as the user types, and from 2 characters also
     * searches everyone else on Greywire (the Friends tab's Find, which leaves
     * friends out).
     */
    fun updateInviteQuery(query: String) {
        _uiState.value = _uiState.value.copy(inviteQuery = query, inviteMessage = null, roomDialogError = null)
        findJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.value = _uiState.value.copy(found = emptyList())
            return
        }
        findJob = viewModelScope.launch {
            delay(300)
            val result = friendsRepository.find(trimmed)
            if (result is AuthResult.Success && _uiState.value.inviteQuery.trim() == trimmed) {
                _uiState.value = _uiState.value.copy(found = result.data.users)
            }
        }
    }

    fun invite(person: FriendUser) = roomDialogCall({ repository.inviteToRoom(room.id, person.id) }) {
        _uiState.value = _uiState.value.copy(
            invitedIds = _uiState.value.invitedIds + person.id,
            inviteMessage = "Invited ${person.handle}."
        )
    }
    val uiState: StateFlow<ChatRoomUiState> = _uiState

    private var liveJob: Job? = null

    fun mediaHttpClient() = repository.mediaHttpClient()

    fun isMine(message: ChatMessage) = repository.isMine(message)

    fun startAction(action: MessageAction) {
        _uiState.value = _uiState.value.copy(action = action, actionBusy = false, actionError = null, notice = null)
    }

    fun dismissAction() {
        if (_uiState.value.actionBusy) return
        _uiState.value = _uiState.value.copy(action = null, actionError = null)
    }

    /** Runs the open action's call, then closes its dialog and applies [onDone], or shows the error in the dialog. */
    private fun <T> runAction(call: suspend (ChatMessage) -> AuthResult<T>, onDone: (ChatRoomUiState, ChatMessage, T) -> ChatRoomUiState) {
        val action = _uiState.value.action ?: return
        if (_uiState.value.actionBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(actionBusy = true, actionError = null)
            when (val result = call(action.message)) {
                is AuthResult.Success -> _uiState.value = onDone(
                    _uiState.value.copy(action = null, actionBusy = false),
                    action.message,
                    result.data
                )
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    actionBusy = false,
                    actionError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    fun saveEdit(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        runAction({ repository.editMessage(room.id, it.id, trimmed) }) { state, _, edited ->
            state.copy(messages = state.messages.map { if (it.id == edited.id) edited else it })
        }
    }

    fun confirmDelete() = runAction({ repository.deleteMessage(room.id, it.id) }) { state, message, _ ->
        state.copy(messages = state.messages.filterNot { it.id == message.id })
    }

    /** The backend hides a reported message from everyone, so it leaves the list here too. */
    fun submitReport(reason: String) = runAction({ moderation.flagChatMessage(it.id, reason) }) { state, message, _ ->
        state.copy(
            messages = state.messages.filterNot { it.id == message.id },
            notice = "Thanks. The message was reported and is hidden while a moderator reviews it."
        )
    }

    // Typing: whether we've told the room we're typing, the job that says
    // we've stopped after a pause, and one expiry per person typing (in case
    // their "stopped" never arrives).
    private var sentTyping = false
    private var typingStopJob: Job? = null
    private val typingExpiry = mutableMapOf<String, Job>()

    /**
     * Joins the room's live updates while it's on screen (see ChatRoomScreen).
     * After a reconnect it reloads the newest messages, in case any were missed.
     */
    fun startLive() {
        if (liveJob != null) return
        val socket = repository.socket
        socket.joinRoom(room.id)
        liveJob = viewModelScope.launch {
            launch {
                socket.events.filter { it.roomId == room.id }.collect { event ->
                    when (event) {
                        is ChatSocketEvent.NewMessage -> {
                            addMessages(listOf(event.message))
                            event.message.handle?.let { setTypist(it, false) }
                            repository.markRead(room.id)
                        }
                        is ChatSocketEvent.Typing -> setTypist(event.handle, event.isTyping)
                        // The room list's business; an open room has its messages already
                        is ChatSocketEvent.BadgeUpdate -> Unit
                        is ChatSocketEvent.MessageEdited -> _uiState.value = _uiState.value.copy(
                            messages = _uiState.value.messages.map { if (it.id == event.message.id) event.message else it }
                        )
                        is ChatSocketEvent.MessageDeleted -> _uiState.value = _uiState.value.copy(
                            messages = _uiState.value.messages.filterNot { it.id == event.messageId }
                        )
                    }
                }
            }
            launch {
                // Skips the state at the start: the room has just loaded
                var first = true
                socket.state.collect { state ->
                    if (state == SocketState.Connected && !first) catchUp()
                    first = false
                }
            }
        }
    }

    fun stopLive() {
        stopTyping()
        liveJob?.cancel()
        liveJob = null
        typingExpiry.values.forEach { it.cancel() }
        typingExpiry.clear()
        _uiState.value = _uiState.value.copy(typing = emptyList())
        repository.socket.leaveRoom(room.id)
    }

    private fun setTypist(handle: String, typing: Boolean) {
        typingExpiry.remove(handle)?.cancel()
        val others = _uiState.value.typing - handle
        if (typing) {
            typingExpiry[handle] = viewModelScope.launch {
                delay(TYPING_EXPIRY_MS)
                typingExpiry.remove(handle)
                _uiState.value = _uiState.value.copy(typing = _uiState.value.typing - handle)
            }
        }
        _uiState.value = _uiState.value.copy(typing = if (typing) others + handle else others)
    }

    /** Says we're typing while the draft changes, and that we've stopped after a pause. */
    private fun onDraftChanged(text: String) {
        if (text.isBlank()) {
            stopTyping()
            return
        }
        if (!sentTyping) {
            sentTyping = true
            repository.socket.setTyping(room.id, true)
        }
        typingStopJob?.cancel()
        typingStopJob = viewModelScope.launch {
            delay(TYPING_PAUSE_MS)
            stopTyping()
        }
    }

    private fun stopTyping() {
        typingStopJob?.cancel()
        typingStopJob = null
        if (sentTyping) {
            sentTyping = false
            repository.socket.setTyping(room.id, false)
        }
    }

    /** Adds messages not already shown (a sent message also arrives over the socket), in id order. */
    private fun addMessages(new: List<ChatMessage>) {
        val current = _uiState.value.messages
        val ids = current.mapTo(HashSet()) { it.id }
        val added = new.filterNot { it.id in ids }
        if (added.isEmpty()) return
        _uiState.value = _uiState.value.copy(messages = (current + added).sortedBy { it.id })
    }

    private suspend fun catchUp() {
        val result = repository.getMessages(room.id)
        if (result is AuthResult.Success) addMessages(result.data.messages)
    }

    fun updateDraft(text: String) {
        _uiState.value = _uiState.value.copy(draft = text, errorMessage = null)
        onDraftChanged(text)
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = repository.getMessages(room.id)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        // In id order, as live messages are added: the backend sorts by
                        // created_at, which ties for messages sent in the same second
                        messages = result.data.messages.sortedBy { it.id },
                        hasMore = result.data.hasMore,
                        isLoading = false
                    )
                    repository.markRead(room.id)
                }
                is AuthResult.Error -> fail(result)
            }
        }
    }

    fun loadEarlier() {
        val state = _uiState.value
        val oldest = state.messages.firstOrNull()?.createdAt ?: return
        if (state.isLoadingMore || !state.hasMore) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingMore = true, errorMessage = null)
            when (val result = repository.getMessages(room.id, before = oldest)) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(
                    messages = (result.data.messages + _uiState.value.messages).distinctBy { it.id }.sortedBy { it.id },
                    hasMore = result.data.hasMore,
                    isLoadingMore = false
                )
                is AuthResult.Error -> fail(result)
            }
        }
    }

    fun send() {
        val state = _uiState.value
        val text = state.draft.trim()
        if (text.isEmpty() || state.isSending) return
        stopTyping()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, errorMessage = null)
            when (val result = repository.sendMessage(room.id, text)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(draft = "", isSending = false)
                    addMessages(listOf(result.data))
                }
                is AuthResult.Error -> fail(result)
            }
        }
    }

    /**
     * Sends a picked photo or video. Photos are shrunk first (off the main
     * thread); a video is streamed from the file as it uploads.
     */
    fun sendMedia(resolver: ContentResolver, uri: Uri, isVideo: Boolean) {
        if (_uiState.value.uploading != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                uploading = if (isVideo) "Sending video…" else "Sending photo…",
                errorMessage = null
            )
            val media = try {
                withContext(Dispatchers.IO) { prepareChatMedia(resolver, uri, isVideo) }
            } catch (e: ChatMediaException) {
                _uiState.value = _uiState.value.copy(uploading = null, errorMessage = e.message)
                return@launch
            }
            when (val result = repository.sendMedia(room.id, media)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(uploading = null)
                    addMessages(listOf(result.data))
                }
                is AuthResult.Error -> fail(result)
            }
        }
    }

    private fun fail(error: AuthResult.Error) {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            isLoadingMore = false,
            isSending = false,
            uploading = null,
            sessionExpired = error.unauthorized,
            errorMessage = error.message
        )
    }
}

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    repository: ChatRepository,
    moderationRepository: ModerationRepository,
    friendsRepository: FriendsRepository,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.load() }
    DisposableEffect(viewModel) {
        viewModel.startLive()
        onDispose { viewModel.stopLive() }
    }
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }
    // "Message" on Friends, or a tapped notification: open that conversation
    val pending by repository.pendingOpen.collectAsState()
    LaunchedEffect(pending) {
        pending?.let {
            repository.pendingOpen.value = null
            viewModel.selectSection(if (it.isDirectMessage) ChatSection.Messages else ChatSection.Rooms)
            viewModel.open(it)
        }
    }

    val openRoom = uiState.openRoom
    if (openRoom != null) {
        BackHandler(onBack = viewModel::close)
        val roomViewModel = remember(openRoom.id) { ChatRoomViewModel(repository, moderationRepository, friendsRepository, openRoom) }
        ChatRoomScreen(roomViewModel, onBack = viewModel::close, onSessionExpired = viewModel::onSessionExpired)
    } else {
        ChatListScreen(uiState, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatListScreen(uiState: ChatUiState, viewModel: ChatViewModel) {
    GreywireTabFrame(
        title = "Chat",
        testTag = "chat-screen",
        header = {
            GreywireSectionPicker(
                options = listOf(
                    SectionOption(ChatSection.Rooms, "Rooms", badge = uiState.rooms.sumOf { it.unreadCount ?: 0 } + uiState.invites.size, testTag = "chat-section-rooms"),
                    SectionOption(ChatSection.Messages, "Messages", badge = uiState.dms.size, testTag = "chat-section-messages")
                ),
                selected = uiState.section,
                onSelect = viewModel::selectSection
            )
        }
    ) {
        if (!uiState.hasLoaded && uiState.isLoading) {
            LoadingFill()
            return@GreywireTabFrame
        }
        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = viewModel::load,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .readableWidth()
                    .padding(16.dp)
            ) {
                uiState.errorMessage?.let { ErrorText(it, Modifier.testTag("chat-error")) }
                when (uiState.section) {
                    ChatSection.Rooms -> {
                        RoomInvitesSection(
                            invites = uiState.invites,
                            busyRoomId = uiState.busyRoomId,
                            onAccept = viewModel::acceptInvite,
                            onDecline = viewModel::declineInvite
                        )
                        if (uiState.rooms.isEmpty()) {
                            EmptyStateCard(
                                "No chat rooms yet",
                                "Add a room below to chat with other musicians."
                            )
                        } else {
                            Eyebrow(countLabel(uiState.rooms.size, "room"))
                            Spacer(Modifier.height(2.dp))
                            uiState.rooms.forEach { room ->
                                ChatRow(
                                    room = room,
                                    subtitle = room.description,
                                    avatar = { InitialAvatar(room.displayName, icon = Icons.Outlined.Forum) },
                                    testTag = "chat-room-${room.id}",
                                    onClick = { viewModel.open(room) }
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        uiState.roomsError?.let {
                            ErrorText(it, Modifier.testTag("rooms-action-error"))
                            Spacer(Modifier.height(8.dp))
                        }
                        AddRoomSection(
                            showList = uiState.showAddRoom,
                            discoverable = uiState.discoverable,
                            busyRoomId = uiState.busyRoomId,
                            canCreate = uiState.canCreateRoom,
                            onToggle = viewModel::toggleAddRoom,
                            onJoin = viewModel::join,
                            onCreate = viewModel::startCreateRoom
                        )
                    }
                    ChatSection.Messages -> if (uiState.dms.isEmpty()) {
                        EmptyStateCard("No messages yet", "Start a conversation with a friend from the Friends tab.")
                    } else {
                        Eyebrow(countLabel(uiState.dms.size, "conversation"))
                        Spacer(Modifier.height(2.dp))
                        uiState.dms.forEach { dm ->
                            ChatRow(
                                room = dm,
                                subtitle = dm.lastMessage,
                                avatar = { InitialAvatar(dm.displayName) },
                                testTag = "chat-dm-${dm.id}",
                                onClick = { viewModel.open(dm) }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
    if (uiState.creatingRoom) {
        RoomFormDialog(
            title = "Create a room",
            saveLabel = "Create",
            initialName = "",
            initialDescription = "",
            descriptionRequired = true,
            busy = uiState.roomFormBusy,
            error = uiState.roomFormError,
            onSave = viewModel::createRoom,
            onDismiss = viewModel::dismissCreateRoom
        )
    }
}

@Composable
private fun ChatRow(
    room: ChatRoom,
    subtitle: String?,
    avatar: @Composable () -> Unit,
    testTag: String,
    onClick: () -> Unit
) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            avatar()
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(room.displayName, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GreywireMuted, maxLines = 1)
                }
            }
            val unread = room.unreadCount ?: 0
            if (unread > 0) {
                Spacer(Modifier.width(8.dp))
                CountBadge(unread)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GreywireMuted)
        }
    }
}

@Composable
private fun ChatRoomScreen(viewModel: ChatRoomViewModel, onBack: () -> Unit, onSessionExpired: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    var viewing by remember { mutableStateOf<MediaView?>(null) }

    LaunchedEffect(Unit) { viewModel.load() }
    val context = LocalContext.current
    DisposableEffect(viewModel) {
        viewModel.startLive()
        // No notifications for the room on screen
        PushNotifications.roomShown(context, viewModel.room.id)
        onDispose {
            viewModel.stopLive()
            PushNotifications.roomHidden(viewModel.room.id)
        }
    }
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }
    // Left or deleted: back to the list, which reloads
    LaunchedEffect(uiState.closed) {
        if (uiState.closed) onBack()
    }
    // Follow the newest message (on load and after sending), not when earlier ones are prepended
    val newestId = uiState.messages.lastOrNull()?.id
    LaunchedEffect(newestId) {
        if (uiState.messages.isNotEmpty()) listState.animateScrollToItem(uiState.messages.size)
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("chat-room-screen")) {
        GreywireTopBar(
            title = (uiState.room ?: viewModel.room).displayName,
            onBack = onBack,
            actions = if (viewModel.isGroupRoom) {
                { RoomMenuButton(isOwner = viewModel.isOwner, onSelect = viewModel::openRoomDialog) }
            } else null
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (uiState.isLoading && uiState.messages.isEmpty()) {
                LoadingFill()
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize().readableWidth()
                ) {
                    item(key = "earlier") {
                        if (uiState.hasMore) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (uiState.isLoadingMore) {
                                    CircularProgressIndicator(Modifier.size(20.dp), color = GreywireCopper, strokeWidth = 2.dp)
                                } else {
                                    TextButton(onClick = viewModel::loadEarlier, modifier = Modifier.testTag("load-earlier-button")) {
                                        Text("Load earlier messages", style = MaterialTheme.typography.bodySmall, color = GreywireCopper)
                                    }
                                }
                            }
                        }
                    }
                    if (uiState.messages.isEmpty()) {
                        item(key = "empty") {
                            Text("No messages yet. Say hello!", style = MaterialTheme.typography.bodyMedium, color = GreywireMuted)
                        }
                    }
                    items(uiState.messages, key = { it.id }) { message ->
                        MessageRow(
                            message,
                            isMine = viewModel.isMine(message),
                            onOpenMedia = { viewing = it },
                            onAction = viewModel::startAction
                        )
                    }
                }
            }
        }
        when (val media = viewing) {
            is MediaView.Image -> ImageViewerDialog(media.path, onDismiss = { viewing = null })
            is MediaView.Video -> VideoPlayerDialog(media.path, viewModel.mediaHttpClient(), onDismiss = { viewing = null })
            null -> Unit
        }

        uiState.errorMessage?.let {
            ErrorText(it, Modifier.padding(horizontal = 16.dp).testTag("chat-error"))
        }
        uiState.notice?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = GreywireMuted,
                modifier = Modifier.fillMaxWidth().readableWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("chat-notice")
            )
        }
        when (val action = uiState.action) {
            is MessageAction.Edit -> EditMessageDialog(
                initial = action.message.message.orEmpty(),
                busy = uiState.actionBusy,
                error = uiState.actionError,
                onSave = viewModel::saveEdit,
                onDismiss = viewModel::dismissAction
            )
            is MessageAction.Delete -> ConfirmDialog(
                title = "Delete this message?",
                text = uiState.actionError ?: "It will be removed for everyone in the conversation.",
                confirmLabel = if (uiState.actionBusy) "Deleting" else "Delete",
                dismissLabel = "Cancel",
                onConfirm = viewModel::confirmDelete,
                onDismiss = viewModel::dismissAction
            )
            is MessageAction.Report -> FlagDialog(
                busy = uiState.actionBusy,
                error = uiState.actionError,
                onSubmit = viewModel::submitReport,
                onDismiss = viewModel::dismissAction,
                title = "Report message",
                text = "Our moderation team will review this message. It's hidden from everyone until then."
            )
            null -> Unit
        }
        val roomName = (uiState.room ?: viewModel.room).displayName
        when (uiState.roomDialog) {
            RoomDialog.Edit -> RoomFormDialog(
                title = "Edit room",
                saveLabel = "Save",
                initialName = uiState.room?.name.orEmpty(),
                initialDescription = uiState.room?.description.orEmpty(),
                descriptionRequired = false,
                busy = uiState.roomDialogBusy,
                error = uiState.roomDialogError,
                onSave = viewModel::saveRoom,
                onDismiss = viewModel::dismissRoomDialog
            )
            RoomDialog.Delete -> ConfirmDialog(
                title = "Delete $roomName?",
                text = uiState.roomDialogError ?: "The room and its messages go away for everyone in it.",
                confirmLabel = if (uiState.roomDialogBusy) "Deleting" else "Delete room",
                dismissLabel = "Cancel",
                onConfirm = viewModel::confirmDeleteRoom,
                onDismiss = viewModel::dismissRoomDialog
            )
            RoomDialog.Leave -> ConfirmDialog(
                title = "Leave $roomName?",
                text = uiState.roomDialogError ?: "You can add it again from Add a room if it's open to everyone; otherwise you'll need a new invite.",
                confirmLabel = if (uiState.roomDialogBusy) "Leaving" else "Leave",
                dismissLabel = "Cancel",
                onConfirm = viewModel::confirmLeaveRoom,
                onDismiss = viewModel::dismissRoomDialog
            )
            RoomDialog.Invite -> RoomInviteDialog(
                state = uiState,
                onQueryChange = viewModel::updateInviteQuery,
                onInvite = viewModel::invite,
                onDismiss = viewModel::dismissRoomDialog
            )
            null -> Unit
        }
        typingLabel(uiState.typing)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = GreywireMuted,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .readableWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("typing-indicator")
            )
        }
        uiState.uploading?.let {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .readableWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("media-uploading")
            ) {
                CircularProgressIndicator(Modifier.size(14.dp), color = GreywireCopper, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
            }
        }
        val resolver = LocalContext.current.contentResolver
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { viewModel.sendMedia(resolver, it, isVideo = false) }
        }
        val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { viewModel.sendMedia(resolver, it, isVideo = true) }
        }
        MessageInputBar(
            text = uiState.draft,
            isSending = uiState.isSending,
            canAttach = uiState.uploading == null,
            onTextChange = viewModel::updateDraft,
            onSend = viewModel::send,
            onAttachPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onAttachVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
        )
    }
}

/** "sam is typing…", "sam and alex are typing…", "3 people are typing…", or null. */
internal fun typingLabel(handles: List<String>): String? = when (handles.size) {
    0 -> null
    1 -> "${handles[0]} is typing…"
    2 -> "${handles[0]} and ${handles[1]} are typing…"
    else -> "${handles.size} people are typing…"
}

/** We say we've stopped typing after this long without a change. */
private const val TYPING_PAUSE_MS = 3_000L

/** Someone else's typing is forgotten after this long without news. */
private const val TYPING_EXPIRY_MS = 6_000L

/** An image or video shown full screen from a message. */
private sealed interface MediaView {
    val path: String
    data class Image(override val path: String) : MediaView
    data class Video(override val path: String) : MediaView
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: ChatMessage,
    isMine: Boolean,
    onOpenMedia: (MediaView) -> Unit,
    onAction: (MessageAction) -> Unit
) {
    val handle = message.handle ?: "Unknown"
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .combinedClickable(
                    onClick = {},
                    onLongClick = { menuOpen = true },
                    onLongClickLabel = "Message options"
                )
                .padding(end = 40.dp)
                .testTag("message-${message.id}")
        ) {
            InitialAvatar(handle, size = 32.dp)
            Spacer(Modifier.width(8.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(handle, style = MonoSmallStyle, color = GreywireCopper)
                    message.createdAt?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(formatTime(it), style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
                    }
                }
                Spacer(Modifier.height(2.dp))
                if (!message.message.isNullOrBlank()) {
                    Text(message.message, style = MaterialTheme.typography.bodyMedium, color = GreywireText)
                }
                message.imagePath?.let { path ->
                    ChatImage(
                        path = path,
                        onOpen = { onOpenMedia(MediaView.Image(path)) },
                    onLongClick = { menuOpen = true },
                        modifier = Modifier.padding(top = 4.dp).testTag("message-image-${message.id}")
                    )
                }
                message.videoPath?.let { path ->
                    ChatVideoTile(
                        path = path,
                        onOpen = { onOpenMedia(MediaView.Video(path)) },
                    onLongClick = { menuOpen = true },
                        modifier = Modifier.padding(top = 4.dp).testTag("message-video-${message.id}")
                    )
                }
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = GreywireSurface,
            modifier = Modifier.popupTestTags().testTag("message-menu")
        ) {
            fun choose(action: MessageAction) {
                menuOpen = false
                onAction(action)
            }
            if (isMine) {
                // Only the text can be edited (a photo or video stays as it is)
                if (!message.message.isNullOrBlank()) {
                    DropdownMenuItem(
                        text = { Text("Edit", color = GreywireText) },
                        onClick = { choose(MessageAction.Edit(message)) },
                        modifier = Modifier.testTag("edit-message-item")
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    onClick = { choose(MessageAction.Delete(message)) },
                    modifier = Modifier.testTag("delete-message-item")
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Report", color = MaterialTheme.colorScheme.error) },
                    onClick = { choose(MessageAction.Report(message)) },
                    modifier = Modifier.testTag("report-message-item")
                )
            }
        }
    }
}

/** Edits a message's text (the web allows up to 1000 characters). */
@Composable
private fun EditMessageDialog(
    initial: String,
    busy: Boolean,
    error: String?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val canSave = text.isNotBlank() && text.trim() != initial.trim() && text.length <= 1000 && !busy
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags().testTag("edit-message-dialog"),
        containerColor = GreywireSurface,
        titleContentColor = GreywireText,
        textContentColor = GreywireMuted,
        title = { Text("Edit message") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 2,
                    maxLines = 8,
                    shape = RoundedCornerShape(10.dp),
                    colors = greywireTextFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    supportingText = if (text.length > 900) {
                        { Text("${text.length} / 1000") }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("edit-message-input")
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    ErrorText(it, Modifier.testTag("edit-message-error"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = canSave, modifier = Modifier.testTag("edit-message-save-button")) {
                Text(if (busy) "Saving" else "Save", color = if (canSave) GreywireCopper else GreywireMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GreywireText) }
        }
    )
}

@Composable
private fun MessageInputBar(
    text: String,
    isSending: Boolean,
    canAttach: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachVideo: () -> Unit
) {
    val canSend = text.isNotBlank() && !isSending
    var attachMenuOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.background(GreywireSurface)) {
        HorizontalDivider(color = GreywireLine, thickness = 1.dp)
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                IconButton(
                    onClick = { attachMenuOpen = true },
                    enabled = canAttach,
                    modifier = Modifier.testTag("attach-button")
                ) {
                    Icon(
                        Icons.Outlined.AddPhotoAlternate,
                        contentDescription = "Send a photo or video",
                        tint = if (canAttach) GreywireCopper else GreywireMuted
                    )
                }
                DropdownMenu(
                    expanded = attachMenuOpen,
                    onDismissRequest = { attachMenuOpen = false },
                    containerColor = GreywireSurface,
                    modifier = Modifier.popupTestTags()
                ) {
                    DropdownMenuItem(
                        text = { Text("Photo", color = GreywireText) },
                        leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null, tint = GreywireMuted) },
                        onClick = {
                            attachMenuOpen = false
                            onAttachPhoto()
                        },
                        modifier = Modifier.testTag("attach-photo-item")
                    )
                    DropdownMenuItem(
                        text = { Text("Video", color = GreywireText) },
                        leadingIcon = { Icon(Icons.Outlined.Videocam, contentDescription = null, tint = GreywireMuted) },
                        onClick = {
                            attachMenuOpen = false
                            onAttachVideo()
                        },
                        modifier = Modifier.testTag("attach-video-item")
                    )
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text("Message") },
                maxLines = 5,
                shape = RoundedCornerShape(20.dp),
                colors = greywireTextFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f).testTag("message-input")
            )
            Spacer(Modifier.width(8.dp))
            if (isSending) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = GreywireCopper, strokeWidth = 2.dp)
                }
            } else {
                IconButton(onClick = onSend, enabled = canSend, modifier = Modifier.testTag("send-message-button")) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend) GreywireCopper else GreywireMuted
                    )
                }
            }
        }
    }
}
