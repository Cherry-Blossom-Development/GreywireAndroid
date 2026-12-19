package com.cherryblossomdev.greywire.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

// Greywire-specific endpoints (Breakroom/backend/routes/greywire.js).
// New Greywire backend routes belong in the Breakroom backend, under /api/greywire.

data class GreywirePedal(
    val id: Int,
    val model: String,
    val serial: String,
    val buildDate: String? = null,
    val claimedAt: String? = null
)

data class MembershipResponse(
    val member: Boolean,
    val grantedAt: String? = null,
    val pedals: List<GreywirePedal> = emptyList(),
    /** Pedal transfers waiting for this user's answer. */
    val transfersWaiting: Int = 0
)

/**
 * A pedal in the Linework catalog (GET /api/greywire/catalog, migration 101),
 * as Home shows it. The app bundles the illustrations and picks one by [slug].
 */
data class CatalogPedal(
    val id: Int,
    val slug: String,
    val name: String,
    val type: String,
    val blurb: String = "",
    val status: String = "",
    /** "main" (a card each) or "upcoming" (the "Next in the series" row) */
    val tier: String = "upcoming"
) {
    val isMain: Boolean get() = tier == "main"
}

data class CatalogResponse(val pedals: List<CatalogPedal> = emptyList())

data class ClaimPedalRequest(val serial: String)

// 201 for a new claim, 200 when the pedal is already yours. Errors carry `message`,
// and a 409 for a pedal someone else holds also has code ALREADY_CLAIMED.
data class ClaimPedalResponse(
    val message: String? = null,
    val membership: MembershipResponse? = null
)

// Pedal transfers (Breakroom/backend/utilities/pedalTransfers.js). An "offer" is
// started by the owner (the recipient answers), a "request" by someone with the
// serial (the owner answers). The requester never sees the owner's handle.

data class TransferPedal(val id: Int, val model: String, val serial: String)

data class PedalTransfer(
    val id: Int,
    /** "offer" or "request" */
    val kind: String,
    /** True when the pedal is this user's (they're the one giving it). */
    val youOwn: Boolean,
    val pedal: TransferPedal,
    /** The other person; null for a request this user sent (the owner stays hidden). */
    val otherHandle: String? = null,
    val createdAt: String? = null
) {
    val isOffer: Boolean get() = kind == "offer"
}

data class TransfersResponse(
    val waitingForYou: List<PedalTransfer> = emptyList(),
    val waitingForOthers: List<PedalTransfer> = emptyList()
)

data class TransferOfferRequest(val handle: String)

data class TransferRequestBody(val serial: String)

// Offers and requests answer with the transfers; accept, decline and cancel
// also with the membership after the change.
data class TransferResult(
    val message: String? = null,
    val membership: MembershipResponse? = null,
    val transfers: TransfersResponse? = null
)

interface GreywireApiService {

    /** Public: the backend doesn't need the token, but it does no harm. */
    @GET("api/greywire/catalog")
    suspend fun getCatalog(@Header("Authorization") token: String): Response<CatalogResponse>

    @GET("api/greywire/membership")
    suspend fun getMembership(@Header("Authorization") token: String): Response<MembershipResponse>

    @POST("api/greywire/claim")
    suspend fun claimPedal(
        @Header("Authorization") token: String,
        @Body request: ClaimPedalRequest
    ): Response<ClaimPedalResponse>

    @GET("api/greywire/transfers")
    suspend fun getTransfers(@Header("Authorization") token: String): Response<TransfersResponse>

    @POST("api/greywire/pedals/{id}/transfer")
    suspend fun offerTransfer(
        @Header("Authorization") token: String,
        @Path("id") pedalId: Int,
        @Body request: TransferOfferRequest
    ): Response<TransferResult>

    @POST("api/greywire/transfers/request")
    suspend fun requestTransfer(
        @Header("Authorization") token: String,
        @Body request: TransferRequestBody
    ): Response<TransferResult>

    /** [action] is accept, decline or cancel. */
    @POST("api/greywire/transfers/{id}/{action}")
    suspend fun answerTransfer(
        @Header("Authorization") token: String,
        @Path("id") transferId: Int,
        @Path("action") action: String
    ): Response<TransferResult>
}
