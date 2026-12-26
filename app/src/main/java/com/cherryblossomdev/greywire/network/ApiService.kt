package com.cherryblossomdev.greywire.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.POST

// Auth endpoints -- the same Breakroom backend routes the Prosaurus app uses
// (Breakroom/backend/routes/authentication.js).

data class LoginRequest(
    // The backend matches this against handle, email or alternate email
    val handle: String,
    val password: String
)

// The password is hashed on the device (SHA-256 of password + salt), as the
// Prosaurus app and website do; the backend stores hash and salt as given.
data class SignupRequest(
    val handle: String,
    val first_name: String,
    val last_name: String,
    val email: String,
    val hash: String,
    val salt: String
)

data class ForgotPasswordRequest(val email: String)

data class AuthResponse(
    val message: String,
    val token: String? = null
)

data class MeResponse(
    val username: String,
    val userId: Int,
    val isGuest: Boolean = false,
    val greywireMember: Boolean = false
)

// EULA endpoints (Breakroom/backend/routes/eula.js). Greywire shares the
// Prosaurus account, so it shares the same acceptance record.
data class EulaStatusResponse(
    val accepted: Boolean,
    val notificationId: Int? = null,
    val acceptedAt: String? = null
)

data class EulaAcceptResponse(
    val accepted: Boolean
)

data class ErrorResponse(
    val message: String,
    /** A machine-readable reason some endpoints add, e.g. ALREADY_CLAIMED on a claim. */
    val code: String? = null
)

/** This device's Firebase token, for push notifications. */
data class FcmTokenRequest(val fcmToken: String)

interface ApiService {

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    // 201 with a token (the new user is signed in), or 409 if the handle or email is taken
    @POST("api/auth/signup")
    suspend fun signup(@Body request: SignupRequest): Response<AuthResponse>

    // Emails a reset link (to the website, for now). Always 200 for a well-formed
    // request, whether or not the email is registered, so accounts can't be probed.
    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<AuthResponse>

    @GET("api/auth/me")
    suspend fun getMe(@Header("Authorization") token: String): Response<MeResponse>

    @POST("api/auth/logout")
    suspend fun logout(@Header("Authorization") token: String): Response<AuthResponse>

    @POST("api/auth/fcm-token")
    suspend fun registerFcmToken(@Header("Authorization") token: String, @Body request: FcmTokenRequest): Response<AuthResponse>

    @HTTP(method = "DELETE", path = "api/auth/fcm-token", hasBody = true)
    suspend fun removeFcmToken(@Header("Authorization") token: String, @Body request: FcmTokenRequest): Response<AuthResponse>

    @GET("api/eula/status")
    suspend fun getEulaStatus(@Header("Authorization") token: String): Response<EulaStatusResponse>

    @POST("api/eula/accept")
    suspend fun acceptEula(@Header("Authorization") token: String): Response<EulaAcceptResponse>
}
