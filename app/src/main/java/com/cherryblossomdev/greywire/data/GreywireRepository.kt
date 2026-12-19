package com.cherryblossomdev.greywire.data

import com.cherryblossomdev.greywire.network.CatalogResponse
import com.cherryblossomdev.greywire.network.ClaimPedalRequest
import com.cherryblossomdev.greywire.network.ClaimPedalResponse
import com.cherryblossomdev.greywire.network.GreywireApiService
import com.cherryblossomdev.greywire.network.MembershipResponse
import com.cherryblossomdev.greywire.network.TransferOfferRequest
import com.cherryblossomdev.greywire.network.TransferRequestBody
import com.cherryblossomdev.greywire.network.TransferResult
import com.cherryblossomdev.greywire.network.TransfersResponse

/** What to do with a pending pedal transfer (POST /api/greywire/transfers/:id/<action>). */
enum class TransferAction(val path: String) {
    /** The one who has to answer agrees: the pedal moves. */
    Accept("accept"),
    Decline("decline"),
    /** The one who started it takes it back. */
    Cancel("cancel")
}

class GreywireRepository(
    private val api: GreywireApiService,
    private val tokenManager: TokenManager
) {

    /** The Linework pedals for Home, in order (hidden ones are left out by the backend). */
    suspend fun getCatalog(): AuthResult<CatalogResponse> =
        authedCall(tokenManager, "Couldn't load the pedals") { api.getCatalog(it) }

    suspend fun getMembership(): AuthResult<MembershipResponse> =
        authedCall(tokenManager, "Couldn't load your membership") { api.getMembership(it) }

    /**
     * Claims a pedal by serial, which makes the user a member. The backend
     * normalizes the serial (spaces, dashes, case) and its error messages are
     * written for users, so they're passed through: bad format (400), unknown
     * serial (404), already claimed by someone else (409, code ALREADY_CLAIMED:
     * offer [requestTransfer]), guest account (403), too many failed attempts (429).
     */
    suspend fun claimPedal(serial: String): AuthResult<ClaimPedalResponse> =
        authedCall(tokenManager, "Couldn't claim the pedal") { api.claimPedal(it, ClaimPedalRequest(serial)) }

    /** The user's pending pedal transfers. */
    suspend fun getTransfers(): AuthResult<TransfersResponse> =
        authedCall(tokenManager, "Couldn't load your transfers") { api.getTransfers(it) }

    /** Offers one of the user's pedals to [handle], who accepts or declines. */
    suspend fun offerTransfer(pedalId: Int, handle: String): AuthResult<TransferResult> =
        authedCall(tokenManager, "Couldn't start the transfer") {
            api.offerTransfer(it, pedalId, TransferOfferRequest(handle.trim()))
        }

    /** Asks the owner of a claimed pedal to move it to this user (a second-hand pedal). */
    suspend fun requestTransfer(serial: String): AuthResult<TransferResult> =
        authedCall(tokenManager, "Couldn't send the request") { api.requestTransfer(it, TransferRequestBody(serial)) }

    suspend fun answerTransfer(transferId: Int, action: TransferAction): AuthResult<TransferResult> =
        authedCall(tokenManager, "Couldn't update the transfer") { api.answerTransfer(it, transferId, action.path) }
}
