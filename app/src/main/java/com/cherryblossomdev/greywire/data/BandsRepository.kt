package com.cherryblossomdev.greywire.data

import com.cherryblossomdev.greywire.network.BandDetailResponse
import com.cherryblossomdev.greywire.network.BandEmailInviteRequest
import com.cherryblossomdev.greywire.network.BandInviteAnswer
import com.cherryblossomdev.greywire.network.BandInviteRequest
import com.cherryblossomdev.greywire.network.BandRequest
import com.cherryblossomdev.greywire.network.BandsApiService
import com.cherryblossomdev.greywire.network.MessageResponse

/** Bands (roadmap 2.5). The list of the user's bands is [SessionsRepository.getBands]. */
class BandsRepository(
    private val api: BandsApiService,
    private val tokenManager: TokenManager
) {
    /** The signed-in user's handle, to find them in a band's members. */
    fun myHandle(): String? = tokenManager.getUsername()

    suspend fun getBand(bandId: Int): AuthResult<BandDetailResponse> =
        authedCall(tokenManager, "Couldn't load the band") { api.getBand(it, bandId) }

    /** A 402 (free-tier limit) comes back with requiresSubscription. */
    suspend fun create(name: String, description: String): AuthResult<BandDetailResponse> =
        authedCall(tokenManager, "Couldn't create the band") {
            api.create(it, BandRequest(name.trim(), description.trim().ifEmpty { null }))
        }

    suspend fun update(bandId: Int, name: String, description: String): AuthResult<BandDetailResponse> =
        authedCall(tokenManager, "Couldn't save the band") {
            api.update(it, bandId, BandRequest(name.trim(), description.trim().ifEmpty { null }))
        }

    suspend fun delete(bandId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't delete the band") { api.delete(it, bandId) }

    /** Invites by @handle (with or without the @). */
    suspend fun invite(bandId: Int, handle: String): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't send the invite") {
            api.invite(it, bandId, BandInviteRequest(handle.trim().removePrefix("@")))
        }

    suspend fun inviteByEmail(bandId: Int, email: String): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't send the invite") {
            api.inviteByEmail(it, bandId, BandEmailInviteRequest(email.trim()))
        }

    suspend fun answerInvite(bandId: Int, accept: Boolean): AuthResult<MessageResponse> =
        authedCall(tokenManager, if (accept) "Couldn't accept the invite" else "Couldn't decline the invite") {
            api.answerInvite(it, bandId, BandInviteAnswer(if (accept) "accept" else "decline"))
        }

    /** Removes a member or cancels their invite (owner), or leaves (the user's own id). */
    suspend fun removeMember(bandId: Int, userId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't remove the member") { api.removeMember(it, bandId, userId) }
}
