package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.BandsRepository
import com.cherryblossomdev.greywire.network.Band
import com.cherryblossomdev.greywire.network.BandDetail
import com.cherryblossomdev.greywire.ui.components.EmptyStateCard
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.InitialAvatar
import com.cherryblossomdev.greywire.ui.components.countLabel
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Bands (roadmap 2.5): the Bands section of the Sessions tab, as on the web's
// Sessions page. Pending invites (accept or decline), the user's bands, and
// the form to create or edit a band. A band opens inside the tab
// (BandDetailScreen).

/** The Bands section's content: Create, pending invites, then the user's bands. */
@Composable
internal fun BandsSection(
    bands: List<Band>,
    answering: Set<Int>,
    onCreate: () -> Unit,
    onOpen: (Band) -> Unit,
    onAnswer: (Band, Boolean) -> Unit
) {
    GreywireButton(onClick = onCreate, modifier = Modifier.fillMaxWidth().testTag("create-band-button")) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Create a band")
    }
    Spacer(Modifier.height(16.dp))

    val invites = bands.filter { it.isInvite }
    if (invites.isNotEmpty()) {
        Eyebrow(countLabel(invites.size, "invite"))
        Spacer(Modifier.height(2.dp))
        invites.forEach { band ->
            BandInviteCard(band, isAnswering = band.id in answering, onAnswer = { onAnswer(band, it) })
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(16.dp))
    }

    val active = bands.filter { !it.isInvite }
    if (active.isEmpty()) {
        EmptyStateCard(
            "No bands yet",
            "Create a band and invite your bandmates, or accept an invite. Bandmates hear each other's recordings."
        )
    } else {
        Eyebrow(countLabel(active.size, "band"))
        Spacer(Modifier.height(2.dp))
        active.forEach { band ->
            BandRow(band, onClick = { onOpen(band) })
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun BandInviteCard(band: Band, isAnswering: Boolean, onAnswer: (Boolean) -> Unit) {
    GreywireCard(modifier = Modifier.testTag("band-invite-${band.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(band.name, icon = Icons.Filled.Groups)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(band.name, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1)
                Text("You're invited to join", style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GreywireButton(
                onClick = { onAnswer(true) },
                enabled = !isAnswering,
                modifier = Modifier.weight(1f).testTag("accept-band-${band.id}")
            ) { Text("Accept") }
            GreywireGhostButton(
                onClick = { onAnswer(false) },
                enabled = !isAnswering,
                modifier = Modifier.weight(1f).height(48.dp).testTag("decline-band-${band.id}")
            ) { Text("Decline") }
        }
    }
}

@Composable
private fun BandRow(band: Band, onClick: () -> Unit) {
    GreywireCard(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("band-${band.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(band.name, icon = Icons.Filled.Groups)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(band.name, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1)
                Text(
                    countLabel(band.memberCount, "member") + if (band.role == "owner") " · Owner" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = GreywireMuted
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GreywireMuted)
        }
    }
}

// ─── Create or edit a band ──────────────────────────────────────────────────

data class BandFormUiState(
    val name: String = "",
    val description: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    /** Set over the free-tier limit; the screen hands it to the paywall. */
    val paywallMessage: String? = null,
    /** The band as saved (create: with my_role owner; edit: without members). */
    val saved: BandDetail? = null,
    val sessionExpired: Boolean = false
)

/** Creates a band, or edits [bandId]'s name and description (owner only). */
class BandFormViewModel(
    private val repository: BandsRepository,
    private val bandId: Int? = null,
    name: String = "",
    description: String = ""
) : ViewModel() {

    val isEditing: Boolean get() = bandId != null

    private val _uiState = MutableStateFlow(BandFormUiState(name = name, description = description))
    val uiState: StateFlow<BandFormUiState> = _uiState

    fun setName(value: String) { _uiState.value = _uiState.value.copy(name = value.take(255), errorMessage = null) }
    fun setDescription(value: String) { _uiState.value = _uiState.value.copy(description = value, errorMessage = null) }
    fun paywallShown() { _uiState.value = _uiState.value.copy(paywallMessage = null) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        if (state.name.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Give the band a name.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val result = if (bandId == null) repository.create(state.name, state.description)
            else repository.update(bandId, state.name, state.description)
            _uiState.value = when (result) {
                is AuthResult.Success -> _uiState.value.copy(isSaving = false, saved = result.data.band)
                is AuthResult.Error -> _uiState.value.copy(
                    isSaving = false,
                    sessionExpired = result.unauthorized,
                    paywallMessage = if (result.requiresSubscription) result.message else null,
                    errorMessage = if (result.requiresSubscription) null else result.message
                )
            }
        }
    }
}

@Composable
internal fun BandFormScreen(
    viewModel: BandFormViewModel,
    onBack: () -> Unit,
    onSaved: (BandDetail) -> Unit,
    onShowPaywall: (String) -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.sessionExpired) { if (uiState.sessionExpired) onSessionExpired() }
    LaunchedEffect(uiState.saved) { uiState.saved?.let(onSaved) }
    LaunchedEffect(uiState.paywallMessage) {
        uiState.paywallMessage?.let {
            viewModel.paywallShown()
            onShowPaywall(it)
        }
    }

    ProfileFormFrame(
        title = if (viewModel.isEditing) "Edit band" else "Create a band",
        testTag = "band-form-screen",
        onBack = if (uiState.isSaving) null else onBack
    ) {
        ProfileTextField(
            value = uiState.name,
            onValueChange = viewModel::setName,
            label = "Band name",
            enabled = !uiState.isSaving,
            testTag = "band-form-name-input"
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = uiState.description,
            onValueChange = viewModel::setDescription,
            label = { Text("Description (optional)") },
            shape = RoundedCornerShape(10.dp),
            colors = greywireTextFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Default),
            enabled = !uiState.isSaving,
            minLines = 3,
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).testTag("band-form-description-input")
        )
        if (!viewModel.isEditing) {
            Spacer(Modifier.height(12.dp))
            Text(
                "You'll be the band's owner: you invite and remove members. Bandmates hear each other's recordings.",
                style = MaterialTheme.typography.bodySmall,
                color = GreywireMuted
            )
        }
        uiState.errorMessage?.let { FormError(it, "band-form-error") }
        Spacer(Modifier.height(24.dp))
        SaveButton(
            isSaving = uiState.isSaving,
            onClick = viewModel::save,
            testTag = "band-form-save-button",
            label = if (viewModel.isEditing) "Save" else "Create band"
        )
        Spacer(Modifier.height(40.dp))
    }
}
