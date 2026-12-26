package com.cherryblossomdev.greywire.data

import com.cherryblossomdev.greywire.network.ChatApiService
import com.cherryblossomdev.greywire.network.ChatDmsResponse
import com.cherryblossomdev.greywire.network.ChatMessage
import com.cherryblossomdev.greywire.network.ChatMessagesResponse
import com.cherryblossomdev.greywire.network.ChatRoomsResponse
import com.cherryblossomdev.greywire.network.MessageResponse
import com.cherryblossomdev.greywire.network.SendMessageRequest
import com.cherryblossomdev.greywire.network.RetrofitClient
import com.cherryblossomdev.greywire.network.SocketManager
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import com.cherryblossomdev.greywire.network.ChatRoom
import com.cherryblossomdev.greywire.network.ChatRoomResponse
import com.cherryblossomdev.greywire.network.RoomInvite
import com.cherryblossomdev.greywire.network.RoomInviteRequest
import com.cherryblossomdev.greywire.network.RoomRequest
import com.cherryblossomdev.greywire.network.StartDmRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import com.cherryblossomdev.greywire.network.UnreadRoom

// Chat: messages load over REST when a room opens and on "Load earlier
// messages", and sending is REST too. While a room is open, new, edited and
// deleted messages arrive live over Socket.IO ([socket]).
class ChatRepository(
    private val api: ChatApiService,
    /** [api] with long timeouts and no body logging, for photos and videos. */
    private val uploadApi: ChatApiService,
    private val tokenManager: TokenManager,
    val socket: SocketManager
) {
    suspend fun getRooms(): AuthResult<ChatRoomsResponse> =
        authedCall(tokenManager, "Couldn't load chat rooms") { api.getRooms(it) }

    suspend fun getUnreadSummary(): AuthResult<List<UnreadRoom>> =
        authedCall(tokenManager, "Couldn't load unread counts") { api.getUnreadSummary(it) }

    /** The conversation with a user (made the first time), to open in the Chat tab. */
    suspend fun startDm(userId: Int): AuthResult<ChatRoom> =
        when (val result = authedCall(tokenManager, "Couldn't open the conversation") {
            api.startDm(it, StartDmRequest(userId))
        }) {
            is AuthResult.Success -> result.data.room?.let { AuthResult.Success(it) }
                ?: AuthResult.Error("Couldn't open the conversation")
            is AuthResult.Error -> result
        }

    /**
     * A conversation for the Chat tab to open when it next shows (set by
     * "Message" on Friends or a tapped notification, which then switches tabs).
     */
    val pendingOpen = MutableStateFlow<ChatRoom?>(null)

    suspend fun getDms(): AuthResult<ChatDmsResponse> =
        authedCall(tokenManager, "Couldn't load your messages") { api.getDms(it) }

    /** One of the user's rooms or conversations; null if they're no longer in it, or it can't be loaded. */
    suspend fun findRoom(roomId: Int): ChatRoom? {
        (getRooms() as? AuthResult.Success)?.data?.rooms?.find { it.id == roomId }?.let { return it }
        return (getDms() as? AuthResult.Success)?.data?.dms?.find { it.id == roomId }
    }

    suspend fun getMessages(roomId: Int, before: String? = null): AuthResult<ChatMessagesResponse> =
        authedCall(tokenManager, "Couldn't load messages") { api.getMessages(it, roomId, before = before) }

    suspend fun sendMessage(roomId: Int, text: String): AuthResult<ChatMessage> =
        when (val result = authedCall(tokenManager, "Couldn't send the message") {
            api.sendMessage(it, roomId, SendMessageRequest(text))
        }) {
            is AuthResult.Success -> result.data.message?.let { AuthResult.Success(it) }
                ?: AuthResult.Error("Couldn't send the message")
            is AuthResult.Error -> result
        }

    suspend fun editMessage(roomId: Int, messageId: Int, text: String): AuthResult<ChatMessage> =
        when (val result = authedCall(tokenManager, "Couldn't edit the message") {
            api.editMessage(it, roomId, messageId, SendMessageRequest(text))
        }) {
            is AuthResult.Success -> result.data.message?.let { AuthResult.Success(it) }
                ?: AuthResult.Error("Couldn't edit the message")
            is AuthResult.Error -> result
        }

    suspend fun deleteMessage(roomId: Int, messageId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't delete the message") { api.deleteMessage(it, roomId, messageId) }

    // Rooms: adding, inviting, managing

    suspend fun getDiscoverable(): AuthResult<List<ChatRoom>> =
        authedCall(tokenManager, "Couldn't load the rooms you can add") { api.getDiscoverable(it) }.map { it.rooms }

    suspend fun joinRoom(roomId: Int): AuthResult<ChatRoom> =
        authedCall(tokenManager, "Couldn't join the room") { api.joinRoom(it, roomId) }.room("Couldn't join the room")

    suspend fun leaveRoom(roomId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't leave the room") { api.leaveRoom(it, roomId) }

    suspend fun getInvites(): AuthResult<List<RoomInvite>> =
        authedCall(tokenManager, "Couldn't load room invites") { api.getInvites(it) }.map { it.invites }

    suspend fun acceptInvite(roomId: Int): AuthResult<ChatRoom> =
        authedCall(tokenManager, "Couldn't accept the invite") { api.acceptInvite(it, roomId) }.room("Couldn't accept the invite")

    suspend fun declineInvite(roomId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't decline the invite") { api.declineInvite(it, roomId) }

    /** False when the check fails: the button just doesn't show. */
    suspend fun canCreateRoom(): Boolean =
        (authedCall(tokenManager, "") { api.canCreateRoom(it) } as? AuthResult.Success)?.data?.hasPermission == true

    suspend fun createRoom(name: String, description: String?): AuthResult<ChatRoom> =
        authedCall(tokenManager, "Couldn't create the room") {
            api.createRoom(it, RoomRequest(name.trim(), description?.trim()?.ifEmpty { null }))
        }.room("Couldn't create the room")

    suspend fun updateRoom(roomId: Int, name: String, description: String?): AuthResult<ChatRoom> =
        authedCall(tokenManager, "Couldn't save the room") {
            api.updateRoom(it, roomId, RoomRequest(name.trim(), description?.trim()?.ifEmpty { null }))
        }.room("Couldn't save the room")

    suspend fun deleteRoom(roomId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't delete the room") { api.deleteRoom(it, roomId) }

    suspend fun inviteToRoom(roomId: Int, userId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't send the invite") { api.inviteToRoom(it, roomId, RoomInviteRequest(userId)) }

    private fun <T, R> AuthResult<T>.map(transform: (T) -> R): AuthResult<R> = when (this) {
        is AuthResult.Success -> AuthResult.Success(transform(data))
        is AuthResult.Error -> this
    }

    private fun AuthResult<ChatRoomResponse>.room(fallback: String): AuthResult<ChatRoom> = when (this) {
        is AuthResult.Success -> data.room?.let { AuthResult.Success(it) } ?: AuthResult.Error(fallback)
        is AuthResult.Error -> this
    }

    /** True when the signed-in user made [room] (and so can invite, edit and delete). */
    fun isOwner(room: ChatRoom): Boolean {
        val me = tokenManager.getUsername() ?: return false
        return room.ownerHandle.equals(me, ignoreCase = true)
    }

    /** True for the signed-in user's own messages (the handle is saved on sign in and checked on launch). */
    fun isMine(message: ChatMessage): Boolean {
        val me = tokenManager.getUsername() ?: return false
        return message.handle.equals(me, ignoreCase = true)
    }

    /** Sends a photo or video ([media], from [prepareChatMedia]) as a message. */
    suspend fun sendMedia(roomId: Int, media: ChatMediaUpload): AuthResult<ChatMessage> {
        val fallback = if (media.isVideo) "Couldn't send the video" else "Couldn't send the photo"
        val part = MultipartBody.Part.createFormData(if (media.isVideo) "video" else "image", media.fileName, media.body)
        val result = authedCall(tokenManager, fallback) {
            if (media.isVideo) uploadApi.sendVideo(it, roomId, part) else uploadApi.sendImage(it, roomId, part)
        }
        return when (result) {
            is AuthResult.Success -> result.data.message?.let { AuthResult.Success(it) } ?: AuthResult.Error(fallback)
            is AuthResult.Error -> result
        }
    }

    /** For playing chat videos (ExoPlayer through OkHttp, which follows the redirect to S3). */
    fun mediaHttpClient(): OkHttpClient = RetrofitClient.mediaHttpClient(tokenManager.getBearerToken())

    private val _roomRead = MutableSharedFlow<Int>(extraBufferCapacity = 16)

    /** Rooms just marked read (for the Chat tab's unread badge). */
    val roomRead: SharedFlow<Int> = _roomRead

    suspend fun markRead(roomId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't mark the room read") { api.markRead(it, roomId) }
            .also { if (it is AuthResult.Success) _roomRead.tryEmit(roomId) }
}
