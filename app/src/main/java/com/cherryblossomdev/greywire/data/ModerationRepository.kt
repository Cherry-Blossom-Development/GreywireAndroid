package com.cherryblossomdev.greywire.data

import com.cherryblossomdev.greywire.network.FlagRequest
import com.cherryblossomdev.greywire.network.MessageResponse
import com.cherryblossomdev.greywire.network.ModerationApiService

class ModerationRepository(
    private val api: ModerationApiService,
    private val tokenManager: TokenManager
) {
    /** Reports a person to the moderators, with an optional reason. */
    suspend fun flagUser(userId: Int, reason: String?): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't send the report") {
            api.flag(it, FlagRequest(contentType = "user", contentId = userId, reason = reason?.trim()?.ifEmpty { null }))
        }

    /**
     * Reports a chat message. The backend hides it from everyone straight
     * away (no socket event), until a moderator reviews it.
     */
    suspend fun flagChatMessage(messageId: Int, reason: String?): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't send the report") {
            api.flag(it, FlagRequest(contentType = "chat_message", contentId = messageId, reason = reason?.trim()?.ifEmpty { null }))
        }
}
