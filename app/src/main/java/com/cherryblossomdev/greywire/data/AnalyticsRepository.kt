package com.cherryblossomdev.greywire.data

import androidx.compose.runtime.staticCompositionLocalOf
import com.cherryblossomdev.greywire.network.AnalyticsApiService
import com.cherryblossomdev.greywire.network.FeatureUsageRequest
import com.cherryblossomdev.greywire.network.VisitRequest
import java.util.Collections

/**
 * Usage analytics, as the Prosaurus app and the website record them: one visit
 * per app process, and one touch per feature per process (the web does the same
 * per browser session). Errors are ignored: analytics must never get in the way.
 */
class AnalyticsRepository(
    private val apiService: AnalyticsApiService,
    private val tokenManager: TokenManager
) {
    suspend fun recordVisit() {
        if (visitRecorded) return
        visitRecorded = true
        try {
            apiService.recordVisit(tokenManager.getBearerToken(), VisitRequest(tokenManager.getOrCreateVisitorId()))
        } catch (e: Exception) {
            // Ignored
        }
    }

    /** [feature] is a key of the backend's FEATURES registry (routes/analytics.js). */
    suspend fun recordFeature(feature: String) {
        if (!recordedFeatures.add(feature)) return
        try {
            apiService.recordFeatureUsage(
                tokenManager.getBearerToken(),
                FeatureUsageRequest(feature, tokenManager.getOrCreateVisitorId())
            )
        } catch (e: Exception) {
            // Ignored
        }
    }

    companion object {
        // Per process, not per repository, so a recreated activity doesn't count again
        @Volatile private var visitRecorded = false
        private val recordedFeatures: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

        // The backend's feature keys the app records
        const val SESSIONS = "sessions"
        const val CHAT = "chat"
        const val FRIENDS = "friends"
        const val LYRICS = "lyrics"
        const val BAND_PAGES = "band_pages"
    }
}

/** Lets screens deep in a tab record a feature without passing the repository down. */
val LocalAnalytics = staticCompositionLocalOf<AnalyticsRepository?> { null }
