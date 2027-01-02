package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

enum class DeepLinkType(val wireValue: String) {
    RIDE("ride"),
    CHAT("chat"),
    ACCOUNT("account");

    companion object {
        fun fromWire(raw: String?): DeepLinkType? =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) }
    }
}

data class DeepLinkEvent(
    val type: DeepLinkType,
    val rideId: String? = null,
    val nonce: Long = System.nanoTime()
)

object FahrNotificationChannels {
    const val RIDE_UPDATES = "ride_updates"
    const val CHAT_MESSAGES = "chat_messages"
    const val ACCOUNT_UPDATES = "account_updates"
    const val LOCATION_TRACKING = "location_tracking"

    const val EXTRA_DEEP_LINK_TYPE = "fahr_deep_link_type"
    const val EXTRA_RIDE_ID = "fahr_deep_link_ride_id"

    const val LOCATION_NOTIFICATION_ID = 4101

    fun ensureAll(context: Context, language: AppLanguage = AppLanguage.DE) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val strings = stringsFor(language)

        val channels = listOf(
            NotificationChannel(
                RIDE_UPDATES,
                strings.notifChannelRides,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = strings.notifChannelRidesDesc
            },
            NotificationChannel(
                CHAT_MESSAGES,
                strings.notifChannelChat,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = strings.notifChannelChatDesc
            },
            NotificationChannel(
                ACCOUNT_UPDATES,
                strings.notifChannelAccount,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = strings.notifChannelAccountDesc
            },
            NotificationChannel(
                LOCATION_TRACKING,
                strings.notifChannelLocation,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = strings.notifChannelLocationDesc
                setShowBadge(false)
            }
        )
        manager.createNotificationChannels(channels)
    }
}
