package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.FriendsRepository
import com.cherryblossomdev.greywire.data.ModerationRepository
import com.cherryblossomdev.greywire.data.ProfileRepository
import com.cherryblossomdev.greywire.network.MusicianProfile
import com.cherryblossomdev.greywire.network.Profile
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireSubScreen
import com.cherryblossomdev.greywire.ui.components.LoadingFill
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Another member's profile (roadmap 2.9), as the web's PublicProfilePage shows
// it on Greywire: photo, name, @handle, member since and friend count; About
// (left out when they show only their Musician Profile); and the Musician
// Profile. Read only. Opened from the Friends tab.
//
// Block and Flag (needed for the app stores, which expect apps with user
// content to offer both). Block is the friends block (POST
// /api/friends/block/:id): it removes any friendship or request, keeps them
// out of Find and stops DMs either way, and they then show under Blocked on
// the Friends tab. Flag reports the profile to the moderators (POST
// /api/moderation/flag, content type "user"), as the web's Flag Profile does.

data class UserProfileUiState(
    val profile: Profile? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false,
    /** Whether you've blocked them; null until known. */
    val isBlocked: Boolean? = null,
    val blockBusy: Boolean = false,
    val blockError: String? = null,
    val flagBusy: Boolean = false,
    val flagError: String? = null,
    /** Set once a report has been sent; closes the flag dialog. */
    val flagSent: Boolean = false
)

class UserProfileViewModel(
    private val repository: ProfileRepository,
    private val friendsRepository: FriendsRepository,
    private val moderationRepository: ModerationRepository,
    private val handle: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserProfileUiState())
    val uiState: StateFlow<UserProfileUiState> = _uiState

    init {
        viewModelScope.launch {
            val blocked = async { friendsRepository.getBlocked() }
            _uiState.value = when (val result = repository.getUserProfile(handle)) {
                is AuthResult.Success -> {
                    val profile = result.data.user
                    val blockedList = blocked.await()
                    UserProfileUiState(
                        profile = profile,
                        isLoading = false,
                        sessionExpired = blockedList is AuthResult.Error && blockedList.unauthorized,
                        // If the list can't be loaded, offer Block (blocking again is harmless)
                        isBlocked = (blockedList as? AuthResult.Success)?.data?.blocked?.any { it.id == profile.id } ?: false
                    )
                }
                is AuthResult.Error -> UserProfileUiState(
                    isLoading = false,
                    sessionExpired = result.unauthorized,
                    errorMessage = result.message
                )
            }
        }
    }

    fun block() = setBlocked(true)

    fun unblock() = setBlocked(false)

    private fun setBlocked(block: Boolean) {
        val profile = _uiState.value.profile ?: return
        if (_uiState.value.blockBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(blockBusy = true, blockError = null)
            val result = if (block) friendsRepository.block(profile.id) else friendsRepository.unblock(profile.id)
            val state = _uiState.value.copy(blockBusy = false)
            _uiState.value = when (result) {
                is AuthResult.Success -> state.copy(isBlocked = block)
                is AuthResult.Error -> if (result.unauthorized) state.copy(sessionExpired = true) else state.copy(blockError = result.message)
            }
        }
    }

    fun flag(reason: String) {
        val profile = _uiState.value.profile ?: return
        if (_uiState.value.flagBusy) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(flagBusy = true, flagError = null)
            val result = moderationRepository.flagUser(profile.id, reason)
            val state = _uiState.value.copy(flagBusy = false)
            _uiState.value = when (result) {
                is AuthResult.Success -> state.copy(flagSent = true)
                is AuthResult.Error -> if (result.unauthorized) state.copy(sessionExpired = true) else state.copy(flagError = result.message)
            }
        }
    }

    /** Clears a previous report's error before the flag dialog opens again. */
    fun clearFlagError() {
        _uiState.value = _uiState.value.copy(flagError = null)
    }
}

@Composable
fun UserProfileScreen(viewModel: UserProfileViewModel, handle: String, onBack: () -> Unit, onSessionExpired: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }

    GreywireSubScreen(title = "@$handle", onBack = onBack, testTag = "user-profile-screen", maxWidth = 632.dp) {
        Spacer(Modifier.height(16.dp))
        val profile = uiState.profile
        when {
            uiState.isLoading -> LoadingFill()
            profile == null -> ErrorText(uiState.errorMessage ?: "Couldn't load this profile", Modifier.testTag("user-profile-error"))
            else -> {
                ProfileHeader(profile)
                Spacer(Modifier.height(16.dp))
                ModerationActions(
                    uiState,
                    handle = profile.handle,
                    onBlock = viewModel::block,
                    onUnblock = viewModel::unblock,
                    onFlag = viewModel::flag,
                    onOpenFlag = viewModel::clearFlagError
                )
                Spacer(Modifier.height(32.dp))
                // Hidden when they show only their Musician Profile (the backend sends no bio then)
                if (profile.musician?.musicianOnly != true) {
                    Eyebrow("About")
                    GreywireCard(modifier = Modifier.testTag("profile-about")) {
                        BioText(profile.bio, empty = "No bio yet.")
                    }
                    Spacer(Modifier.height(32.dp))
                }
                profile.musician?.let { MusicianSectionsReadOnly(it) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Block (or Unblock) and Flag, under the header. Blocking asks first; Flag
 * opens a dialog with an optional reason. After a report, a thank-you line
 * replaces the Flag button.
 */
@Composable
private fun ModerationActions(
    state: UserProfileUiState,
    handle: String,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onFlag: (String) -> Unit,
    onOpenFlag: () -> Unit
) {
    var confirmBlock by remember { mutableStateOf(false) }
    var showFlag by remember { mutableStateOf(false) }
    LaunchedEffect(state.flagSent) {
        if (state.flagSent) showFlag = false
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.isBlocked == true) {
            GreywireGhostButton(
                onClick = onUnblock,
                enabled = !state.blockBusy,
                modifier = Modifier.testTag("unblock-user-button")
            ) {
                Text(if (state.blockBusy) "Unblocking" else "Unblock")
            }
        } else {
            GreywireGhostButton(
                onClick = { confirmBlock = true },
                enabled = state.isBlocked != null && !state.blockBusy,
                modifier = Modifier.testTag("block-user-button")
            ) {
                Icon(Icons.Outlined.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.blockBusy) "Blocking" else "Block")
            }
        }
        if (!state.flagSent) {
            GreywireGhostButton(
                onClick = { onOpenFlag(); showFlag = true },
                modifier = Modifier.testTag("flag-user-button")
            ) {
                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Flag")
            }
        }
    }
    if (state.isBlocked == true) {
        Spacer(Modifier.height(8.dp))
        Text(
            "You've blocked @$handle. They can't message you or send you friend requests.",
            style = MaterialTheme.typography.bodyMedium,
            color = GreywireMuted,
            modifier = Modifier.testTag("blocked-message")
        )
    }
    if (state.flagSent) {
        Spacer(Modifier.height(8.dp))
        Text(
            "Thanks. Your report has gone to the moderators.",
            style = MaterialTheme.typography.bodyMedium,
            color = GreywireMuted,
            modifier = Modifier.testTag("flag-sent-message")
        )
    }
    state.blockError?.let {
        Spacer(Modifier.height(8.dp))
        ErrorText(it, Modifier.testTag("block-error"))
    }

    if (confirmBlock) {
        ConfirmDialog(
            title = "Block @$handle?",
            text = "This also removes them from your friends and cancels any friend requests. They won't be able to message you. You can unblock them from the Friends tab.",
            confirmLabel = "Block",
            dismissLabel = "Cancel",
            onConfirm = { confirmBlock = false; onBlock() },
            onDismiss = { confirmBlock = false }
        )
    }
    if (showFlag) {
        FlagDialog(
            busy = state.flagBusy,
            error = state.flagError,
            onSubmit = onFlag,
            onDismiss = { showFlag = false }
        )
    }
}

/** The web's FlagDialog: an optional reason, then Submit report. Also used for chat messages. */
@Composable
internal fun FlagDialog(
    busy: Boolean,
    error: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Report profile",
    text: String = "Our moderation team will review this profile."
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags().testTag("flag-dialog"),
        containerColor = GreywireSurface,
        titleContentColor = GreywireText,
        textContentColor = GreywireMuted,
        title = { Text(title) },
        text = {
            Column {
                Text(text)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (optional)") },
                    placeholder = { Text("Describe the issue...") },
                    minLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = greywireTextFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("flag-reason-input")
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    ErrorText(it, Modifier.testTag("flag-error"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(reason) }, enabled = !busy, modifier = Modifier.testTag("flag-submit-button")) {
                Text(if (busy) "Sending" else "Submit report", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GreywireText) }
        }
    )
}

/** The Musician Profile without the edit controls: music bio, instruments and bands. */
@Composable
private fun MusicianSectionsReadOnly(musician: MusicianProfile) {
    Eyebrow("Musician profile")
    GreywireCard(modifier = Modifier.testTag("musician-profile")) {
        BioText(musician.bio, empty = "No music bio yet.")
    }
    Spacer(Modifier.height(24.dp))

    Eyebrow("Instruments")
    GreywireCard(modifier = Modifier.testTag("profile-instruments")) {
        if (musician.instruments.isEmpty()) {
            EmptyLine("No instruments listed.")
        } else {
            musician.instruments.forEachIndexed { index, instrument ->
                if (index > 0) ListDivider()
                Column(Modifier.testTag("profile-instrument-${instrument.id}")) {
                    InstrumentInfo(instrument)
                }
            }
        }
    }
    Spacer(Modifier.height(24.dp))

    Eyebrow("Bands")
    GreywireCard(modifier = Modifier.testTag("profile-bands")) {
        if (musician.bands.isEmpty()) {
            EmptyLine("No bands listed.")
        } else {
            musician.bands.forEachIndexed { index, band ->
                if (index > 0) ListDivider()
                Column(Modifier.testTag("profile-band-${band.id}")) {
                    BandInfo(band)
                }
            }
        }
    }
}
