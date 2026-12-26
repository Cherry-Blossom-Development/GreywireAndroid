package com.cherryblossomdev.greywire

import android.content.Context
import com.cherryblossomdev.greywire.data.AnalyticsRepository
import com.cherryblossomdev.greywire.data.AuthRepository
import com.cherryblossomdev.greywire.data.BandsRepository
import com.cherryblossomdev.greywire.data.BillingRepository
import com.cherryblossomdev.greywire.data.ChatRepository
import com.cherryblossomdev.greywire.data.FriendsRepository
import com.cherryblossomdev.greywire.data.ModerationRepository
import com.cherryblossomdev.greywire.data.GreywireRepository
import com.cherryblossomdev.greywire.data.LyricsRepository
import com.cherryblossomdev.greywire.data.ProfileRepository
import com.cherryblossomdev.greywire.data.PushTokenRepository
import com.cherryblossomdev.greywire.data.SessionsRepository
import com.cherryblossomdev.greywire.data.SettingsRepository
import com.cherryblossomdev.greywire.data.TokenManager
import com.cherryblossomdev.greywire.network.RetrofitClient
import com.cherryblossomdev.greywire.network.SocketManager

// Simple manual dependency container, as in the Prosaurus app.
class AppContainer(context: Context) {
    val tokenManager by lazy { TokenManager(context) }

    init {
        // Whenever the backend sends a refreshed token, persist it
        RetrofitClient.tokenUpdateCallback = { token -> tokenManager.saveToken(token) }
    }

    val authRepository by lazy { AuthRepository(RetrofitClient.apiService, tokenManager, pushTokenRepository) }
    val pushTokenRepository by lazy { PushTokenRepository(RetrofitClient.apiService, tokenManager) }
    val greywireRepository by lazy { GreywireRepository(RetrofitClient.greywireApiService, tokenManager) }
    val billingRepository by lazy { BillingRepository(RetrofitClient.billingApiService, tokenManager) }
    val socketManager by lazy { SocketManager(tokenManager) }
    val chatRepository by lazy { ChatRepository(RetrofitClient.chatApiService, RetrofitClient.chatUploadApiService, tokenManager, socketManager) }
    val sessionsRepository by lazy { SessionsRepository(RetrofitClient.sessionsApiService, RetrofitClient.sessionsUploadApiService, tokenManager) }
    val bandsRepository by lazy { BandsRepository(RetrofitClient.bandsApiService, RetrofitClient.bandsUploadApiService, tokenManager) }
    val lyricsRepository by lazy { LyricsRepository(RetrofitClient.lyricsApiService, tokenManager) }
    val friendsRepository by lazy { FriendsRepository(RetrofitClient.friendsApiService, tokenManager) }
    val moderationRepository by lazy { ModerationRepository(RetrofitClient.moderationApiService, tokenManager) }
    val settingsRepository by lazy { SettingsRepository(RetrofitClient.settingsApiService, tokenManager) }
    val analyticsRepository by lazy { AnalyticsRepository(RetrofitClient.analyticsApiService, tokenManager) }
    val profileRepository by lazy { ProfileRepository(RetrofitClient.profileApiService, RetrofitClient.profileUploadApiService, tokenManager) }
}
