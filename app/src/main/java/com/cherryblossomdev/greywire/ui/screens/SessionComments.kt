package com.cherryblossomdev.greywire.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cherryblossomdev.greywire.data.AuthResult
import com.cherryblossomdev.greywire.data.SessionsRepository
import com.cherryblossomdev.greywire.network.SessionComment
import com.cherryblossomdev.greywire.ui.components.ErrorText
import com.cherryblossomdev.greywire.ui.components.Eyebrow
import com.cherryblossomdev.greywire.ui.components.GreywireButton
import com.cherryblossomdev.greywire.ui.components.GreywireCard
import com.cherryblossomdev.greywire.ui.components.ProfileAvatar
import com.cherryblossomdev.greywire.ui.components.formatShortDate
import com.cherryblossomdev.greywire.ui.components.formatTime
import com.cherryblossomdev.greywire.ui.components.greywireTextFieldColors
import com.cherryblossomdev.greywire.ui.theme.GreywireBg
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireText
import com.cherryblossomdev.greywire.ui.theme.MonoSmallStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Comments on a session (roadmap 2.4), on the session screen for every
// session the user can play, as the web's SessionComments component:
// comments oldest first, replies one level deep, Delete on your own.

/** The longest comment the backend takes. */
private const val MAX_COMMENT = 2000

data class SessionCommentsUiState(
    val comments: List<SessionComment> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val draft: String = "",
    /** The top-level comment being replied to, if any. */
    val replyingTo: Int? = null,
    val replyDraft: String = "",
    val isPosting: Boolean = false,
    val postError: String? = null,
    /** A comment waiting for Delete to be confirmed. */
    val confirmDelete: SessionComment? = null,
    val deleting: Int? = null,
    val sessionExpired: Boolean = false
) {
    val count: Int get() = comments.sumOf { 1 + (it.replies?.size ?: 0) }
}

class SessionCommentsViewModel(
    private val repository: SessionsRepository,
    private val sessionId: Int
) : ViewModel() {

    private val _uiState = MutableStateFlow(SessionCommentsUiState())
    val uiState: StateFlow<SessionCommentsUiState> = _uiState

    init { load() }

    fun isMine(comment: SessionComment) = repository.isMine(comment)

    fun load() {
        viewModelScope.launch {
            when (val result = repository.getComments(sessionId)) {
                is AuthResult.Success -> _uiState.value = _uiState.value.copy(
                    comments = result.data.comments,
                    isLoading = false,
                    loadError = null
                )
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    sessionExpired = result.unauthorized,
                    loadError = result.message
                )
            }
        }
    }

    fun updateDraft(text: String) {
        _uiState.value = _uiState.value.copy(draft = text.take(MAX_COMMENT), postError = null)
    }

    fun updateReplyDraft(text: String) {
        _uiState.value = _uiState.value.copy(replyDraft = text.take(MAX_COMMENT), postError = null)
    }

    fun startReply(comment: SessionComment) {
        _uiState.value = _uiState.value.copy(replyingTo = comment.id, replyDraft = "", postError = null)
    }

    fun cancelReply() {
        _uiState.value = _uiState.value.copy(replyingTo = null, replyDraft = "", postError = null)
    }

    /** Posts the comment, or the reply when [reply] is set, then reloads the list. */
    fun post(reply: Boolean) {
        val state = _uiState.value
        val text = if (reply) state.replyDraft else state.draft
        if (state.isPosting || text.isBlank()) return
        val parentId = if (reply) state.replyingTo ?: return else null
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPosting = true, postError = null)
            when (val result = repository.postComment(sessionId, text, parentId)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isPosting = false,
                        draft = if (reply) _uiState.value.draft else "",
                        replyingTo = if (reply) null else _uiState.value.replyingTo,
                        replyDraft = if (reply) "" else _uiState.value.replyDraft
                    )
                    load()
                }
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    isPosting = false,
                    sessionExpired = result.unauthorized,
                    postError = result.message
                )
            }
        }
    }

    fun askDelete(comment: SessionComment) {
        _uiState.value = _uiState.value.copy(confirmDelete = comment)
    }

    fun dismissDelete() {
        _uiState.value = _uiState.value.copy(confirmDelete = null)
    }

    fun confirmDelete() {
        val comment = _uiState.value.confirmDelete ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(confirmDelete = null, deleting = comment.id, postError = null)
            when (val result = repository.deleteComment(comment.id)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(deleting = null)
                    load()
                }
                is AuthResult.Error -> _uiState.value = _uiState.value.copy(
                    deleting = null,
                    sessionExpired = result.unauthorized,
                    postError = result.message
                )
            }
        }
    }
}

/** The Comments section of the session screen. */
@Composable
internal fun SessionCommentsSection(
    viewModel: SessionCommentsViewModel,
    onOpenProfile: (String) -> Unit,
    onSessionExpired: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) onSessionExpired()
    }
    uiState.confirmDelete?.let { comment ->
        ConfirmDialog(
            title = "Delete this comment?",
            text = if (!comment.replies.isNullOrEmpty()) "Its replies will stay." else null,
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete
        )
    }

    Column(modifier = Modifier.testTag("session-comments")) {
        Eyebrow(if (uiState.count > 0) "Comments (${uiState.count})" else "Comments")
        Spacer(Modifier.height(2.dp))
        GreywireCard {
            CommentInput(
                value = uiState.draft,
                onValueChange = viewModel::updateDraft,
                placeholder = "Write a comment…",
                busy = uiState.isPosting && uiState.replyingTo == null,
                enabled = !uiState.isPosting,
                inputTag = "comment-input",
                buttonTag = "post-comment-button",
                buttonLabel = "Post",
                onPost = { viewModel.post(reply = false) }
            )
            if (uiState.replyingTo == null) {
                uiState.postError?.let {
                    Spacer(Modifier.height(8.dp))
                    ErrorText(it, Modifier.testTag("comment-error"))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            uiState.isLoading -> CircularProgressIndicator(
                Modifier.size(24.dp).align(Alignment.CenterHorizontally),
                color = GreywireMuted,
                strokeWidth = 2.dp
            )
            uiState.loadError != null -> ErrorText(uiState.loadError!!, Modifier.testTag("comments-error"))
            uiState.comments.isEmpty() -> Text(
                "No comments yet. Start the conversation.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreywireMuted,
                modifier = Modifier.testTag("comments-empty")
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.comments.forEach { comment ->
                    GreywireCard(modifier = Modifier.testTag("comment-${comment.id}")) {
                        CommentBody(comment, viewModel, uiState, canReply = true, onOpenProfile = onOpenProfile)
                        if (uiState.replyingTo == comment.id) {
                            Spacer(Modifier.height(8.dp))
                            CommentInput(
                                value = uiState.replyDraft,
                                onValueChange = viewModel::updateReplyDraft,
                                placeholder = "Write a reply…",
                                busy = uiState.isPosting,
                                enabled = !uiState.isPosting,
                                inputTag = "reply-input",
                                buttonTag = "post-reply-button",
                                buttonLabel = "Reply",
                                onPost = { viewModel.post(reply = true) },
                                onCancel = viewModel::cancelReply
                            )
                            uiState.postError?.let {
                                Spacer(Modifier.height(8.dp))
                                ErrorText(it, Modifier.testTag("comment-error"))
                            }
                        }
                        comment.replies.orEmpty().forEach { reply ->
                            Spacer(Modifier.height(12.dp))
                            Column(modifier = Modifier.padding(start = 40.dp).testTag("comment-${reply.id}")) {
                                CommentBody(reply, viewModel, uiState, canReply = false, onOpenProfile = onOpenProfile)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentBody(
    comment: SessionComment,
    viewModel: SessionCommentsViewModel,
    uiState: SessionCommentsUiState,
    canReply: Boolean,
    onOpenProfile: (String) -> Unit
) {
    val author = comment.author
    val name = author?.displayName ?: "Unknown"
    val mine = viewModel.isMine(comment)
    // Your own name doesn't open anything; others' open their profile
    val openAuthor = author?.handle?.takeIf { !mine }?.let { handle -> { onOpenProfile(handle) } }
    Row(verticalAlignment = Alignment.Top) {
        ProfileAvatar(
            author?.photo,
            name,
            size = 32.dp,
            modifier = if (openAuthor != null) Modifier.clickable(onClick = openAuthor) else Modifier
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                color = GreywireText,
                modifier = if (openAuthor != null) Modifier.clickable(onClick = openAuthor) else Modifier
            )
            comment.createdAt?.let {
                Text("${formatShortDate(it)} · ${formatTime(it)}", style = MonoSmallStyle, color = GreywireMuted)
            }
            Spacer(Modifier.height(4.dp))
            Text(comment.content, style = MaterialTheme.typography.bodyMedium, color = GreywireText)
            Row {
                if (canReply) {
                    SmallAction("Reply", "reply-comment-${comment.id}", enabled = !uiState.isPosting) {
                        viewModel.startReply(comment)
                    }
                }
                if (mine) {
                    if (uiState.deleting == comment.id) {
                        CircularProgressIndicator(
                            Modifier.padding(12.dp).size(16.dp),
                            color = GreywireMuted,
                            strokeWidth = 2.dp
                        )
                    } else {
                        SmallAction("Delete", "delete-comment-${comment.id}", enabled = uiState.deleting == null, danger = true) {
                            viewModel.askDelete(comment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallAction(label: String, tag: String, enabled: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (danger) MaterialTheme.colorScheme.error else GreywireCopper
        )
    }
}

@Composable
private fun CommentInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    busy: Boolean,
    enabled: Boolean,
    inputTag: String,
    buttonTag: String,
    buttonLabel: String,
    onPost: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        minLines = 2,
        maxLines = 6,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = greywireTextFieldColors(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        supportingText = if (value.length > MAX_COMMENT - 200) {
            { Text("${value.length} / $MAX_COMMENT") }
        } else null,
        modifier = Modifier.fillMaxWidth().testTag(inputTag)
    )
    Spacer(Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        if (onCancel != null) {
            TextButton(onClick = onCancel, enabled = enabled, modifier = Modifier.testTag("cancel-reply-button")) {
                Text("Cancel", style = MaterialTheme.typography.labelMedium, color = GreywireMuted)
            }
            Spacer(Modifier.width(8.dp))
        }
        GreywireButton(
            onClick = onPost,
            enabled = enabled && value.isNotBlank(),
            modifier = Modifier.testTag(buttonTag)
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(16.dp), color = GreywireBg, strokeWidth = 2.dp)
            } else {
                Text(buttonLabel)
            }
        }
    }
}
