package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.BandsRepository
import com.cherryblossomdev.greywire.network.Setlist
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.TabContentMaxWidth
import com.cherryblossomdev.greywire.ui.components.countLabel
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

// A band's set list (roadmap 2.6), opened from the band screen: its songs in
// order. Any member can add, remove and drag songs (each change saves the
// whole list), rename the set list or delete it, as on the web.

/** A song in the list. [key] stays with it while it's dragged (titles can repeat). */
data class SetlistSong(val key: Long, val title: String)

data class SetlistUiState(
    val name: String,
    val songs: List<SetlistSong>,
    val newSong: String = "",
    val isRenaming: Boolean = false,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null,
    /** The set list was deleted: go back to the band. */
    val isDeleted: Boolean = false,
    val sessionExpired: Boolean = false
)

class SetlistViewModel(
    private val repository: BandsRepository,
    private val bandId: Int,
    setlist: Setlist
) : ViewModel() {

    private val setlistId = setlist.id
    private var nextKey = 0L
    /** The songs as last saved, to go back to if a save fails. */
    private var saved: List<String> = setlist.songs
    /** Saves run one at a time, so they reach the server in order. */
    private val saveLock = Mutex()

    private val _uiState = MutableStateFlow(SetlistUiState(name = setlist.name, songs = keyed(setlist.songs)))
    val uiState: StateFlow<SetlistUiState> = _uiState

    private fun keyed(titles: List<String>) = titles.map { SetlistSong(nextKey++, it) }

    fun setNewSong(value: String) {
        _uiState.value = _uiState.value.copy(newSong = value.take(255), errorMessage = null)
    }

    /** Adds the typed song to the end. Returns whether one was added. */
    fun addSong(): Boolean {
        val title = _uiState.value.newSong.trim()
        if (title.isEmpty()) return false
        _uiState.value = _uiState.value.copy(songs = _uiState.value.songs + SetlistSong(nextKey++, title), newSong = "")
        saveSongs()
        return true
    }

    fun removeSong(song: SetlistSong) {
        _uiState.value = _uiState.value.copy(songs = _uiState.value.songs.filter { it.key != song.key })
        saveSongs()
    }

    /** While dragging: moves the song with key [from] to where [to] is. Saved when the drag ends ([saveSongs]). */
    fun moveWhileDragging(from: Any, to: Any) {
        val songs = _uiState.value.songs.toMutableList()
        val fromIndex = songs.indexOfFirst { it.key == from }
        val toIndex = songs.indexOfFirst { it.key == to }
        if (fromIndex < 0 || toIndex < 0) return
        songs.add(toIndex, songs.removeAt(fromIndex))
        _uiState.value = _uiState.value.copy(songs = songs)
    }

    /** Moves a song up (-1) or down (+1) a place, for TalkBack's actions. */
    fun moveBy(song: SetlistSong, delta: Int) {
        val songs = _uiState.value.songs.toMutableList()
        val index = songs.indexOfFirst { it.key == song.key }
        val target = index + delta
        if (index < 0 || target !in songs.indices) return
        songs.add(target, songs.removeAt(index))
        _uiState.value = _uiState.value.copy(songs = songs)
        saveSongs()
    }

    fun saveSongs() {
        val titles = _uiState.value.songs.map { it.title }
        if (titles == saved) return
        viewModelScope.launch {
            saveLock.withLock {
                when (val result = repository.saveSongs(bandId, setlistId, titles)) {
                    is AuthResult.Success -> saved = result.data.songs
                    is AuthResult.Error -> {
                        // Back to what the server has
                        _uiState.value = _uiState.value.copy(
                            songs = keyed(saved),
                            sessionExpired = result.unauthorized,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun rename(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == _uiState.value.name || _uiState.value.isRenaming) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRenaming = true, errorMessage = null)
            _uiState.value = when (val result = repository.renameSetlist(bandId, setlistId, trimmed)) {
                is AuthResult.Success -> _uiState.value.copy(isRenaming = false, name = result.data.setlist?.name ?: trimmed)
                is AuthResult.Error -> _uiState.value.copy(
                    isRenaming = false,
                    sessionExpired = result.unauthorized,
                    errorMessage = result.message
                )
            }
        }
    }

    fun delete() {
        if (_uiState.value.isDeleting) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true, errorMessage = null)
            _uiState.value = when (val result = repository.deleteSetlist(bandId, setlistId)) {
                is AuthResult.Success -> _uiState.value.copy(isDeleting = false, isDeleted = true)
                is AuthResult.Error -> _uiState.value.copy(
                    isDeleting = false,
                    sessionExpired = result.unauthorized,
                    errorMessage = result.message
                )
            }
        }
    }
}

@Composable
internal fun SetlistScreen(
    viewModel: SetlistViewModel,
    bandName: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRenaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }
    LaunchedEffect(uiState.isDeleted) { if (uiState.isDeleted) onDeleted() }

    if (isRenaming) {
        SetlistNameDialog(
            title = "Rename set list",
            initialName = uiState.name,
            confirmLabel = "Save",
            onConfirm = { isRenaming = false; viewModel.rename(it) },
            onDismiss = { isRenaming = false }
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete ${uiState.name}?",
            text = "The set list will be deleted for everyone in $bandName. This can't be undone.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            onConfirm = { confirmDelete = false; viewModel.delete() },
            onDismiss = { confirmDelete = false }
        )
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        viewModel.moveWhileDragging(from.key, to.key)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("setlist-screen")) {
        GreywireTopBar(title = "Set list", onBack = onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val itemModifier = Modifier.widthIn(max = TabContentMaxWidth).fillMaxWidth().padding(horizontal = 16.dp)
            item(key = "header") {
                Column(modifier = itemModifier) {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        uiState.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = GreywireText,
                        modifier = Modifier.semantics { heading() }.testTag("setlist-name")
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$bandName · ${countLabel(uiState.songs.size, "song")}",
                        style = MonoSmallStyle,
                        color = GreywireMuted
                    )
                    Spacer(Modifier.height(16.dp))
                    GreywireGhostButton(
                        onClick = { isRenaming = true },
                        enabled = !uiState.isRenaming,
                        modifier = Modifier.testTag("rename-setlist-button")
                    ) {
                        Text(if (uiState.isRenaming) "Renaming..." else "Rename", style = MaterialTheme.typography.labelMedium)
                    }
                    uiState.errorMessage?.let { FormError(it, "setlist-error") }
                    Spacer(Modifier.height(24.dp))
                    Eyebrow("Songs")
                    if (uiState.songs.size > 1) {
                        Text("Drag a song by its handle to reorder.", style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (uiState.songs.isEmpty()) {
                        EmptyStateCard(
                            "No songs yet",
                            "Add the songs below, in the order you'll play them.",
                            modifier = Modifier.testTag("setlist-empty")
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            itemsIndexed(uiState.songs, key = { _, song -> song.key }) { index, song ->
                ReorderableItem(reorderState, key = song.key, modifier = itemModifier) { isDragging ->
                    val number = index + 1
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .then(if (isDragging) Modifier.shadow(8.dp, RoundedCornerShape(10.dp)) else Modifier)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDragging) GreywireSurface2 else GreywireSurface)
                            .fillMaxWidth()
                            .semantics {
                                customActions = listOfNotNull(
                                    if (index > 0) CustomAccessibilityAction("Move up") { viewModel.moveBy(song, -1); true } else null,
                                    if (index < uiState.songs.lastIndex) CustomAccessibilityAction("Move down") { viewModel.moveBy(song, 1); true } else null
                                )
                            }
                            .testTag("setlist-song-$number")
                    ) {
                        Icon(
                            Icons.Filled.DragHandle,
                            contentDescription = "Reorder",
                            tint = GreywireMuted,
                            modifier = Modifier
                                .draggableHandle(
                                    onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                                    onDragStopped = { viewModel.saveSongs() }
                                )
                                .padding(12.dp)
                                .size(24.dp)
                                .testTag("drag-song-$number")
                        )
                        Text("$number", style = MonoSmallStyle, color = GreywireMuted, modifier = Modifier.width(28.dp))
                        Text(
                            song.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = GreywireText,
                            modifier = Modifier.weight(1f).padding(vertical = 12.dp)
                        )
                        IconButton(onClick = { viewModel.removeSong(song) }, modifier = Modifier.testTag("remove-song-$number")) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove ${song.title}", tint = GreywireMuted)
                        }
                    }
                }
            }
            item(key = "footer") {
                Column(modifier = itemModifier) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val add = {
                            if (viewModel.addSong()) {
                                // Keep the field in view under the new song
                                scope.launch { listState.animateScrollToItem(listState.layoutInfo.totalItemsCount - 1) }
                            }
                        }
                        OutlinedTextField(
                            value = uiState.newSong,
                            onValueChange = viewModel::setNewSong,
                            label = { Text("Add a song") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = greywireTextFieldColors(),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            // Done adds the song and keeps the keyboard up for the next one
                            keyboardActions = KeyboardActions(onDone = { add() }),
                            modifier = Modifier.weight(1f).testTag("add-song-input")
                        )
                        GreywireButton(
                            onClick = { add() },
                            enabled = uiState.newSong.isNotBlank(),
                            modifier = Modifier.padding(top = 8.dp).testTag("add-song-button")
                        ) { Text("Add") }
                    }
                    Spacer(Modifier.height(32.dp))
                    HorizontalRule()
                    Spacer(Modifier.height(24.dp))
                    DangerButton(
                        label = "Delete set list",
                        isBusy = uiState.isDeleting,
                        testTag = "delete-setlist-button",
                        onClick = { confirmDelete = true }
                    )
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun HorizontalRule() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(GreywireLine))
}

/** Asks for a set list's name: to create one, or to rename it. */
@Composable
internal fun SetlistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    val canConfirm = name.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags().testTag("setlist-name-dialog"),
        containerColor = GreywireSurface,
        titleContentColor = GreywireText,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(255) },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = greywireTextFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm(name) }),
                modifier = Modifier.fillMaxWidth().testTag("setlist-name-input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = canConfirm,
                modifier = Modifier.testTag("setlist-name-confirm-button")
            ) { Text(confirmLabel, color = if (canConfirm) MaterialTheme.colorScheme.primary else GreywireMuted) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GreywireText) }
        }
    )
}
