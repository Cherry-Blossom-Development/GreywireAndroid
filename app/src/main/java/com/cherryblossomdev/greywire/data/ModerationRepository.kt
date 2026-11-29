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
}
