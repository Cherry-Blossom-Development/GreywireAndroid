package com.cherryblossomdev.greywire.network

import com.cherryblossomdev.greywire.BuildConfig
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.InetAddress
import java.util.concurrent.TimeUnit

// Same client setup as the Prosaurus app (../Android network/RetrofitClient.kt).
object RetrofitClient {

    val BASE_URL = BuildConfig.BASE_URL

    // Called by AppContainer to wire up token persistence: the token the request
    // was sent with, and the refreshed one
    var tokenUpdateCallback: ((sent: String, refreshed: String) -> Unit)? = null

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
    }

    // Save the refreshed token if the server sent one
    private val tokenRefreshInterceptor = Interceptor { chain ->
        val response = chain.proceed(chain.request())
        val sent = chain.request().header("Authorization")?.removePrefix("Bearer ")
        val refreshed = response.header("X-New-Token")
        if (sent != null && refreshed != null) tokenUpdateCallback?.invoke(sent, refreshed)
        response
    }

    // Tags every request for the backend's analytics: the platform (web /
    // android / ios, backend/utilities/platform.js), and through X-Site the
    // site, so the analytics count this app as Greywire, not Prosaurus.
    //
    // X-Site tells the backend this is the Greywire community, not Prosaurus
    // (backend/utilities/site.js). It decides which site's rooms, sessions and
    // bands the app sees, and makes the backend require Greywire membership
    // outside /api/auth, /api/greywire and /api/eula (middleware/greywireAccess.js).
    private val platformInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .addHeader("X-Client-Platform", "android")
            .addHeader("X-Site", "greywire")
            .build()
        chain.proceed(request)
    }

    // Some backend routes read the JWT from a cookie rather than the header
    private val cookieInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val authHeader = originalRequest.header("Authorization")
        val newRequest = if (authHeader != null && authHeader.startsWith("Bearer ")) {
            originalRequest.newBuilder()
                .addHeader("Cookie", "jwtToken=${authHeader.removePrefix("Bearer ")}")
                .build()
        } else {
            originalRequest
        }
        chain.proceed(newRequest)
    }

    // Falls back to direct resolution when emulator DNS fails
    private val fallbackDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return try {
                Dns.SYSTEM.lookup(hostname)
            } catch (e: Exception) {
                val addresses = InetAddress.getAllByName(hostname)
                if (addresses.isNotEmpty()) addresses.toList() else throw e
            }
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .dns(fallbackDns)
        .addInterceptor(platformInterceptor)
        .addInterceptor(cookieInterceptor)
        .addNetworkInterceptor(tokenRefreshInterceptor)
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * For Socket.IO (SocketManager): the same DNS fallback, but no logging or
     * token interceptors. The socket sends its own headers and token.
     */
    val socketHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(fallbackDns)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.MINUTES)
            .build()
    }

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val apiService: ApiService = retrofit.create(ApiService::class.java)

    val greywireApiService: GreywireApiService = retrofit.create(GreywireApiService::class.java)

    val billingApiService: BillingApiService = retrofit.create(BillingApiService::class.java)

    val friendsApiService: FriendsApiService = retrofit.create(FriendsApiService::class.java)
    val moderationApiService: ModerationApiService = retrofit.create(ModerationApiService::class.java)

    val analyticsApiService: AnalyticsApiService = retrofit.create(AnalyticsApiService::class.java)

    val chatApiService: ChatApiService = retrofit.create(ChatApiService::class.java)

    val sessionsApiService: SessionsApiService = retrofit.create(SessionsApiService::class.java)

    val bandsApiService: BandsApiService = retrofit.create(BandsApiService::class.java)

    val lyricsApiService: LyricsApiService = retrofit.create(LyricsApiService::class.java)

    val profileApiService: ProfileApiService = retrofit.create(ProfileApiService::class.java)
    val settingsApiService: SettingsApiService = retrofit.create(SettingsApiService::class.java)

    // Session uploads: sending up to 100 MB, then the backend transcodes the
    // recording before it answers, which can take well over 30 seconds.
    // No body logging: it would copy the whole recording into the log.
    private val uploadRetrofit = retrofit.newBuilder()
        .client(
            okHttpClient.newBuilder()
                .apply { interceptors().remove(loggingInterceptor) }
                .readTimeout(5, TimeUnit.MINUTES)
                .writeTimeout(5, TimeUnit.MINUTES)
                .build()
        )
        .build()

    /** [SessionsApiService] with long timeouts; use it for [SessionsApiService.upload]. */
    val sessionsUploadApiService: SessionsApiService = uploadRetrofit.create(SessionsApiService::class.java)

    /** [ChatApiService] for sending photos and videos (up to 100 MB): long timeouts, no body logging. */
    val chatUploadApiService: ChatApiService = uploadRetrofit.create(ChatApiService::class.java)

    /** [ProfileApiService] without body logging; use it for [ProfileApiService.uploadPhoto]. */
    val profileUploadApiService: ProfileApiService = uploadRetrofit.create(ProfileApiService::class.java)

    /** [BandsApiService] without body logging; use it for [BandsApiService.uploadPageBackground]. */
    val bandsUploadApiService: BandsApiService = uploadRetrofit.create(BandsApiService::class.java)

    /**
     * The Greywire web community, where public pages such as band pages live.
     * Always production: the test backends have no Greywire web front end.
     */
    const val COMMUNITY_URL = "https://community.greywirestudio.com/"

    /** A band's public page on the Greywire community. */
    fun bandPageUrl(bandUrl: String): String = "${COMMUNITY_URL}band/$bandUrl"

    /**
     * A session's share link, as the web's Share gives on Greywire: a public
     * page where anyone with the link can play it, without signing in.
     */
    fun sessionShareUrl(sessionId: Int): String = "${COMMUNITY_URL}sessions/$sessionId"

    /** A file the backend serves from S3, such as a profile photo: `/api/uploads/<path>`. */
    fun uploadUrl(path: String): String = "${BASE_URL}api/uploads/$path"

    /**
     * An HTTP client for streaming media (ExoPlayer), with the same headers as
     * the API calls plus the user's [bearerToken]. The token goes in first so
     * the cookie interceptor copies it into the jwtToken cookie too.
     */
    fun mediaHttpClient(bearerToken: String?): OkHttpClient = okHttpClient.newBuilder()
        .apply {
            if (bearerToken != null) {
                interceptors().add(0, Interceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("Authorization", bearerToken).build())
                })
            }
        }
        .build()
}
