package com.cherryblossomdev.greywire.data

import com.cherryblossomdev.greywire.network.BandDetailResponse
import com.cherryblossomdev.greywire.network.BandPageBackgroundResponse
import com.cherryblossomdev.greywire.network.BandPageInstrumentsRequest
import com.cherryblossomdev.greywire.network.BandPageSettings
import com.cherryblossomdev.greywire.network.BandPageSongsRequest
import com.cherryblossomdev.greywire.network.BandPageUpdate
import com.cherryblossomdev.greywire.network.BandEmailInviteRequest
import com.cherryblossomdev.greywire.network.BandInviteAnswer
import com.cherryblossomdev.greywire.network.BandInviteRequest
import com.cherryblossomdev.greywire.network.BandRequest
import com.cherryblossomdev.greywire.network.BandsApiService
import com.cherryblossomdev.greywire.network.MessageResponse
import com.cherryblossomdev.greywire.network.SetlistRequest
import com.cherryblossomdev.greywire.network.SetlistResponse
import com.cherryblossomdev.greywire.network.SetlistSongsRequest
import com.cherryblossomdev.greywire.network.SetlistSongsResponse
import com.cherryblossomdev.greywire.network.SetlistsResponse
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Bands (roadmap 2.5). The list of the user's bands is [SessionsRepository.getBands]. */
class BandsRepository(
    private val api: BandsApiService,
    /** [api] without body logging, for the band page background upload. */
    private val uploadApi: BandsApiService,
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

    // ─── Set lists (roadmap 2.6) ───

    suspend fun getSetlists(bandId: Int): AuthResult<SetlistsResponse> =
        authedCall(tokenManager, "Couldn't load the set lists") { api.getSetlists(it, bandId) }

    suspend fun createSetlist(bandId: Int, name: String): AuthResult<SetlistResponse> =
        authedCall(tokenManager, "Couldn't create the set list") { api.createSetlist(it, bandId, SetlistRequest(name.trim())) }

    suspend fun renameSetlist(bandId: Int, setlistId: Int, name: String): AuthResult<SetlistResponse> =
        authedCall(tokenManager, "Couldn't rename the set list") {
            api.renameSetlist(it, bandId, setlistId, SetlistRequest(name.trim()))
        }

    suspend fun deleteSetlist(bandId: Int, setlistId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't delete the set list") { api.deleteSetlist(it, bandId, setlistId) }

    /** Saves the whole ordered list; the answer is the songs as saved. */
    suspend fun saveSongs(bandId: Int, setlistId: Int, songs: List<String>): AuthResult<SetlistSongsResponse> =
        authedCall(tokenManager, "Couldn't save the songs") {
            api.saveSetlistSongs(it, bandId, setlistId, SetlistSongsRequest(songs))
        }

    // ─── Band page (roadmap 3.2; owner only) ───

    /** Also creates the page's row on first load, which [updatePage] needs. */
    suspend fun getPage(bandId: Int): AuthResult<BandPageSettings> =
        authedCall(tokenManager, "Couldn't load the band page") { api.getPage(it, bandId) }

    suspend fun updatePage(bandId: Int, update: BandPageUpdate): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't save the band page") { api.updatePage(it, bandId, update) }

    suspend fun uploadPageBackground(bandId: Int, jpeg: ByteArray): AuthResult<BandPageBackgroundResponse> {
        val part = MultipartBody.Part.createFormData("photo", "background.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
        return authedCall(tokenManager, "Couldn't upload the photo") { uploadApi.uploadPageBackground(it, bandId, part) }
    }

    suspend fun removePageBackground(bandId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't remove the photo") { api.removePageBackground(it, bandId) }

    suspend fun setPageMemberInstruments(bandId: Int, userId: Int, instrumentIds: List<Int>): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't save the instruments") {
            api.setPageMemberInstruments(it, bandId, userId, BandPageInstrumentsRequest(instrumentIds))
        }

    suspend fun setPageSongs(bandId: Int, sessionIds: List<Int>): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't save the featured songs") { api.setPageSongs(it, bandId, BandPageSongsRequest(sessionIds)) }
}
