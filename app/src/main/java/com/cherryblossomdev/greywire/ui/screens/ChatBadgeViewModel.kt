package com.cherryblossomdev.greywire.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.ChatRepository
import com.cherryblossomdev.greywire.network.ChatSocketEvent
import com.cherryblossomdev.greywire.network.SocketState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * The unread count on the Chat tab's icon: every unread message in the
 * user's rooms and DMs (`/api/chat/rooms/unread-summary`), as on iOS.
 * While signed in it keeps the socket connected and reloads the count when
 * a message arrives anywhere (chat_badge_update), when a room is read, and
 * after a reconnect.
 */
class ChatBadgeViewModel(private val repository: ChatRepository) : ViewModel() {

    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread

    private var liveJob: Job? = null
    private var refreshJob: Job? = null

    /** Starts keeping the count current (signed in, on a tab). Safe to call again. */
    fun start() {
        if (liveJob != null) return
        repository.socket.connect()
        liveJob = viewModelScope.launch {
            refresh()
            launch {
                repository.socket.events.filter { it is ChatSocketEvent.BadgeUpdate }.collect { refreshSoon() }
            }
            launch { repository.roomRead.collect { refreshSoon() } }
            launch {
                // Skips the state at the start: the count has just loaded
                var first = true
                repository.socket.state.collect { state ->
                    if (state == SocketState.Connected && !first) refreshSoon()
                    first = false
                }
            }
        }
    }

    /** Stops and clears the count (on sign out). */
    fun stop() {
        liveJob?.cancel()
        liveJob = null
        refreshJob?.cancel()
        _unread.value = 0
    }

    /** Several messages at once reload once. */
    private fun refreshSoon() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(500)
            refresh()
        }
    }

    // A failed load keeps the last count; a 401 is the open screen's to handle
    private suspend fun refresh() {
        val result = repository.getUnreadSummary()
        if (result is AuthResult.Success) _unread.value = result.data.sumOf { it.unreadCount }
    }
}
