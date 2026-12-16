package com.cherryblossomdev.greywire.network

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

// Sessions endpoints (Breakroom/backend/routes/sessions.js). With X-Site:
// greywire the lists hold Greywire's sessions only (sessions.site).

/** A recording. Ratings are 1 to 10; [avgRating] is null until someone rates it. */
data class Session(
    val id: Int,
    val name: String? = null,
    @SerializedName("mime_type") val mimeType: String? = null,
    @SerializedName("file_size") val fileSize: Long? = null,
    @SerializedName("uploaded_at") val uploadedAt: String? = null,
    @SerializedName("recorded_at") val recordedAt: String? = null,
    /** "band", "individual" or "mashup". */
    @SerializedName("session_type") val sessionType: String? = null,
    @SerializedName("band_id") val bandId: Int? = null,
    @SerializedName("band_name") val bandName: String? = null,
    @SerializedName("instrument_id") val instrumentId: Int? = null,
    @SerializedName("instrument_name") val instrumentName: String? = null,
    @SerializedName("duration_ms") val durationMs: Long? = null,
    @SerializedName("avg_rating") val avgRating: Double? = null,
    @SerializedName("rating_count") val ratingCount: Int = 0,
    @SerializedName("my_rating") val myRating: Int? = null,
    @SerializedName("shortlist_count") val shortlistCount: Int = 0,
    /** Band members' sessions only. */
    @SerializedName("uploader_handle") val uploaderHandle: String? = null
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: "Untitled Session"

    val typeLabel: String
        get() = when (sessionType) {
            "band" -> "Band"
            "individual" -> "Solo"
            "mashup" -> "Mashup"
            else -> "Recording"
        }

    /** "3:07", or "--:--" when the length isn't known (older uploads). */
    val formattedDuration: String
        get() = durationMs?.takeIf { it > 0 }?.let { formatDuration(it) } ?: "--:--"
}

/** "m:ss" for a length in milliseconds. */
fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

data class SessionsResponse(val sessions: List<Session> = emptyList())

/** null clears the user's rating. */
data class RateSessionRequest(val rating: Int?)

data class SessionRatingResponse(
    @SerializedName("avg_rating") val avgRating: Double? = null,
    @SerializedName("rating_count") val ratingCount: Int = 0,
    @SerializedName("my_rating") val myRating: Int? = null
)

data class SessionResponse(val session: Session? = null)

/**
 * The details of one of the user's sessions (PATCH, which changes only the
 * fields sent; Gson leaves null ones out). An empty [recordedAt] clears the
 * date, and 0 clears the band or instrument (the backend stores `|| null`).
 */
data class SessionUpdate(
    val name: String,
    @SerializedName("recorded_at") val recordedAt: String,
    @SerializedName("band_id") val bandId: Int? = null,
    @SerializedName("instrument_id") val instrumentId: Int? = null
)

/** A band the user is in (or invited to). Greywire's bands only, with X-Site: greywire. */
data class Band(
    val id: Int,
    val name: String,
    val description: String? = null,
    /** "active" or "invited". */
    val status: String? = null,
    /** "owner" or "member". */
    val role: String? = null,
    @SerializedName("member_count") val memberCount: Int = 0
) {
    val isInvite: Boolean get() = status == "invited"
}

data class BandsResponse(val bands: List<Band> = emptyList())

/**
 * Defaults for the upload form from the user's last 2 months of uploads:
 * their most used band, and their most used session names for a band
 * (most used first, up to 10).
 */
data class PracticeSuggestions(
    val defaultBandId: Int? = null,
    val commonNames: List<String> = emptyList()
)

/** A comment's author, as `/api/sessions/:id/comments` sends it (camelCase). */
data class CommentAuthor(
    val handle: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    /** An `/api/uploads/` path. */
    val photo: String? = null
) {
    val displayName: String
        get() = listOfNotNull(firstName, lastName).joinToString(" ").trim().ifBlank { handle ?: "Unknown" }
}

/**
 * A comment on a session. Top-level comments carry their [replies] (one level
 * deep); a reply whose parent was deleted comes back as a top-level comment.
 */
data class SessionComment(
    val id: Int = 0,
    val userId: Int = 0,
    val parentId: Int? = null,
    val content: String = "",
    val createdAt: String? = null,
    val author: CommentAuthor? = null,
    val replies: List<SessionComment>? = null
)

data class SessionCommentsResponse(val comments: List<SessionComment> = emptyList())

data class SessionCommentResponse(val comment: SessionComment? = null)

/** [parentId] makes it a reply (to a top-level comment). Up to 2000 characters. */
data class NewSessionCommentRequest(
    val content: String,
    @SerializedName("parent_id") val parentId: Int? = null
)

data class Instrument(val id: Int, val name: String)

data class InstrumentsResponse(val instruments: List<Instrument> = emptyList())

/**
 * The user's recording settings (`GET /api/user/audio-defaults`), set on the
 * web's Sessions page. With no saved row the backend sends these defaults:
 * no voice processing (best for instruments), 256 kbps, peaks raised to 0.9.
 */
data class AudioDefaults(
    @SerializedName("echo_cancellation") @JsonAdapter(LenientBooleanAdapter::class)
    val echoCancellation: Boolean = false,
    @SerializedName("noise_suppression") @JsonAdapter(LenientBooleanAdapter::class)
    val noiseSuppression: Boolean = false,
    @SerializedName("auto_gain_control") @JsonAdapter(LenientBooleanAdapter::class)
    val autoGainControl: Boolean = false,
    @SerializedName("recording_normalization") val recordingNormalization: Float? = 0.9f,
    val bitrate: Int? = 256000
)

interface SessionsApiService {

    /**
     * Uploads a recording in one request (the backend transcodes it before
     * answering, so call this on [RetrofitClient.sessionsUploadApiService],
     * which waits longer). 402 when a free-tier limit is reached.
     */
    @Multipart
    @POST("api/sessions")
    suspend fun upload(
        @Header("Authorization") token: String,
        @Part audio: MultipartBody.Part,
        @Part("name") name: RequestBody,
        @Part("session_type") sessionType: RequestBody,
        @Part("recorded_at") recordedAt: RequestBody?,
        @Part("band_id") bandId: RequestBody?,
        @Part("instrument_id") instrumentId: RequestBody?
    ): Response<SessionResponse>

    /** Changes one of the user's own sessions' details. */
    @PATCH("api/sessions/{id}")
    suspend fun update(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: SessionUpdate
    ): Response<SessionResponse>

    /** Deletes one of the user's own sessions. */
    @DELETE("api/sessions/{id}")
    suspend fun delete(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<MessageResponse>

    /** The user's bands, for the upload form. */
    @GET("api/bands")
    suspend fun getBands(@Header("Authorization") token: String): Response<BandsResponse>

    /**
     * Suggestions for the upload form. Without [bandId], the names are for
     * the user's most used band ([PracticeSuggestions.defaultBandId]).
     */
    @GET("api/sessions/practice-suggestions")
    suspend fun getPracticeSuggestions(
        @Header("Authorization") token: String,
        @Query("bandId") bandId: Int?
    ): Response<PracticeSuggestions>

    /** The instrument list (public), for the upload form. */
    @GET("api/instruments")
    suspend fun getInstruments(@Header("Authorization") token: String): Response<InstrumentsResponse>

    @GET("api/user/audio-defaults")
    suspend fun getAudioDefaults(@Header("Authorization") token: String): Response<AudioDefaults>

    /** The user's own sessions. */
    @GET("api/sessions")
    suspend fun getSessions(@Header("Authorization") token: String): Response<SessionsResponse>

    /** Sessions uploaded by the user's bandmates in shared bands. */
    @GET("api/sessions/band-members")
    suspend fun getBandMemberSessions(@Header("Authorization") token: String): Response<SessionsResponse>

    /** Comments, oldest first, with their replies. Anyone who can play the session can read and post. */
    @GET("api/sessions/{id}/comments")
    suspend fun getComments(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<SessionCommentsResponse>

    @POST("api/sessions/{id}/comments")
    suspend fun postComment(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: NewSessionCommentRequest
    ): Response<SessionCommentResponse>

    /** Deletes one of the user's own comments (a soft delete). */
    @DELETE("api/sessions/comments/{commentId}")
    suspend fun deleteComment(
        @Header("Authorization") token: String,
        @Path("commentId") commentId: Int
    ): Response<MessageResponse>

    @POST("api/sessions/{id}/rate")
    suspend fun rate(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: RateSessionRequest
    ): Response<SessionRatingResponse>
}
