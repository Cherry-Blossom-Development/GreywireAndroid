package com.cherryblossomdev.greywire.ui.screens

import android.Manifest
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.cherryblossomdev.greywire.ui.theme.GreywireSignal
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import kotlinx.coroutines.delay
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.BandsRepository
import com.cherryblossomdev.greywire.data.MAX_UPLOAD_BYTES
import com.cherryblossomdev.greywire.data.MAX_UPLOAD_MB
import com.cherryblossomdev.greywire.data.RecordingService
import com.cherryblossomdev.greywire.data.SessionRecorder
import com.cherryblossomdev.greywire.network.AudioDefaults
import com.cherryblossomdev.greywire.data.SessionsRepository
import com.cherryblossomdev.greywire.data.tooLargeMessage
import com.cherryblossomdev.greywire.network.Band
import com.cherryblossomdev.greywire.network.Instrument
import com.cherryblossomdev.greywire.network.Session
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.components.readableWidth
import com.cherryblossomdev.greywire.ui.theme.GreywireBg
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

// Uploading a recording (roadmap 2.2): pick an audio file, name it, say
// whether it's a band practice or a solo take, and when it was recorded.
// Opens inside the Sessions tab, like a session. Uses the single-request
// upload (POST /api/sessions), as the Prosaurus app does; the server
// transcodes it before answering. Over the free-tier limit it answers 402,
// and the screen hands the message to the paywall.

/**
 * An audio file for upload in the app's cache: one picked (and copied), or
 * one recorded here, which has [recordedSeconds].
 */
data class PickedAudio(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val size: Long,
    val recordedSeconds: Int? = null
) {
    val isRecording: Boolean get() = recordedSeconds != null
}

/** What a confirmed "discard the recording" leads to. */
enum class PendingDiscard { Close, RecordAgain }

/** The earliest recording date the backend accepts (MIN_RECORDED_YEAR). */
private const val MIN_RECORDED_YEAR = 1950

enum class UploadType(val apiValue: String, val label: String) {
    Band("band", "Band practice"),
    Solo("individual", "Solo take")
}

data class SessionUploadUiState(
    val picked: PickedAudio? = null,
    val isPreparing: Boolean = false,
    val name: String = "",
    /** The user typed the name; suggestions and the file's name leave it alone. */
    val nameTyped: Boolean = false,
    /**
     * Names to suggest for a band practice, as on the web: the user's most
     * used names for the band (most used first), then the songs on the band's
     * set lists (A to Z).
     */
    val nameSuggestions: List<String> = emptyList(),
    val type: UploadType = UploadType.Band,
    val bands: List<Band> = emptyList(),
    val bandId: Int? = null,
    val instruments: List<Instrument> = emptyList(),
    val instrumentId: Int? = null,
    /** UTC midnight of the recording date (what DatePicker uses), or null for no date. */
    val recordedAtMillis: Long? = todayUtcMillis(),
    val isUploading: Boolean = false,
    val errorMessage: String? = null,
    /** The backend's message when a free-tier limit was reached (402). */
    val paywallMessage: String? = null,
    val uploaded: Session? = null,
    val sessionExpired: Boolean = false,
    /** Recording now (roadmap 2.3); [SessionUploadViewModel.recordingSeconds] has the time. */
    val isRecording: Boolean = false,
    /** Stopped, and the file is being finished. */
    val isFinishingRecording: Boolean = false,
    /** About how many minutes fit under the upload limit with the user's settings. */
    val recordingLimitMinutes: Int = 0,
    /** Said after a recording stops itself at the upload limit. */
    val recordingNotice: String? = null,
    /** Waiting for the user to confirm throwing a recording away. */
    val pendingDiscard: PendingDiscard? = null
) {
    val isBusy: Boolean get() = isPreparing || isUploading || isRecording || isFinishingRecording
    val canUpload: Boolean get() = picked != null && !isBusy
    /** Leaving would lose a recording made here. */
    val hasUnsavedRecording: Boolean get() = isRecording || isFinishingRecording || picked?.isRecording == true
}

class SessionUploadViewModel(
    private val repository: SessionsRepository,
    private val bandsRepository: BandsRepository,
    private val appContext: Context
) : ViewModel() {

    private val cacheDir: File = appContext.cacheDir
    private val _uiState = MutableStateFlow(SessionUploadUiState(recordingLimitMinutes = limitMinutes(AudioDefaults())))
    val uiState: StateFlow<SessionUploadUiState> = _uiState

    private val recorder = SessionRecorder(appContext, viewModelScope)
    /** Separate from [uiState], so the clock and meter don't redraw the whole form. */
    val recordingSeconds: StateFlow<Int> = recorder.seconds
    val recordingLevel: StateFlow<Float> = recorder.level
    /** The user's recording settings from the web; the backend's defaults until they load. */
    private var audioDefaults = AudioDefaults()

    init {
        viewModelScope.launch {
            recorder.limitReached.collect { reached -> if (reached) finishRecording(atLimit = true) }
        }
    }

    /** The picked file's name without its extension, the name to fall back on. */
    private var fileName: String? = null
    /** The user's most used name for the chosen band, filled in for a band practice. */
    private var commonName: String? = null
    /** The band [SessionUploadUiState.nameSuggestions] are for, so they load once per band. */
    private var suggestionsBandId: Int? = null
    private var suggestionsJob: Job? = null

    /** Loads the bands and instruments for the pickers; neither is required to upload. */
    fun load() {
        viewModelScope.launch {
            val bands = async { repository.getBands() }
            val instruments = async { repository.getInstruments() }
            launch {
                (repository.getAudioDefaults() as? AuthResult.Success)?.data?.let { defaults ->
                    audioDefaults = defaults
                    _uiState.value = _uiState.value.copy(recordingLimitMinutes = limitMinutes(defaults))
                }
            }
            val bandsResult = bands.await()
            if (bandsResult is AuthResult.Error && bandsResult.unauthorized) {
                _uiState.value = _uiState.value.copy(sessionExpired = true)
                return@launch
            }
            val activeBands = (bandsResult as? AuthResult.Success)?.data?.bands.orEmpty().filter { it.status != "invited" }
            // Awaited before the state is read below: what the user does meanwhile
            // (Record, typing a name) mustn't be overwritten with an older copy
            val instrumentsResult = instruments.await()
            val state = _uiState.value
            _uiState.value = state.copy(
                bands = activeBands,
                // One band: pick it. Otherwise the user chooses (or leaves it empty).
                bandId = state.bandId ?: activeBands.singleOrNull()?.id,
                instruments = (instrumentsResult as? AuthResult.Success)?.data?.instruments.orEmpty()
            )
            val bandId = _uiState.value.bandId
            if (bandId != null) {
                loadSuggestions(bandId)
            } else if (activeBands.size > 1) {
                // As on the web: start with the band the user uploads to most
                val defaultBandId = (repository.getPracticeSuggestions(null) as? AuthResult.Success)?.data?.defaultBandId
                if (_uiState.value.bandId == null && activeBands.any { it.id == defaultBandId }) setBand(defaultBandId)
            }
        }
    }

    /** Loads the name suggestions for [bandId] (once per band), and fills in the most used name. */
    private fun loadSuggestions(bandId: Int?) {
        if (bandId == suggestionsBandId) return
        suggestionsBandId = bandId
        suggestionsJob?.cancel()
        if (bandId == null) {
            commonName = null
            _uiState.value = _uiState.value.copy(nameSuggestions = emptyList())
            fillName()
            return
        }
        suggestionsJob = viewModelScope.launch {
            val common = async { repository.getPracticeSuggestions(bandId) }
            val setlists = async { bandsRepository.getSetlists(bandId) }
            // Neither is needed to upload, so errors just mean fewer suggestions
            val names = (common.await() as? AuthResult.Success)?.data?.commonNames.orEmpty()
            val songs = (setlists.await() as? AuthResult.Success)?.data?.setlists.orEmpty()
                .flatMap { it.songs }
                .sortedBy { it.lowercase() }
            commonName = names.firstOrNull()
            _uiState.value = _uiState.value.copy(nameSuggestions = (names + songs).distinct())
            fillName()
        }
    }

    /**
     * Fills in the name unless the user typed one: for a band practice the
     * most used name for the band, otherwise the file's name.
     */
    private fun fillName() {
        val state = _uiState.value
        if (state.nameTyped) return
        val suggested = if (state.type == UploadType.Band) commonName else null
        _uiState.value = state.copy(name = suggested ?: fileName.orEmpty())
    }

    /** Copies the picked file into the cache, so it can be sent as a multipart part. */
    fun pick(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPreparing = true, errorMessage = null)
            val result = withContext(Dispatchers.IO) { copyToCache(resolver, uri) }
            result.fold(
                onSuccess = { picked ->
                    discardPicked()
                    fileName = picked.fileName.substringBeforeLast('.')
                    _uiState.value = _uiState.value.copy(picked = picked, isPreparing = false)
                    // Named after the file, unless the user typed a name or there's a suggested one
                    fillName()
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(isPreparing = false, errorMessage = e.message ?: "Couldn't open that file")
                }
            )
        }
    }

    /** The user typed (or picked a suggestion). Clearing the field lets names be filled in again. */
    fun setName(name: String) { _uiState.value = _uiState.value.copy(name = name, nameTyped = name.isNotBlank()) }

    fun setType(type: UploadType) {
        _uiState.value = _uiState.value.copy(type = type)
        fillName()
    }

    fun setBand(bandId: Int?) {
        _uiState.value = _uiState.value.copy(bandId = bandId)
        loadSuggestions(bandId)
    }
    fun setInstrument(instrumentId: Int?) { _uiState.value = _uiState.value.copy(instrumentId = instrumentId) }
    fun setRecordedAt(millis: Long?) { _uiState.value = _uiState.value.copy(recordedAtMillis = millis) }
    fun paywallShown() { _uiState.value = _uiState.value.copy(paywallMessage = null) }

    fun upload() {
        val state = _uiState.value
        val picked = state.picked ?: return
        if (!state.canUpload) return
        viewModelScope.launch {
            _uiState.value = state.copy(isUploading = true, errorMessage = null)
            val result = repository.upload(
                file = picked.file,
                fileName = picked.fileName,
                mimeType = picked.mimeType,
                name = state.name.trim(),
                sessionType = state.type.apiValue,
                recordedAt = state.recordedAtMillis?.let(::formatApiDate),
                bandId = if (state.type == UploadType.Band) state.bandId else null,
                instrumentId = if (state.type == UploadType.Solo) state.instrumentId else null
            )
            _uiState.value = when (result) {
                is AuthResult.Success -> {
                    discardPicked()
                    _uiState.value.copy(isUploading = false, picked = null, uploaded = result.data.session)
                }
                is AuthResult.Error -> _uiState.value.copy(
                    isUploading = false,
                    sessionExpired = result.unauthorized,
                    paywallMessage = if (result.requiresSubscription) result.message else null,
                    errorMessage = if (result.requiresSubscription) null else result.message
                )
            }
        }
    }

    // ===== Recording (roadmap 2.3) =====

    /**
     * Record was tapped (with the microphone allowed). Over an earlier
     * recording it asks first, as that recording would be lost.
     */
    fun requestRecord() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.picked?.isRecording == true) {
            _uiState.value = state.copy(pendingDiscard = PendingDiscard.RecordAgain)
        } else {
            startRecording()
        }
    }

    /** Starts recording; [RecordingService] keeps it going with the screen off. */
    fun startRecording() {
        val state = _uiState.value
        if (state.isBusy) return
        try {
            recorder.start(File(cacheDir, "uploads"), audioDefaults)
        } catch (e: Exception) {
            _uiState.value = state.copy(
                pendingDiscard = null,
                errorMessage = "Couldn't start recording. Another app may be using the microphone."
            )
            return
        }
        RecordingService.start(appContext)
        _uiState.value = state.copy(isRecording = true, pendingDiscard = null, errorMessage = null, recordingNotice = null)
    }

    fun stopRecording() = finishRecording(atLimit = false)

    /** Stops and puts the recording in the form, replacing any file there. */
    private fun finishRecording(atLimit: Boolean) {
        if (!_uiState.value.isRecording) return
        _uiState.value = _uiState.value.copy(isRecording = false, isFinishingRecording = true)
        viewModelScope.launch {
            val recording = recorder.stop()
            RecordingService.stop(appContext)
            if (recording == null) {
                _uiState.value = _uiState.value.copy(
                    isFinishingRecording = false,
                    errorMessage = "Nothing was recorded. Check that the app can use the microphone."
                )
                return@launch
            }
            discardPicked()
            fileName = defaultRecordingName()
            _uiState.value = _uiState.value.copy(
                isFinishingRecording = false,
                picked = PickedAudio(recording.file, recording.fileName, recording.mimeType, recording.file.length(), recording.seconds),
                recordingNotice = if (atLimit) "Recording stopped at the $MAX_UPLOAD_MB MB upload limit. Upload this part, then record the rest." else null
            )
            fillName()
        }
    }

    /**
     * Back or the top bar's arrow. True when the form can close now;
     * otherwise it asks first, as a recording made here would be lost.
     */
    fun requestClose(): Boolean {
        val state = _uiState.value
        if (!state.hasUnsavedRecording) return true
        _uiState.value = state.copy(pendingDiscard = PendingDiscard.Close)
        return false
    }

    fun dismissDiscard() { _uiState.value = _uiState.value.copy(pendingDiscard = null) }

    /** The confirmation to throw away the recording; the screen closes the form for [PendingDiscard.Close]. */
    fun confirmDiscard() {
        when (_uiState.value.pendingDiscard) {
            PendingDiscard.RecordAgain -> startRecording()
            PendingDiscard.Close -> {
                discard()
                _uiState.value = _uiState.value.copy(pendingDiscard = null)
            }
            null -> Unit
        }
    }

    override fun onCleared() {
        discard()
    }

    /** Stops any recording and deletes the form's file. The form calls it when it closes. */
    fun discard() {
        if (recorder.isRecording) {
            recorder.cancel()
            RecordingService.stop(appContext)
            _uiState.value = _uiState.value.copy(isRecording = false)
        }
        discardPicked()
    }

    /** Deletes the cached copy of the picked (or recorded) file. */
    private fun discardPicked() {
        _uiState.value.picked?.file?.delete()
    }

    private fun copyToCache(resolver: ContentResolver, uri: Uri): Result<PickedAudio> = runCatching {
        var fileName = "recording"
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 && !cursor.isNull(it) }
                    ?.let { fileName = cursor.getString(it) }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !cursor.isNull(it) }
                    ?.let { size = cursor.getLong(it) }
            }
        }
        // Check the size first, so a huge file isn't copied for nothing
        if (size > MAX_UPLOAD_BYTES) throw IllegalArgumentException(tooLargeMessage(size))

        val dir = File(cacheDir, "uploads").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.${fileName.substringAfterLast('.', "audio")}")
        val input = resolver.openInputStream(uri) ?: throw IllegalStateException("Couldn't open that file")
        input.use { src -> file.outputStream().use { src.copyTo(it) } }
        if (file.length() > MAX_UPLOAD_BYTES) {
            val length = file.length()
            file.delete()
            throw IllegalArgumentException(tooLargeMessage(length))
        }
        PickedAudio(file, fileName, resolver.getType(uri) ?: "application/octet-stream", file.length())
    }
}

/** "Session - December 16, 2026", the web's name for a new recording. */
private fun defaultRecordingName(): String =
    "Session - " + SimpleDateFormat("MMMM d, yyyy", Locale.US).format(java.util.Date())

/** About how many minutes of recording fit under the upload limit. */
private fun limitMinutes(defaults: AudioDefaults): Int {
    val bytesPerSecond = if (SessionRecorder.isEmulator) 44100 * 2 // 16-bit mono WAV
    else (defaults.bitrate ?: 256_000).coerceIn(64_000, 320_000) / 8
    return (MAX_UPLOAD_BYTES / bytesPerSecond / 60).toInt()
}

/** "3:07" or "1:02:45". */
internal fun formatClock(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

/** Today as UTC midnight of the local date, the way DatePicker counts. */
internal fun todayUtcMillis(): Long {
    val local = Calendar.getInstance()
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

internal fun utcFormat(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

/** "2026-11-24", what the backend takes for recorded_at. */
internal fun formatApiDate(millis: Long): String = utcFormat("yyyy-MM-dd").format(millis)

/** "Nov 24, 2026", like the rest of the app. */
internal fun formatPickedDate(millis: Long): String = utcFormat("MMM d, yyyy").format(millis)

/** "4.2 MB". */
private fun formatFileSize(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))

@Composable
fun SessionUploadScreen(
    viewModel: SessionUploadViewModel,
    onBack: () -> Unit,
    onUploaded: (Session?) -> Unit,
    onShowPaywall: (String) -> Unit,
    onSessionExpired: () -> Unit,
    /** The user confirmed leaving and losing the recording. */
    onDiscardConfirmed: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.pick(context.contentResolver, it) }
    }
    var showDatePicker by remember { mutableStateOf(false) }
    // Set when the microphone was refused; once Android stops asking, only Settings can allow it
    var micRefused by remember { mutableStateOf(false) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micRefused = !granted
        if (granted) viewModel.requestRecord()
    }
    val onRecord = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            micRefused = false
            viewModel.requestRecord()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    uiState.pendingDiscard?.let { pending ->
        ConfirmDialog(
            title = if (uiState.isRecording) "Stop and discard the recording?" else "Discard the recording?",
            text = when (pending) {
                PendingDiscard.Close -> "It hasn't been uploaded, so it will be lost."
                PendingDiscard.RecordAgain -> "Recording again replaces the one you made, which hasn't been uploaded."
            },
            confirmLabel = if (pending == PendingDiscard.Close) "Discard" else "Record again",
            dismissLabel = "Keep it",
            onConfirm = {
                viewModel.confirmDiscard()
                if (pending == PendingDiscard.Close) onDiscardConfirmed()
            },
            onDismiss = viewModel::dismissDiscard
        )
    }

    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }
    LaunchedEffect(uiState.uploaded) {
        uiState.uploaded?.let(onUploaded)
    }
    LaunchedEffect(uiState.paywallMessage) {
        uiState.paywallMessage?.let {
            viewModel.paywallShown()
            onShowPaywall(it)
        }
    }

    if (showDatePicker) {
        RecordedDateDialog(
            initialMillis = uiState.recordedAtMillis,
            onConfirm = {
                viewModel.setRecordedAt(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("upload-screen")) {
        GreywireTopBar(title = "Upload", onBack = if (uiState.isUploading) null else onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .readableWidth()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            Eyebrow("Sessions")
            Text(
                "Upload a recording",
                style = MaterialTheme.typography.headlineMedium,
                color = GreywireText,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Record here, or choose an MP3, WAV, M4A, FLAC, OGG or other audio file, up to 100 MB.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreywireMuted
            )
            Spacer(Modifier.height(24.dp))

            FileCard(
                uiState = uiState,
                recordingSeconds = viewModel.recordingSeconds,
                recordingLevel = viewModel.recordingLevel,
                onPick = { picker.launch("audio/*") },
                onRecord = onRecord,
                onStop = viewModel::stopRecording
            )
            if (micRefused) {
                Spacer(Modifier.height(12.dp))
                MicRefusedNotice(onOpenSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                })
            }
            Spacer(Modifier.height(20.dp))

            SessionNameField(
                uiState = uiState,
                // Suggestions are for band practices, as on the web
                suggestions = if (uiState.type == UploadType.Band) uiState.nameSuggestions else emptyList(),
                onValueChange = viewModel::setName
            )
            Spacer(Modifier.height(20.dp))

            FieldLabel("Type")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                UploadType.entries.forEach { type ->
                    ChoiceButton(
                        label = type.label,
                        selected = uiState.type == type,
                        enabled = !uiState.isUploading,
                        onClick = { viewModel.setType(type) },
                        modifier = Modifier.weight(1f).testTag("upload-type-${type.apiValue}")
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            when (uiState.type) {
                UploadType.Band -> if (uiState.bands.isNotEmpty()) {
                    PickerField(
                        label = "Band",
                        noneLabel = "No band",
                        options = uiState.bands.map { it.id to it.name },
                        selectedId = uiState.bandId,
                        enabled = !uiState.isUploading,
                        onSelect = viewModel::setBand,
                        testTag = "band-picker"
                    )
                    Spacer(Modifier.height(20.dp))
                }
                UploadType.Solo -> if (uiState.instruments.isNotEmpty()) {
                    PickerField(
                        label = "Instrument (optional)",
                        noneLabel = "No instrument",
                        options = uiState.instruments.map { it.id to it.name },
                        selectedId = uiState.instrumentId,
                        enabled = !uiState.isUploading,
                        onSelect = viewModel::setInstrument,
                        testTag = "instrument-picker"
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }

            FieldLabel("Recorded")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    uiState.recordedAtMillis?.let(::formatPickedDate) ?: "No date",
                    style = MaterialTheme.typography.bodyLarge,
                    color = GreywireText,
                    modifier = Modifier.weight(1f).testTag("recorded-date")
                )
                GreywireGhostButton(
                    onClick = { showDatePicker = true },
                    enabled = !uiState.isUploading,
                    modifier = Modifier.testTag("recorded-date-button")
                ) {
                    Text("Change", style = MaterialTheme.typography.labelMedium)
                }
            }

            uiState.errorMessage?.let { error ->
                Spacer(Modifier.height(16.dp))
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("upload-error").semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Spacer(Modifier.height(24.dp))
            GreywireButton(
                onClick = viewModel::upload,
                enabled = uiState.canUpload,
                modifier = Modifier.fillMaxWidth().testTag("upload-submit-button")
            ) {
                if (uiState.isUploading) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Uploading...")
                } else {
                    Text("Upload")
                }
            }
            if (uiState.isUploading) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "The server prepares the recording for playback before it's saved, which can take a minute for long files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GreywireMuted
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

/**
 * The name field. With [suggestions] it's also a dropdown: all of them while
 * the name is one that was filled in, or those matching what's typed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionNameField(
    uiState: SessionUploadUiState,
    suggestions: List<String>,
    onValueChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val query = uiState.name.trim()
    val shown = if (!uiState.nameTyped || query.isEmpty()) suggestions
    else suggestions.filter { it.contains(query, ignoreCase = true) && !it.equals(query, ignoreCase = true) }
    val enabled = !uiState.isUploading

    ExposedDropdownMenuBox(
        expanded = expanded && shown.isNotEmpty(),
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            value = uiState.name,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text("Name") },
            placeholder = { Text("Untitled Session") },
            supportingText = if (suggestions.isNotEmpty()) {
                { Text("Tap for your recent names and the band's set list songs") }
            } else null,
            trailingIcon = if (suggestions.isNotEmpty()) {
                { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && shown.isNotEmpty()) }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = greywireTextFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { expanded = false }),
            enabled = enabled,
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled && suggestions.isNotEmpty())
                .fillMaxWidth()
                .testTag("session-name-input")
        )
        ExposedDropdownMenu(
            expanded = expanded && shown.isNotEmpty(),
            onDismissRequest = { expanded = false },
            containerColor = GreywireSurface,
            modifier = Modifier.popupTestTags().testTag("name-suggestions")
        ) {
            shown.forEachIndexed { index, name ->
                DropdownMenuItem(
                    text = { Text(name, color = GreywireText) },
                    onClick = {
                        onValueChange(name)
                        expanded = false
                    },
                    modifier = Modifier.testTag("name-suggestion-$index")
                )
            }
        }
    }
}

@Composable
private fun FileCard(
    uiState: SessionUploadUiState,
    recordingSeconds: StateFlow<Int>,
    recordingLevel: StateFlow<Float>,
    onPick: () -> Unit,
    onRecord: () -> Unit,
    onStop: () -> Unit
) {
    val picked = uiState.picked
    GreywireCard(modifier = Modifier.testTag("upload-file-card")) {
        if (uiState.isRecording) {
            RecordingPanel(uiState.recordingLimitMinutes, recordingSeconds, recordingLevel, onStop)
            return@GreywireCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (picked?.isRecording == true) Icons.Filled.Mic else Icons.Filled.AudioFile,
                contentDescription = null,
                tint = if (picked != null) GreywireCopper else GreywireMuted
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                when {
                    uiState.isFinishingRecording -> Text("Finishing the recording...", style = MaterialTheme.typography.bodyMedium, color = GreywireMuted)
                    uiState.isPreparing -> Text("Opening the file...", style = MaterialTheme.typography.bodyMedium, color = GreywireMuted)
                    picked?.recordedSeconds != null -> {
                        Text("Recorded here", style = MaterialTheme.typography.titleMedium, color = GreywireText, modifier = Modifier.testTag("recorded-file"))
                        Text(
                            "${formatClock(picked.recordedSeconds)} · ${formatFileSize(picked.size)}",
                            style = MonoSmallStyle,
                            color = GreywireMuted,
                            modifier = Modifier.testTag("recorded-length")
                        )
                    }
                    picked != null -> {
                        Text(picked.fileName, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 2)
                        Text(formatFileSize(picked.size), style = MonoSmallStyle, color = GreywireMuted)
                    }
                    else -> Text("No recording or file yet", style = MaterialTheme.typography.bodyMedium, color = GreywireMuted)
                }
            }
        }
        uiState.recordingNotice?.let { notice ->
            Spacer(Modifier.height(12.dp))
            Text(
                notice,
                style = MaterialTheme.typography.bodySmall,
                color = GreywireCopper,
                modifier = Modifier.testTag("recording-notice").semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        if (picked != null && !uiState.isPreparing) {
            Spacer(Modifier.height(16.dp))
            // Keyed on the file, so a new recording or file gets a fresh player
            androidx.compose.runtime.key(picked.file) {
                AudioPreview(picked.file, paused = uiState.isUploading)
            }
        }
        Spacer(Modifier.height(16.dp))
        val enabled = !uiState.isBusy
        GreywireButton(
            onClick = onRecord,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().testTag("record-button")
        ) {
            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (picked?.isRecording == true) "Record again" else "Record")
        }
        Spacer(Modifier.height(8.dp))
        GreywireGhostButton(
            onClick = onPick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().testTag("choose-file-button")
        ) {
            Text(if (picked == null) "Choose audio file" else "Choose a file instead", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** While recording: the time, a level meter and Stop. */
@Composable
private fun RecordingPanel(
    limitMinutes: Int,
    secondsFlow: StateFlow<Int>,
    levelFlow: StateFlow<Float>,
    onStop: () -> Unit
) {
    val seconds by secondsFlow.collectAsState()
    val level by levelFlow.collectAsState()
    val shownLevel by animateFloatAsState(level.coerceIn(0f, 1f), animationSpec = tween(80), label = "level")
    val pulse = rememberInfiniteTransition(label = "pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "dot"
    )

    Column(modifier = Modifier.fillMaxWidth().testTag("recording-panel")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(GreywireCopper.copy(alpha = dotAlpha))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "RECORDING",
                style = MonoSmallStyle,
                color = GreywireCopper,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            formatClock(seconds),
            style = MaterialTheme.typography.displaySmall,
            color = GreywireText,
            modifier = Modifier.testTag("recording-time")
        )
        Spacer(Modifier.height(12.dp))
        // The input level, so the user can see the microphone is hearing them
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(GreywireLine)
                .testTag("recording-level")
                .semantics { contentDescription = "Input level" }
        ) {
            Box(
                Modifier
                    .fillMaxWidth(shownLevel)
                    .height(8.dp)
                    .background(if (shownLevel > 0.95f) MaterialTheme.colorScheme.error else GreywireSignal)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Keeps recording with the screen off. Stops by itself at the $MAX_UPLOAD_MB MB upload limit, after about $limitMinutes minutes.",
            style = MaterialTheme.typography.bodySmall,
            color = GreywireMuted
        )
        Spacer(Modifier.height(16.dp))
        GreywireButton(onClick = onStop, modifier = Modifier.fillMaxWidth().testTag("stop-recording-button")) {
            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Stop")
        }
    }
}

/** Play and pause for the file in the form, to listen before uploading. */
@Composable
private fun AudioPreview(file: File, paused: Boolean) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var failed by remember { mutableStateOf(false) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                if (player.duration > 0) duration = player.duration
                if (state == Player.STATE_ENDED) {
                    player.pause()
                    player.seekTo(0)
                }
            }
            override fun onPlayerError(error: PlaybackException) { failed = true }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(paused) { if (paused) player.pause() }
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            position = player.currentPosition
            delay(250)
        }
        position = player.currentPosition
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GreywireSurface2)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(GreywireCopper)
                .clickable(enabled = !failed && !paused) { if (player.isPlaying) player.pause() else player.play() }
                .semantics {
                    role = Role.Button
                    contentDescription = if (isPlaying) "Pause" else "Listen"
                }
                .testTag("preview-play-button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, tint = GreywireBg)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            if (failed) "Can't play this file here" else "${formatClock((position / 1000).toInt())} / ${if (duration > 0) formatClock((duration / 1000).toInt()) else "--:--"}",
            style = MonoSmallStyle,
            color = if (failed) MaterialTheme.colorScheme.error else GreywireMuted,
            modifier = Modifier.testTag("preview-time")
        )
    }
}

/** Shown after the microphone was refused. */
@Composable
private fun MicRefusedNotice(onOpenSettings: () -> Unit) {
    Column(modifier = Modifier.testTag("mic-permission-message")) {
        Text(
            "Recording needs the microphone. If Android doesn't ask again, allow it in the app's settings under Permissions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        Spacer(Modifier.height(8.dp))
        GreywireGhostButton(onClick = onOpenSettings, modifier = Modifier.testTag("mic-settings-button")) {
            Text("Open settings", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = GreywireMuted, modifier = Modifier.padding(bottom = 8.dp))
}

/** One of a row of mutually exclusive options: copper when selected. */
@Composable
internal fun ChoiceButton(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) GreywireCopper else GreywireSurface)
            .border(1.dp, if (selected) GreywireCopper else GreywireLine, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) GreywireBg else GreywireText)
    }
}

/** A dropdown of [options] (id to name) plus a "none" choice, unless [allowNone] is false. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickerField(
    label: String,
    noneLabel: String,
    options: List<Pair<Int, String>>,
    selectedId: Int?,
    enabled: Boolean,
    onSelect: (Int?) -> Unit,
    testTag: String,
    allowNone: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == selectedId }?.second ?: noneLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(10.dp),
            colors = greywireTextFieldColors(),
            enabled = enabled,
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth()
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = GreywireSurface,
            modifier = Modifier.popupTestTags()
        ) {
            if (allowNone) {
                DropdownMenuItem(
                    text = { Text(noneLabel, color = GreywireMuted) },
                    onClick = { onSelect(null); expanded = false }
                )
            }
            options.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name, color = GreywireText) },
                    onClick = { onSelect(id); expanded = false }
                )
            }
        }
    }
}

/** A date picker limited to the dates the backend accepts: 1950 to today. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecordedDateDialog(initialMillis: Long?, onConfirm: (Long?) -> Unit, onDismiss: () -> Unit) {
    val today = remember { todayUtcMillis() }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        yearRange = MIN_RECORDED_YEAR..currentYear,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today
            override fun isSelectableYear(year: Int) = year in MIN_RECORDED_YEAR..currentYear
        }
    )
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
