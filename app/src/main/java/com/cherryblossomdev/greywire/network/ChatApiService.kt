package com.cherryblossomdev.greywire.network

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

// Chat endpoints (Breakroom/backend/routes/chat.js). With X-Site: greywire,
// /rooms lists the Greywire community's rooms. MariaDB booleans arrive as 1/0,
// so flags the app doesn't use are left out.

/** A group room (from /rooms) or a direct message (from /dms). */
data class ChatRoom(
    val id: Int,
    val name: String? = null,
    val description: String? = null,
    /** "room" or "dm"; /rooms doesn't send it. */
    val type: String? = null,
    @SerializedName("owner_handle") val ownerHandle: String? = null,
    /** Null for the community's default rooms (General and the others), which nobody owns. */
    @SerializedName("owner_id") val ownerId: Int? = null,
    // Direct messages only
    @SerializedName("partner_id") val partnerId: Int? = null,
    @SerializedName("partner_handle") val partnerHandle: String? = null,
    @SerializedName("unread_count") val unreadCount: Int? = null,
    @SerializedName("last_message") val lastMessage: String? = null,
    @SerializedName("last_message_at") val lastMessageAt: String? = null
) {
    val isDirectMessage: Boolean get() = type == "dm" || partnerHandle != null

    val displayName: String
        get() = if (isDirectMessage) partnerHandle ?: "Unknown" else name ?: "Chat"
}

data class ChatMessage(
    val id: Int,
    val message: String? = null,
    @SerializedName("image_path") val imagePath: String? = null,
    @SerializedName("video_path") val videoPath: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("user_id") val userId: Int? = null,
    val handle: String? = null
) {
    val hasMedia: Boolean get() = imagePath != null || videoPath != null
}

data class ChatRoomsResponse(val rooms: List<ChatRoom> = emptyList())

/** One room, as create, edit, join and accepting an invite answer. */
data class ChatRoomResponse(val room: ChatRoom? = null)

/** A room someone invited the user to (owner-made rooms are invite only unless discoverable). */
data class RoomInvite(
    @SerializedName("room_id") val roomId: Int,
    @SerializedName("room_name") val roomName: String? = null,
    @SerializedName("room_description") val roomDescription: String? = null,
    @SerializedName("invited_by_handle") val invitedByHandle: String? = null
)

data class RoomInvitesResponse(val invites: List<RoomInvite> = emptyList())

/** Create or edit a room: a name up to 64 characters, unique on the site. */
data class RoomRequest(val name: String, val description: String?)

data class RoomInviteRequest(val userId: Int)

data class PermissionResponse(@SerializedName("has_permission") val hasPermission: Boolean = false)

data class ChatDmsResponse(val dms: List<ChatRoom> = emptyList())

/** Oldest first. [hasMore]: there are older messages before the first one. */
data class ChatMessagesResponse(
    val messages: List<ChatMessage> = emptyList(),
    val hasMore: Boolean = false
)

data class StartDmRequest(val userId: Int)

/** POST /dm's answer: the conversation (existing or new) with its partner. */
data class StartDmResponse(val room: ChatRoom? = null)

/** A room or DM with unread messages, from /rooms/unread-summary. */
data class UnreadRoom(
    val id: Int,
    @SerializedName("unread_count") val unreadCount: Int = 0
)

data class SendMessageRequest(val message: String)

/** POST /rooms/:id/messages answers `{ message: <the new message> }`. */
data class SendMessageResponse(val message: ChatMessage? = null)

interface ChatApiService {

    @GET("api/chat/rooms")
    suspend fun getRooms(@Header("Authorization") token: String): Response<ChatRoomsResponse>

    /** Rooms and DMs with unread messages (rooms from /rooms don't carry counts). */
    @GET("api/chat/rooms/unread-summary")
    suspend fun getUnreadSummary(@Header("Authorization") token: String): Response<List<UnreadRoom>>

    /** Opens the direct message conversation with a user, creating it the first time. */
    @POST("api/chat/dm")
    suspend fun startDm(@Header("Authorization") token: String, @Body body: StartDmRequest): Response<StartDmResponse>

    @GET("api/chat/dms")
    suspend fun getDms(@Header("Authorization") token: String): Response<ChatDmsResponse>

    /** The newest [limit] messages, or those before [before] (a message's created_at). */
    @GET("api/chat/rooms/{roomId}/messages")
    suspend fun getMessages(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Query("limit") limit: Int = 50,
        @Query("before") before: String? = null
    ): Response<ChatMessagesResponse>

    @POST("api/chat/rooms/{roomId}/messages")
    suspend fun sendMessage(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Body request: SendMessageRequest
    ): Response<SendMessageResponse>

    /**
     * Sends an image (part `image`: JPEG, PNG, GIF or WebP, up to 10 MB) as a
     * message. Answers like [sendMessage]; the room also gets it over the socket.
     */
    @Multipart
    @POST("api/chat/rooms/{roomId}/image")
    suspend fun sendImage(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Part image: MultipartBody.Part
    ): Response<SendMessageResponse>

    /** Sends a video (part `video`: MP4, WebM, MOV, AVI or MKV, up to 100 MB) as a message. */
    @Multipart
    @POST("api/chat/rooms/{roomId}/video")
    suspend fun sendVideo(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Part video: MultipartBody.Part
    ): Response<SendMessageResponse>

    /** Changes the text of one of your own messages (up to 1000 characters); the room gets `message_edited`. */
    @PUT("api/chat/rooms/{roomId}/messages/{messageId}")
    suspend fun editMessage(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Path("messageId") messageId: Int,
        @Body request: SendMessageRequest
    ): Response<SendMessageResponse>

    /** Deletes (hides) one of your own messages; the room gets `message_deleted`. */
    @DELETE("api/chat/rooms/{roomId}/messages/{messageId}")
    suspend fun deleteMessage(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Path("messageId") messageId: Int
    ): Response<MessageResponse>

    /** Rooms the user can add: discoverable rooms they're not in, and default rooms they left. */
    @GET("api/chat/rooms/discoverable")
    suspend fun getDiscoverable(@Header("Authorization") token: String): Response<ChatRoomsResponse>

    @POST("api/chat/rooms/{roomId}/join")
    suspend fun joinRoom(@Header("Authorization") token: String, @Path("roomId") roomId: Int): Response<ChatRoomResponse>

    /** Leaves a room; for a default room it records that the user opted out. */
    @DELETE("api/chat/rooms/{roomId}/leave")
    suspend fun leaveRoom(@Header("Authorization") token: String, @Path("roomId") roomId: Int): Response<MessageResponse>

    @GET("api/chat/invites")
    suspend fun getInvites(@Header("Authorization") token: String): Response<RoomInvitesResponse>

    @POST("api/chat/invites/{roomId}/accept")
    suspend fun acceptInvite(@Header("Authorization") token: String, @Path("roomId") roomId: Int): Response<ChatRoomResponse>

    @POST("api/chat/invites/{roomId}/decline")
    suspend fun declineInvite(@Header("Authorization") token: String, @Path("roomId") roomId: Int): Response<MessageResponse>

    /** Whether the user may create rooms (the web's Create Room button). */
    @GET("api/auth/can/create_room")
    suspend fun canCreateRoom(@Header("Authorization") token: String): Response<PermissionResponse>

    /** Needs the create_room permission (403 otherwise); 409 if the name is taken on this site. */
    @POST("api/chat/rooms")
    suspend fun createRoom(@Header("Authorization") token: String, @Body body: RoomRequest): Response<ChatRoomResponse>

    /** Owner only. */
    @PUT("api/chat/rooms/{roomId}")
    suspend fun updateRoom(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Body body: RoomRequest
    ): Response<ChatRoomResponse>

    /** Owner only; the room is switched off, not erased. */
    @DELETE("api/chat/rooms/{roomId}")
    suspend fun deleteRoom(@Header("Authorization") token: String, @Path("roomId") roomId: Int): Response<MessageResponse>

    /** Owner only; 409 if they're already a member or invited. */
    @POST("api/chat/rooms/{roomId}/invite")
    suspend fun inviteToRoom(
        @Header("Authorization") token: String,
        @Path("roomId") roomId: Int,
        @Body body: RoomInviteRequest
    ): Response<MessageResponse>

    @POST("api/chat/rooms/{roomId}/mark-read")
    suspend fun markRead(@Header("Authorization") token: String, @Path("roomId") roomId: Int): Response<MessageResponse>
}
