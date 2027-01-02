package com.example.core

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FahrMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        val db = try {
            FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        } catch (e: Exception) {
            Log.w(TAG, "Firestore unavailable during onNewToken: ${e.message}")
            return
        }
        serviceScope.launch {
            FcmTokenManager.saveTokenForUser(applicationContext, db, uid, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        FahrNotificationChannels.ensureAll(applicationContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val data = message.data
        val rawChannel = data["channel"] ?: data["channelId"]
        val rawType = (data["type"] ?: "").lowercase()
        val channelId = when {
            rawChannel == FahrNotificationChannels.CHAT_MESSAGES || rawType.contains("chat") || rawType.contains("message") ->
                FahrNotificationChannels.CHAT_MESSAGES
            rawChannel == FahrNotificationChannels.ACCOUNT_UPDATES || rawType.contains("account") || rawType.contains("approval") || rawType.contains("deletion") ->
                FahrNotificationChannels.ACCOUNT_UPDATES
            else -> FahrNotificationChannels.RIDE_UPDATES
        }

        val deepLinkType = when (channelId) {
            FahrNotificationChannels.CHAT_MESSAGES -> DeepLinkType.CHAT
            FahrNotificationChannels.ACCOUNT_UPDATES -> DeepLinkType.ACCOUNT
            else -> DeepLinkType.RIDE
        }
        val rideId = data["rideId"]?.takeIf { it.isNotBlank() }

        val title = message.notification?.title
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: data["body"]
            ?: ""

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(FahrNotificationChannels.EXTRA_DEEP_LINK_TYPE, deepLinkType.wireValue)
            if (rideId != null) {
                putExtra(FahrNotificationChannels.EXTRA_RIDE_ID, rideId)
            }
        }
        val requestCode = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (channelId == FahrNotificationChannels.ACCOUNT_UPDATES) {
            NotificationCompat.PRIORITY_DEFAULT
        } else {
            NotificationCompat.PRIORITY_HIGH
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(requestCode, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing: ${e.message}")
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FahrMessagingService"
    }
}
