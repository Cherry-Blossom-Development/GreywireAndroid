package com.cherryblossomdev.greywire.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.LyricsRepository
import com.cherryblossomdev.greywire.network.Lyric
import com.cherryblossomdev.greywire.network.LyricStatus
import com.cherryblossomdev.greywire.network.Song
import com.cherryblossomdev.greywire.network.SongStatus
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireSectionPicker
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.InitialAvatar
import com.cherryblossomdev.greywire.ui.components.LoadingFill
import com.cherryblossomdev.greywire.ui.components.SectionOption
import com.cherryblossomdev.greywire.ui.components.countLabel
import com.cherryblossomdev.greywire.ui.components.formatShortDate
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.components.readableWidth
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSignal
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Lyric Lab (roadmap 3.1), opened from a card on the Sessions tab, as on iOS:
// the user's songs (their own and those shared with them) and their ideas
// (lyrics in no song). Songs and ideas are shared with Prosaurus. The forms
// (LyricLabForms.kt) open inside it.

enum class LyricLabSection { Songs, Ideas }

/** A form open over the lists. */
sealed class LyricLabForm {
    object NewSong : LyricLabForm()
    data class EditSong(val song: Song) : LyricLabForm()
    object QuickIdea : LyricLabForm()
    data class EditIdea(val idea: Lyric) : LyricLabForm()
    /** Promote to Song: a new song, with the idea as its first lyric. */
    data class PromoteIdea(val idea: Lyric) : LyricLabForm()
}

data class LyricLabUiState(
    val songs: List<Song> = emptyList(),
    val ideas: List<Lyric> = emptyList(),
    val section: LyricLabSection = LyricLabSection.Songs,
    val form: LyricLabForm? = null,
    /** A new one each time a form opens, so its view model starts fresh. */
    val formKey: Int = 0,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false
) {
    val mySongs: List<Song> get() = songs.filter { it.isOwner }
    val sharedSongs: List<Song> get() = songs.filter { !it.isOwner }
}

class LyricLabViewModel(private val repository: LyricsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LyricLabUiState())
    val uiState: StateFlow<LyricLabUiState> = _uiState

    fun selectSection(section: LyricLabSection) {
        _uiState.value = _uiState.value.copy(section = section)
    }

    fun openForm(form: LyricLabForm) {
        _uiState.value = _uiState.value.copy(form = form, formKey = _uiState.value.formKey + 1)
    }

    /**
     * Back from a form. After a change, reload (a deleted song's lyrics become
     * ideas) and show the section the change was in.
     */
    fun closeForm(changed: Boolean) {
        val form = _uiState.value.form
        val section = when (form) {
            is LyricLabForm.QuickIdea, is LyricLabForm.EditIdea -> LyricLabSection.Ideas
            is LyricLabForm.NewSong, is LyricLabForm.EditSong, is LyricLabForm.PromoteIdea -> LyricLabSection.Songs
            null -> _uiState.value.section
        }
        _uiState.value = _uiState.value.copy(form = null, section = if (changed) section else _uiState.value.section)
        if (changed) load()
    }

    fun onSessionExpired() {
        _uiState.value = _uiState.value.copy(sessionExpired = true)
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val songs = async { repository.getSongs() }
            val ideas = async { repository.getIdeas() }
            val results = listOf(songs.await(), ideas.await())
            if (results.any { it is AuthResult.Error && it.unauthorized }) {
                _uiState.value = _uiState.value.copy(isLoading = false, sessionExpired = true)
                return@launch
            }
            val state = _uiState.value
            _uiState.value = state.copy(
                songs = (songs.await() as? AuthResult.Success)?.data?.songs ?: state.songs,
                ideas = (ideas.await() as? AuthResult.Success)?.data?.lyrics ?: state.ideas,
                isLoading = false,
                hasLoaded = true,
                errorMessage = results.filterIsInstance<AuthResult.Error>().firstOrNull()?.message
            )
        }
    }
}

/** The card on My Sessions that opens Lyric Lab. */
@Composable
internal fun LyricLabCard(onClick: () -> Unit) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("lyric-lab-card")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar("Lyric Lab", icon = Icons.Filled.FormatQuote)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Lyric Lab", style = MaterialTheme.typography.titleMedium, color = GreywireText)
                Text("Write and organize your lyrics", style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GreywireMuted)
        }
    }
}

@Composable
internal fun LyricLabScreen(
    viewModel: LyricLabViewModel,
    repository: LyricsRepository,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }

    when (val form = uiState.form) {
        null -> {
            BackHandler(onBack = onBack)
            LyricLabLists(uiState, viewModel, onBack)
        }
        is LyricLabForm.NewSong, is LyricLabForm.EditSong, is LyricLabForm.PromoteIdea -> {
            val song = (form as? LyricLabForm.EditSong)?.song
            val idea = (form as? LyricLabForm.PromoteIdea)?.idea
            val formViewModel = viewModel(key = "song-form-${uiState.formKey}") { SongFormViewModel(repository, song, idea) }
            val isBusy = formViewModel.uiState.collectAsState().value.isBusy
            BackHandler { if (!isBusy) viewModel.closeForm(changed = false) }
            SongFormScreen(
                formViewModel,
                onBack = { viewModel.closeForm(changed = false) },
                onDone = { viewModel.closeForm(changed = true) },
                onSessionExpired = viewModel::onSessionExpired
            )
        }
        is LyricLabForm.QuickIdea, is LyricLabForm.EditIdea -> {
            val idea = (form as? LyricLabForm.EditIdea)?.idea
            val formViewModel = viewModel(key = "idea-form-${uiState.formKey}") { IdeaFormViewModel(repository, idea) }
            val isBusy = formViewModel.uiState.collectAsState().value.isBusy
            BackHandler { if (!isBusy) viewModel.closeForm(changed = false) }
            IdeaFormScreen(
                formViewModel,
                onBack = { viewModel.closeForm(changed = false) },
                onPromote = { idea?.let { viewModel.openForm(LyricLabForm.PromoteIdea(it)) } },
                onDone = { viewModel.closeForm(changed = true) },
                onSessionExpired = viewModel::onSessionExpired
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricLabLists(uiState: LyricLabUiState, viewModel: LyricLabViewModel, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("lyric-lab-screen")) {
        GreywireTopBar(title = "Lyric Lab", onBack = onBack, actions = { AddMenu(viewModel::openForm) })
        Box(modifier = Modifier.readableWidth()) {
            GreywireSectionPicker(
                options = listOf(
                    SectionOption(LyricLabSection.Songs, "Songs", badge = uiState.songs.size, testTag = "lyric-lab-section-songs"),
                    SectionOption(LyricLabSection.Ideas, "Ideas", badge = uiState.ideas.size, testTag = "lyric-lab-section-ideas")
                ),
                selected = uiState.section,
                onSelect = viewModel::selectSection,
                mutedBadges = true
            )
        }
        if (!uiState.hasLoaded && uiState.isLoading) {
            LoadingFill()
            return@Column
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
                uiState.errorMessage?.let { ErrorText(it, Modifier.testTag("lyric-lab-error")) }
                when (uiState.section) {
                    LyricLabSection.Songs -> SongsSection(uiState, onOpen = { song ->
                        // Viewers can't edit; the song screen (step 4) will open for everyone
                        if (song.canEdit) viewModel.openForm(LyricLabForm.EditSong(song))
                    })
                    LyricLabSection.Ideas -> IdeasSection(uiState.ideas, onOpen = {
                        viewModel.openForm(LyricLabForm.EditIdea(it))
                    })
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** The top bar's "+": a quick idea or a new song, as on iOS. */
@Composable
private fun AddMenu(onOpen: (LyricLabForm) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.testTag("lyric-lab-add-button")) {
            Icon(Icons.Filled.Add, contentDescription = "Add", tint = GreywireCopper)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = GreywireSurface,
            modifier = Modifier.popupTestTags()
        ) {
            DropdownMenuItem(
                text = { Text("Quick idea", color = GreywireText) },
                leadingIcon = { Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = GreywireMuted) },
                onClick = { expanded = false; onOpen(LyricLabForm.QuickIdea) },
                modifier = Modifier.testTag("quick-idea-item")
            )
            DropdownMenuItem(
                text = { Text("New song", color = GreywireText) },
                leadingIcon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = GreywireMuted) },
                onClick = { expanded = false; onOpen(LyricLabForm.NewSong) },
                modifier = Modifier.testTag("new-song-item")
            )
        }
    }
}

@Composable
private fun SongsSection(uiState: LyricLabUiState, onOpen: (Song) -> Unit) {
    if (uiState.songs.isEmpty()) {
        EmptyStateCard(
            "No songs yet",
            "Create a song to organize your lyrics into verses, choruses and more. Tap + to start one.",
            Modifier.testTag("songs-empty")
        )
        return
    }
    if (uiState.mySongs.isNotEmpty()) {
        Eyebrow("My songs · ${countLabel(uiState.mySongs.size, "song")}")
        Spacer(Modifier.height(2.dp))
        uiState.mySongs.forEach { song ->
            SongRow(song, onOpen)
            Spacer(Modifier.height(8.dp))
        }
    }
    if (uiState.sharedSongs.isNotEmpty()) {
        if (uiState.mySongs.isNotEmpty()) Spacer(Modifier.height(16.dp))
        Eyebrow("Collaborations")
        Spacer(Modifier.height(2.dp))
        uiState.sharedSongs.forEach { song ->
            SongRow(song, onOpen)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SongRow(song: Song, onOpen: (Song) -> Unit) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = song.canEdit) { onOpen(song) }
            .testTag("song-${song.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium,
                color = GreywireText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Badge(song.songStatus.label, songStatusColor(song.songStatus))
        }
        song.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = GreywireMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            song.genre?.takeIf { it.isNotBlank() }?.let { Badge(it, GreywireMuted, background = GreywireSurface2) }
            if (!song.isOwner) {
                Badge(song.role.orEmpty().replaceFirstChar { it.uppercase() }, GreywireCopper)
                if (song.ownerHandle != null) {
                    Text("by @${song.ownerHandle}", style = MaterialTheme.typography.bodySmall, color = GreywireMuted, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            val count = song.lyricCount ?: 0
            if (count > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics { contentDescription = countLabel(count, "lyric") }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null, tint = GreywireMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$count", style = MonoSmallStyle, color = GreywireMuted)
                }
            }
        }
    }
}

@Composable
private fun IdeasSection(ideas: List<Lyric>, onOpen: (Lyric) -> Unit) {
    if (ideas.isEmpty()) {
        EmptyStateCard(
            "No ideas yet",
            "Capture a line or a verse as it comes to you, then build it into a song later. Tap + for a quick idea.",
            Modifier.testTag("ideas-empty")
        )
        return
    }
    Eyebrow(countLabel(ideas.size, "idea"))
    Spacer(Modifier.height(2.dp))
    ideas.forEach { idea ->
        IdeaRow(idea, onOpen)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun IdeaRow(idea: Lyric, onOpen: (Lyric) -> Unit) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpen(idea) }
            .testTag("idea-${idea.id}")
    ) {
        idea.title?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
        }
        Text(idea.preview, style = MaterialTheme.typography.bodyMedium, color = GreywireText, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            idea.mood?.takeIf { it.isNotBlank() }?.let { Badge(it, MoodColor) }
            Badge(idea.lyricStatus.label, lyricStatusColor(idea.lyricStatus))
            Spacer(Modifier.weight(1f))
            idea.createdAt?.let { Text(formatShortDate(it), style = MonoSmallStyle, color = GreywireMuted) }
        }
    }
}

/** A small label in [color] on a tint of it, as iOS's badges. */
@Composable
internal fun Badge(text: String, color: Color, background: Color = color.copy(alpha = 0.2f)) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .background(background, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

// The badge colors match iOS. Blue and purple aren't in the site's palette;
// these are lightened to read on the dark background.
private val StatusBlue = Color(0xFF6FA8DC)
private val StatusPurple = Color(0xFFB48EDB)
private val MoodColor = StatusPurple

internal fun songStatusColor(status: SongStatus): Color = when (status) {
    SongStatus.IDEA -> GreywireMuted
    SongStatus.WRITING -> StatusBlue
    SongStatus.COMPLETE -> GreywireSignal
    SongStatus.RECORDED -> StatusPurple
    SongStatus.RELEASED -> GreywireCopper
}

internal fun lyricStatusColor(status: LyricStatus): Color = when (status) {
    LyricStatus.DRAFT -> GreywireMuted
    LyricStatus.IN_PROGRESS -> StatusBlue
    LyricStatus.COMPLETE -> GreywireSignal
    LyricStatus.ARCHIVED -> GreywireMuted
}
