package com.cherryblossomdev.greywire.network

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Bands endpoints (Breakroom/backend/routes/bands.js). With X-Site: greywire
// these are Greywire's bands (bands.site), and invites only reach Greywire
// users. The list itself (GET /api/bands) is in SessionsApiService, which
// the upload form also uses.

/** A person in a band: active, or invited and not yet answered. */
data class BandMember(
    /** The user's id. */
    val id: Int,
    val handle: String,
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("photo_path") val photoPath: String? = null,
    /** "owner" or "member". */
    val role: String? = null,
    /** "active", "invited" or "declined". */
    val status: String? = null,
    @SerializedName("joined_at") val joinedAt: String? = null
) {
    val displayName: String
        get() = listOfNotNull(firstName, lastName).joinToString(" ").trim().ifEmpty { handle }
    val isOwner: Boolean get() = role == "owner"
    val isInvited: Boolean get() = status == "invited"
}

/** A band with its members. Only active members can load it. */
data class BandDetail(
    val id: Int,
    val name: String,
    val description: String? = null,
    @SerializedName("created_by") val createdBy: Int? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    val members: List<BandMember> = emptyList(),
    /** "owner" or "member". */
    @SerializedName("my_role") val myRole: String? = null
) {
    val isOwner: Boolean get() = myRole == "owner"
}

data class BandDetailResponse(val band: BandDetail? = null)

/** For creating and editing. An empty description is saved as none. */
data class BandRequest(val name: String, val description: String?)

data class BandInviteRequest(val handle: String)

data class BandEmailInviteRequest(val email: String)

/** "accept" or "decline". */
data class BandInviteAnswer(val action: String)

/** A band's set list (roadmap 2.6): a name and an ordered list of song titles. Any active member can edit it. */
data class Setlist(
    val id: Int,
    @SerializedName("band_id") val bandId: Int? = null,
    val name: String,
    val songs: List<String> = emptyList(),
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class SetlistsResponse(val setlists: List<Setlist> = emptyList())

data class SetlistResponse(val setlist: Setlist? = null)

/** For creating (empty) and renaming. */
data class SetlistRequest(val name: String)

/** The whole ordered song list; the backend trims titles and drops blank ones. */
data class SetlistSongsRequest(val songs: List<String>)

data class SetlistSongsResponse(val songs: List<String> = emptyList())

interface BandsApiService {

    @GET("api/bands/{id}")
    suspend fun getBand(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<BandDetailResponse>

    /** Creates a band with the user as owner. 402 over the free-tier limit (1 band). */
    @POST("api/bands")
    suspend fun create(
        @Header("Authorization") token: String,
        @Body request: BandRequest
    ): Response<BandDetailResponse>

    /** Owner only. The answer's band has no members. */
    @PATCH("api/bands/{id}")
    suspend fun update(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: BandRequest
    ): Response<BandDetailResponse>

    /** Owner only. */
    @DELETE("api/bands/{id}")
    suspend fun delete(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<MessageResponse>

    /** Owner only: invites a Greywire user by handle. */
    @POST("api/bands/{id}/invites")
    suspend fun invite(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: BandInviteRequest
    ): Response<MessageResponse>

    /**
     * Owner only: invites by email. An address with an account gets the same
     * invite as by handle; any other gets an email with a sign-up link.
     */
    @POST("api/bands/{id}/email-invites")
    suspend fun inviteByEmail(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: BandEmailInviteRequest
    ): Response<MessageResponse>

    /** Accepts or declines the user's own invite to the band. */
    @PATCH("api/bands/{id}/members/me")
    suspend fun answerInvite(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: BandInviteAnswer
    ): Response<MessageResponse>

    /** The owner removes a member (or cancels an invite), or a member leaves (their own id). */
    @DELETE("api/bands/{id}/members/{userId}")
    suspend fun removeMember(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Path("userId") userId: Int
    ): Response<MessageResponse>

    // ─── Set lists (any active member; 403 otherwise) ───

    /** Newest first. */
    @GET("api/bands/{id}/setlists")
    suspend fun getSetlists(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<SetlistsResponse>

    /** Creates an empty set list. */
    @POST("api/bands/{id}/setlists")
    suspend fun createSetlist(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: SetlistRequest
    ): Response<SetlistResponse>

    @PATCH("api/bands/{id}/setlists/{setlistId}")
    suspend fun renameSetlist(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Path("setlistId") setlistId: Int,
        @Body request: SetlistRequest
    ): Response<SetlistResponse>

    @DELETE("api/bands/{id}/setlists/{setlistId}")
    suspend fun deleteSetlist(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Path("setlistId") setlistId: Int
    ): Response<MessageResponse>

    /** Replaces the ordered song list. */
    @PUT("api/bands/{id}/setlists/{setlistId}/songs")
    suspend fun saveSetlistSongs(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Path("setlistId") setlistId: Int,
        @Body request: SetlistSongsRequest
    ): Response<SetlistSongsResponse>
}
