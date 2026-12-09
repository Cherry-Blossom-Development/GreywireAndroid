package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.LyricDraft
import com.cherryblossomdev.greywire.data.LyricsRepository
import com.cherryblossomdev.greywire.data.SongDraft
import com.cherryblossomdev.greywire.network.Lyric
import com.cherryblossomdev.greywire.network.LyricStatus
import com.cherryblossomdev.greywire.network.Song
import com.cherryblossomdev.greywire.network.SongStatus
import com.cherryblossomdev.greywire.network.SongVisibility
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.ParseException

// Lyric Lab's forms (roadmap 3.1): a song (new or edit) and an idea (quick or
// edit). Each opens inside Lyric Lab; editing has Delete at the bottom.
// Both PUTs replace every field, so the forms always send all of them.

// ─── Song ───

data class SongFormUiState(
    val title: String = "",
    val description: String = "",
    val genre: String = "",
    val status: SongStatus = SongStatus.IDEA,
    val visibility: SongVisibility = SongVisibility.PRIVATE,
    /** UTC midnight of the song's date (what DatePicker uses), or null for none. */
    val dateMillis: Long? = null,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null,
    /** Saved or deleted: close the form and reload. */
    val done: Boolean = false,
    /** The song was deleted (so its song screen closes too). */
    val deleted: Boolean = false,
    /** After Promote to Song: the new song, to open, as on iOS. */
    val openAfter: Song? = null,
    val sessionExpired: Boolean = false
) {
    val isBusy: Boolean get() = isSaving || isDeleting
}

class SongFormViewModel(
    private val repository: LyricsRepository,
    /** Null for a new song. */
    private val song: Song?,
    /** Promote to Song: the idea that becomes the new song's first lyric. */
    private val promoting: Lyric? = null
) : ViewModel() {

    val isEditing: Boolean get() = song != null
    val isPromoting: Boolean get() = promoting != null

    /**
     * Promote to Song: the song, once created. If moving the idea into it
     * fails, saving again retries only the move, so there's no second song.
     */
    private var promotedSong: Song? = null
    /** Only the owner can delete a song. */
    val canDelete: Boolean get() = song?.isOwner == true
    val songTitle: String get() = song?.title.orEmpty()

    private val _uiState = MutableStateFlow(
        if (promoting != null) {
            // As on iOS: the idea's title or first line, and already being written
            SongFormUiState(
                title = (promoting.title?.takeIf { it.isNotBlank() }
                    ?: promoting.content.lines().firstOrNull { it.isNotBlank() }.orEmpty()).trim().take(255),
                status = SongStatus.WRITING,
                dateMillis = todayUtcMillis()
            )
        } else if (song == null) {
            // A new song is dated today, as on iOS
            SongFormUiState(dateMillis = todayUtcMillis())
        } else {
            SongFormUiState(
                title = song.title,
                description = song.description.orEmpty(),
                genre = song.genre.orEmpty(),
                status = song.songStatus,
                visibility = song.songVisibility,
                dateMillis = song.songDate?.let(::parseApiDate)
            )
        }
    )
    val uiState: StateFlow<SongFormUiState> = _uiState

    private fun update(change: SongFormUiState.() -> SongFormUiState) {
        _uiState.value = _uiState.value.change().copy(errorMessage = null)
    }

    fun setTitle(value: String) = update { copy(title = value.take(255)) }
    fun setDescription(value: String) = update { copy(description = value) }
    fun setGenre(value: String) = update { copy(genre = value.take(100)) }
    fun setStatus(value: SongStatus) = update { copy(status = value) }
    fun setVisibility(value: SongVisibility) = update { copy(visibility = value) }
    fun setDate(millis: Long?) = update { copy(dateMillis = millis) }

    fun save() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.title.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Give the song a title.")
            return
        }
        val draft = SongDraft(
            title = state.title,
            description = state.description,
            genre = state.genre,
            status = state.status,
            visibility = state.visibility,
            songDate = state.dateMillis?.let(::formatApiDate)
        )
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val result = when {
                promoting != null -> promote(promoting, draft)
                song == null -> repository.createSong(draft)
                else -> repository.updateSong(song.id, draft)
            }
            finish(result) { copy(isSaving = false) }
        }
    }

    /** Creates the song (unless an earlier try did), then moves the idea into it. */
    private suspend fun promote(idea: Lyric, draft: SongDraft): AuthResult<*> {
        val song = promotedSong ?: when (val created = repository.createSong(draft)) {
            is AuthResult.Success -> created.data.song ?: return AuthResult.Error("Couldn't create the song")
            is AuthResult.Error -> return created
        }
        promotedSong = song
        return when (val moved = repository.moveIdeaToSong(idea, song.id)) {
            is AuthResult.Success -> {
                _uiState.value = _uiState.value.copy(openAfter = song)
                moved
            }
            is AuthResult.Error -> moved.copy(
                message = "The song was created, but the idea couldn't be moved into it (${moved.message}). Tap Try again."
            )
        }
    }

    /** After a half-done promotion, the button retries the move. */
    val saveLabel: String
        get() = when {
            promotedSong != null -> "Try again"
            isEditing -> "Save"
            else -> "Create song"
        }

    fun delete() {
        val song = song ?: return
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true, errorMessage = null)
            finish(repository.deleteSong(song.id)) { copy(isDeleting = false, deleted = true) }
        }
    }

    private fun finish(result: AuthResult<*>, idle: SongFormUiState.() -> SongFormUiState) {
        _uiState.value = when (result) {
            is AuthResult.Success -> _uiState.value.idle().copy(done = true)
            is AuthResult.Error -> _uiState.value.idle().copy(
                deleted = false,
                sessionExpired = result.unauthorized,
                errorMessage = result.message
            )
        }
    }
}

@Composable
internal fun SongFormScreen(
    viewModel: SongFormViewModel,
    onBack: () -> Unit,
    /** Saved or deleted; the state says which, and what to open next. */
    onDone: (SongFormUiState) -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val enabled = !uiState.isBusy

    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }
    LaunchedEffect(uiState.done) { if (uiState.done) onDone(uiState) }

    if (showDatePicker) {
        SongDateDialog(
            initialMillis = uiState.dateMillis,
            onConfirm = {
                viewModel.setDate(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this song?",
            text = "“${viewModel.songTitle}” and its collaborators will be removed. Its lyrics aren't deleted: each one goes back to its writer's ideas.",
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
        title = when {
            viewModel.isPromoting -> "Promote to song"
            viewModel.isEditing -> "Edit song"
            else -> "New song"
        },
        testTag = when {
            viewModel.isPromoting -> "promote-song-screen"
            viewModel.isEditing -> "edit-song-screen"
            else -> "new-song-screen"
        },
        onBack = if (uiState.isBusy) null else onBack
    ) {
        if (viewModel.isPromoting) {
            Text(
                "A new song, with your idea as its first lyric. The idea leaves your ideas and goes into the song.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreywireMuted
            )
            Spacer(Modifier.height(16.dp))
        }
        ProfileTextField(
            value = uiState.title,
            onValueChange = viewModel::setTitle,
            label = "Title",
            enabled = enabled,
            testTag = "song-title-input"
        )
        Spacer(Modifier.height(16.dp))
        MultilineField(
            value = uiState.description,
            onValueChange = viewModel::setDescription,
            label = "Description (optional)",
            enabled = enabled,
            testTag = "song-description-input"
        )
        Spacer(Modifier.height(16.dp))
        ProfileTextField(
            value = uiState.genre,
            onValueChange = viewModel::setGenre,
            label = "Genre (optional)",
            enabled = enabled,
            testTag = "song-genre-input",
            imeAction = ImeAction.Done
        )
        Spacer(Modifier.height(16.dp))
        PickerField(
            label = "Status",
            noneLabel = "",
            options = SongStatus.entries.map { it.ordinal to it.label },
            selectedId = uiState.status.ordinal,
            enabled = enabled,
            onSelect = { index -> index?.let { viewModel.setStatus(SongStatus.entries[it]) } },
            testTag = "song-status-picker",
            allowNone = false
        )
        Spacer(Modifier.height(16.dp))
        PickerField(
            label = "Visibility",
            noneLabel = "",
            options = SongVisibility.entries.map { it.ordinal to it.label },
            selectedId = uiState.visibility.ordinal,
            enabled = enabled,
            onSelect = { index -> index?.let { viewModel.setVisibility(SongVisibility.entries[it]) } },
            testTag = "song-visibility-picker",
            allowNone = false
        )
        Spacer(Modifier.height(4.dp))
        Text(
            when (uiState.visibility) {
                // The backend lets collaborators in either way (the web's "Only you" for Private isn't so)
                SongVisibility.PRIVATE, SongVisibility.COLLABORATORS -> "You and your collaborators can open it."
                SongVisibility.PUBLIC -> "Any signed-in member can open it, to read only."
            },
            style = MaterialTheme.typography.bodySmall,
            color = GreywireMuted
        )
        Spacer(Modifier.height(20.dp))
        Text("Song date", style = MaterialTheme.typography.labelLarge, color = GreywireMuted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                uiState.dateMillis?.let(::formatPickedDate) ?: "No date",
                style = MaterialTheme.typography.bodyLarge,
                color = GreywireText,
                modifier = Modifier.weight(1f).testTag("song-date")
            )
            if (uiState.dateMillis != null) {
                TextButton(
                    onClick = { viewModel.setDate(null) },
                    enabled = enabled,
                    modifier = Modifier.testTag("song-date-clear-button")
                ) { Text("Clear", color = GreywireMuted) }
                Spacer(Modifier.width(4.dp))
            }
            GreywireGhostButton(
                onClick = { showDatePicker = true },
                enabled = enabled,
                modifier = Modifier.testTag("song-date-button")
            ) {
                Text(if (uiState.dateMillis == null) "Set" else "Change", style = MaterialTheme.typography.labelMedium)
            }
        }
        uiState.errorMessage?.let { FormError(it, "song-form-error") }
        Spacer(Modifier.height(24.dp))
        SaveButton(
            isSaving = uiState.isSaving,
            onClick = viewModel::save,
            testTag = "song-save-button",
            label = viewModel.saveLabel
        )
        if (viewModel.canDelete) {
            Spacer(Modifier.height(12.dp))
            DeleteButton("Delete song", uiState.isDeleting, enabled, "delete-song-button") { confirmDelete = true }
        }
        Spacer(Modifier.height(40.dp))
    }
}

// ─── Idea ───

data class IdeaFormUiState(
    val title: String = "",
    val content: String = "",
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

/** A quick idea (text, mood, notes) or an idea being edited (adds title and status), as on iOS. */
class IdeaFormViewModel(
    private val repository: LyricsRepository,
    /** Null for a quick idea. */
    private val idea: Lyric?
) : ViewModel() {

    val isEditing: Boolean get() = idea != null

    private val _uiState = MutableStateFlow(
        if (idea == null) IdeaFormUiState()
        else IdeaFormUiState(
            title = idea.title.orEmpty(),
            content = idea.content,
            mood = idea.mood.orEmpty(),
            notes = idea.notes.orEmpty(),
            status = idea.lyricStatus
        )
    )
    val uiState: StateFlow<IdeaFormUiState> = _uiState

    /** The form as loaded, to tell whether it has unsaved changes. */
    private val initial = _uiState.value

    /** Promote to Song uses the idea as saved, so it waits until changes are saved or undone. */
    fun hasChanges(state: IdeaFormUiState): Boolean =
        state.title != initial.title || state.content != initial.content || state.mood != initial.mood ||
            state.notes != initial.notes || state.status != initial.status

    private fun update(change: IdeaFormUiState.() -> IdeaFormUiState) {
        _uiState.value = _uiState.value.change().copy(errorMessage = null)
    }

    fun setTitle(value: String) = update { copy(title = value.take(255)) }
    fun setContent(value: String) = update { copy(content = value) }
    fun setMood(value: String) = update { copy(mood = value.take(100)) }
    fun setNotes(value: String) = update { copy(notes = value) }
    fun setStatus(value: LyricStatus) = update { copy(status = value) }

    fun save() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.content.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Write the idea first.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val result = if (idea == null) {
                repository.createLyric(
                    songId = null,
                    draft = LyricDraft(content = state.content, mood = state.mood, notes = state.notes)
                )
            } else {
                // Keeps the idea's section; the rest is the form
                repository.updateLyric(
                    idea.id,
                    LyricDraft.of(idea).copy(
                        content = state.content,
                        title = state.title,
                        mood = state.mood,
                        notes = state.notes,
                        status = state.status
                    )
                )
            }
            finish(result) { copy(isSaving = false) }
        }
    }

    fun delete() {
        val idea = idea ?: return
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true, errorMessage = null)
            finish(repository.deleteLyric(idea.id)) { copy(isDeleting = false) }
        }
    }

    private fun finish(result: AuthResult<*>, idle: IdeaFormUiState.() -> IdeaFormUiState) {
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
internal fun IdeaFormScreen(
    viewModel: IdeaFormViewModel,
    onBack: () -> Unit,
    onPromote: () -> Unit,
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
            title = "Delete this idea?",
            text = "This can't be undone.",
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
        title = if (viewModel.isEditing) "Edit idea" else "Quick idea",
        testTag = if (viewModel.isEditing) "edit-idea-screen" else "quick-idea-screen",
        onBack = if (uiState.isBusy) null else onBack
    ) {
        if (viewModel.isEditing) {
            ProfileTextField(
                value = uiState.title,
                onValueChange = viewModel::setTitle,
                label = "Title (optional)",
                enabled = enabled,
                testTag = "idea-title-input"
            )
            Spacer(Modifier.height(16.dp))
        }
        MultilineField(
            value = uiState.content,
            onValueChange = viewModel::setContent,
            label = "Your lyric idea",
            enabled = enabled,
            testTag = "idea-content-input",
            minLines = 5
        )
        Spacer(Modifier.height(16.dp))
        ProfileTextField(
            value = uiState.mood,
            onValueChange = viewModel::setMood,
            label = "Mood (optional)",
            enabled = enabled,
            testTag = "idea-mood-input",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
        )
        Spacer(Modifier.height(16.dp))
        MultilineField(
            value = uiState.notes,
            onValueChange = viewModel::setNotes,
            label = "Notes (optional)",
            enabled = enabled,
            testTag = "idea-notes-input"
        )
        if (viewModel.isEditing) {
            Spacer(Modifier.height(16.dp))
            PickerField(
                label = "Status",
                noneLabel = "",
                options = LyricStatus.entries.map { it.ordinal to it.label },
                selectedId = uiState.status.ordinal,
                enabled = enabled,
                onSelect = { index -> index?.let { viewModel.setStatus(LyricStatus.entries[it]) } },
                testTag = "idea-status-picker",
                allowNone = false
            )
        }
        uiState.errorMessage?.let { FormError(it, "idea-form-error") }
        Spacer(Modifier.height(24.dp))
        SaveButton(isSaving = uiState.isSaving, onClick = viewModel::save, testTag = "idea-save-button")
        if (viewModel.isEditing) {
            val unsaved = viewModel.hasChanges(uiState)
            Spacer(Modifier.height(12.dp))
            GreywireGhostButton(
                onClick = onPromote,
                enabled = enabled && !unsaved,
                modifier = Modifier.fillMaxWidth().testTag("promote-idea-button")
            ) {
                Text("Promote to song")
            }
            if (unsaved) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Save your changes first to promote this idea.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GreywireMuted,
                    modifier = Modifier.testTag("promote-save-first")
                )
            }
            Spacer(Modifier.height(12.dp))
            DeleteButton("Delete idea", uiState.isDeleting, enabled, "delete-idea-button") { confirmDelete = true }
        }
        Spacer(Modifier.height(40.dp))
    }
}

// ─── Shared pieces ───

@Composable
internal fun MultilineField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    testTag: String,
    minLines: Int = 3
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        shape = RoundedCornerShape(10.dp),
        colors = greywireTextFieldColors(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Default),
        enabled = enabled,
        minLines = minLines,
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).testTag(testTag)
    )
}

@Composable
private fun DeleteButton(label: String, isDeleting: Boolean, enabled: Boolean, testTag: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag(testTag)) {
        Text(if (isDeleting) "Deleting..." else label, color = MaterialTheme.colorScheme.error)
    }
}

/** "2026-11-24…" (a song's date, sent as UTC midnight) to DatePicker's UTC millis. */
private fun parseApiDate(value: String): Long? = try {
    utcFormat("yyyy-MM-dd").parse(value.take(10))?.time
} catch (e: ParseException) {
    null
}

/** Any date: songs can be dated ahead, for a planned release. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongDateDialog(initialMillis: Long?, onConfirm: (Long?) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis ?: todayUtcMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags(),
        confirmButton = {
            TextButton(onClick = { onConfirm(state.selectedDateMillis) }, modifier = Modifier.testTag("date-confirm-button")) {
                Text("OK", color = GreywireCopper)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GreywireText) }
        }
    ) {
        DatePicker(state = state)
    }
}
