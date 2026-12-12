package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.GreywireRepository
import com.cherryblossomdev.greywire.data.TransferAction
import com.cherryblossomdev.greywire.network.GreywirePedal
import com.cherryblossomdev.greywire.network.MembershipResponse
import com.cherryblossomdev.greywire.network.PedalTransfer
import com.cherryblossomdev.greywire.network.TransfersResponse
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.GreywireSubScreen
import com.cherryblossomdev.greywire.ui.components.formatMonthYear
import com.cherryblossomdev.greywire.ui.components.formatShortDate
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// My Pedals (roadmap 4.1): the member's claimed pedals, opened from Home's
// "My Pedals" card. Matches GreywireiPhone's MyPedalsView. Uses the same
// GET /api/greywire/membership as Home.
//
// Pedal transfers (roadmap 4.2, Android and web; not on iOS yet): each pedal
// can be offered to a username, and the transfers waiting for this user
// (offers to them, requests for their pedals) and for others (what they
// started) are listed here with Accept/Decline or Cancel. The web's version is
// Breakroom's GreywireClaimPage.vue.

data class MyPedalsUiState(
    val membership: MembershipResponse? = null,
    val transfers: TransfersResponse = TransfersResponse(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** The transfer being accepted, declined or cancelled. */
    val busyTransferId: Int? = null,
    val transferError: String? = null,
    /** The backend's message after a change ("Transfer complete"). */
    val notice: String? = null,
    /** The pedal whose Transfer dialog is open. */
    val offering: GreywirePedal? = null,
    val offerBusy: Boolean = false,
    val offerError: String? = null,
    val sessionExpired: Boolean = false
)

class MyPedalsViewModel(private val repository: GreywireRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MyPedalsUiState())
    val uiState: StateFlow<MyPedalsUiState> = _uiState

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val transfers = async { repository.getTransfers() }
            val membership = repository.getMembership()
            val transfersResult = transfers.await()
            _uiState.value = when (membership) {
                is AuthResult.Success -> _uiState.value.copy(
                    membership = membership.data,
                    // Not fatal: the pedals still show without the transfers
                    transfers = (transfersResult as? AuthResult.Success)?.data ?: _uiState.value.transfers,
                    isLoading = false,
                    sessionExpired = (transfersResult as? AuthResult.Error)?.unauthorized == true
                )
                is AuthResult.Error -> _uiState.value.copy(
                    isLoading = false,
                    errorMessage = membership.message,
                    sessionExpired = membership.unauthorized
                )
            }
        }
    }

    fun answer(transfer: PedalTransfer, action: TransferAction) {
        if (_uiState.value.busyTransferId != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyTransferId = transfer.id, transferError = null, notice = null)
            when (val result = repository.answerTransfer(transfer.id, action)) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(
                    busyTransferId = null,
                    membership = result.data.membership ?: _uiState.value.membership,
                    transfers = result.data.transfers ?: _uiState.value.transfers,
                    notice = result.data.message
                )
                is AuthResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        busyTransferId = null,
                        transferError = result.message,
                        sessionExpired = result.unauthorized
                    )
                    // e.g. the pedal changed hands meanwhile: show what's still open
                    if (!result.unauthorized) refreshTransfers()
                }
            }
        }
    }

    private suspend fun refreshTransfers() {
        (repository.getTransfers() as? AuthResult.Success)?.let {
            _uiState.value = _uiState.value.copy(transfers = it.data)
        }
    }

    fun startOffer(pedal: GreywirePedal) {
        _uiState.value = _uiState.value.copy(offering = pedal, offerError = null, notice = null)
    }

    fun dismissOffer() {
        if (_uiState.value.offerBusy) return
        _uiState.value = _uiState.value.copy(offering = null, offerError = null)
    }

    fun sendOffer(handle: String) {
        val pedal = _uiState.value.offering ?: return
        if (_uiState.value.offerBusy || handle.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(offerBusy = true, offerError = null)
            when (val result = repository.offerTransfer(pedal.id, handle.removePrefix("@"))) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(
                    offerBusy = false,
                    offering = null,
                    transfers = result.data.transfers ?: _uiState.value.transfers,
                    notice = result.data.message
                )
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    offerBusy = false,
                    offerError = result.message,
                    sessionExpired = result.unauthorized
                )
            }
        }
    }
}

@Composable
fun MyPedalsScreen(
    viewModel: MyPedalsViewModel,
    onBack: () -> Unit,
    onClaimPedal: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    // An owner approving a request gives the pedal away: confirm first
    var confirmApprove by remember { mutableStateOf<PedalTransfer?>(null) }

    // Also on coming back from the claim screen, so a new pedal shows
    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }

    GreywireSubScreen(title = "My Pedals", onBack = onBack, testTag = "my-pedals-screen", maxWidth = 632.dp) {
        Spacer(Modifier.height(24.dp))
        val membership = uiState.membership
        val transfers = uiState.transfers
        when {
            membership == null && uiState.isLoading -> Box(
                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), color = GreywireCopper, strokeWidth = 2.dp)
            }
            membership == null -> ErrorText(
                uiState.errorMessage ?: "Couldn't load your pedals.",
                modifier = Modifier.testTag("my-pedals-error")
            )
            else -> {
                uiState.notice?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreywireText,
                        modifier = Modifier
                            .testTag("transfer-notice")
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Spacer(Modifier.height(16.dp))
                }
                uiState.transferError?.let {
                    ErrorText(it, Modifier.testTag("transfer-error"))
                    Spacer(Modifier.height(16.dp))
                }

                if (transfers.waitingForYou.isNotEmpty()) {
                    Eyebrow("Waiting for you")
                    transfers.waitingForYou.forEach { transfer ->
                        TransferCard(transfer, waitingForYou = true, busy = uiState.busyTransferId == transfer.id) { action ->
                            if (action == TransferAction.Accept && transfer.youOwn) confirmApprove = transfer
                            else viewModel.answer(transfer, action)
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (membership.pedals.isEmpty()) {
                    // No pedals: a membership granted by the studio, or someone answering an offer
                    GreywireCard {
                        Text(
                            "You haven't claimed any pedals yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GreywireMuted,
                            modifier = Modifier.testTag("empty-state-message")
                        )
                        Spacer(Modifier.height(16.dp))
                        GreywireButton(onClick = onClaimPedal, modifier = Modifier.testTag("claim-another-button")) {
                            Text("Claim a pedal")
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                } else {
                    if (transfers.waitingForYou.isNotEmpty()) Eyebrow("Your pedals")
                    val offered = transfers.waitingForYou.plus(transfers.waitingForOthers)
                        .filter { it.youOwn }.map { it.pedal.id }.toSet()
                    membership.pedals.forEach { pedal ->
                        PedalDetailCard(
                            pedal,
                            // A pedal with an open transfer can't be offered again until it's answered
                            onTransfer = if (pedal.id in offered) null else ({ viewModel.startOffer(pedal) })
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }

                if (transfers.waitingForOthers.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Eyebrow("Waiting for others")
                    transfers.waitingForOthers.forEach { transfer ->
                        TransferCard(transfer, waitingForYou = false, busy = uiState.busyTransferId == transfer.id) { action ->
                            viewModel.answer(transfer, action)
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (membership.pedals.isNotEmpty()) {
                    GreywireCard(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClaimPedal)
                            .testTag("claim-another-button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = GreywireCopper)
                            Spacer(Modifier.width(12.dp))
                            Text("Claim another pedal", style = MaterialTheme.typography.bodyLarge, color = GreywireText)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    uiState.offering?.let { pedal ->
        OfferTransferDialog(
            pedal = pedal,
            busy = uiState.offerBusy,
            error = uiState.offerError,
            onSend = viewModel::sendOffer,
            onDismiss = viewModel::dismissOffer
        )
    }
    confirmApprove?.let { transfer ->
        ConfirmDialog(
            title = "Transfer your ${transfer.pedal.model}?",
            text = "It moves to @${transfer.otherHandle ?: "the requester"}, with its membership. You lose that membership unless you hold another pedal.",
            confirmLabel = "Transfer",
            dismissLabel = "Cancel",
            onConfirm = {
                confirmApprove = null
                viewModel.answer(transfer, TransferAction.Accept)
            },
            onDismiss = { confirmApprove = null }
        )
    }
}

/** A claimed pedal: model, serial (mono), build month and claim date, and Transfer. */
@Composable
private fun PedalDetailCard(pedal: GreywirePedal, onTransfer: (() -> Unit)?) {
    GreywireCard(modifier = Modifier.testTag("pedal-card-${pedal.id}")) {
        Text(pedal.model, style = MaterialTheme.typography.titleLarge, color = GreywireText)
        Spacer(Modifier.height(12.dp))
        PedalFact("Serial", pedal.serial, mono = true)
        pedal.buildDate?.let { PedalFact("Built", formatMonthYear(it)) }
        pedal.claimedAt?.let { PedalFact("Claimed", formatShortDate(it)) }
        if (onTransfer != null) {
            Spacer(Modifier.height(12.dp))
            GreywireGhostButton(onClick = onTransfer, modifier = Modifier.testTag("transfer-pedal-${pedal.id}")) {
                Text("Transfer", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * A pending transfer. Waiting for this user: Accept (Approve for a request
 * for their pedal) and Decline. Waiting for others: Cancel.
 */
@Composable
private fun TransferCard(
    transfer: PedalTransfer,
    waitingForYou: Boolean,
    busy: Boolean,
    onAction: (TransferAction) -> Unit
) {
    val pedal = "${transfer.pedal.model} (${transfer.pedal.serial})"
    val other = "@${transfer.otherHandle ?: "someone"}"
    val text = buildAnnotatedString {
        fun bold(s: String) = withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = GreywireText)) { append(s) }
        when {
            waitingForYou && transfer.isOffer -> { bold(other); append(" wants to transfer their "); bold(pedal); append(" to you.") }
            waitingForYou -> {
                bold(other); append(" asked for your "); bold(pedal)
                append(". If you sold it or gave it away, approve. If you still have it, decline.")
            }
            transfer.isOffer -> { append("You offered your "); bold(pedal); append(" to "); bold(other); append(".") }
            else -> {
                append("You asked for the "); bold(pedal)
                append(". We've asked its owner to approve; if they don't answer in 14 days, Greywire Studio will review it.")
            }
        }
    }
    GreywireCard(modifier = Modifier.testTag("transfer-${transfer.id}")) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = GreywireMuted)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (waitingForYou) {
                GreywireButton(
                    onClick = { onAction(TransferAction.Accept) },
                    enabled = !busy,
                    modifier = Modifier.testTag("accept-transfer-${transfer.id}")
                ) {
                    Text(if (transfer.isOffer) "Accept" else "Approve")
                }
                GreywireGhostButton(
                    onClick = { onAction(TransferAction.Decline) },
                    enabled = !busy,
                    modifier = Modifier.testTag("decline-transfer-${transfer.id}")
                ) {
                    Text("Decline", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                GreywireGhostButton(
                    onClick = { onAction(TransferAction.Cancel) },
                    enabled = !busy,
                    modifier = Modifier.testTag("cancel-transfer-${transfer.id}")
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = GreywireCopper, strokeWidth = 2.dp)
        }
    }
}

/** Transfer: the new owner's username, then Send. */
@Composable
private fun OfferTransferDialog(
    pedal: GreywirePedal,
    busy: Boolean,
    error: String?,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var handle by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags().testTag("transfer-dialog"),
        containerColor = GreywireSurface,
        titleContentColor = GreywireText,
        textContentColor = GreywireMuted,
        title = { Text("Transfer your ${pedal.model}") },
        text = {
            Column {
                Text("Sold it or giving it away? Enter the new owner's username. Once they accept, the pedal and its membership are theirs.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Username") },
                    singleLine = true,
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    colors = greywireTextFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSend(handle) }),
                    modifier = Modifier.fillMaxWidth().testTag("transfer-handle-input")
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    ErrorText(it, Modifier.testTag("transfer-dialog-error"))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSend(handle) },
                enabled = !busy && handle.isNotBlank(),
                modifier = Modifier.testTag("transfer-send-button")
            ) {
                Text(if (busy) "Sending" else "Send", color = GreywireCopper)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel", color = GreywireText) }
        }
    )
}

@Composable
private fun PedalFact(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
        Text(
            value,
            style = if (mono) MonoSmallStyle else MaterialTheme.typography.bodySmall,
            color = GreywireText
        )
    }
}
