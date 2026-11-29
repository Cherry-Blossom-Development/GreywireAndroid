package com.cherryblossomdev.greywire.network

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

// Reporting (Breakroom/backend/routes/moderation.js). A flag goes to the
// admins' review queue and sends them an email.

data class FlagRequest(
    /** "user" for a person's profile, as the web's Flag Profile sends. */
    @SerializedName("content_type") val contentType: String,
    @SerializedName("content_id") val contentId: Int?,
    /** Optional, except for content type "other". */
    val reason: String?
)

interface ModerationApiService {

    @POST("api/moderation/flag")
    suspend fun flag(@Header("Authorization") token: String, @Body request: FlagRequest): Response<MessageResponse>
}
