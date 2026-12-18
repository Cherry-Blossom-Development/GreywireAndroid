package com.cherryblossomdev.greywire.ui.screens

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.cherryblossomdev.greywire.data.AnalyticsRepository
import com.cherryblossomdev.greywire.data.LocalAnalytics
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.BandsRepository
import com.cherryblossomdev.greywire.data.MAX_BACKGROUND_SIDE
import com.cherryblossomdev.greywire.data.resizePhotoForUpload
import com.cherryblossomdev.greywire.network.BandPageInstrument
import com.cherryblossomdev.greywire.network.BandPageMember
import com.cherryblossomdev.greywire.network.BandPageSession
import com.cherryblossomdev.greywire.network.BandPageUpdate
import com.cherryblossomdev.greywire.network.RetrofitClient
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.LoadingFill
import com.cherryblossomdev.greywire.ui.components.ProfileAvatar
import com.cherryblossomdev.greywire.ui.components.TabContentMaxWidth
import com.cherryblossomdev.greywire.ui.components.formatCalendarDate
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.theme.GreywireBg
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSignal
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

// A band's public page setup (roadmap 3.2), opened by the owner from the band
// screen: publishing, the page's URL, story, background color and photo, each
// member's instruments, and the featured recordings in order. The page itself
// is on the Greywire community at /band/<url> (RetrofitClient.bandPageUrl).
// Instruments, songs, the photo and publishing save as they change; the URL,
// story and color save with Save.

/** The background color presets, as on iOS. */
private val BACKGROUND_PRESETS = listOf(
    "#141619", "#1c1f23", "#1a1a2e", "#16213e",
    "#0f3460", "#533483", "#7d1e6a", "#000000"
)

private val HEX_COLOR = Regex("^#[0-9a-fA-F]{6}$")

data class BandPageUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val bandName: String = "",
    // The settings saved with Save: as typed, and as last saved
    val url: String = "",
    val savedUrl: String = "",
    val story: String = "",
    val savedStory: String = "",
    val color: String = "",
    val savedColor: String = "",
    val isSavingSettings: Boolean = false,
    val settingsSaved: Boolean = false,
    val settingsError: String? = null,
    val isPublished: Boolean = false,
    val isPublishing: Boolean = false,
    val publishError: String? = null,
    val backgroundUrl: String? = null,
    val isSavingBackground: Boolean = false,
    val backgroundError: String? = null,
    val members: List<BandPageMember> = emptyList(),
    /** Each member's instruments on the page, by user id. */
    val memberInstruments: Map<Int, Set<Int>> = emptyMap(),
    val instruments: List<BandPageInstrument> = emptyList(),
    /** Members whose instruments are being saved. */
    val savingMembers: Set<Int> = emptySet(),
    val membersError: String? = null,
    /** The featured recordings, in page order. */
    val featured: List<BandPageSession> = emptyList(),
    /** The band's other recordings, newest first. */
    val others: List<BandPageSession> = emptyList(),
    val songsError: String? = null,
    val sessionExpired: Boolean = false
) {
    val hasUnsavedSettings: Boolean get() = url != savedUrl || story != savedStory || color != savedColor

    /** The live page, once it's published with a URL. */
    val publicUrl: String? get() = if (isPublished && savedUrl.isNotEmpty()) RetrofitClient.bandPageUrl(savedUrl) else null
}

class BandPageViewModel(
    private val repository: BandsRepository,
    private val bandId: Int
) : ViewModel() {

    private val _uiState = MutableStateFlow(BandPageUiState())
    val uiState: StateFlow<BandPageUiState> = _uiState

    /** Every recording, to put a song back among the others where it was. */
    private var allSessions: List<BandPageSession> = emptyList()
    /** The featured ids as last saved, to go back to if a save fails. */
    private var savedFeatured: List<Int> = emptyList()
    /** Each member's instruments as last saved. */
    private var savedInstruments: Map<Int, Set<Int>> = emptyMap()
    /** Saves of the same kind run one at a time, so they reach the server in order. */
    private val songsLock = Mutex()
    private val membersLock = Mutex()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, loadError = null)
            when (val result = repository.getPage(bandId)) {
                is AuthResult.Success -> {
                    val page = result.data
                    allSessions = page.sessions
                    savedFeatured = page.sessions.filter { it.onPage == 1 }.sortedBy { it.displayOrder }.map { it.id }
                    savedInstruments = page.members.associate { it.id to it.instrumentIds.toSet() }
                    _uiState.value = BandPageUiState(
                        isLoading = false,
                        bandName = page.bandName,
                        url = page.bandUrl,
                        savedUrl = page.bandUrl,
                        story = page.story,
                        savedStory = page.story,
                        color = page.backgroundColor,
                        savedColor = page.backgroundColor,
                        isPublished = page.isPublished,
                        backgroundUrl = page.backgroundPhotoUrl,
                        members = page.members,
                        memberInstruments = savedInstruments,
                        instruments = page.instruments,
                        featured = featuredFrom(savedFeatured),
                        others = othersExcept(savedFeatured)
                    )
                }
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    loadError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    private fun featuredFrom(ids: List<Int>): List<BandPageSession> =
        ids.mapNotNull { id -> allSessions.firstOrNull { it.id == id } }

    /** The recordings not in [featuredIds], newest first (as the backend lists them). */
    private fun othersExcept(featuredIds: List<Int>): List<BandPageSession> =
        allSessions.filter { it.id !in featuredIds }.sortedByDescending { it.recordedAt.orEmpty() }

    // ─── Settings ───

    /** Lowercase letters, numbers and hyphens, as the backend requires. */
    fun setUrl(value: String) {
        val cleaned = value.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.take(100)
        _uiState.value = _uiState.value.copy(url = cleaned, settingsSaved = false, settingsError = null)
    }

    fun setStory(value: String) {
        _uiState.value = _uiState.value.copy(story = value, settingsSaved = false, settingsError = null)
    }

    /** Keeps up to six hex digits after a "#"; empty means the default background. */
    fun setColor(value: String) {
        val digits = value.lowercase().filter { it in '0'..'9' || it in 'a'..'f' }.take(6)
        _uiState.value = _uiState.value.copy(
            color = if (digits.isEmpty()) "" else "#$digits",
            settingsSaved = false,
            settingsError = null
        )
    }

    fun saveSettings() {
        val state = _uiState.value
        if (state.isSavingSettings) return
        val story = state.story.trim()
        val error = when {
            state.url.isEmpty() -> "Choose a URL for the page."
            state.url.trim('-').isEmpty() -> "The URL needs a letter or a number."
            state.color.isNotEmpty() && !HEX_COLOR.matches(state.color) -> "The color needs six hex digits, like #1a1a2e."
            else -> null
        }
        if (error != null) {
            _uiState.value = state.copy(settingsError = error)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingSettings = true, settingsSaved = false, settingsError = null)
            val update = BandPageUpdate(bandUrl = state.url, story = story, backgroundColor = state.color)
            _uiState.value = when (val result = repository.updatePage(bandId, update)) {
                is AuthResult.Success -> _uiState.value.copy(
                    isSavingSettings = false,
                    settingsSaved = true,
                    savedUrl = state.url,
                    story = if (_uiState.value.story == state.story) story else _uiState.value.story,
                    savedStory = story,
                    savedColor = state.color
                )
                is AuthResult.Error -> _uiState.value.copy(
                    isSavingSettings = false,
                    settingsError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    /** Publishes or unpublishes the page; it needs a saved URL first. */
    fun setPublished(published: Boolean) {
        val state = _uiState.value
        if (state.isPublishing || (published && state.savedUrl.isEmpty())) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPublished = published, isPublishing = true, publishError = null)
            _uiState.value = when (val result = repository.updatePage(bandId, BandPageUpdate(isPublished = published))) {
                is AuthResult.Success -> _uiState.value.copy(isPublishing = false)
                is AuthResult.Error -> _uiState.value.copy(
                    isPublished = !published,
                    isPublishing = false,
                    publishError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    // ─── Background photo ───

    /** Shrinks the picked image to [MAX_BACKGROUND_SIDE] and uploads it. */
    fun uploadBackground(resolver: ContentResolver, uri: Uri) {
        if (_uiState.value.isSavingBackground) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingBackground = true, backgroundError = null)
            val jpeg = try {
                withContext(Dispatchers.IO) { resizePhotoForUpload(resolver, uri, MAX_BACKGROUND_SIDE) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isSavingBackground = false, backgroundError = "That file isn't an image the app can read.")
                return@launch
            }
            _uiState.value = when (val result = repository.uploadPageBackground(bandId, jpeg)) {
                is AuthResult.Success -> _uiState.value.copy(
                    isSavingBackground = false,
                    backgroundUrl = result.data.backgroundPhotoUrl
                )
                is AuthResult.Error -> _uiState.value.copy(
                    isSavingBackground = false,
                    backgroundError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    fun removeBackground() {
        if (_uiState.value.isSavingBackground) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingBackground = true, backgroundError = null)
            _uiState.value = when (val result = repository.removePageBackground(bandId)) {
                is AuthResult.Success -> _uiState.value.copy(isSavingBackground = false, backgroundUrl = null)
                is AuthResult.Error -> _uiState.value.copy(
                    isSavingBackground = false,
                    backgroundError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }

    // ─── Members' instruments ───

    fun toggleInstrument(memberId: Int, instrumentId: Int) {
        val current = _uiState.value.memberInstruments[memberId].orEmpty()
        val updated = if (instrumentId in current) current - instrumentId else current + instrumentId
        _uiState.value = _uiState.value.copy(
            memberInstruments = _uiState.value.memberInstruments + (memberId to updated),
            savingMembers = _uiState.value.savingMembers + memberId,
            membersError = null
        )
        viewModelScope.launch {
            membersLock.withLock {
                // The member's latest choice, which may have changed while waiting
                val ids = _uiState.value.memberInstruments[memberId].orEmpty()
                if (ids == savedInstruments[memberId].orEmpty()) {
                    _uiState.value = _uiState.value.copy(savingMembers = _uiState.value.savingMembers - memberId)
                    return@withLock
                }
                when (val result = repository.setPageMemberInstruments(bandId, memberId, ids.sorted())) {
                    is AuthResult.Success -> {
                        savedInstruments = savedInstruments + (memberId to ids)
                        _uiState.value = _uiState.value.copy(savingMembers = _uiState.value.savingMembers - memberId)
                    }
                    is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                        memberInstruments = _uiState.value.memberInstruments + (memberId to savedInstruments[memberId].orEmpty()),
                        savingMembers = _uiState.value.savingMembers - memberId,
                        membersError = result.message,
                        sessionExpired = result.unauthorized
                    )
                }
            }
        }
    }

    // ─── Featured songs ───

    fun feature(session: BandPageSession) {
        val ids = _uiState.value.featured.map { it.id } + session.id
        showFeatured(ids)
        saveSongs()
    }

    fun unfeature(session: BandPageSession) {
        showFeatured(_uiState.value.featured.map { it.id } - session.id)
        saveSongs()
    }

    private fun showFeatured(ids: List<Int>) {
        _uiState.value = _uiState.value.copy(featured = featuredFrom(ids), others = othersExcept(ids), songsError = null)
    }

    /** While dragging: moves the song with key [from] to where [to] is. Saved when the drag ends ([saveSongs]). */
    fun moveWhileDragging(from: Any, to: Any) {
        val songs = _uiState.value.featured.toMutableList()
        val fromIndex = songs.indexOfFirst { featuredKey(it) == from }
        val toIndex = songs.indexOfFirst { featuredKey(it) == to }
        if (fromIndex < 0 || toIndex < 0) return
        songs.add(toIndex, songs.removeAt(fromIndex))
        _uiState.value = _uiState.value.copy(featured = songs)
    }

    /** Moves a featured song up (-1) or down (+1) a place, for TalkBack's actions. */
    fun moveBy(session: BandPageSession, delta: Int) {
        val songs = _uiState.value.featured.toMutableList()
        val index = songs.indexOfFirst { it.id == session.id }
        val target = index + delta
        if (index < 0 || target !in songs.indices) return
        songs.add(target, songs.removeAt(index))
        _uiState.value = _uiState.value.copy(featured = songs)
        saveSongs()
    }

    fun saveSongs() {
        viewModelScope.launch {
            songsLock.withLock {
                val ids = _uiState.value.featured.map { it.id }
                if (ids == savedFeatured) return@withLock
                when (val result = repository.setPageSongs(bandId, ids)) {
                    is AuthResult.Success -> savedFeatured = ids
                    is AuthResult.Error -> {
                        // Back to what the server has
                        _uiState.value = _uiState.value.copy(
                            featured = featuredFrom(savedFeatured),
                            others = othersExcept(savedFeatured),
                            songsError = result.message,
                            sessionExpired = result.unauthorized
                        )
                    }
                }
            }
        }
    }
}

/** A featured song's key in the list (the other lists' rows use other keys). */
internal fun featuredKey(session: BandPageSession): String = "featured-${session.id}"

/** "#rrggbb" as a Color, or null if it isn't one. */
private fun hexColor(hex: String): Color? =
    if (HEX_COLOR.matches(hex)) Color(0xFF000000 or hex.substring(1).toLong(16)) else null

@Composable
internal fun BandPageScreen(
    viewModel: BandPageViewModel,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }
    val analytics = LocalAnalytics.current
    LaunchedEffect(Unit) { analytics?.recordFeature(AnalyticsRepository.BAND_PAGES) }

    // The URL, story and color save only with Save, so ask before leaving them
    var confirmDiscard by remember { mutableStateOf(false) }
    val back = { if (uiState.hasUnsavedSettings) confirmDiscard = true else onBack() }
    BackHandler(onBack = back)
    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard your changes?",
            text = "Your changes to the page URL, story or color haven't been saved.",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            onConfirm = { confirmDiscard = false; onBack() },
            onDismiss = { confirmDiscard = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("band-page-setup-screen")) {
        GreywireTopBar(title = "Band page", onBack = back)
        when {
            uiState.isLoading -> LoadingFill()
            uiState.loadError != null -> Column(
                modifier = Modifier.widthIn(max = TabContentMaxWidth).fillMaxWidth().padding(16.dp).align(Alignment.CenterHorizontally)
            ) {
                ErrorText(uiState.loadError!!, Modifier.testTag("band-page-error"))
                GreywireGhostButton(onClick = viewModel::load) { Text("Try again") }
            }
            else -> BandPageContent(uiState, viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BandPageContent(uiState: BandPageUiState, viewModel: BandPageViewModel) {
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        viewModel.moveWhileDragging(from.key, to.key)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    // Members whose full instrument list is open
    var editingMember by remember { mutableStateOf<Int?>(null) }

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
                    uiState.bandName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = GreywireText,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "A public page for your band on the Greywire community: your story, members and songs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GreywireMuted
                )
                Spacer(Modifier.height(20.dp))
                PublishCard(uiState, viewModel)
                Spacer(Modifier.height(16.dp))
                SettingsCard(uiState, viewModel)
                Spacer(Modifier.height(16.dp))
                BackgroundCard(uiState, viewModel)
                Spacer(Modifier.height(32.dp))
                Eyebrow("Members and instruments")
                Text(
                    "The instruments shown under each member on the page. Changes save straight away.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GreywireMuted
                )
                uiState.membersError?.let { FormError(it, "members-error") }
                Spacer(Modifier.height(12.dp))
            }
        }

        itemsIndexed(uiState.members, key = { _, member -> "member-${member.id}" }) { _, member ->
            Column(modifier = itemModifier) {
                MemberInstrumentsCard(
                    member = member,
                    selected = uiState.memberInstruments[member.id].orEmpty(),
                    instruments = uiState.instruments,
                    isEditing = editingMember == member.id,
                    isSaving = member.id in uiState.savingMembers,
                    onEdit = { editingMember = if (editingMember == member.id) null else member.id },
                    onToggle = { viewModel.toggleInstrument(member.id, it) }
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "songs-header") {
            Column(modifier = itemModifier) {
                Spacer(Modifier.height(24.dp))
                Eyebrow("Featured songs")
                Text(
                    if (uiState.featured.size > 1) "Played on the page in this order. Drag a song by its handle to reorder."
                    else "Recordings from the band to play on the page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GreywireMuted
                )
                uiState.songsError?.let { FormError(it, "songs-error") }
                Spacer(Modifier.height(12.dp))
                if (uiState.featured.isEmpty()) {
                    EmptyStateCard(
                        "No featured songs",
                        if (uiState.others.isEmpty()) "Upload a band practice on My Sessions and choose ${uiState.bandName} as its band, then feature it here."
                        else "Add recordings from the list below.",
                        modifier = Modifier.testTag("featured-empty")
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        itemsIndexed(uiState.featured, key = { _, session -> featuredKey(session) }) { index, session ->
            ReorderableItem(reorderState, key = featuredKey(session), modifier = itemModifier) { isDragging ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .then(if (isDragging) Modifier.shadow(8.dp, RoundedCornerShape(10.dp)) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDragging) GreywireSurface2 else GreywireSurface)
                        .border(1.dp, GreywireLine, RoundedCornerShape(10.dp))
                        .fillMaxWidth()
                        .semantics {
                            customActions = listOfNotNull(
                                if (index > 0) CustomAccessibilityAction("Move up") { viewModel.moveBy(session, -1); true } else null,
                                if (index < uiState.featured.lastIndex) CustomAccessibilityAction("Move down") { viewModel.moveBy(session, 1); true } else null
                            )
                        }
                        .testTag("band-page-song-${session.id}")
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
                            .testTag("drag-band-song-${session.id}")
                    )
                    Text("${index + 1}", style = MonoSmallStyle, color = GreywireMuted, modifier = Modifier.width(24.dp))
                    SongText(session, Modifier.weight(1f))
                    IconButton(onClick = { viewModel.unfeature(session) }, modifier = Modifier.testTag("unfeature-song-${session.id}")) {
                        Icon(Icons.Filled.Close, contentDescription = "Take ${songTitle(session)} off the page", tint = GreywireMuted)
                    }
                }
            }
        }

        if (uiState.others.isNotEmpty()) {
            item(key = "others-header") {
                Column(modifier = itemModifier) {
                    Spacer(Modifier.height(20.dp))
                    Eyebrow("The band's other recordings")
                    Spacer(Modifier.height(8.dp))
                }
            }
            itemsIndexed(uiState.others, key = { _, session -> "other-${session.id}" }) { _, session ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = itemModifier
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GreywireBg)
                        .border(1.dp, GreywireLine, RoundedCornerShape(10.dp))
                        .testTag("band-page-song-${session.id}")
                ) {
                    Spacer(Modifier.width(16.dp))
                    SongText(session, Modifier.weight(1f))
                    IconButton(onClick = { viewModel.feature(session) }, modifier = Modifier.testTag("feature-song-${session.id}")) {
                        Icon(Icons.Filled.Add, contentDescription = "Feature ${songTitle(session)}", tint = GreywireCopper)
                    }
                }
            }
        }

        item(key = "footer") {
            Column(modifier = itemModifier) {
                Spacer(Modifier.height(32.dp))
                uiState.publicUrl?.let { url ->
                    val uriHandler = LocalUriHandler.current
                    GreywireButton(
                        onClick = { uriHandler.openUri(url) },
                        modifier = Modifier.fillMaxWidth().testTag("view-public-page-button")
                    ) {
                        Text("View public page")
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

private fun songTitle(session: BandPageSession): String = session.name?.takeIf { it.isNotBlank() } ?: "Untitled"

@Composable
private fun SongText(session: BandPageSession, modifier: Modifier) {
    Column(modifier = modifier.padding(vertical = 12.dp)) {
        Text(songTitle(session), style = MaterialTheme.typography.bodyLarge, color = GreywireText)
        val meta = listOfNotNull(
            session.uploaderHandle?.let { "@$it" },
            session.instrumentName,
            session.recordedAt?.let { formatCalendarDate(it) }
        ).joinToString(" · ")
        if (meta.isNotEmpty()) Text(meta, style = MonoSmallStyle, color = GreywireMuted)
    }
}

@Composable
private fun PublishCard(uiState: BandPageUiState, viewModel: BandPageViewModel) {
    GreywireCard(modifier = Modifier.testTag("publish-toggle-card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Publish the page", style = MaterialTheme.typography.titleMedium, color = GreywireText)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        uiState.savedUrl.isEmpty() -> "Save a URL below first."
                        uiState.isPublished -> "Anyone with the link can see it."
                        else -> "Only you can see these settings until it's published."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = GreywireMuted
                )
                if (uiState.savedUrl.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        RetrofitClient.bandPageUrl(uiState.savedUrl).removePrefix("https://"),
                        style = MonoSmallStyle,
                        color = if (uiState.isPublished) GreywireSignal else GreywireMuted
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = uiState.isPublished,
                onCheckedChange = viewModel::setPublished,
                enabled = !uiState.isPublishing && (uiState.isPublished || uiState.savedUrl.isNotEmpty()),
                colors = greywireSwitchColors(),
                modifier = Modifier
                    .semantics { contentDescription = "Publish the page" }
                    .testTag("publish-switch")
            )
        }
        uiState.publishError?.let { FormError(it, "publish-error") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCard(uiState: BandPageUiState, viewModel: BandPageViewModel) {
    GreywireCard {
        Text("Page settings", style = MaterialTheme.typography.titleMedium, color = GreywireText)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = uiState.url,
            onValueChange = viewModel::setUrl,
            label = { Text("Page URL") },
            prefix = { Text("/band/", color = GreywireMuted) },
            placeholder = { Text("my-band", color = GreywireMuted) },
            supportingText = { Text("Lowercase letters, numbers and hyphens.") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = greywireTextFieldColors(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth().testTag("band-url-input")
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.story,
            onValueChange = viewModel::setStory,
            label = { Text("Your story") },
            minLines = 4,
            shape = RoundedCornerShape(10.dp),
            colors = greywireTextFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().testTag("band-story-input")
        )
        Spacer(Modifier.height(20.dp))
        Text("Background color", style = MaterialTheme.typography.bodyMedium, color = GreywireText)
        Text("Shown behind the page, under any photo.", style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BACKGROUND_PRESETS.forEachIndexed { index, hex ->
                val selected = uiState.color.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(hexColor(hex) ?: Color.Black)
                        .border(if (selected) 3.dp else 1.dp, if (selected) GreywireCopper else GreywireLine, CircleShape)
                        .toggleable(value = selected, role = Role.RadioButton, onValueChange = { viewModel.setColor(hex) })
                        .semantics { contentDescription = "Color $hex" }
                        .testTag("color-preset-$index")
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = uiState.color,
                onValueChange = viewModel::setColor,
                label = { Text("Hex") },
                placeholder = { Text("Default", color = GreywireMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = greywireTextFieldColors(),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
                modifier = Modifier.width(150.dp).testTag("background-color-input")
            )
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(hexColor(uiState.color) ?: GreywireBg)
                    .border(1.dp, GreywireLine, RoundedCornerShape(8.dp))
            )
            if (uiState.color.isNotEmpty()) {
                TextButton(onClick = { viewModel.setColor("") }, modifier = Modifier.padding(top = 8.dp).testTag("color-reset-button")) {
                    Text("Default", color = GreywireCopper)
                }
            }
        }
        uiState.settingsError?.let { FormError(it, "settings-error") }
        if (uiState.settingsSaved && !uiState.hasUnsavedSettings) {
            Spacer(Modifier.height(16.dp))
            Text("Saved", style = MaterialTheme.typography.bodyMedium, color = GreywireSignal, modifier = Modifier.testTag("settings-saved"))
        }
        Spacer(Modifier.height(20.dp))
        if (uiState.hasUnsavedSettings || uiState.isSavingSettings) {
            SaveButton(isSaving = uiState.isSavingSettings, onClick = viewModel::saveSettings, testTag = "save-settings-button")
        } else {
            GreywireButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().testTag("save-settings-button")) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun BackgroundCard(uiState: BandPageUiState, viewModel: BandPageViewModel) {
    val context = LocalContext.current
    var confirmRemove by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.uploadBackground(context.contentResolver, it) }
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = "Remove the background photo?",
            text = "The page will show its background color instead.",
            confirmLabel = "Remove",
            dismissLabel = "Keep",
            onConfirm = { confirmRemove = false; viewModel.removeBackground() },
            onDismiss = { confirmRemove = false }
        )
    }

    GreywireCard {
        Text("Background photo", style = MaterialTheme.typography.titleMedium, color = GreywireText)
        Spacer(Modifier.height(12.dp))
        val url = uiState.backgroundUrl
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = "The background photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(GreywireSurface2)
                    .testTag("background-preview")
            )
        } else {
            Text("No photo: the page shows its background color.", style = MaterialTheme.typography.bodyMedium, color = GreywireMuted)
        }
        uiState.backgroundError?.let { FormError(it, "background-error") }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GreywireGhostButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !uiState.isSavingBackground,
                modifier = Modifier.testTag("upload-background-button")
            ) {
                if (uiState.isSavingBackground) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = GreywireMuted, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Saving...", style = MaterialTheme.typography.labelMedium)
                } else {
                    Text(if (url != null) "Change photo" else "Add a photo", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (url != null) {
                TextButton(
                    onClick = { confirmRemove = true },
                    enabled = !uiState.isSavingBackground,
                    modifier = Modifier.testTag("remove-background-button")
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberInstrumentsCard(
    member: BandPageMember,
    selected: Set<Int>,
    instruments: List<BandPageInstrument>,
    isEditing: Boolean,
    isSaving: Boolean,
    onEdit: () -> Unit,
    onToggle: (Int) -> Unit
) {
    GreywireCard(modifier = Modifier.testTag("member-instruments-${member.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(member.photoPath, member.displayName, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(member.displayName, style = MaterialTheme.typography.titleMedium, color = GreywireText)
                Text(
                    "@${member.handle}" + if (member.role == "owner") " · owner" else "",
                    style = MonoSmallStyle,
                    color = GreywireMuted
                )
            }
            if (isSaving) {
                CircularProgressIndicator(Modifier.size(16.dp), color = GreywireMuted, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = onEdit, modifier = Modifier.testTag("edit-instruments-${member.id}")) {
                Text(if (isEditing) "Done" else "Edit", color = GreywireCopper)
            }
        }
        Spacer(Modifier.height(12.dp))
        // Editing shows every instrument to pick from; otherwise only the chosen ones
        val shown = if (isEditing) instruments else instruments.filter { it.id in selected }
        if (shown.isEmpty()) {
            Text("No instruments chosen.", style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shown.forEach { instrument ->
                    val isOn = instrument.id in selected
                    Text(
                        instrument.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOn) GreywireBg else GreywireText,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isOn) GreywireCopper else GreywireSurface2)
                            .then(
                                if (isEditing) Modifier.toggleable(value = isOn, role = Role.Checkbox, onValueChange = { onToggle(instrument.id) })
                                else Modifier
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("instrument-chip-${member.id}-${instrument.id}")
                    )
                }
            }
        }
    }
}
