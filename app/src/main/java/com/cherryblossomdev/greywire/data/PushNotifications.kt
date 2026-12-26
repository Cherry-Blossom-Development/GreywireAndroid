package com.cherryblossomdev.greywire.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cherryblossomdev.greywire.MainActivity
import com.cherryblossomdev.greywire.R
import com.cherryblossomdev.greywire.network.ApiService
import com.cherryblossomdev.greywire.network.FcmTokenRequest
import com.cherryblossomdev.greywire.network.RetrofitClient
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Push notifications (roadmap 5.1), sent by the backend's utilities/fcm.js.
// Each push has a title and text plus data (type, roomId...). With the app in
// the background Android shows it by itself; with the app open it comes to
// GreywireMessagingService, which shows it. Either way a tap opens
// MainActivity with the data as extras, and NavGraph goes to what it's about.

/** Where a tapped notification leads. */
sealed class PushTarget {
    data class Room(val roomId: Int) : PushTarget()
    data class Session(val sessionId: Int) : PushTarget()
    object FriendRequests : PushTarget()
    object BandInvites : PushTarget()

    companion object {
        /** From a push's data; null for a type the app doesn't know. */
        fun from(type: String?, roomId: String?, sessionId: String?): PushTarget? = when (type) {
            "chat_message", "chat_mention" -> roomId?.toIntOrNull()?.let { Room(it) }
            "session_comment", "shortlist_comment" -> sessionId?.toIntOrNull()?.let { Session(it) }
            "friend_request" -> FriendRequests
            "band_invite" -> BandInvites
            else -> null
        }
    }
}

object PushNotifications {
    /** Also in the manifest, for the notifications Android shows by itself. */
    private const val CHANNEL_ID = "greywire_notifications"
    private const val NOTIFICATION_ID = 5101

    /** A tapped notification NavGraph hasn't gone to yet (it waits for sign in and the EULA step). */
    val pending = MutableStateFlow<PushTarget?>(null)

    /** The chat room on screen: its messages are already in view, so they don't notify. */
    @Volatile
    var visibleRoomId: Int? = null
        private set

    fun roomShown(context: Context, roomId: Int) {
        visibleRoomId = roomId
        NotificationManagerCompat.from(context).cancel(roomTag(roomId), NOTIFICATION_ID)
    }

    fun roomHidden(roomId: Int) {
        if (visibleRoomId == roomId) visibleRoomId = null
    }

    /** Takes the target from the intent of a tapped notification, if it is one. */
    fun handleIntent(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        PushTarget.from(
            intent.getStringExtra("type"), intent.getStringExtra("roomId"), intent.getStringExtra("sessionId")
        )?.let { pending.value = it }
    }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Notifications", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Messages, friend requests, band invites and comments"
            }
        )
    }

    /** Shows a push that arrived with the app open. */
    fun show(context: Context, title: String, body: String, data: Map<String, String>) {
        val target = PushTarget.from(data["type"], data["roomId"], data["sessionId"])
        if (target is PushTarget.Room && target.roomId == visibleRoomId) return
        // One notification per room, session or kind; a newer one replaces it
        val tag = when (target) {
            is PushTarget.Room -> roomTag(target.roomId)
            is PushTarget.Session -> "session-${target.sessionId}"
            else -> data["type"] ?: "other"
        }
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        data.forEach { (key, value) -> intent.putExtra(key, value) }
        val open = PendingIntent.getActivity(
            context, tag.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        createChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_greywire)
            .setColor(ContextCompat.getColor(context, R.color.greywire_copper))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(tag, NOTIFICATION_ID, notification)
        } catch (e: SecurityException) { /* notifications aren't allowed */ }
    }

    private fun roomTag(roomId: Int) = "room-$roomId"
}

/**
 * This device's push token on the backend, so pushes reach the signed-in user.
 * The app's X-Site header files it under Greywire. A failure isn't shown: the
 * next launch registers again.
 */
class PushTokenRepository(private val api: ApiService, private val tokenManager: TokenManager) {

    /** After signing in and on each launch. */
    suspend fun register() = withContext(Dispatchers.IO) {
        try {
            register(Tasks.await(FirebaseMessaging.getInstance().token))
        } catch (e: Exception) { /* no Play services, or offline */ }
    }

    suspend fun register(fcmToken: String) {
        val bearerToken = tokenManager.getBearerToken() ?: return
        try {
            api.registerFcmToken(bearerToken, FcmTokenRequest(fcmToken))
        } catch (e: Exception) { /* the next launch tries again */ }
    }

    /** On sign out, with the token being signed out: this device gets no more of the user's pushes. */
    suspend fun unregister(bearerToken: String) = withContext(Dispatchers.IO) {
        try {
            api.removeFcmToken(bearerToken, FcmTokenRequest(Tasks.await(FirebaseMessaging.getInstance().token)))
        } catch (e: Exception) { /* signed out all the same */ }
    }
}

class GreywireMessagingService : FirebaseMessagingService() {

    /** Firebase gave the device a new token. */
    override fun onNewToken(token: String) {
        val tokenManager = TokenManager(applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            PushTokenRepository(RetrofitClient.apiService, tokenManager).register(token)
        }
    }

    /** Only with the app open; otherwise Android shows the notification itself. */
    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        if (!TokenManager(applicationContext).isLoggedIn()) return
        PushNotifications.show(
            this, notification.title ?: getString(R.string.app_name), notification.body.orEmpty(), message.data
        )
    }
}
