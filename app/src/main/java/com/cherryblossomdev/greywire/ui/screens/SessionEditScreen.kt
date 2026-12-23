package com.cherryblossomdev.greywire.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.SessionsRepository
import com.cherryblossomdev.greywire.network.Session
import com.cherryblossomdev.greywire.network.SessionUpdate
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireTopBar
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.readableWidth
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Editing one of the user's own sessions (roadmap 2.4), as the web edits a
// row in place: the name, the recording date, and the band (a band practice)
// or the instrument (a solo take). PATCH /api/sessions/:id. Opens inside the
// Sessions tab from the session screen.

data class SessionEditUiState(
    val name: String,
    /** UTC midnight of the recording date, or null for no date. */
    val recordedAtMillis: Long?,
    val bandId: Int?,
    val instrumentId: Int?,
    /** The user's bands (plus the session's own, if they've left it) and the instruments. */
    val bands: List<Pair<Int, String>> = emptyList(),
    val instruments: List<Pair<Int, String>> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saved: Session? = null,
    val sessionExpired: Boolean = false
)

class SessionEditViewModel(
    private val repository: SessionsRepository,
    val session: Session
) : ViewModel() {

    /** A band practice edits its band; anything else its instrument, as on the web. */
    val isBand: Boolean = session.sessionType == "band"

    private val _uiState = MutableStateFlow(
        SessionEditUiState(
            name = session.name.orEmpty(),
            recordedAtMillis = session.recordedAt?.let(::recordedAtMillis),
            bandId = session.bandId,
            instrumentId = session.instrumentId
        )
    )
    val uiState: StateFlow<SessionEditUiState> = _uiState

    init {
        viewModelScope.launch {
            val bands = async { repository.getBands() }
            val instruments = async { repository.getInstruments() }
            val bandsResult = bands.await()
            if (bandsResult is AuthResult.Error && bandsResult.unauthorized) {
                _uiState.value = _uiState.value.copy(sessionExpired = true)
                return@launch
            }
            var bandOptions = (bandsResult as? AuthResult.Success)?.data?.bands.orEmpty()
                .filter { !it.isInvite }
                .map { it.id to it.name }
            // Keep the session's band choosable even if the user has left it
            val ownBand = session.bandId
            if (ownBand != null && bandOptions.none { it.first == ownBand }) {
                bandOptions = bandOptions + (ownBand to (session.bandName ?: "Band $ownBand"))
            }
            // Awaited before the state is read: what the user types meanwhile mustn't be lost
            val instrumentsResult = instruments.await()
            _uiState.value = _uiState.value.copy(
                bands = bandOptions,
                instruments = (instrumentsResult as? AuthResult.Success)?.data?.instruments.orEmpty().map { it.id to it.name }
            )
        }
    }

    fun setName(name: String) { _uiState.value = _uiState.value.copy(name = name, errorMessage = null) }
    fun setRecordedAt(millis: Long?) { _uiState.value = _uiState.value.copy(recordedAtMillis = millis, errorMessage = null) }
    fun setBand(id: Int?) { _uiState.value = _uiState.value.copy(bandId = id, errorMessage = null) }
    fun setInstrument(id: Int?) { _uiState.value = _uiState.value.copy(instrumentId = id, errorMessage = null) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true, errorMessage = null)
            val update = SessionUpdate(
                name = state.name.trim(),
                recordedAt = state.recordedAtMillis?.let(::formatApiDate).orEmpty(),
                bandId = if (isBand) state.bandId ?: 0 else null,
                instrumentId = if (isBand) null else state.instrumentId ?: 0
            )
            _uiState.value = when (val result = repository.update(session.id, update)) {
                is AuthResult.Success -> _uiState.value.copy(
                    isSaving = false,
                    // The answer leaves out what the list adds (such as the uploader)
                    saved = result.data.session?.copy(
                        uploaderHandle = session.uploaderHandle,
                        shortlistCount = session.shortlistCount
                    ) ?: session
                )
                is AuthResult.Error -> _uiState.value.copy(
                    isSaving = false,
                    sessionExpired = result.unauthorized,
                    errorMessage = result.message
                )
            }
        }
    }
}

/** UTC midnight of a backend date ("2026-12-15" or a timestamp starting with it), or null. */
private fun recordedAtMillis(value: String): Long? =
    runCatching { utcFormat("yyyy-MM-dd").parse(value.take(10))?.time }.getOrNull()

@Composable
fun SessionEditScreen(
    viewModel: SessionEditViewModel,
    onBack: () -> Unit,
    onSaved: (Session) -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }
    LaunchedEffect(uiState.saved) {
        uiState.saved?.let(onSaved)
    }
    if (showDatePicker) {
        RecordedDateDialog(
            // With no date yet, start on today, as the upload form does
            initialMillis = uiState.recordedAtMillis ?: todayUtcMillis(),
            onConfirm = {
                viewModel.setRecordedAt(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    val enabled = !uiState.isSaving
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("session-edit-screen")) {
        GreywireTopBar(title = "Edit details", onBack = if (uiState.isSaving) null else onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .readableWidth()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            Eyebrow(viewModel.session.typeLabel)
            Text(
                viewModel.session.displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = GreywireText,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = uiState.name,
                onValueChange = viewModel::setName,
                label = { Text("Name") },
                placeholder = { Text("Untitled Session") },
                singleLine = true,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                colors = greywireTextFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().testTag("edit-session-name-input")
            )
            Spacer(Modifier.height(20.dp))

            if (viewModel.isBand) {
                PickerField(
                    label = "Band",
                    noneLabel = "No band",
                    options = uiState.bands,
                    selectedId = uiState.bandId,
                    enabled = enabled,
                    onSelect = viewModel::setBand,
                    testTag = "edit-session-band-picker"
                )
            } else {
                PickerField(
                    label = "Instrument (optional)",
                    noneLabel = "No instrument",
                    options = uiState.instruments,
                    selectedId = uiState.instrumentId,
                    enabled = enabled,
                    onSelect = viewModel::setInstrument,
                    testTag = "edit-session-instrument-picker"
                )
            }
            Spacer(Modifier.height(20.dp))

            FieldLabel("Recorded")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    uiState.recordedAtMillis?.let(::formatPickedDate) ?: "No date",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (uiState.recordedAtMillis != null) GreywireText else GreywireMuted,
                    modifier = Modifier.weight(1f).testTag("edit-session-date")
                )
                if (uiState.recordedAtMillis != null) {
                    GreywireGhostButton(
                        onClick = { viewModel.setRecordedAt(null) },
                        enabled = enabled,
                        modifier = Modifier.testTag("edit-session-date-clear-button")
                    ) {
                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                GreywireGhostButton(
                    onClick = { showDatePicker = true },
                    enabled = enabled,
                    modifier = Modifier.testTag("edit-session-date-button")
                ) {
                    Text("Change", style = MaterialTheme.typography.labelMedium)
                }
            }

            uiState.errorMessage?.let {
                Spacer(Modifier.height(16.dp))
                ErrorText(it, Modifier.testTag("edit-session-error"))
            }

            Spacer(Modifier.height(24.dp))
            GreywireButton(
                onClick = viewModel::save,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().testTag("edit-session-save-button")
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
