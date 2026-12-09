package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.LyricDraft
import com.cherryblossomdev.greywire.data.LyricsRepository
import com.cherryblossomdev.greywire.network.CollaboratorRole
import com.cherryblossomdev.greywire.network.Lyric
import com.cherryblossomdev.greywire.network.LyricSection
import com.cherryblossomdev.greywire.network.LyricStatus
import com.cherryblossomdev.greywire.network.Song
import com.cherryblossomdev.greywire.network.SongCollaborator
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.InitialAvatar
import com.cherryblossomdev.greywire.ui.components.LoadingFill
import com.cherryblossomdev.greywire.ui.components.formatCalendarDate
import com.cherryblossomdev.greywire.ui.components.readableWidth
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// A song in Lyric Lab (roadmap 3.1, step 4): its details, its lyrics grouped
// by section, and its collaborators. Anyone who can open it sees it; the
// owner and editors add and edit lyrics and edit the song; only the owner
// adds and removes collaborators (as on the web; iOS only lists them).

data class SongDetailUiState(
    val song: Song? = null,
    val lyrics: List<Lyric> = emptyList(),
    val collaborators: List<SongCollaborator> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    /** The song is gone or no longer shared with the user. */
    val notFound: Boolean = false,
    // Adding a collaborator (owner only)
    val collaboratorHandle: String = "",
    val collaboratorRole: CollaboratorRole = CollaboratorRole.EDITOR,
    val isAddingCollaborator: Boolean = false,
    val collaboratorError: String? = null,
    val collaboratorMessage: String? = null,
    /** Collaborators being removed (user ids). */
    val removing: Set<Int> = emptySet(),
    val sessionExpired: Boolean = false
) {
    val canEdit: Boolean get() = song?.canEdit == true
    val isOwner: Boolean get() = song?.role == "owner"

    /** In song order (Intro … Outro, then Idea and Other), each by its order number, as on iOS. */
    val sections: List<Pair<LyricSection, List<Lyric>>>
        get() = LyricSection.entries.mapNotNull { section ->
            lyrics.filter { it.section == section }
                .sortedWith(compareBy<Lyric> { it.sectionOrder ?: 0 }.thenBy { it.id })
                .takeIf { it.isNotEmpty() }
                ?.let { section to it }
        }
}

class SongDetailViewModel(
    private val repository: LyricsRepository,
    val songId: Int,
    /** The song as listed, shown while the whole of it loads. */
    initial: Song?
) : ViewModel() {

    private val _uiState = MutableStateFlow(SongDetailUiState(song = initial))
    val uiState: StateFlow<SongDetailUiState> = _uiState

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            _uiState.value = when (val result = repository.getSong(songId)) {
                is AuthResult.Success -> _uiState.value.copy(
                    song = result.data.song,
                    lyrics = result.data.lyrics,
                    collaborators = result.data.collaborators,
                    isLoading = false,
                    hasLoaded = true,
                    notFound = false
                )
                is AuthResult.Error -> _uiState.value.copy(
                    isLoading = false,
                    hasLoaded = true,
                    sessionExpired = result.unauthorized,
                    // The backend answers 404 for a song the user can't see
                    notFound = result.message == "Song not found",
                    errorMessage = result.message
                )
            }
        }
    }

    fun setCollaboratorHandle(value: String) {
        _uiState.value = _uiState.value.copy(collaboratorHandle = value, collaboratorError = null, collaboratorMessage = null)
    }

    fun setCollaboratorRole(value: CollaboratorRole) {
        _uiState.value = _uiState.value.copy(collaboratorRole = value, collaboratorError = null, collaboratorMessage = null)
    }

    /** Adds by handle; someone already added gets the chosen role instead. */
    fun addCollaborator() {
        val state = _uiState.value
        val handle = state.collaboratorHandle.trim().removePrefix("@")
        if (state.isAddingCollaborator) return
        if (handle.isEmpty()) {
            _uiState.value = state.copy(collaboratorError = "Enter their username.")
            return
        }
        val existing = state.collaborators.firstOrNull { it.handle.equals(handle, ignoreCase = true) }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAddingCollaborator = true, collaboratorError = null, collaboratorMessage = null)
            when (val result = repository.addCollaborator(songId, handle, state.collaboratorRole)) {
                is AuthResult.Success -> {
                    val label = if (state.collaboratorRole == CollaboratorRole.EDITOR) "an editor" else "a viewer"
                    _uiState.value = _uiState.value.copy(
                        isAddingCollaborator = false,
                        collaboratorHandle = "",
                        collaboratorMessage = if (existing != null) "@$handle is now $label." else "Added @$handle as $label."
                    )
                    load()
                }
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    isAddingCollaborator = false,
                    sessionExpired = result.unauthorized,
                    collaboratorError = if (result.message == "User not found") "No one has the username @$handle." else result.message
                )
            }
        }
    }

    fun removeCollaborator(collaborator: SongCollaborator) {
        val userId = collaborator.userId
        if (userId in _uiState.value.removing) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                removing = _uiState.value.removing + userId,
                collaboratorError = null,
                collaboratorMessage = null
            )
            val result = repository.removeCollaborator(songId, userId)
            _uiState.value = _uiState.value.copy(removing = _uiState.value.removing - userId)
            when (result) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(
                    collaborators = _uiState.value.collaborators.filter { it.userId != userId }
                )
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    sessionExpired = result.unauthorized,
                    collaboratorError = result.message
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongScreen(
    viewModel: SongDetailViewModel,
    /** Changes each time a form over the song closes after a change, to reload. */
    reloadKey: Int,
    onBack: () -> Unit,
    onEditSong: (Song) -> Unit,
    onAddLyric: (nextOrder: Int) -> Unit,
    onEditLyric: (Lyric) -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var confirmRemove by remember { mutableStateOf<SongCollaborator?>(null) }

    LaunchedEffect(reloadKey) { viewModel.load() }
    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }

    confirmRemove?.let { collaborator ->
        ConfirmDialog(
            title = "Remove ${collaborator.displayName}?",
            text = "They won't be able to open this song any more. Lyrics they wrote stay in it.",
            confirmLabel = "Remove",
            dismissLabel = "Cancel",
            onConfirm = {
                confirmRemove = null
                viewModel.removeCollaborator(collaborator)
            },
            onDismiss = { confirmRemove = null }
        )
    }

    val song = uiState.song
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("song-detail-screen")) {
        GreywireTopBar(
            title = song?.title ?: "Song",
            onBack = onBack,
            actions = if (uiState.canEdit && song != null) {
                {
                    IconButton(onClick = { onEditSong(song) }, modifier = Modifier.testTag("edit-song-button")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit song", tint = GreywireCopper)
                    }
                }
            } else null
        )
        if (!uiState.hasLoaded && uiState.isLoading) {
            LoadingFill()
            return@Column
        }
        PullToRefreshBox(
            isRefreshing = uiState.isLoading && uiState.hasLoaded,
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
                if (uiState.notFound) {
                    EmptyStateCard("Song not available", "It was deleted, or it's no longer shared with you.")
                    return@Column
                }
                uiState.errorMessage?.let { ErrorText(it, Modifier.testTag("song-detail-error")) }
                if (song == null) return@Column

                SongHeader(song)
                Spacer(Modifier.height(24.dp))

                Eyebrow("Lyrics")
                Spacer(Modifier.height(8.dp))
                if (uiState.canEdit) {
                    GreywireButton(
                        onClick = { onAddLyric((uiState.lyrics.mapNotNull { it.sectionOrder }.maxOrNull() ?: 0) + 1) },
                        modifier = Modifier.fillMaxWidth().testTag("add-lyric-button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add a lyric")
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (uiState.lyrics.isEmpty()) {
                    EmptyStateCard(
                        "No lyrics yet",
                        if (uiState.canEdit) "Add a verse, a chorus or any part of the song." else "The song's writers haven't added any yet.",
                        Modifier.testTag("lyrics-empty")
                    )
                } else {
                    uiState.sections.forEach { (section, lyrics) ->
                        Text(
                            section.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = GreywireText,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(8.dp))
                        lyrics.forEach { lyric ->
                            LyricCard(lyric, showAuthor = uiState.collaborators.isNotEmpty(), enabled = uiState.canEdit) { onEditLyric(lyric) }
                            Spacer(Modifier.height(8.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                if (uiState.isOwner || uiState.collaborators.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    CollaboratorsSection(uiState, viewModel, onRemove = { confirmRemove = it })
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongHeader(song: Song) {
    GreywireCard(modifier = Modifier.testTag("song-header")) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Badge(song.songStatus.label, songStatusColor(song.songStatus))
            Badge(song.songVisibility.label, GreywireMuted, background = GreywireSurface2)
            song.genre?.takeIf { it.isNotBlank() }?.let { Badge(it, GreywireMuted, background = GreywireSurface2) }
            if (!song.isOwner) Badge(song.role.orEmpty().replaceFirstChar { it.uppercase() }, GreywireCopper)
        }
        song.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = GreywireText)
        }
        val details = listOfNotNull(
            song.songDate?.let(::formatCalendarDate),
            if (!song.isOwner) song.ownerHandle?.let { "by @$it" } else null
        )
        if (details.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(details.joinToString(" · "), style = MonoSmallStyle, color = GreywireMuted)
        }
    }
}

@Composable
private fun LyricCard(lyric: Lyric, showAuthor: Boolean, enabled: Boolean, onClick: () -> Unit) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("lyric-${lyric.id}")
    ) {
        lyric.title?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.titleSmall, color = GreywireText)
            Spacer(Modifier.height(4.dp))
        }
        Text(lyric.content, style = MaterialTheme.typography.bodyLarge, color = GreywireText)
        lyric.notes?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            lyric.sectionOrder?.let { Text("#$it", style = MonoSmallStyle, color = GreywireMuted) }
            lyric.mood?.takeIf { it.isNotBlank() }?.let { Badge(it, MoodBadgeColor) }
            Badge(lyric.lyricStatus.label, lyricStatusColor(lyric.lyricStatus))
            Spacer(Modifier.weight(1f))
            if (showAuthor && lyric.authorHandle != null) {
                Text("@${lyric.authorHandle}", style = MaterialTheme.typography.bodySmall, color = GreywireMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CollaboratorsSection(uiState: SongDetailUiState, viewModel: SongDetailViewModel, onRemove: (SongCollaborator) -> Unit) {
    Eyebrow("Collaborators")
    Spacer(Modifier.height(8.dp))
    GreywireCard(modifier = Modifier.testTag("collaborators-card")) {
        if (uiState.collaborators.isEmpty()) {
            Text(
                "Add people by username to write this song with you. Editors can add and change lyrics; viewers can only read them.",
                style = MaterialTheme.typography.bodySmall,
                color = GreywireMuted
            )
        }
        uiState.collaborators.forEachIndexed { index, collaborator ->
            if (index > 0) HorizontalDivider(color = GreywireLine, modifier = Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("collaborator-${collaborator.userId}")) {
                InitialAvatar(collaborator.displayName, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(collaborator.displayName, style = MaterialTheme.typography.titleSmall, color = GreywireText, maxLines = 1)
                    collaborator.handle?.let { Text("@$it", style = MaterialTheme.typography.bodySmall, color = GreywireMuted, maxLines = 1) }
                }
                Badge(collaborator.collaboratorRole.label, GreywireMuted, background = GreywireSurface2)
                if (uiState.isOwner) {
                    if (collaborator.userId in uiState.removing) {
                        Spacer(Modifier.width(16.dp))
                        CircularProgressIndicator(Modifier.size(18.dp), color = GreywireCopper, strokeWidth = 2.dp)
                    } else {
                        TextButton(
                            onClick = { onRemove(collaborator) },
                            modifier = Modifier.testTag("remove-collaborator-${collaborator.userId}")
                        ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        if (uiState.isOwner) {
            Spacer(Modifier.height(16.dp))
            ProfileTextField(
                value = uiState.collaboratorHandle,
                onValueChange = viewModel::setCollaboratorHandle,
                label = "Username",
                enabled = !uiState.isAddingCollaborator,
                testTag = "collaborator-handle-input",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done
                )
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CollaboratorRole.entries.forEach { role ->
                        RoleChoice(role, selected = uiState.collaboratorRole == role, enabled = !uiState.isAddingCollaborator) {
                            viewModel.setCollaboratorRole(role)
                        }
                    }
                }
                GreywireButton(
                    onClick = viewModel::addCollaborator,
                    enabled = !uiState.isAddingCollaborator,
                    modifier = Modifier.testTag("add-collaborator-button")
                ) { Text(if (uiState.isAddingCollaborator) "Adding..." else "Add") }
            }
        }
        uiState.collaboratorMessage?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = GreywireText, modifier = Modifier.testTag("collaborator-message"))
        }
        uiState.collaboratorError?.let { FormError(it, "collaborator-error") }
    }
}

/** Viewer or Editor, as two pills. */
@Composable
private fun RoleChoice(role: CollaboratorRole, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.testTag("collaborator-role-${role.value}").semantics { this.selected = selected }
    ) {
        Text(
            role.label,
            color = if (selected) GreywireCopper else GreywireMuted,
            style = if (selected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium
        )
    }
}

// ─── Lyric form ───

data class LyricFormUiState(
    val content: String = "",
    val section: LyricSection = LyricSection.VERSE,
    /** The order number as typed; blank for none. */
    val order: String = "",
    val mood: String = "",
    val notes: String = "",
    val status: LyricStatus = LyricStatus.DRAFT,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null,
    val done: Boolean = false,
    val sessionExpired: Boolean = false
) {
    val isBusy: Boolean get() = isSaving || isDeleting
}

/** Adds a lyric to a song or edits one, as iOS's lyric sheets. The title, if any, is kept. */
class LyricFormViewModel(
    private val repository: LyricsRepository,
    private val songId: Int,
    /** Null to add one. */
    private val lyric: Lyric?,
    /** For a new lyric: one after the song's last. */
    nextOrder: Int
) : ViewModel() {

    val isEditing: Boolean get() = lyric != null

    private val _uiState = MutableStateFlow(
        if (lyric == null) LyricFormUiState(order = nextOrder.toString())
        else LyricFormUiState(
            content = lyric.content,
            section = lyric.section,
            order = lyric.sectionOrder?.toString().orEmpty(),
            mood = lyric.mood.orEmpty(),
            notes = lyric.notes.orEmpty(),
            status = lyric.lyricStatus
        )
    )
    val uiState: StateFlow<LyricFormUiState> = _uiState

    private fun update(change: LyricFormUiState.() -> LyricFormUiState) {
        _uiState.value = _uiState.value.change().copy(errorMessage = null)
    }

    fun setContent(value: String) = update { copy(content = value) }
    fun setSection(value: LyricSection) = update { copy(section = value) }
    fun setOrder(value: String) = update { copy(order = value.filter { it.isDigit() }.take(4)) }
    fun setMood(value: String) = update { copy(mood = value.take(100)) }
    fun setNotes(value: String) = update { copy(notes = value) }
    fun setStatus(value: LyricStatus) = update { copy(status = value) }

    fun save() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.content.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Write the lyric first.")
            return
        }
        val draft = (lyric?.let { LyricDraft.of(it) } ?: LyricDraft(content = "")).copy(
            content = state.content,
            section = state.section,
            // A blank order on an edit keeps the current one (the backend can't clear it)
            sectionOrder = state.order.toIntOrNull(),
            mood = state.mood,
            notes = state.notes,
            status = state.status
        )
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val result = if (lyric == null) repository.createLyric(songId, draft) else repository.updateLyric(lyric.id, draft)
            finish(result) { copy(isSaving = false) }
        }
    }

    fun delete() {
        val lyric = lyric ?: return
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true, errorMessage = null)
            finish(repository.deleteLyric(lyric.id)) { copy(isDeleting = false) }
        }
    }

    private fun finish(result: AuthResult<*>, idle: LyricFormUiState.() -> LyricFormUiState) {
        _uiState.value = when (result) {
            is AuthResult.Success -> _uiState.value.idle().copy(done = true)
            is AuthResult.Error -> _uiState.value.idle().copy(
                sessionExpired = result.unauthorized,
                errorMessage = result.message
            )
        }
    }
}

@Composable
internal fun LyricFormScreen(
    viewModel: LyricFormViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    val enabled = !uiState.isBusy

    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }
    LaunchedEffect(uiState.done) { if (uiState.done) onDone() }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this lyric?",
            text = "It will be removed from the song. This can't be undone.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false }
        )
    }

    ProfileFormFrame(
        title = if (viewModel.isEditing) "Edit lyric" else "Add a lyric",
        testTag = if (viewModel.isEditing) "edit-lyric-screen" else "add-lyric-screen",
        onBack = if (uiState.isBusy) null else onBack
    ) {
        MultilineField(
            value = uiState.content,
            onValueChange = viewModel::setContent,
            label = "Lyric",
            enabled = enabled,
            testTag = "lyric-content-input",
            minLines = 6
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(2f)) {
                PickerField(
                    label = "Section",
                    noneLabel = "",
                    options = LyricSection.entries.map { it.ordinal to it.label },
                    selectedId = uiState.section.ordinal,
                    enabled = enabled,
                    onSelect = { index -> index?.let { viewModel.setSection(LyricSection.entries[it]) } },
                    testTag = "lyric-section-picker",
                    allowNone = false
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                ProfileTextField(
                    value = uiState.order,
                    onValueChange = viewModel::setOrder,
                    label = "Order",
                    enabled = enabled,
                    testTag = "lyric-order-input",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Lyrics are grouped by section, and ordered by number within one.",
            style = MaterialTheme.typography.bodySmall,
            color = GreywireMuted
        )
        Spacer(Modifier.height(16.dp))
        ProfileTextField(
            value = uiState.mood,
            onValueChange = viewModel::setMood,
            label = "Mood (optional)",
            enabled = enabled,
            testTag = "lyric-mood-input",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
        )
        Spacer(Modifier.height(16.dp))
        MultilineField(
            value = uiState.notes,
            onValueChange = viewModel::setNotes,
            label = "Notes (optional)",
            enabled = enabled,
            testTag = "lyric-notes-input"
        )
        Spacer(Modifier.height(16.dp))
        PickerField(
            label = "Status",
            noneLabel = "",
            options = LyricStatus.entries.map { it.ordinal to it.label },
            selectedId = uiState.status.ordinal,
            enabled = enabled,
            onSelect = { index -> index?.let { viewModel.setStatus(LyricStatus.entries[it]) } },
            testTag = "lyric-status-picker",
            allowNone = false
        )
        uiState.errorMessage?.let { FormError(it, "lyric-form-error") }
        Spacer(Modifier.height(24.dp))
        SaveButton(
            isSaving = uiState.isSaving,
            onClick = viewModel::save,
            testTag = "lyric-save-button",
            label = if (viewModel.isEditing) "Save" else "Add lyric"
        )
        if (viewModel.isEditing) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { confirmDelete = true }, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("delete-lyric-button")) {
                Text(if (uiState.isDeleting) "Deleting..." else "Delete lyric", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}
