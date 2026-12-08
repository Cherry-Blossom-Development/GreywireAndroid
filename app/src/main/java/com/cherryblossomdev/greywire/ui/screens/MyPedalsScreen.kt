package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.GreywireRepository
import com.cherryblossomdev.greywire.network.GreywirePedal
import com.cherryblossomdev.greywire.network.MembershipResponse
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireSubScreen
import com.cherryblossomdev.greywire.ui.components.formatMonthYear
import com.cherryblossomdev.greywire.ui.components.formatShortDate
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// My Pedals (roadmap 4.1): the member's claimed pedals, opened from Home's
// "My Pedals" card. Matches GreywireiPhone's MyPedalsView. Uses the same
// GET /api/greywire/membership as Home.

data class MyPedalsUiState(
    val membership: MembershipResponse? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false
)

class MyPedalsViewModel(private val repository: GreywireRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MyPedalsUiState())
    val uiState: StateFlow<MyPedalsUiState> = _uiState

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            _uiState.value = when (val result = repository.getMembership()) {
                is AuthResult.Success -> _uiState.value.copy(membership = result.data, isLoading = false)
                is AuthResult.Error -> _uiState.value.copy(
                    isLoading = false,
                    errorMessage = result.message,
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

    // Also on coming back from the claim screen, so a new pedal shows
    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }

    GreywireSubScreen(title = "My Pedals", onBack = onBack, testTag = "my-pedals-screen", maxWidth = 632.dp) {
        Spacer(Modifier.height(24.dp))
        val membership = uiState.membership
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
            // A membership granted by the studio, with no pedal claimed yet
            membership.pedals.isEmpty() -> GreywireCard {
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
            else -> {
                membership.pedals.forEach { pedal ->
                    PedalDetailCard(pedal)
                    Spacer(Modifier.height(16.dp))
                }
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
        Spacer(Modifier.height(24.dp))
    }
}

/** A claimed pedal: model, serial (mono), build month and claim date. */
@Composable
private fun PedalDetailCard(pedal: GreywirePedal) {
    GreywireCard(modifier = Modifier.testTag("pedal-card-${pedal.id}")) {
        Text(pedal.model, style = MaterialTheme.typography.titleLarge, color = GreywireText)
        Spacer(Modifier.height(12.dp))
        PedalFact("Serial", pedal.serial, mono = true)
        pedal.buildDate?.let { PedalFact("Built", formatMonthYear(it)) }
        pedal.claimedAt?.let { PedalFact("Claimed", formatShortDate(it)) }
    }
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
