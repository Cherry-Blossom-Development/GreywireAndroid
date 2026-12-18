package com.cherryblossomdev.greywire.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

// Analytics events (Breakroom/backend/routes/analytics.js), as the Prosaurus
// app sends them. Both are open without signing in; with a token the event is
// tied to the account. The backend records the site from X-Site, so these count
// as Greywire, not Prosaurus.

data class VisitRequest(val visitorId: String)

data class FeatureUsageRequest(
    /** A key of the backend's FEATURES registry, such as "sessions" or "lyrics". */
    val feature: String,
    val visitorId: String
)

interface AnalyticsApiService {

    @POST("api/analytics/visit")
    suspend fun recordVisit(
        @Header("Authorization") token: String?,
        @Body request: VisitRequest
    ): Response<MessageResponse>

    @POST("api/analytics/feature")
    suspend fun recordFeatureUsage(
        @Header("Authorization") token: String?,
        @Body request: FeatureUsageRequest
    ): Response<MessageResponse>
}
