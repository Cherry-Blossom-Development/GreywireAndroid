package com.cherryblossomdev.greywire.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.BandsRepository
import com.cherryblossomdev.greywire.data.FriendsRepository
import com.cherryblossomdev.greywire.network.BandDetail
import com.cherryblossomdev.greywire.network.BandMember
import com.cherryblossomdev.greywire.network.FriendUser
import com.cherryblossomdev.greywire.network.Session
import com.cherryblossomdev.greywire.network.Setlist
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.LoadingFill
import com.cherryblossomdev.greywire.ui.components.ProfileAvatar
import com.cherryblossomdev.greywire.ui.components.StatusPill
import com.cherryblossomdev.greywire.ui.components.countLabel
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.readableWidth
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSignal
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// A band, opened from the Bands section of the Sessions tab (roadmap 2.5):
// its members, set lists (SetlistScreen) and recordings. The owner invites (friends, or a handle or
// email), removes members, edits and deletes the band; anyone else can leave.

data class BandDetailUiState(
    val band: BandDetail? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** A failed remove, leave or delete. */
    val actionError: String? = null,
    /** Members being removed (user ids). */
    val removing: Set<Int> = emptySet(),
    val isDeleting: Boolean = false,
    val isLeaving: Boolean = false,
    /** The band was deleted or left: go back to the list. */
    val isGone: Boolean = false,
    val sessionExpired: Boolean = false,
    // Inviting
    val friends: List<FriendUser> = emptyList(),
    val friendsLoaded: Boolean = false,
    val inviteText: String = "",
    val isInvitingText: Boolean = false,
    /** Friends being invited (user ids). */
    val invitingFriends: Set<Int> = emptySet(),
    val inviteMessage: String? = null,
    val inviteError: String? = null,
    // Set lists (roadmap 2.6)
    val setlists: List<Setlist> = emptyList(),
    val setlistsLoaded: Boolean = false,
    val setlistsError: String? = null,
    val isCreatingSetlist: Boolean = false,
    /** The set list being shown, if any. */
    val openSetlistId: Int? = null
)

class BandDetailViewModel(
    private val repository: BandsRepository,
    private val friendsRepository: FriendsRepository,
    val bandId: Int
) : ViewModel() {

    private val _uiState = MutableStateFlow(BandDetailUiState())
    val uiState: StateFlow<BandDetailUiState> = _uiState

    private val myHandle = repository.myHandle()

    /** Whether [member] is the signed-in user. */
    fun isMe(member: BandMember): Boolean = myHandle != null && member.handle.equals(myHandle, ignoreCase = true)

    fun load() {
        loadSetlists()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            _uiState.value = when (val result = repository.getBand(bandId)) {
                is AuthResult.Success -> _uiState.value.copy(isLoading = false, band = result.data.band)
                is AuthResult.Error -> _uiState.value.copy(
                    isLoading = false,
                    sessionExpired = result.unauthorized,
                    errorMessage = result.message
                )
            }
        }
    }

    /** The owner removes a member or cancels an invite. */
    fun remove(member: BandMember) {
        if (member.id in _uiState.value.removing) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(removing = _uiState.value.removing + member.id, actionError = null)
            val result = repository.removeMember(bandId, member.id)
            val state = _uiState.value
            _uiState.value = when (result) {
                is AuthResult.Success -> state.copy(
                    removing = state.removing - member.id,
                    band = state.band?.let { band -> band.copy(members = band.members.filter { it.id != member.id }) }
                )
                is AuthResult.Error -> state.copy(
                    removing = state.removing - member.id,
                    sessionExpired = result.unauthorized,
                    actionError = result.message
                )
            }
        }
    }

    fun leave() {
        val me = _uiState.value.band?.members?.firstOrNull(::isMe) ?: return
        if (_uiState.value.isLeaving) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLeaving = true, actionError = null)
            _uiState.value = when (val result = repository.removeMember(bandId, me.id)) {
                is AuthResult.Success -> _uiState.value.copy(isLeaving = false, isGone = true)
                is AuthResult.Error -> _uiState.value.copy(
                    isLeaving = false,
                    sessionExpired = result.unauthorized,
                    actionError = result.message
                )
            }
        }
    }

    fun delete() {
        if (_uiState.value.isDeleting) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true, actionError = null)
            _uiState.value = when (val result = repository.delete(bandId)) {
                is AuthResult.Success -> _uiState.value.copy(isDeleting = false, isGone = true)
                is AuthResult.Error -> _uiState.value.copy(
                    isDeleting = false,
                    sessionExpired = result.unauthorized,
                    actionError = result.message
                )
            }
        }
    }

    // ─── Set lists ───

    fun loadSetlists() {
        viewModelScope.launch {
            _uiState.value = when (val result = repository.getSetlists(bandId)) {
                is AuthResult.Success -> _uiState.value.copy(
                    setlists = result.data.setlists,
                    setlistsLoaded = true,
                    setlistsError = null
                )
                is AuthResult.Error -> _uiState.value.copy(
                    setlistsLoaded = true,
                    sessionExpired = result.unauthorized,
                    setlistsError = result.message
                )
            }
        }
    }

    /** Creates an empty set list and opens it. */
    fun createSetlist(name: String) {
        if (name.isBlank() || _uiState.value.isCreatingSetlist) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCreatingSetlist = true, setlistsError = null)
            val result = repository.createSetlist(bandId, name)
            val created = (result as? AuthResult.Success)?.data?.setlist
            _uiState.value = when {
                created != null -> _uiState.value.copy(
                    isCreatingSetlist = false,
                    setlists = listOf(created) + _uiState.value.setlists,
                    openSetlistId = created.id
                )
                result is AuthResult.Error -> _uiState.value.copy(
                    isCreatingSetlist = false,
                    sessionExpired = result.unauthorized,
                    setlistsError = result.message
                )
                else -> _uiState.value.copy(isCreatingSetlist = false)
            }
        }
    }

    fun openSetlist(setlist: Setlist) {
        _uiState.value = _uiState.value.copy(openSetlistId = setlist.id)
    }

    /** Back from a set list: reload, as its songs or name may have changed, or it was deleted. */
    fun closeSetlist() {
        _uiState.value = _uiState.value.copy(openSetlistId = null)
        loadSetlists()
    }

    // ─── Inviting ───

    /** Loads the user's friends for the invite screen (once). */
    fun loadFriends() {
        if (_uiState.value.friendsLoaded) return
        viewModelScope.launch {
            when (val result = friendsRepository.getFriends()) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(friends = result.data.friends, friendsLoaded = true)
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    friendsLoaded = true,
                    sessionExpired = result.unauthorized,
                    inviteError = result.message
                )
            }
        }
    }

    fun setInviteText(value: String) {
        _uiState.value = _uiState.value.copy(inviteText = value, inviteError = null, inviteMessage = null)
    }

    /** Invites whoever is typed: an email address, or a username (with or without @). */
    fun inviteTyped() {
        val text = _uiState.value.inviteText.trim()
        if (text.isEmpty() || _uiState.value.isInvitingText) return
        val isEmail = EMAIL_PATTERN.matches(text)
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isInvitingText = true, inviteError = null, inviteMessage = null)
            val result = if (isEmail) repository.inviteByEmail(bandId, text) else repository.invite(bandId, text)
            _uiState.value = when (result) {
                is AuthResult.Success -> _uiState.value.copy(
                    isInvitingText = false,
                    inviteText = "",
                    inviteMessage = result.data.message ?: "Invite sent"
                )
                is AuthResult.Error -> _uiState.value.copy(
                    isInvitingText = false,
                    sessionExpired = result.unauthorized,
                    inviteError = result.message
                )
            }
            if (result is AuthResult.Success) load()
        }
    }

    fun inviteFriend(friend: FriendUser) {
        if (friend.id in _uiState.value.invitingFriends) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                invitingFriends = _uiState.value.invitingFriends + friend.id,
                inviteError = null,
                inviteMessage = null
            )
            val result = repository.invite(bandId, friend.handle)
            val state = _uiState.value
            _uiState.value = when (result) {
                is AuthResult.Success -> state.copy(
                    invitingFriends = state.invitingFriends - friend.id,
                    inviteMessage = result.data.message ?: "Invite sent"
                )
                is AuthResult.Error -> state.copy(
                    invitingFriends = state.invitingFriends - friend.id,
                    sessionExpired = result.unauthorized,
                    inviteError = result.message
                )
            }
            if (result is AuthResult.Success) load()
        }
    }

    /** Clears the invite screen's messages on leaving it. */
    fun closeInvite() {
        _uiState.value = _uiState.value.copy(inviteText = "", inviteMessage = null, inviteError = null)
    }

    private companion object {
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }
}

@Composable
internal fun BandDetailScreen(
    viewModel: BandDetailViewModel,
    repository: BandsRepository,
    recordings: List<Session>,
    onBack: () -> Unit,
    onGone: () -> Unit,
    onOpenSession: (Session) -> Unit,
    onOpenProfile: (String) -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var isInviting by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var isEditingPage by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }
    LaunchedEffect(uiState.isGone) { if (uiState.isGone) onGone() }

    val band = uiState.band
    val openSetlist = uiState.openSetlistId?.let { id -> uiState.setlists.firstOrNull { it.id == id } }
    when {
        openSetlist != null && band != null -> {
            BackHandler(onBack = viewModel::closeSetlist)
            val setlistViewModel = remember(openSetlist.id) { SetlistViewModel(repository, band.id, openSetlist) }
            SetlistScreen(
                setlistViewModel,
                bandName = band.name,
                onBack = viewModel::closeSetlist,
                onDeleted = viewModel::closeSetlist,
                onSessionExpired = onSessionExpired
            )
        }
        isEditing && band != null -> {
            val closeEdit = { isEditing = false }
            BackHandler(onBack = closeEdit)
            val formViewModel = remember(band.id) {
                BandFormViewModel(repository, band.id, band.name, band.description.orEmpty())
            }
            BandFormScreen(
                formViewModel,
                onBack = closeEdit,
                onSaved = {
                    isEditing = false
                    viewModel.load()
                },
                onShowPaywall = {},
                onSessionExpired = onSessionExpired
            )
        }
        isEditingPage && band != null -> {
            val closePage = { isEditingPage = false }
            BackHandler(onBack = closePage)
            val pageViewModel = remember(band.id) { BandPageViewModel(repository, band.id) }
            BandPageScreen(pageViewModel, onBack = closePage, onSessionExpired = onSessionExpired)
        }
        isInviting && band != null -> {
            val closeInvite = {
                viewModel.closeInvite()
                isInviting = false
            }
            BackHandler(onBack = closeInvite)
            BandInviteScreen(viewModel, band, onBack = closeInvite)
        }
        else -> BandDetailContent(
            uiState = uiState,
            viewModel = viewModel,
            recordings = recordings,
            onBack = onBack,
            onInvite = { isInviting = true },
            onEdit = { isEditing = true },
            onBandPage = { isEditingPage = true },
            onOpenSession = onOpenSession,
            onOpenProfile = onOpenProfile
        )
    }
}

/** What a confirmation dialog on the band screen is for. */
private sealed interface BandConfirm {
    data class Remove(val member: BandMember) : BandConfirm
    data object Leave : BandConfirm
    data object Delete : BandConfirm
}

@Composable
private fun BandDetailContent(
    uiState: BandDetailUiState,
    viewModel: BandDetailViewModel,
    recordings: List<Session>,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onEdit: () -> Unit,
    onBandPage: () -> Unit,
    onOpenSession: (Session) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    var confirm by remember { mutableStateOf<BandConfirm?>(null) }
    var isNamingSetlist by remember { mutableStateOf(false) }
    val band = uiState.band

    if (isNamingSetlist) {
        SetlistNameDialog(
            title = "New set list",
            // As on the web: today's date, to change if they like
            initialName = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
            confirmLabel = "Create",
            onConfirm = { isNamingSetlist = false; viewModel.createSetlist(it) },
            onDismiss = { isNamingSetlist = false }
        )
    }

    confirm?.let { action ->
        val bandName = band?.name ?: "this band"
        when (action) {
            is BandConfirm.Remove -> ConfirmDialog(
                title = if (action.member.isInvited) "Cancel the invite?" else "Remove @${action.member.handle}?",
                text = if (action.member.isInvited) "@${action.member.handle} won't be able to join $bandName unless you invite them again."
                else "They'll leave $bandName and stop hearing its recordings.",
                confirmLabel = if (action.member.isInvited) "Cancel invite" else "Remove",
                dismissLabel = "Keep",
                onConfirm = { confirm = null; viewModel.remove(action.member) },
                onDismiss = { confirm = null }
            )
            BandConfirm.Leave -> ConfirmDialog(
                title = "Leave $bandName?",
                text = "You'll stop hearing the band's recordings. The owner can invite you again.",
                confirmLabel = "Leave",
                dismissLabel = "Cancel",
                onConfirm = { confirm = null; viewModel.leave() },
                onDismiss = { confirm = null }
            )
            BandConfirm.Delete -> ConfirmDialog(
                title = "Delete $bandName?",
                text = "The band and its member list will be deleted for everyone. This can't be undone.",
                confirmLabel = "Delete",
                dismissLabel = "Cancel",
                onConfirm = { confirm = null; viewModel.delete() },
                onDismiss = { confirm = null }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("band-detail-screen")) {
        GreywireTopBar(title = "Band", onBack = onBack)
        if (band == null) {
            if (uiState.isLoading || uiState.errorMessage == null) {
                LoadingFill()
            } else {
                Column(modifier = Modifier.readableWidth().padding(16.dp)) {
                    ErrorText(uiState.errorMessage, Modifier.testTag("band-detail-error"))
                    GreywireGhostButton(onClick = viewModel::load) { Text("Try again") }
                }
            }
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .readableWidth()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                band.name,
                style = MaterialTheme.typography.headlineMedium,
                color = GreywireText,
                modifier = Modifier.semantics { heading() }.testTag("band-name")
            )
            band.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = GreywireMuted, modifier = Modifier.testTag("band-description"))
            }
            Spacer(Modifier.height(12.dp))
            val active = band.members.filter { it.status == "active" }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(if (band.isOwner) "Owner" else "Member")
                StatusPill(countLabel(active.size, "member"))
            }
            uiState.errorMessage?.let {
                Spacer(Modifier.height(12.dp))
                ErrorText(it, Modifier.testTag("band-detail-error"))
            }
            if (band.isOwner) {
                Spacer(Modifier.height(24.dp))
                GreywireButton(onClick = onInvite, modifier = Modifier.fillMaxWidth().testTag("band-invite-button")) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Invite members")
                }
                Spacer(Modifier.height(12.dp))
                // The band's public page on the Greywire community (roadmap 3.2)
                GreywireGhostButton(onClick = onBandPage, modifier = Modifier.fillMaxWidth().testTag("band-page-button")) {
                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Band page", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(24.dp))

            BandDivider()
            Eyebrow("Members")
            Spacer(Modifier.height(2.dp))
            // Declined invites are hidden, as on the web
            band.members.filter { it.status != "declined" }.forEach { member ->
                MemberCard(
                    member = member,
                    isMe = viewModel.isMe(member),
                    canRemove = band.isOwner && !member.isOwner,
                    isRemoving = member.id in uiState.removing,
                    onOpenProfile = { onOpenProfile(member.handle) },
                    onRemove = { confirm = BandConfirm.Remove(member) }
                )
                Spacer(Modifier.height(8.dp))
            }
            uiState.actionError?.let {
                Spacer(Modifier.height(4.dp))
                ErrorText(it, Modifier.testTag("band-action-error"))
            }
            Spacer(Modifier.height(24.dp))

            BandDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Set lists", modifier = Modifier.weight(1f))
                GreywireGhostButton(
                    onClick = { isNamingSetlist = true },
                    enabled = !uiState.isCreatingSetlist,
                    modifier = Modifier.testTag("new-setlist-button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New set list", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
            uiState.setlistsError?.let {
                ErrorText(it, Modifier.testTag("setlists-error"))
                Spacer(Modifier.height(8.dp))
            }
            when {
                !uiState.setlistsLoaded -> CircularProgressIndicator(
                    Modifier.size(28.dp).align(Alignment.CenterHorizontally),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
                uiState.setlists.isEmpty() -> EmptyStateCard(
                    "No set lists yet",
                    "Plan a gig or a practice: make a set list and put the songs in order. Everyone in the band can edit it.",
                    modifier = Modifier.testTag("setlists-empty")
                )
                else -> uiState.setlists.forEach { setlist ->
                    SetlistRow(setlist, onClick = { viewModel.openSetlist(setlist) })
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(24.dp))

            BandDivider()
            Eyebrow("Recordings")
            Spacer(Modifier.height(2.dp))
            if (recordings.isEmpty()) {
                EmptyStateCard(
                    "No recordings yet",
                    "Upload a band practice on My Sessions and choose ${band.name} as its band.",
                    modifier = Modifier.testTag("band-recordings-empty")
                )
            } else {
                recordings.forEach { session ->
                    SessionRow(session, showUploader = session.uploaderHandle != null) { onOpenSession(session) }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(24.dp))

            if (band.isOwner) {
                GreywireGhostButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().testTag("edit-band-button")) {
                    Text("Edit band", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(12.dp))
                DangerButton(
                    label = "Delete band",
                    isBusy = uiState.isDeleting,
                    testTag = "delete-band-button",
                    onClick = { confirm = BandConfirm.Delete }
                )
            } else {
                DangerButton(
                    label = "Leave band",
                    isBusy = uiState.isLeaving,
                    testTag = "leave-band-button",
                    onClick = { confirm = BandConfirm.Leave }
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun MemberCard(
    member: BandMember,
    isMe: Boolean,
    canRemove: Boolean,
    isRemoving: Boolean,
    onOpenProfile: () -> Unit,
    onRemove: () -> Unit
) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .then(if (isMe) Modifier else Modifier.clickable(onClickLabel = "View profile", onClick = onOpenProfile))
            .testTag("band-member-${member.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(member.photoPath, member.displayName)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    member.displayName + if (isMe) " (you)" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = GreywireText,
                    maxLines = 1
                )
                Text("@${member.handle}", style = MonoSmallStyle, color = GreywireMuted, maxLines = 1)
                if (member.isOwner || member.isInvited) {
                    Spacer(Modifier.height(6.dp))
                    if (member.isOwner) StatusPill("Owner") else StatusPill("Invited", dotColor = GreywireMuted)
                }
            }
            if (canRemove) {
                GreywireGhostButton(
                    onClick = onRemove,
                    enabled = !isRemoving,
                    modifier = Modifier.testTag("remove-member-${member.id}")
                ) {
                    Text(if (member.isInvited) "Cancel" else "Remove")
                }
            }
        }
    }
}

@Composable
private fun SetlistRow(setlist: Setlist, onClick: () -> Unit) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("setlist-${setlist.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = GreywireMuted)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(setlist.name, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1)
                Text(countLabel(setlist.songs.size, "song"), style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GreywireMuted)
        }
    }
}

@Composable
internal fun DangerButton(label: String, isBusy: Boolean, testTag: String, onClick: () -> Unit) {
    GreywireGhostButton(
        onClick = onClick,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        if (isBusy) {
            CircularProgressIndicator(Modifier.size(16.dp), color = GreywireMuted, strokeWidth = 2.dp)
        } else {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun BandDivider() {
    HorizontalDivider(color = GreywireLine, thickness = 1.dp)
    Spacer(Modifier.height(32.dp))
}

// ─── Inviting ───────────────────────────────────────────────────────────────

/**
 * The owner's invite screen: a username or email field, then the user's
 * friends who aren't in the band yet, each with Invite.
 */
@Composable
private fun BandInviteScreen(viewModel: BandDetailViewModel, band: BandDetail, onBack: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadFriends() }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("band-invite-screen")) {
        GreywireTopBar(title = "Invite to ${band.name}", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .readableWidth()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = uiState.inviteText,
                onValueChange = viewModel::setInviteText,
                label = { Text("Username or email") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = greywireTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { viewModel.inviteTyped() }),
                enabled = !uiState.isInvitingText,
                modifier = Modifier.fillMaxWidth().testTag("band-invite-input")
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Someone without an account gets an email with a link to sign up and join.",
                style = MaterialTheme.typography.bodySmall,
                color = GreywireMuted
            )
            Spacer(Modifier.height(16.dp))
            GreywireButton(
                onClick = viewModel::inviteTyped,
                enabled = !uiState.isInvitingText && uiState.inviteText.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("band-invite-send-button")
            ) {
                Text(if (uiState.isInvitingText) "Sending..." else "Send invite")
            }
            uiState.inviteMessage?.let {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = GreywireSignal, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreywireText,
                        modifier = Modifier.testTag("band-invite-message").semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
            uiState.inviteError?.let { FormError(it, "band-invite-error") }
            Spacer(Modifier.height(32.dp))

            BandDivider()
            Eyebrow("Friends")
            Spacer(Modifier.height(2.dp))
            // Members and pending invites can't be invited again; declined ones can
            val inBand = band.members.filter { it.status == "active" || it.isInvited }.map { it.id }.toSet()
            val candidates = uiState.friends.filter { it.id !in inBand }
            when {
                !uiState.friendsLoaded -> CircularProgressIndicator(
                    Modifier.size(28.dp).align(Alignment.CenterHorizontally),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
                uiState.friends.isEmpty() -> EmptyStateCard(
                    "No friends yet",
                    "Invite people by username or email above, or add friends on the Friends tab."
                )
                candidates.isEmpty() -> EmptyStateCard(
                    "Everyone's invited",
                    "All your friends are in ${band.name} or have an invite."
                )
                else -> candidates.forEach { friend ->
                    val sending = friend.id in uiState.invitingFriends
                    GreywireCard(modifier = Modifier.testTag("invite-candidate-${friend.id}")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProfileAvatar(friend.photoPath, friend.displayName)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(friend.displayName, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1)
                                Text("@${friend.handle}", style = MonoSmallStyle, color = GreywireMuted, maxLines = 1)
                            }
                            GreywireGhostButton(
                                onClick = { viewModel.inviteFriend(friend) },
                                enabled = !sending,
                                modifier = Modifier.testTag("invite-friend-${friend.id}")
                            ) {
                                Text(if (sending) "Sending" else "Invite")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
