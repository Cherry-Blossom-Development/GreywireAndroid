package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.cherryblossomdev.greywire.network.ChatRoom
import com.cherryblossomdev.greywire.network.FriendUser
import com.cherryblossomdev.greywire.network.RoomInvite
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.GreywireGhostButton
import com.cherryblossomdev.greywire.ui.components.InitialAvatar
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.components.popupTestTags
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireLine
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle

// Managing chat rooms, as the web's sidebar does: room invites, adding a
// discoverable room, creating a room (with the create_room permission), and
// the room's menu (owners invite, edit and delete; others leave).

/** Rooms the user was invited to, with Accept and Decline. */
@Composable
internal fun RoomInvitesSection(
    invites: List<RoomInvite>,
    busyRoomId: Int?,
    onAccept: (RoomInvite) -> Unit,
    onDecline: (RoomInvite) -> Unit
) {
    if (invites.isEmpty()) return
    Eyebrow(if (invites.size == 1) "1 room invite" else "${invites.size} room invites")
    invites.forEach { invite ->
        GreywireCard(modifier = Modifier.testTag("room-invite-${invite.roomId}")) {
            Text(invite.roomName ?: "A room", style = MaterialTheme.typography.titleMedium, color = GreywireText)
            invite.invitedByHandle?.let {
                Text("Invited by $it", style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
            }
            if (!invite.roomDescription.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(invite.roomDescription, style = MaterialTheme.typography.bodySmall, color = GreywireMuted)
            }
            Spacer(Modifier.height(12.dp))
            val busy = busyRoomId == invite.roomId
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GreywireGhostButton(
                    onClick = { onAccept(invite) },
                    enabled = busyRoomId == null,
                    modifier = Modifier.testTag("accept-room-invite-${invite.roomId}")
                ) { Text(if (busy) "Working" else "Accept", color = GreywireCopper) }
                GreywireGhostButton(
                    onClick = { onDecline(invite) },
                    enabled = busyRoomId == null,
                    modifier = Modifier.testTag("decline-room-invite-${invite.roomId}")
                ) { Text("Decline") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    Spacer(Modifier.height(16.dp))
}

/**
 * "Add a room" (opens the list of rooms the user can join) and, with the
 * permission, "Create a room".
 */
@Composable
internal fun AddRoomSection(
    showList: Boolean,
    discoverable: List<ChatRoom>?,
    busyRoomId: Int?,
    canCreate: Boolean,
    onToggle: () -> Unit,
    onJoin: (ChatRoom) -> Unit,
    onCreate: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GreywireGhostButton(onClick = onToggle, modifier = Modifier.testTag("add-room-button")) {
            Text(if (showList) "Hide rooms to add" else "Add a room")
        }
        if (canCreate) {
            GreywireGhostButton(onClick = onCreate, modifier = Modifier.testTag("create-room-button")) {
                Text("Create a room")
            }
        }
    }
    if (!showList) return
    Spacer(Modifier.height(12.dp))
    GreywireCard(modifier = Modifier.testTag("discoverable-rooms")) {
        when {
            discoverable == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(20.dp), color = GreywireCopper, strokeWidth = 2.dp)
            }
            discoverable.isEmpty() -> Text(
                "No rooms to add. You're in every open room.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreywireMuted,
                modifier = Modifier.testTag("discoverable-empty")
            )
            else -> discoverable.forEachIndexed { index, room ->
                if (index > 0) HorizontalDivider(color = GreywireLine, modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("discoverable-room-${room.id}")
                ) {
                    InitialAvatar(room.displayName, size = 36.dp, icon = Icons.Outlined.Forum)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(room.displayName, style = MaterialTheme.typography.titleMedium, color = GreywireText, maxLines = 1)
                        if (!room.description.isNullOrBlank()) {
                            Text(room.description, style = MaterialTheme.typography.bodySmall, color = GreywireMuted, maxLines = 2)
                        }
                    }
                    TextButton(
                        onClick = { onJoin(room) },
                        enabled = busyRoomId == null,
                        modifier = Modifier.testTag("join-room-${room.id}")
                    ) {
                        Text(if (busyRoomId == room.id) "Joining" else "Join", color = GreywireCopper)
                    }
                }
            }
        }
    }
}

/**
 * Create or edit a room: a name (up to 64 characters, unique on Greywire) and
 * a description, which the web asks for when creating.
 */
@Composable
internal fun RoomFormDialog(
    title: String,
    saveLabel: String,
    initialName: String,
    initialDescription: String,
    descriptionRequired: Boolean,
    busy: Boolean,
    error: String?,
    onSave: (name: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    val canSave = name.isNotBlank() && name.trim().length <= 64 &&
        (!descriptionRequired || description.isNotBlank()) && !busy
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags().testTag("room-form-dialog"),
        containerColor = GreywireSurface,
        titleContentColor = GreywireText,
        textContentColor = GreywireMuted,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 64) name = it },
                    label = { Text("Room name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = greywireTextFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("room-name-input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(if (descriptionRequired) "Description" else "Description (optional)") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(10.dp),
                    colors = greywireTextFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("room-description-input")
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    ErrorText(it, Modifier.testTag("room-form-error"))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, description) },
                enabled = canSave,
                modifier = Modifier.testTag("room-form-save-button")
            ) {
                Text(if (busy) "Saving" else saveLabel, color = if (canSave) GreywireCopper else GreywireMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GreywireText) }
        }
    )
}

/** The open room's menu: Invite, Edit and Delete for its owner, Leave for everyone else. */
@Composable
internal fun RoomMenuButton(isOwner: Boolean, onSelect: (RoomDialog) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("room-menu-button")) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Room options", tint = GreywireText)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = GreywireSurface,
            modifier = Modifier.popupTestTags()
        ) {
            @Composable
            fun Item(label: String, dialog: RoomDialog, tag: String, danger: Boolean = false) {
                DropdownMenuItem(
                    text = { Text(label, color = if (danger) MaterialTheme.colorScheme.error else GreywireText) },
                    onClick = {
                        open = false
                        onSelect(dialog)
                    },
                    modifier = Modifier.testTag(tag)
                )
            }
            if (isOwner) {
                Item("Invite people", RoomDialog.Invite, "invite-to-room-item")
                Item("Edit room", RoomDialog.Edit, "edit-room-item")
                Item("Delete room", RoomDialog.Delete, "delete-room-item", danger = true)
            } else {
                Item("Leave room", RoomDialog.Leave, "leave-room-item", danger = true)
            }
        }
    }
}

/**
 * Invite people to a room the user owns: their friends and friend requests,
 * filtered as they type, and from 2 characters anyone else on Greywire who matches.
 */
@Composable
internal fun RoomInviteDialog(
    state: ChatRoomUiState,
    onQueryChange: (String) -> Unit,
    onInvite: (FriendUser) -> Unit,
    onDismiss: () -> Unit
) {
    val query = state.inviteQuery.trim()
    val friends = state.friends
    val matchingFriends = friends.orEmpty().filter {
        query.isEmpty() || it.handle.contains(query, ignoreCase = true) || it.displayName.contains(query, ignoreCase = true)
    }
    val others = state.found.filterNot { found -> friends.orEmpty().any { it.id == found.id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupTestTags().testTag("room-invite-dialog"),
        containerColor = GreywireSurface,
        titleContentColor = GreywireText,
        textContentColor = GreywireMuted,
        title = { Text("Invite people") },
        text = {
            Column {
                OutlinedTextField(
                    value = state.inviteQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search by name or username") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = greywireTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("room-invite-input")
                )
                state.inviteMessage?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GreywireCopper, modifier = Modifier.testTag("room-invite-message"))
                }
                state.roomDialogError?.let {
                    Spacer(Modifier.height(8.dp))
                    ErrorText(it, Modifier.testTag("room-invite-error"))
                }
                Spacer(Modifier.height(8.dp))
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (friends == null) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = GreywireCopper, strokeWidth = 2.dp)
                    } else {
                        if (matchingFriends.isNotEmpty()) Eyebrow("People you know")
                        matchingFriends.forEach { InviteRow(it, state, onInvite) }
                        if (others.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Eyebrow("Others on Greywire")
                            others.forEach { InviteRow(it, state, onInvite) }
                        }
                        if (matchingFriends.isEmpty() && others.isEmpty()) {
                            Text(
                                if (query.length < 2) "Type at least 2 letters to search everyone on Greywire."
                                else "Nobody matches \"$query\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = GreywireMuted,
                                modifier = Modifier.testTag("room-invite-empty")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("room-invite-done-button")) {
                Text("Done", color = GreywireCopper)
            }
        }
    )
}

@Composable
private fun InviteRow(person: FriendUser, state: ChatRoomUiState, onInvite: (FriendUser) -> Unit) {
    val invited = person.id in state.invitedIds
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("room-invite-candidate-${person.id}")
    ) {
        InitialAvatar(person.displayName, size = 32.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(person.displayName, style = MaterialTheme.typography.bodyMedium, color = GreywireText, maxLines = 1)
            Text(person.handle, style = MonoSmallStyle, color = GreywireMuted, maxLines = 1)
        }
        TextButton(
            onClick = { onInvite(person) },
            enabled = !invited && !state.roomDialogBusy,
            modifier = Modifier.testTag("room-invite-send-${person.id}")
        ) {
            Text(if (invited) "Invited" else "Invite", color = if (invited) GreywireMuted else GreywireCopper)
        }
    }
}
